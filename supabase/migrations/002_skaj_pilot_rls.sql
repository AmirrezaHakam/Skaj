begin;

revoke execute on all functions in schema skaj_private from public, anon, authenticated;
grant usage on schema skaj_private to authenticated;

create function skaj_private.actor(p_branch uuid, p_allow_gate boolean default false)
returns public.staff_profiles
language sql stable security definer set search_path = public
as $$
  select s from public.staff_profiles s join public.branches b on b.id = s.branch_id
  where s.branch_id = p_branch and s.auth_user_id = (select auth.uid())
    and s.active and b.active and (p_allow_gate or not s.must_change_password)
    and (s.sessions_valid_after is null or case
      when auth.jwt() ->> 'iat' ~ '^[0-9]{1,12}$' then
        to_timestamp((auth.jwt() ->> 'iat')::double precision) >= s.sessions_valid_after
      else false end)
$$;

create function skaj_private.actor_role(p_branch uuid) returns text
language sql stable security definer set search_path = public
as $$ select (skaj_private.actor(p_branch)).role $$;

create function skaj_private.actor_id(p_branch uuid) returns text
language sql stable security definer set search_path = public
as $$ select (skaj_private.actor(p_branch)).id $$;

create function skaj_private.is_scheduler(p_branch uuid) returns boolean
language sql stable security definer set search_path = public
as $$ select coalesce(skaj_private.actor_role(p_branch) in ('manager', 'assistant_manager'), false) $$;

create function skaj_private.is_open_week(p_branch uuid, p_week uuid) returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (select from public.schedule_weeks w where w.branch_id = p_branch and w.id = p_week
    and w.archived_at is null and extract(epoch from statement_timestamp()) * 1000 < w.locks_at_ms)
$$;

create function skaj_private.is_published_version(p_branch uuid, p_week uuid, p_version bigint) returns boolean
language sql stable security definer set search_path = public
as $$
  select exists (select from public.schedule_weeks w
    where w.branch_id = p_branch and w.id = p_week and w.published_version = p_version)
$$;

grant execute on function skaj_private.actor_role(uuid), skaj_private.actor_id(uuid),
  skaj_private.is_scheduler(uuid), skaj_private.is_open_week(uuid, uuid),
  skaj_private.is_published_version(uuid, uuid, bigint) to authenticated;

grant usage on schema skaj_private to service_role;
grant execute on function skaj_private.day_set(jsonb), skaj_private.jalali_dates(jsonb),
  skaj_private.selections_valid(jsonb), skaj_private.policy_valid(jsonb), skaj_private.quota_map_valid(jsonb)
  to service_role;

grant select on public.branches, public.schedule_weeks, public.availability_submissions,
  public.schedule_assignments to authenticated;
grant select (branch_id, id, display_name, role, star_rating, can_baker_open,
  can_cashier, can_floor, default_target_shifts, active, must_change_password, revision, updated_at)
  on public.staff_profiles to authenticated;
grant select, insert, update, delete on public.branches, public.staff_profiles,
  public.schedule_weeks, public.availability_submissions, public.schedule_assignments to service_role;

create policy branch_members_read on public.branches for select to authenticated
  using (skaj_private.actor_role(id) is not null);

create policy profile_self_or_scheduler_read on public.staff_profiles for select to authenticated
  using (skaj_private.is_scheduler(branch_id) or id = skaj_private.actor_id(branch_id));

create policy weeks_scheduler_read on public.schedule_weeks for select to authenticated
  using (skaj_private.is_scheduler(branch_id));

create policy submissions_self_open_or_scheduler_read on public.availability_submissions for select to authenticated
  using (skaj_private.is_scheduler(branch_id)
    or (staff_id = skaj_private.actor_id(branch_id) and skaj_private.is_open_week(branch_id, week_id)));

create policy assignments_self_published_or_scheduler_read on public.schedule_assignments for select to authenticated
  using (skaj_private.is_scheduler(branch_id)
    or (staff_id = skaj_private.actor_id(branch_id)
      and skaj_private.is_published_version(branch_id, week_id, version)));

create function public.skaj_password_gate()
returns table (must_change_password boolean)
language sql stable security definer set search_path = public
as $$
  select (actor.profile).must_change_password
  from public.branches b cross join lateral (select skaj_private.actor(b.id, true) profile) actor
  where (actor.profile).id is not null
$$;

