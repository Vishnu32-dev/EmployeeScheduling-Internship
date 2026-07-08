-- Sales Force Scheduling — initial schema (Supabase / Postgres)
-- Run via Supabase CLI or SQL editor.

-- ---------------------------------------------------------------------------
-- Profiles (linked to Supabase Auth)
-- ---------------------------------------------------------------------------
create table if not exists public.profiles (
  id uuid primary key references auth.users (id) on delete cascade,
  role text not null check (role in (
    'admin', 'asm', 'rsm', 'ch', 'zd', 'dealer', 'champion'
  )),
  role_id text,
  name text,
  email text
);

alter table public.profiles enable row level security;

create policy "profiles_select_own"
  on public.profiles for select
  using (auth.uid() = id);

create policy "profiles_update_own"
  on public.profiles for update
  using (auth.uid() = id);

create policy "profiles_insert_own"
  on public.profiles for insert
  with check (auth.uid() = id);

-- ---------------------------------------------------------------------------
-- Master data (CSV uploads → Admin)
-- ---------------------------------------------------------------------------
create table if not exists public.dealers (
  dealer_id text primary key,
  store_name text,
  city text,
  lat double precision,
  lon double precision,
  asm_id text,
  rsm_id text,
  ch_id text,
  zone text,
  brand text,
  tier text,
  weekly_off text,
  visit_duration_min int,
  visits_planned_monthly int,
  monthly_target_inr bigint,
  has_draft_order boolean default false,
  has_mop_violation boolean default false
);

create table if not exists public.asms (
  asm_id text primary key,
  name text,
  rsm_id text,
  ch_id text,
  zone text,
  weekly_off text,
  travel_limit_km int,
  home_lat double precision,
  home_lon double precision
);

create table if not exists public.rsms (
  rsm_id text primary key,
  name text,
  region text,
  zone text,
  ch_id text,
  mobile text,
  email text,
  beat_visit_days_planned int,
  zd_review_days int,
  troubleshoot_days int,
  dealer_minimeet_days int,
  network_planning_day boolean default true,
  market_dev_btl_day boolean default true
);

create table if not exists public.cluster_heads (
  ch_id text primary key,
  name text,
  zone text,
  mobile text default '',
  email text default '',
  beat_days_planned int,
  zd_review_days int,
  network_planning_day boolean default true,
  btl_planning_day boolean default true
);

create table if not exists public.zonal_distributors (
  zd_id text primary key,
  name text,
  brand text,
  zone text,
  ch_id text,
  lat double precision,
  lon double precision,
  dealer_visits_planned int
);

-- ---------------------------------------------------------------------------
-- Schedule results
-- ---------------------------------------------------------------------------
create table if not exists public.dealer_visits (
  id uuid primary key default gen_random_uuid(),
  run_id text not null,
  dealer_id text not null,
  asm_id text not null,
  visit_date date,
  start_time time,
  duration_min int,
  created_at timestamptz default now()
);

create index if not exists dealer_visits_run_idx on public.dealer_visits (run_id);
create index if not exists dealer_visits_asm_idx on public.dealer_visits (asm_id);
create index if not exists dealer_visits_dealer_idx on public.dealer_visits (dealer_id);

create table if not exists public.ch_activities (
  id uuid primary key default gen_random_uuid(),
  run_id text not null,
  ch_id text not null,
  activity_type text not null,
  activity_date date,
  week_number int,
  created_at timestamptz default now()
);

create index if not exists ch_activities_run_idx on public.ch_activities (run_id);
create index if not exists ch_activities_ch_idx on public.ch_activities (ch_id);

create table if not exists public.zd_activities (
  id uuid primary key default gen_random_uuid(),
  run_id text not null,
  zd_id text not null,
  activity_type text not null,
  activity_date date,
  week_number int,
  created_at timestamptz default now()
);

create index if not exists zd_activities_run_idx on public.zd_activities (run_id);
create index if not exists zd_activities_zd_idx on public.zd_activities (zd_id);

create table if not exists public.rsm_activities (
  id uuid primary key default gen_random_uuid(),
  run_id text not null,
  rsm_id text not null,
  activity_type text not null,
  activity_date date,
  week_number int,
  created_at timestamptz default now()
);

create index if not exists rsm_activities_run_idx on public.rsm_activities (run_id);
create index if not exists rsm_activities_rsm_idx on public.rsm_activities (rsm_id);

-- ---------------------------------------------------------------------------
-- Dealer orders, escalations, credit, complaints, champion uploads
-- ---------------------------------------------------------------------------
create table if not exists public.dealer_orders (
  id uuid primary key default gen_random_uuid(),
  dealer_id text not null,
  order_date date default (now() at time zone 'utc')::date,
  items jsonb default '[]'::jsonb,
  status text default 'submitted',
  created_at timestamptz default now()
);

create table if not exists public.escalations (
  id uuid primary key default gen_random_uuid(),
  raised_by_role text not null,
  raised_by_id text not null,
  description text not null,
  attachment_url text,
  status text default 'open',
  created_at timestamptz default now()
);

create table if not exists public.credit_limit_requests (
  id uuid primary key default gen_random_uuid(),
  zd_id text not null,
  action text not null,
  document_url text,
  status text default 'submitted',
  created_at timestamptz default now()
);

create table if not exists public.complaints (
  id uuid primary key default gen_random_uuid(),
  dealer_id text not null,
  description text not null,
  status text default 'open',
  created_at timestamptz default now()
);

