begin;

-- NULL means an older draft has never been checked. 0 records an explicit empty baseline.
alter table public.schedule_weeks add column draft_predecessor_version bigint
  check (draft_predecessor_version >= 0);

create function skaj_private.lock_cycle(p_branch uuid, p_week uuid)
returns public.schedule_weeks language plpgsql set search_path = public as $$
declare
  start_ms bigint;
  w public.schedule_weeks;
begin
  if not skaj_private.is_scheduler(p_branch) then raise insufficient_privilege; end if;
  select starts_at_ms into strict start_ms from public.schedule_weeks
    where branch_id = p_branch and id = p_week;
  -- Serialize adjacent publications even if a missing week is created concurrently.
  perform 1 from public.branches where id = p_branch for no key update;
  perform 1 from public.schedule_weeks where branch_id = p_branch
    and starts_at_ms between start_ms - 604800000 and start_ms + 604800000
    order by starts_at_ms for update;
  select * into strict w from public.schedule_weeks where branch_id = p_branch and id = p_week;
  if w.archived_at is not null then raise insufficient_privilege; end if;
  return w;
end;
$$;

create function skaj_private.check_cycle(w public.schedule_weeks, predecessor bigint)
returns void language plpgsql set search_path = public as $$
declare
  previous_version bigint;
begin
  select published_version into previous_version from public.schedule_weeks
    where branch_id = w.branch_id and starts_at_ms = w.starts_at_ms - 604800000;
  if coalesce(previous_version, 0) is distinct from predecessor then
    raise exception using errcode = 'PT409', message = 'Predecessor changed, regenerate draft';
  end if;

  -- Hold the same roster through validation and the published snapshot.
  perform 1 from public.staff_profiles where branch_id = w.branch_id order by id for share;
  if exists (
    with cycle as (
      select a.staff_id, a.station, a.day + ((b.starts_at_ms - w.starts_at_ms) / 86400000) as day_index
      from public.schedule_weeks b join public.schedule_assignments a
        on a.branch_id = b.branch_id and a.week_id = b.id
        and a.version = case when b.id = w.id then w.draft_version else b.published_version end
      where b.branch_id = w.branch_id and b.starts_at_ms in
        (w.starts_at_ms - 604800000, w.starts_at_ms, w.starts_at_ms + 604800000)
        and a.staff_id is not null
    )
    select from cycle n join cycle m on n.staff_id = m.staff_id and n.day_index + 1 = m.day_index
    where n.day_index between -1 and 6
      and n.station in ('CloseSupervisor','CloseBar','NightCashier','Salon')
      and m.station in ('OpenSupervisor','OpenBar','BakerOpen','MorningCashier')
  ) then raise exception using errcode = 'PT409', message = 'Night followed by morning'; end if;

  if exists (
    select from public.schedule_assignments a
    join public.staff_profiles s on s.branch_id = a.branch_id and s.id = a.staff_id
    left join public.availability_submissions r on r.branch_id = a.branch_id
      and r.week_id = a.week_id and r.staff_id = a.staff_id
    cross join lateral (select coalesce(r.selections -> a.day::text, '{}') as choice) d
    where a.branch_id = w.branch_id and a.week_id = w.id and a.version = w.draft_version
    group by s.branch_id, s.id, r.target
    having count(*) > (case when s.role in ('manager','assistant_manager') then 4
      else coalesce(r.target, s.default_target_shifts) end)
      or bool_or(not s.active or (s.role = 'barista' and
          (r.staff_id is null or a.station in ('OpenSupervisor','CloseSupervisor')))
        or (a.station = 'BakerOpen' and not s.can_baker_open)
        or (a.station in ('MorningCashier','NightCashier') and not s.can_cashier)
        or (a.station = 'Salon' and not s.can_floor)
        or (s.role in ('manager','assistant_manager') and a.station in ('MorningCashier','NightCashier','Salon'))
        or (r.staff_id is not null and (a.day < 5 or choice @> '{"specialConditions":true}')
          and (choice @> '{"off":true}' or not coalesce(choice -> 'shifts' ?| array['Open',
            case when a.station = 'Middle' then 'Mid'
              when a.station in ('OpenSupervisor','OpenBar','BakerOpen','MorningCashier') then 'Morning'
              else 'Night' end], false))))
  ) then raise exception using errcode = 'PT409', message = 'Roster, quota or availability conflict'; end if;
end;
$$;

-- Reuse the versioned insert and atomic publication logic. Remove direct access to both old entry points.
alter function public.skaj_replace_draft(uuid,uuid,bigint,jsonb) set schema skaj_private;
alter function public.skaj_publish_week(uuid,uuid,bigint) set schema skaj_private;
revoke all on function skaj_private.lock_cycle(uuid,uuid),
  skaj_private.check_cycle(public.schedule_weeks,bigint),
  skaj_private.skaj_replace_draft(uuid,uuid,bigint,jsonb),
  skaj_private.skaj_publish_week(uuid,uuid,bigint) from public, anon, authenticated;