create function public.skaj_personnel_codes(p_branch uuid)
returns table (staff_id text, personnel_code text)
language sql stable security definer set search_path = public
as $$
  select s.id, s.personnel_code from public.staff_profiles s where s.branch_id = p_branch
    and (s.id = skaj_private.actor_id(p_branch) or skaj_private.actor_role(p_branch) = 'manager')
$$;

create function public.skaj_week_status(p_branch uuid)
returns table (id uuid, starts_at_ms bigint, locks_at_ms bigint, dates jsonb, range_label text,
  status_label text, compact_status_label text, published_at timestamptz, archived_at timestamptz)
language sql stable security definer set search_path = public
as $$
  select w.id, w.starts_at_ms, w.locks_at_ms, w.dates, w.range_label, w.status_label,
    w.compact_status_label, w.published_at, w.archived_at
  from public.schedule_weeks w where w.branch_id = p_branch
    and skaj_private.actor_role(p_branch) is not null
  order by w.starts_at_ms
$$;

create function public.skaj_submit_availability(
  p_branch uuid, p_week uuid, p_target smallint, p_selections jsonb,
  p_expected_count integer, p_request uuid
) returns public.availability_submissions
language plpgsql security definer set search_path = public
as $$
declare
  actor public.staff_profiles := skaj_private.actor(p_branch);
  week public.schedule_weeks;
  submission public.availability_submissions;
  quota integer;
  allowed_edits integer;
  overrides jsonb;
  rest_days integer;
begin
  if actor.id is null then raise insufficient_privilege; end if;
  select * into week from public.schedule_weeks where branch_id = p_branch and id = p_week for update;
  if not found then raise insufficient_privilege; end if;
  select * into submission from public.availability_submissions
    where branch_id = p_branch and week_id = p_week and staff_id = actor.id;
  if submission.request_id = p_request then
    if submission.target is distinct from p_target or submission.selections is distinct from p_selections then
      raise exception using errcode = '23505', message = 'Conflicting submission request';
    end if;
    return submission;
  end if;
  if week.archived_at is not null or extract(epoch from clock_timestamp()) * 1000 >= week.locks_at_ms then
    raise insufficient_privilege using message = 'Week is locked';
  end if;
  if p_request is null or p_expected_count is distinct from coalesce(submission.submit_count, 0) then
    raise exception using errcode = 'PT409', message = 'Submission count changed';
  end if;
  if submission.target = p_target and submission.selections = p_selections then
    return submission;
  end if;
  if p_target is null or p_target not between 4 and 6
    or (actor.role in ('manager', 'assistant_manager') and p_target <> 4)
    or skaj_private.selections_valid(p_selections) is not true then
    raise invalid_parameter_value using message = 'Invalid target or day selections';
  end if;
  overrides := week.policy -> 'staffOverrides' -> actor.id;
  quota := coalesce((overrides -> 'offDaysByTarget' ->> p_target::text)::integer,
    (week.policy -> 'offDaysByTarget' ->> p_target::text)::integer, case when p_target = 4 then 2 else 1 end);
  allowed_edits := coalesce((week.policy ->> 'allowedPostSubmitEdits')::integer, 1)
    + coalesce((overrides ->> 'bonusEdits')::integer, 0);
  if p_expected_count > allowed_edits then
    raise insufficient_privilege using message = 'Submission edit allowance exhausted';
  end if;
  select count(*) into rest_days from jsonb_each(p_selections) as d(day, selection)
    where selection @> '{"off": true}' and (day::int < 5 or selection @> '{"specialConditions": true}');
  if rest_days > quota or exists (
    select from generate_series(0, 6) as d(day)
    cross join lateral (select coalesce(p_selections -> d.day::text, '{}') selection) s
    where (day < 5 or s.selection @> '{"specialConditions": true}')
      and ((day >= 5 and coalesce(s.selection ->> 'note', '') !~ '[^[:space:]]')
        or (not s.selection @> '{"off": true}' and coalesce(jsonb_array_length(s.selection -> 'shifts'), 0) = 0))
  ) or not exists (
    select from jsonb_each(p_selections) as d(day, selection)
    where (day::int < 5 or selection @> '{"specialConditions": true}')
      and not selection @> '{"off": true}' and selection -> 'shifts' ? 'Mid'
  ) or exists (
    select from jsonb_each(p_selections) as d(day, selection)
    where not selection @> '{"off": true}'
      and (day::int < 5 or selection @> '{"specialConditions": true}')
      and selection -> 'shifts' ? 'Morning'
      and p_selections -> (day::int - 1)::text -> 'shifts' ? 'Night'
      and not (p_selections -> (day::int - 1)::text @> '{"off": true}')
      and (day::int <= 5 or p_selections -> (day::int - 1)::text @> '{"specialConditions": true}')
  ) then
    raise invalid_parameter_value using message = 'Invalid weekly availability';
  end if;
  insert into public.availability_submissions (branch_id, week_id, staff_id, target, selections,
    policy_snapshot, submit_count, submitted_at, request_id)
  values (p_branch, p_week, actor.id, p_target, p_selections, week.policy,
    p_expected_count + 1, clock_timestamp(), p_request)
  on conflict (branch_id, week_id, staff_id) do update set target = excluded.target,
    selections = excluded.selections, policy_snapshot = excluded.policy_snapshot,
    submit_count = excluded.submit_count, submitted_at = excluded.submitted_at, request_id = excluded.request_id
  returning * into submission;
  update public.schedule_weeks set updated_at = clock_timestamp() where branch_id = p_branch and id = p_week;
  return submission;