create table if not exists public.champion_uploads (
  id uuid primary key default gen_random_uuid(),
  champion_id text not null,
  upload_type text not null,
  file_urls text[] default '{}',
  text_feedback text,
  created_at timestamptz default now()
);

-- ---------------------------------------------------------------------------
-- RLS helpers
-- ---------------------------------------------------------------------------
create or replace function public.is_admin()
returns boolean language sql stable security definer set search_path = public as $$
  select exists (
    select 1 from public.profiles p
    where p.id = auth.uid() and p.role = 'admin'
  );
$$;

-- Master tables: admin full access; others no access
alter table public.dealers enable row level security;
alter table public.asms enable row level security;
alter table public.rsms enable row level security;
alter table public.cluster_heads enable row level security;
alter table public.zonal_distributors enable row level security;

create policy "dealers_admin" on public.dealers for all using (public.is_admin()) with check (public.is_admin());
create policy "asms_admin" on public.asms for all using (public.is_admin()) with check (public.is_admin());
create policy "rsms_admin" on public.rsms for all using (public.is_admin()) with check (public.is_admin());
create policy "chs_admin" on public.cluster_heads for all using (public.is_admin()) with check (public.is_admin());
create policy "zds_admin" on public.zonal_distributors for all using (public.is_admin()) with check (public.is_admin());

-- Schedule reads by role; inserts by admin
alter table public.dealer_visits enable row level security;
create policy "dealer_visits_select"
  on public.dealer_visits for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'asm' and p.role_id = dealer_visits.asm_id)
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'dealer' and p.role_id = dealer_visits.dealer_id)
  );
create policy "dealer_visits_insert_admin" on public.dealer_visits for insert with check (public.is_admin());

alter table public.ch_activities enable row level security;
create policy "ch_act_select"
  on public.ch_activities for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'ch' and p.role_id = ch_activities.ch_id)
  );
create policy "ch_act_insert_admin" on public.ch_activities for insert with check (public.is_admin());

alter table public.zd_activities enable row level security;
create policy "zd_act_select"
  on public.zd_activities for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'zd' and p.role_id = zd_activities.zd_id)
  );
create policy "zd_act_insert_admin" on public.zd_activities for insert with check (public.is_admin());

alter table public.rsm_activities enable row level security;
create policy "rsm_act_select"
  on public.rsm_activities for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'rsm' and p.role_id = rsm_activities.rsm_id)
  );
create policy "rsm_act_insert_admin" on public.rsm_activities for insert with check (public.is_admin());

-- Dealer orders
alter table public.dealer_orders enable row level security;
create policy "dealer_orders_select"
  on public.dealer_orders for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'dealer' and p.role_id = dealer_orders.dealer_id)
  );
create policy "dealer_orders_insert"
  on public.dealer_orders for insert
  with check (
    exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'dealer' and p.role_id = dealer_orders.dealer_id)
    or public.is_admin()
  );

-- Escalations
alter table public.escalations enable row level security;
create policy "escalations_select"
  on public.escalations for select
  using (
    public.is_admin()
    or exists (
      select 1 from public.profiles p
      where p.id = auth.uid()
        and p.role_id = escalations.raised_by_id
        and p.role = escalations.raised_by_role
    )
  );
create policy "escalations_insert"
  on public.escalations for insert
  with check (
    exists (
      select 1 from public.profiles p
      where p.id = auth.uid()
        and p.role_id = escalations.raised_by_id
        and p.role = escalations.raised_by_role
    )
    or public.is_admin()
  );

alter table public.credit_limit_requests enable row level security;
create policy "clr_select"
  on public.credit_limit_requests for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'zd' and p.role_id = credit_limit_requests.zd_id)
  );
create policy "clr_insert"
  on public.credit_limit_requests for insert
  with check (
    exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'zd' and p.role_id = credit_limit_requests.zd_id)
    or public.is_admin()
  );

alter table public.complaints enable row level security;
create policy "complaints_select"
  on public.complaints for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'dealer' and p.role_id = complaints.dealer_id)
  );
create policy "complaints_insert"
  on public.complaints for insert
  with check (
    exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'dealer' and p.role_id = complaints.dealer_id)
    or public.is_admin()
  );

alter table public.champion_uploads enable row level security;

create policy "champion_uploads_select"
  on public.champion_uploads for select
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'champion' and p.role_id = champion_uploads.champion_id)
  );

create policy "champion_uploads_insert"
  on public.champion_uploads for insert
  with check (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'champion' and p.role_id = champion_uploads.champion_id)
  );

create policy "champion_uploads_update"
  on public.champion_uploads for update
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'champion' and p.role_id = champion_uploads.champion_id)
  )
  with check (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'champion' and p.role_id = champion_uploads.champion_id)
  );

create policy "champion_uploads_delete"
  on public.champion_uploads for delete
  using (
    public.is_admin()
    or exists (select 1 from public.profiles p where p.id = auth.uid() and p.role = 'champion' and p.role_id = champion_uploads.champion_id)
  );

-- ---------------------------------------------------------------------------
-- Realtime (publication)
-- ---------------------------------------------------------------------------
alter publication supabase_realtime add table public.dealer_visits;
alter publication supabase_realtime add table public.ch_activities;
alter publication supabase_realtime add table public.zd_activities;
alter publication supabase_realtime add table public.rsm_activities;

-- Storage buckets: create in Supabase Dashboard (escalations, champion-uploads, credit-docs)
-- and attach policies as needed.
