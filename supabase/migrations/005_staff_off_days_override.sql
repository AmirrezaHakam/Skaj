begin;

alter table public.staff_profiles
  add column if not exists personal_off_days_override integer
    check (personal_off_days_override between 0 and 7 - default_target_shifts);
grant select (personal_off_days_override) on public.staff_profiles to authenticated;

-- Keep the existing staff edit allowance when a profile supplies the off-day rule.
create or replace function skaj_private.personal_off_day_policy(p_policy jsonb, p_staff text, p_off_days integer)
returns jsonb language sql immutable set search_path = '' as $$
  with rules as (
    select p_policy || jsonb_build_object('offDaysByTarget', '{"4":2,"5":2,"6":1}'::jsonb ||
      case p_policy -> 'offDaysByTarget' when '{"4":2,"5":1,"6":1}'::jsonb then '{}'::jsonb
        else coalesce(p_policy -> 'offDaysByTarget', '{}'::jsonb) end) as policy
  )
  select case when p_off_days is null then policy else
    policy || jsonb_build_object('staffOverrides',
      coalesce(p_policy -> 'staffOverrides', '{}'::jsonb) || jsonb_build_object(p_staff,
        coalesce(p_policy -> 'staffOverrides' -> p_staff, '{}'::jsonb) ||
        jsonb_build_object('offDaysByTarget', jsonb_build_object(
          '4', least(p_off_days, 3), '5', least(p_off_days, 2), '6', least(p_off_days, 1)))))
    end from rules
$$;
revoke all on function skaj_private.personal_off_day_policy(jsonb, text, integer) from public, anon, authenticated;

create or replace function public.skaj_update_staff(p_branch uuid, p_id text, p_revision bigint, p_patch jsonb)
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
      'default_target_shifts', 'active', 'personal_off_days_override'] <> '{}' then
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
    default_target_shifts = profile.default_target_shifts, active = profile.active,
    personal_off_days_override = profile.personal_off_days_override
    where branch_id = p_branch and id = p_id returning revision into p_revision;
  return p_revision;
end;
$$;

create or replace function public.skaj_reserve_staff(p_actor uuid, p_issued_at bigint, p_request uuid, p_profile jsonb)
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
    provision_fingerprint, personal_off_days_override)
  values (actor.branch_id, gen_random_uuid()::text, profile.personnel_code, profile.display_name, profile.role,
    profile.star_rating, profile.can_baker_open, profile.can_cashier, profile.can_floor,
    profile.default_target_shifts, p_request, actor.auth_user_id, fingerprint, profile.personal_off_days_override)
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

create or replace function public.skaj_submit_availability(
  p_branch uuid, p_week uuid, p_target smallint, p_selections jsonb,
  p_expected_count integer, p_request uuid
) returns public.availability_submissions
language plpgsql security definer set search_path = public
as $$
declare
  actor public.staff_profiles := skaj_private.actor(p_branch);
  week public.schedule_weeks;
  submission public.availability_submissions;
  effective_policy jsonb;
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
  effective_policy := skaj_private.personal_off_day_policy(week.policy, actor.id, actor.personal_off_days_override);
  overrides := effective_policy -> 'staffOverrides' -> actor.id;
  quota := coalesce((overrides -> 'offDaysByTarget' ->> p_target::text)::integer,
    (effective_policy -> 'offDaysByTarget' ->> p_target::text)::integer);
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
  values (p_branch, p_week, actor.id, p_target, p_selections, effective_policy,
    p_expected_count + 1, clock_timestamp(), p_request)
  on conflict (branch_id, week_id, staff_id) do update set target = excluded.target,
    selections = excluded.selections, policy_snapshot = excluded.policy_snapshot,
    submit_count = excluded.submit_count, submitted_at = excluded.submitted_at, request_id = excluded.request_id
  returning * into submission;
  update public.schedule_weeks set updated_at = clock_timestamp() where branch_id = p_branch and id = p_week;
  return submission;
end;
$$;

create or replace function public.skaj_my_policy(p_branch uuid, p_week uuid)
returns jsonb language sql stable security definer set search_path = public as $$
  select skaj_private.personal_off_day_policy((w.policy - 'staffOverrides') || jsonb_build_object('staffOverrides',
    case when w.policy -> 'staffOverrides' ? a.id then
      jsonb_build_object(a.id, w.policy -> 'staffOverrides' -> a.id) else '{}'::jsonb end), a.id, a.personal_off_days_override)
  from public.schedule_weeks w cross join lateral skaj_private.actor(p_branch) a
  where w.branch_id = p_branch and w.id = p_week and a.id is not null
$$;

commit;