end;
$$;

create function public.skaj_update_staff(p_branch uuid, p_id text, p_revision bigint, p_patch jsonb)
returns bigint
language plpgsql security definer set search_path = public
as $$
declare
  actor_role text := skaj_private.actor_role(p_branch);
  profile public.staff_profiles;
begin
  if (actor_role in ('manager', 'assistant_manager')) is not true then raise insufficient_privilege; end if;
  if jsonb_typeof(p_patch) is distinct from 'object' or p_patch = '{}'
    or p_patch - array['display_name', 'star_rating', 'can_baker_open', 'can_cashier', 'can_floor',
      'default_target_shifts', 'active'] <> '{}' then
    raise invalid_parameter_value using message = 'Invalid profile patch';
  end if;
  select * into profile from public.staff_profiles where branch_id = p_branch and id = p_id for update;
  if not found or profile.role = 'manager' or (actor_role = 'assistant_manager' and profile.role = 'assistant_manager')
    or profile.auth_user_id is null then raise insufficient_privilege; end if;
  if profile.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Profile revision changed';
  end if;
  select * into profile from jsonb_populate_record(profile, p_patch);
  update public.staff_profiles set display_name = profile.display_name, star_rating = profile.star_rating,
    can_baker_open = profile.can_baker_open, can_cashier = profile.can_cashier, can_floor = profile.can_floor,
    default_target_shifts = profile.default_target_shifts, active = profile.active
    where branch_id = p_branch and id = p_id returning revision into p_revision;
  return p_revision;
end;
$$;

create function public.skaj_save_assignment(
  p_branch uuid, p_week uuid, p_version bigint, p_day smallint, p_slot text, p_revision bigint, p_patch jsonb
) returns public.schedule_assignments
language plpgsql security definer set search_path = public
as $$
declare
  week public.schedule_weeks;
  seat public.schedule_assignments;
begin
  if not skaj_private.is_scheduler(p_branch) then raise insufficient_privilege; end if;
  if jsonb_typeof(p_patch) is distinct from 'object' or p_patch = '{}'
    or p_patch - array['station', 'time_label', 'slot_index', 'staff_id', 'locked', 'unassigned_reason'] <> '{}' then
    raise invalid_parameter_value using message = 'Invalid assignment patch';
  end if;
  select * into week from public.schedule_weeks where branch_id = p_branch and id = p_week for update;
  if not found or week.archived_at is not null or week.version_snapshots ? p_version::text
    or week.draft_version is distinct from p_version then raise insufficient_privilege; end if;
  select * into seat from public.schedule_assignments where branch_id = p_branch and week_id = p_week
    and version = p_version and day = p_day and slot_id = p_slot;
  if seat.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Assignment revision changed';
  end if;
  if seat.revision is null then seat.locked := false; end if;
  select * into seat from jsonb_populate_record(seat, p_patch);
  if seat.staff_id is not null and not exists (
    select from public.staff_profiles s where s.branch_id = p_branch and s.id = seat.staff_id and s.active
      and (seat.station <> 'BakerOpen' or s.can_baker_open)
      and (seat.station not in ('MorningCashier', 'NightCashier')
        or (s.can_cashier and s.role not in ('manager', 'assistant_manager')))
      and (seat.station <> 'Salon' or (s.can_floor and s.role not in ('manager', 'assistant_manager')))
  ) then raise invalid_parameter_value using message = 'Staff is not eligible for this assignment'; end if;
  insert into public.schedule_assignments (branch_id, week_id, version, day, slot_id, station,
    time_label, slot_index, staff_id, locked, unassigned_reason)
  values (p_branch, p_week, p_version, p_day, p_slot, seat.station, seat.time_label, seat.slot_index,
    seat.staff_id, seat.locked, seat.unassigned_reason)
  on conflict (branch_id, week_id, version, day, slot_id) do update set station = excluded.station,
    time_label = excluded.time_label, slot_index = excluded.slot_index, staff_id = excluded.staff_id,
    locked = excluded.locked, unassigned_reason = excluded.unassigned_reason
  returning * into seat;
  update public.schedule_weeks set updated_at = clock_timestamp() where branch_id = p_branch and id = p_week;
  return seat;
