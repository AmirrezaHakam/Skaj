begin;

-- Identify the caller even when the roster projection contains the entire team.
create function public.skaj_me()
returns table (branch_id uuid, id text, display_name text, role text, default_target_shifts smallint,
               server_ms bigint)
language sql stable security definer set search_path = public as $$
  select s.branch_id, s.id, s.display_name, s.role, s.default_target_shifts,
    floor(extract(epoch from statement_timestamp()) * 1000)::bigint
  from public.staff_profiles s where s.auth_user_id = auth.uid()
    and s.id = skaj_private.actor_id(s.branch_id)
$$;

-- Never send another employee's policy overrides to a staff client.
create function public.skaj_my_policy(p_branch uuid, p_week uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select (w.policy - 'staffOverrides') || jsonb_build_object('staffOverrides',
    case when w.policy -> 'staffOverrides' ? a.id then
      jsonb_build_object(a.id, w.policy -> 'staffOverrides' -> a.id) else '{}'::jsonb end)
  from public.schedule_weeks w cross join lateral skaj_private.actor(p_branch) a
  where w.branch_id = p_branch and w.id = p_week and a.id is not null
$$;

-- Only the trusted first-password function calls this after a verified change and logout.
create function public.skaj_finish_password(p_subject uuid, p_revision bigint)
returns boolean language plpgsql security definer set search_path = public as $$
begin
  update public.staff_profiles s set must_change_password = false, sessions_valid_after = clock_timestamp()
  where s.auth_user_id = p_subject and s.active and s.must_change_password and s.revision = p_revision
    and exists (select from public.branches b where b.id = s.branch_id and b.active);
  return found;
end;
$$;

-- Replace a solver draft in one transaction so swaps never violate occupied-seat uniqueness.
create function public.skaj_replace_draft(p_branch uuid, p_week uuid, p_revision bigint, p_seats jsonb)
returns bigint language plpgsql security definer set search_path = public as $$
declare
  w public.schedule_weeks;
  next_version bigint;
begin
  if not skaj_private.is_scheduler(p_branch) then raise insufficient_privilege; end if;
  select * into w from public.schedule_weeks where branch_id = p_branch and id = p_week for update;
  if not found or w.archived_at is not null then raise insufficient_privilege; end if;
  if w.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Week revision changed';
  end if;
  if jsonb_typeof(p_seats) is distinct from 'array' or jsonb_array_length(p_seats) not between 7 and 200
    or (select count(distinct seat ->> 'day') from jsonb_array_elements(p_seats) seat) <> 7 then
    raise invalid_parameter_value;
  end if;
  next_version := w.draft_version;
  if w.version_snapshots ? next_version::text then
    next_version := next_version + 1;
  else
    delete from public.schedule_assignments
      where branch_id = p_branch and week_id = p_week and version = next_version;
  end if;
  insert into public.schedule_assignments (branch_id, week_id, version, day, slot_id, station,
    time_label, slot_index, staff_id, locked, unassigned_reason)
  select p_branch, p_week, next_version, a.day, a.slot_id, a.station,
    a.time_label, a.slot_index, a.staff_id, a.locked, a.unassigned_reason
  from jsonb_populate_recordset(null::public.schedule_assignments, p_seats) a;
  if exists (
    select from public.schedule_assignments a join public.staff_profiles s
      on s.branch_id = a.branch_id and s.id = a.staff_id
    where a.branch_id = p_branch and a.week_id = p_week and a.version = next_version
      and (not s.active or (a.station = 'BakerOpen' and not s.can_baker_open)
        or (a.station in ('MorningCashier', 'NightCashier') and not s.can_cashier)
        or (a.station = 'Salon' and not s.can_floor)
        or (a.station in ('MorningCashier', 'NightCashier', 'Salon') and s.role in ('manager','assistant_manager')))
  ) then raise invalid_parameter_value; end if;
  update public.schedule_weeks set draft_version = next_version
    where branch_id = p_branch and id = p_week returning revision into p_revision;
  return p_revision;
end;
$$;

revoke all on function public.skaj_me(), public.skaj_my_policy(uuid, uuid),
  public.skaj_finish_password(uuid, bigint), public.skaj_replace_draft(uuid, uuid, bigint, jsonb)
  from public, anon, authenticated;
grant execute on function public.skaj_me(), public.skaj_my_policy(uuid, uuid),
  public.skaj_replace_draft(uuid, uuid, bigint, jsonb) to authenticated;
grant execute on function public.skaj_finish_password(uuid, bigint) to service_role;
commit;
