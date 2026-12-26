begin;

create schema skaj_private;
revoke all on schema skaj_private from public, anon, authenticated;

create function skaj_private.day_set(days jsonb) returns boolean
language sql immutable strict set search_path = public
as $$
  select case when jsonb_typeof(days) = 'array' then (
    select count(*) = count(distinct value)
      and coalesce(bool_and(value in ('0', '1', '2', '3', '4', '5', '6')), true)
    from jsonb_array_elements(days)
  ) else false end
$$;

create function skaj_private.jalali_dates(dates jsonb) returns boolean
language sql immutable strict set search_path = public
as $$
  select case when jsonb_typeof(dates) = 'array' then jsonb_array_length(dates) = 7 and (
    select bool_and(case when jsonb_typeof(value) = 'array' then
      jsonb_array_length(value) = 3
      and value ->> 0 ~ '^[1-9][0-9]{3}$'
      and value ->> 1 ~ '^([1-9]|1[0-2])$'
      and value ->> 2 ~ '^([1-9]|[12][0-9]|3[01])$'
      and jsonb_typeof(value -> 0) = 'number'
      and jsonb_typeof(value -> 1) = 'number'
      and jsonb_typeof(value -> 2) = 'number'
      else false end)
    from jsonb_array_elements(dates)
  ) else false end
$$;

create function skaj_private.selections_valid(selections jsonb) returns boolean
language sql immutable strict set search_path = public
as $$
  select case when jsonb_typeof(selections) = 'object' then not exists (
    select from jsonb_each(selections) as day(key, value)
    where key !~ '^[0-6]$' or not (
      case when jsonb_typeof(value) = 'object' then
        value - array['shifts', 'off', 'note', 'specialConditions'] = '{}'::jsonb
        and (not value ? 'off' or jsonb_typeof(value -> 'off') = 'boolean')
        and (not value ? 'note' or (jsonb_typeof(value -> 'note') = 'string' and length(value ->> 'note') <= 2000))
        and (not value ? 'specialConditions' or jsonb_typeof(value -> 'specialConditions') = 'boolean')
        and case when not value ? 'shifts' then true
          when jsonb_typeof(value -> 'shifts') = 'array' then (
            select count(*) = count(distinct shift)
              and coalesce(bool_and(shift in ('"Morning"', '"Mid"', '"Night"', '"Open"')), true)
            from jsonb_array_elements(value -> 'shifts') as s(shift)
          ) else false end
        else false end
    )
  ) else false end
$$;

create function skaj_private.quota_map_valid(quotas jsonb) returns boolean
language sql immutable strict set search_path = public
as $$
  select case when jsonb_typeof(quotas) = 'object' then not exists (
    select from jsonb_each(quotas)
    where key not in ('4', '5', '6') or jsonb_typeof(value) <> 'number' or value::text !~ '^[0-9]{1,6}$'
  ) else false end
$$;

create function skaj_private.policy_valid(policy jsonb) returns boolean
language sql immutable strict set search_path = public
as $$
  select case when jsonb_typeof(policy) = 'object' then
    policy - array['offDaysByTarget', 'allowedPostSubmitEdits', 'staffOverrides'] = '{}'
    and (not policy ? 'offDaysByTarget' or skaj_private.quota_map_valid(policy -> 'offDaysByTarget'))
    and (not policy ? 'allowedPostSubmitEdits'
      or (jsonb_typeof(policy -> 'allowedPostSubmitEdits') = 'number'
        and policy ->> 'allowedPostSubmitEdits' ~ '^[0-9]{1,6}$'))
    and case when not policy ? 'staffOverrides' then true
      when jsonb_typeof(policy -> 'staffOverrides') = 'object' then not exists (
        select from jsonb_each(policy -> 'staffOverrides')
        where not (case when jsonb_typeof(value) = 'object' then
          value - array['offDaysByTarget', 'bonusEdits'] = '{}'
          and (not value ? 'offDaysByTarget' or skaj_private.quota_map_valid(value -> 'offDaysByTarget'))
          and (not value ? 'bonusEdits'
            or (jsonb_typeof(value -> 'bonusEdits') = 'number' and value ->> 'bonusEdits' ~ '^[0-9]{1,6}$'))
          else false end)
      ) else false end
    else false end