end;
$$;

create function public.skaj_save_week(p_branch uuid, p_week uuid, p_revision bigint, p_patch jsonb)
returns public.schedule_weeks
language plpgsql security definer set search_path = public
as $$
declare
  week public.schedule_weeks;
  new_draft boolean;
begin
  if not skaj_private.is_scheduler(p_branch) then raise insufficient_privilege; end if;
  if jsonb_typeof(p_patch) is distinct from 'object' or p_patch = '{}'
    or p_patch - array['starts_at_ms', 'locks_at_ms', 'dates', 'range_label', 'status_label',
      'compact_status_label', 'holidays', 'extra_salon_days', 'second_hall_days', 'leadership_modes',
      'leadership_pre_assignments', 'policy', 'roster_snapshot'] <> '{}' then
    raise invalid_parameter_value using message = 'Invalid week patch';
  end if;
  if p_week is null then
    if p_revision is not null or skaj_private.actor_role(p_branch) <> 'manager' then raise insufficient_privilege; end if;
    select * into week from jsonb_populate_record(null::public.schedule_weeks, p_patch);
    insert into public.schedule_weeks (branch_id, starts_at_ms, locks_at_ms, dates, range_label, status_label,
      compact_status_label, holidays, extra_salon_days, second_hall_days, leadership_modes,
      leadership_pre_assignments, policy, roster_snapshot)
    values (p_branch, week.starts_at_ms, week.locks_at_ms, week.dates, week.range_label, week.status_label,
      week.compact_status_label, coalesce(week.holidays, '[]'), coalesce(week.extra_salon_days, '[]'),
      week.second_hall_days, coalesce(week.leadership_modes, '{}'),
      coalesce(week.leadership_pre_assignments, '{}'), week.policy, week.roster_snapshot)
    returning * into week;
    return week;
  end if;
  if p_patch ?| array['starts_at_ms', 'locks_at_ms', 'dates'] then
    raise invalid_parameter_value using message = 'Week identity is immutable';
  end if;
  select * into week from public.schedule_weeks where branch_id = p_branch and id = p_week for update;
  if not found or week.archived_at is not null then raise insufficient_privilege; end if;
  if week.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Week revision changed';
  end if;
  new_draft := week.version_snapshots ? week.draft_version::text;
  if new_draft then
    insert into public.schedule_assignments (branch_id, week_id, version, day, slot_id, station,
      time_label, slot_index, staff_id, locked, unassigned_reason)
    select branch_id, week_id, week.draft_version + 1, day, slot_id, station,
      time_label, slot_index, staff_id, locked, unassigned_reason
    from public.schedule_assignments where branch_id = p_branch and week_id = p_week and version = week.draft_version;
  end if;
  select * into week from jsonb_populate_record(week, p_patch);
  update public.schedule_weeks set range_label = week.range_label, status_label = week.status_label,
    compact_status_label = week.compact_status_label, holidays = week.holidays,
    extra_salon_days = week.extra_salon_days, second_hall_days = week.second_hall_days,
    leadership_modes = week.leadership_modes, leadership_pre_assignments = week.leadership_pre_assignments,
    policy = week.policy, roster_snapshot = week.roster_snapshot,
    draft_version = case when new_draft then week.draft_version + 1 else week.draft_version end
    where branch_id = p_branch and id = p_week returning * into week;
  return week;
end;
$$;

create function public.skaj_publish_week(p_branch uuid, p_week uuid, p_revision bigint)
returns public.schedule_weeks
language plpgsql security definer set search_path = public
as $$
declare
  week public.schedule_weeks;
  snapshot jsonb;