create function public.skaj_replace_draft(p_branch uuid, p_week uuid, p_revision bigint,
  p_seats jsonb, p_predecessor bigint)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  w public.schedule_weeks;
begin
  perform skaj_private.lock_cycle(p_branch, p_week);
  perform skaj_private.skaj_replace_draft(p_branch, p_week, p_revision, p_seats);
  update public.schedule_weeks set draft_predecessor_version = p_predecessor
    where branch_id = p_branch and id = p_week returning * into w;
  perform skaj_private.check_cycle(w, p_predecessor);
  return w.revision;
end;
$$;

create function skaj_private.active_roster(p_branch uuid)
returns jsonb language sql stable set search_path = public as $$
    select coalesce(jsonb_agg(jsonb_build_object('id', id, 'display_name', display_name, 'role', role,
      'star_rating', star_rating, 'can_baker_open', can_baker_open, 'can_cashier', can_cashier,
      'can_floor', can_floor, 'default_target_shifts', default_target_shifts) order by display_name, id), '[]')
    from public.staff_profiles where branch_id = p_branch and active
$$;
revoke all on function skaj_private.active_roster(uuid) from public, anon, authenticated;

create function public.skaj_publish_week(p_branch uuid, p_week uuid, p_revision bigint)
returns public.schedule_weeks language plpgsql security definer set search_path = public as $$
declare
  w public.schedule_weeks;
begin
  w := skaj_private.lock_cycle(p_branch, p_week);
  if w.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Week revision changed';
  end if;
  if w.published_version = w.draft_version then return w; end if;
  perform skaj_private.check_cycle(w, w.draft_predecessor_version);
  update public.schedule_weeks set roster_snapshot = skaj_private.active_roster(p_branch)
    where branch_id = p_branch and id = p_week returning revision into p_revision;
  return skaj_private.skaj_publish_week(p_branch, p_week, p_revision);
end;
$$;

revoke all on function public.skaj_replace_draft(uuid,uuid,bigint,jsonb,bigint),
  public.skaj_publish_week(uuid,uuid,bigint) from public, anon;
grant execute on function public.skaj_replace_draft(uuid,uuid,bigint,jsonb,bigint),
  public.skaj_publish_week(uuid,uuid,bigint) to authenticated;

-- Copy only recurring choices. Every other mutable input comes from the new week's defaults.
create function public.skaj_clone_week(p_branch uuid, p_week uuid, p_revision bigint, p_calendar jsonb)
returns uuid language plpgsql security definer set search_path = public as $$
declare
  source_week public.schedule_weeks;
  target_id uuid;
  start_ms bigint;
  recurring jsonb;
begin
  if skaj_private.actor_role(p_branch) is distinct from 'manager' then raise insufficient_privilege; end if;
  select * into strict source_week from public.schedule_weeks
    where branch_id = p_branch and id = p_week for share;
  start_ms := source_week.starts_at_ms + 604800000;
  select id into target_id from public.schedule_weeks where branch_id = p_branch and starts_at_ms = start_ms;
  if found then return target_id; end if;
  if source_week.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Source changed';
  end if;
  select coalesce(jsonb_object_agg(key, value - 'bonusEdits'), '{}') into recurring
    from jsonb_each(source_week.policy -> 'staffOverrides') where value ? 'offDaysByTarget';
  insert into public.schedule_weeks (branch_id, starts_at_ms, locks_at_ms, dates, range_label, status_label,
    compact_status_label, second_hall_days, leadership_modes, policy, roster_snapshot, cloned_from)
  values (p_branch, start_ms, start_ms - 172800000, p_calendar -> 'dates', p_calendar ->> 'range_label',
    p_calendar ->> 'status_label', p_calendar ->> 'compact_status_label', source_week.second_hall_days,
    source_week.leadership_modes, source_week.policy || jsonb_build_object('staffOverrides', recurring),
    skaj_private.active_roster(p_branch), p_week)
  on conflict (branch_id, starts_at_ms) do nothing returning id into target_id;
  if not found then
    select id into strict target_id from public.schedule_weeks where branch_id = p_branch and starts_at_ms = start_ms;
  end if;
  return target_id;
end;
$$;

create function public.skaj_archive_week(p_branch uuid, p_week uuid, p_revision bigint)
returns void language plpgsql security definer set search_path = public as $$
begin
  if skaj_private.actor_role(p_branch) is distinct from 'manager' then raise insufficient_privilege; end if;
  update public.schedule_weeks set archived_at = clock_timestamp()
    where branch_id = p_branch and id = p_week and revision = p_revision and archived_at is null
      and published_version = draft_version and starts_at_ms + 604800000 <= extract(epoch from now()) * 1000;
  if not found then raise exception using errcode = 'PT409', message = 'Completed publication required'; end if;
end;
$$;

revoke all on function public.skaj_clone_week(uuid,uuid,bigint,jsonb),
  public.skaj_archive_week(uuid,uuid,bigint) from public, anon;
grant execute on function public.skaj_clone_week(uuid,uuid,bigint,jsonb),
  public.skaj_archive_week(uuid,uuid,bigint) to authenticated;

commit;