$$;

create table public.branches (
  id uuid primary key default gen_random_uuid(),
  slug text not null unique check (slug = 'velenjak'),
  display_name text not null check (display_name = btrim(display_name) and length(display_name) between 1 and 120),
  timezone text not null default 'Asia/Tehran' check (timezone = 'Asia/Tehran'),
  active boolean not null default true,
  revision bigint not null default 1 check (revision > 0),
  updated_at timestamptz not null default now()
);

create table public.staff_profiles (
  branch_id uuid not null references public.branches(id),
  id text not null check (id ~ '^[A-Za-z0-9][A-Za-z0-9_-]{0,95}$'),
  auth_user_id uuid unique references auth.users(id),
  personnel_code text not null check (personnel_code ~ '^VLN[A-Z0-9]{1,29}$'),
  display_name text not null check (display_name = btrim(display_name) and length(display_name) between 1 and 120),
  role text not null check (role in ('manager', 'assistant_manager', 'shift_supervisor', 'barista')),
  star_rating smallint not null check (star_rating between 1 and 5),
  can_baker_open boolean not null default false,
  can_cashier boolean not null,
  can_floor boolean not null,
  default_target_shifts smallint not null default 5 check (default_target_shifts between 4 and 6),
  active boolean not null default false check (not active or auth_user_id is not null),
  must_change_password boolean not null default true,
  sessions_valid_after timestamptz,
  provision_request_id uuid not null unique default gen_random_uuid(),
  provisioned_by uuid,
  provision_fingerprint bytea,
  provisioned_at timestamptz not null default now(),
  revision bigint not null default 1 check (revision > 0),
  updated_at timestamptz not null default now(),
  primary key (branch_id, id),
  unique (branch_id, personnel_code),
  check (role = 'barista' or star_rating = 5),
  check (role not in ('manager', 'assistant_manager') or default_target_shifts = 4),
  check ((provisioned_by is null) = (provision_fingerprint is null))
);

create table public.schedule_weeks (
  id uuid primary key default gen_random_uuid(),
  branch_id uuid not null references public.branches(id),
  starts_at_ms bigint not null check (starts_at_ms between 0 and 253402214400000),
  locks_at_ms bigint not null check (locks_at_ms = starts_at_ms - 172800000),
  dates jsonb not null check (skaj_private.jalali_dates(dates)),
  range_label text not null check (length(btrim(range_label)) between 1 and 120),
  status_label text not null check (length(btrim(status_label)) between 1 and 120),
  compact_status_label text not null check (length(btrim(compact_status_label)) between 1 and 120),
  holidays jsonb not null default '[]' check (skaj_private.day_set(holidays)),
  extra_salon_days jsonb not null default '[]' check (skaj_private.day_set(extra_salon_days)),
  second_hall_days jsonb check (skaj_private.day_set(second_hall_days)),
  leadership_modes jsonb not null default '{}' check (jsonb_typeof(leadership_modes) = 'object'),
  leadership_pre_assignments jsonb not null default '{}' check (jsonb_typeof(leadership_pre_assignments) = 'object'),
  policy jsonb not null check (skaj_private.policy_valid(policy)),
  roster_snapshot jsonb not null check (jsonb_typeof(roster_snapshot) = 'array'),
  schema_version integer not null default 1 check (schema_version = 1),
  draft_version bigint not null default 1 check (draft_version > 0),
  published_version bigint check (published_version between 1 and draft_version),
  published_at timestamptz,
  archived_at timestamptz,
  cloned_from uuid,
  previous_published_version bigint check (previous_published_version between 1 and draft_version),
  version_snapshots jsonb not null default '{}' check (jsonb_typeof(version_snapshots) = 'object'),
  revision bigint not null default 1 check (revision > 0),
  updated_at timestamptz not null default now(),
  unique (branch_id, id),
  unique (branch_id, starts_at_ms),
  foreign key (branch_id, cloned_from) references public.schedule_weeks(branch_id, id),
  check (cloned_from is distinct from id),
  check ((published_version is null) = (published_at is null)),
  check (published_version is null or version_snapshots ? published_version::text),
  check (extract(dow from to_timestamp(starts_at_ms::double precision / 1000)
    at time zone 'Asia/Tehran') = 6),
  check ((to_timestamp(starts_at_ms::double precision / 1000)
    at time zone 'Asia/Tehran')::time = time '00:00')
);