begin
  if not skaj_private.is_scheduler(p_branch) then raise insufficient_privilege; end if;
  select * into week from public.schedule_weeks where branch_id = p_branch and id = p_week for update;
  if not found or week.archived_at is not null then raise insufficient_privilege; end if;
  if week.revision is distinct from p_revision then
    raise exception using errcode = 'PT409', message = 'Week revision changed';
  end if;
  if week.published_version = week.draft_version then return week; end if;
  if not exists (select from public.schedule_assignments
    where branch_id = p_branch and week_id = p_week and version = week.draft_version) then
    raise invalid_parameter_value using message = 'Draft contains no seats';
  end if;
  select jsonb_build_object(
    'config', to_jsonb(week) - array['version_snapshots', 'previous_published_version', 'published_at', 'published_version'],
    'requests', coalesce(jsonb_agg(to_jsonb(s) order by s.staff_id), '[]'::jsonb)
  ) into snapshot from public.availability_submissions s where s.branch_id = p_branch and s.week_id = p_week;
  update public.schedule_weeks set previous_published_version = published_version,
    published_version = draft_version, published_at = clock_timestamp(),
    version_snapshots = version_snapshots || jsonb_build_object(draft_version::text, snapshot)
    where branch_id = p_branch and id = p_week returning * into week;
  return week;
end;
$$;

create function public.skaj_seed_reserve(p_branch jsonb, p_staff jsonb)
returns table (personnel_code text, auth_user_id uuid, provision_request_id uuid)
language plpgsql security definer set search_path = public
as $$
declare pilot_id uuid;
begin
  insert into public.branches (slug, display_name, timezone)
  values (p_branch ->> 'slug', p_branch ->> 'display_name', p_branch ->> 'timezone')
  on conflict (slug) do nothing;
  select b.id into pilot_id from public.branches b where b.slug = p_branch ->> 'slug' and b.active for update;
  if pilot_id is null or jsonb_array_length(p_staff) is distinct from 16
    or (select count(distinct s ->> 'id') from jsonb_array_elements(p_staff) s) <> 16 then
    raise invalid_parameter_value using message = 'Invalid pilot roster';
  end if;
  insert into public.staff_profiles (branch_id, id, personnel_code, display_name, role, star_rating,
    can_baker_open, can_cashier, can_floor, default_target_shifts)
  select pilot_id, s.id, s.personnel_code, s.display_name, s.role, s.star_rating,
    s.can_baker_open, s.can_cashier, s.can_floor, s.default_target_shifts
  from jsonb_to_recordset(p_staff) as s(id text, personnel_code text, display_name text, role text,
    star_rating smallint, can_baker_open boolean, can_cashier boolean, can_floor boolean, default_target_shifts smallint)
  on conflict (branch_id, id) do nothing;
  if exists (select from jsonb_array_elements(p_staff) s where not exists (
    select from public.staff_profiles p where p.branch_id = pilot_id
      and p.id = s ->> 'id' and p.personnel_code = s ->> 'personnel_code' and p.provisioned_by is null
  )) then raise unique_violation using message = 'Pilot roster identity conflict'; end if;
  return query select p.personnel_code, p.auth_user_id, p.provision_request_id
    from public.staff_profiles p join jsonb_array_elements(p_staff) s
      on p.id = s ->> 'id' and p.personnel_code = s ->> 'personnel_code'
    where p.branch_id = pilot_id order by p.personnel_code;
end;
$$;

create function skaj_private.may_provision(actor_role text, new_role text) returns boolean
language sql immutable set search_path = public
as $$
  select coalesce((actor_role in ('manager', 'assistant_manager') and new_role in ('shift_supervisor', 'barista'))
    or (actor_role = 'manager' and new_role = 'assistant_manager'), false)
$$;

create function public.skaj_reserve_staff(p_actor uuid, p_issued_at bigint, p_request uuid, p_profile jsonb)
returns table (staff_id text, linked boolean)
language plpgsql security definer set search_path = public
as $$
declare
  actor public.staff_profiles;
  profile public.staff_profiles;
  fingerprint bytea := sha256(convert_to(p_profile::text, 'UTF8'));
begin
  select s.* into actor from public.staff_profiles s join public.branches b on b.id = s.branch_id
    where s.auth_user_id = p_actor and s.active and b.active and not s.must_change_password
      and p_issued_at is not null
      and (s.sessions_valid_after is null or to_timestamp(p_issued_at) >= s.sessions_valid_after)
    for update of s;
  if not skaj_private.may_provision(actor.role, p_profile ->> 'role') then raise insufficient_privilege; end if;
  if p_request is null then raise invalid_parameter_value; end if;
  if not exists (select from public.staff_profiles where provision_request_id = p_request)
    and (select count(*) from public.staff_profiles
      where provisioned_by = p_actor and provisioned_at > clock_timestamp() - interval '1 minute') >= 10 then
    raise exception using errcode = 'PT429', message = 'Provisioning rate limit exceeded';
  end if;
  select * into profile from jsonb_populate_record(null::public.staff_profiles, p_profile);
  insert into public.staff_profiles (branch_id, id, personnel_code, display_name, role, star_rating,
    can_baker_open, can_cashier, can_floor, default_target_shifts, provision_request_id, provisioned_by,
    provision_fingerprint)
  values (actor.branch_id, gen_random_uuid()::text, profile.personnel_code, profile.display_name, profile.role,
    profile.star_rating, profile.can_baker_open, profile.can_cashier, profile.can_floor,
    profile.default_target_shifts, p_request, actor.auth_user_id, fingerprint)
  on conflict (provision_request_id) do nothing;
  if not found and not exists (
    select from public.staff_profiles p where p.provision_request_id = p_request
      and p.branch_id = actor.branch_id and p.provisioned_by = actor.auth_user_id
      and p.provision_fingerprint = fingerprint
  ) then raise unique_violation using message = 'Conflicting provisioning request'; end if;
  return query select p.id, p.auth_user_id is not null from public.staff_profiles p
    where p.provision_request_id = p_request and p.branch_id = actor.branch_id;
end;
$$;

-- Runs inside the Auth creation transaction. A failed link also rolls back Auth.
create function skaj_private.link_provisioned_staff() returns trigger
language plpgsql security definer set search_path = public
as $$
declare
  profile public.staff_profiles;
  actor public.staff_profiles;
begin
  if new.email_confirmed_at is null or not coalesce(new.raw_app_meta_data ? 'skaj_provision_request', false) then return new; end if;
  select s.* into profile from public.staff_profiles s join public.branches b on b.id = s.branch_id
    where s.provision_request_id = (new.raw_app_meta_data ->> 'skaj_provision_request')::uuid
      and b.active for update of s;
  if found and profile.auth_user_id = new.id then return new; end if;
  if not found or profile.auth_user_id is not null
    or new.email is distinct from (lower(profile.personnel_code) || '@skaj.internal') then
    raise invalid_parameter_value using message = 'Auth provisioning link rejected';
  end if;
  if profile.provisioned_by is not null then
    select s.* into actor from public.staff_profiles s
      where s.branch_id = profile.branch_id and s.auth_user_id = profile.provisioned_by
        and s.active and not s.must_change_password
      for share;
    if not skaj_private.may_provision(actor.role, profile.role) then raise insufficient_privilege; end if;
  end if;
  update public.staff_profiles set auth_user_id = new.id, active = true, must_change_password = true
    where branch_id = profile.branch_id and id = profile.id;
  return new;
end;
$$;

create trigger skaj_link_provisioned_staff after insert or update of raw_app_meta_data, email_confirmed_at on auth.users
  for each row execute function skaj_private.link_provisioned_staff();

revoke execute on all functions in schema skaj_private from public, anon;
revoke all on function public.skaj_password_gate(), public.skaj_personnel_codes(uuid), public.skaj_week_status(uuid),
  public.skaj_submit_availability(uuid, uuid, smallint, jsonb, integer, uuid),
  public.skaj_update_staff(uuid, text, bigint, jsonb),
  public.skaj_save_assignment(uuid, uuid, bigint, smallint, text, bigint, jsonb),
  public.skaj_save_week(uuid, uuid, bigint, jsonb), public.skaj_publish_week(uuid, uuid, bigint),
  public.skaj_seed_reserve(jsonb, jsonb), public.skaj_reserve_staff(uuid, bigint, uuid, jsonb)
  from public, anon, authenticated;
grant execute on function public.skaj_password_gate(), public.skaj_personnel_codes(uuid), public.skaj_week_status(uuid),
  public.skaj_submit_availability(uuid, uuid, smallint, jsonb, integer, uuid),
  public.skaj_update_staff(uuid, text, bigint, jsonb),
  public.skaj_save_assignment(uuid, uuid, bigint, smallint, text, bigint, jsonb),
  public.skaj_save_week(uuid, uuid, bigint, jsonb), public.skaj_publish_week(uuid, uuid, bigint)
  to authenticated;
grant execute on function public.skaj_seed_reserve(jsonb, jsonb),
  public.skaj_reserve_staff(uuid, bigint, uuid, jsonb) to service_role;

commit;