create table public.availability_submissions (
  branch_id uuid not null,
  week_id uuid not null,
  staff_id text not null,
  target smallint not null default 5 check (target between 4 and 6),
  selections jsonb not null check (skaj_private.selections_valid(selections)),
  policy_snapshot jsonb not null check (skaj_private.policy_valid(policy_snapshot)),
  submit_count integer not null check (submit_count > 0),
  submitted_at timestamptz not null default now(),
  request_id uuid not null,
  revision bigint not null default 1 check (revision > 0),
  updated_at timestamptz not null default now(),
  primary key (branch_id, week_id, staff_id),
  unique (week_id, staff_id),
  foreign key (branch_id, week_id) references public.schedule_weeks(branch_id, id),
  foreign key (branch_id, staff_id) references public.staff_profiles(branch_id, id)
);

create index availability_submissions_by_staff
  on public.availability_submissions (branch_id, staff_id);

create table public.schedule_assignments (
  branch_id uuid not null,
  week_id uuid not null,
  version bigint not null check (version > 0),
  day smallint not null check (day between 0 and 6),
  slot_id text not null check (length(btrim(slot_id)) between 1 and 120),
  station text not null check (station in (
    'OpenSupervisor', 'OpenBar', 'BakerOpen', 'MorningCashier', 'Middle',
    'CloseSupervisor', 'CloseBar', 'NightCashier', 'Salon'
  )),
  time_label text not null check (length(btrim(time_label)) between 1 and 80),
  slot_index integer not null check (slot_index >= 1),
  staff_id text,
  locked boolean not null default false,
  unassigned_reason text check (length(unassigned_reason) <= 2000),
  revision bigint not null default 1 check (revision > 0),
  updated_at timestamptz not null default now(),
  primary key (branch_id, week_id, version, day, slot_id),
  unique (branch_id, week_id, version, day, staff_id),
  foreign key (branch_id, week_id) references public.schedule_weeks(branch_id, id),
  foreign key (branch_id, staff_id) references public.staff_profiles(branch_id, id),
  check (staff_id is null or unassigned_reason is null)
);

create index schedule_assignments_by_staff
  on public.schedule_assignments (branch_id, staff_id, week_id, version);

create function skaj_private.touch_revision() returns trigger
language plpgsql set search_path = public as $$
begin
  new.revision := old.revision + 1;
  new.updated_at := clock_timestamp();
  return new;
end;
$$;

create function skaj_private.default_compact_label() returns trigger
language plpgsql set search_path = public as $$
begin
  new.compact_status_label := coalesce(new.compact_status_label, new.status_label);
  return new;
end;
$$;

create trigger default_compact_label before insert on public.schedule_weeks
  for each row execute function skaj_private.default_compact_label();

do $$
declare table_name text;
begin
  foreach table_name in array array['branches', 'staff_profiles', 'schedule_weeks',
    'availability_submissions', 'schedule_assignments']
  loop
    execute format('create trigger touch_revision before update on public.%I for each row
      execute function skaj_private.touch_revision()', table_name);
    execute format('revoke all on public.%I from public, anon, authenticated', table_name);
    execute format('alter table public.%I enable row level security', table_name);
  end loop;
end;
$$;

commit;
