-- migration_v31_thermal_printers.sql
-- Thermal printer details collected from the Branch Offices.
-- Run once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto).
--
--   /thermal         public form: a BPM picks the BO and fills in the figures
--   /thermal/admin   portal login (Admin): BO-wise status and Excel download
--
-- One row per B.O (office_id from the Office Master). Submitting again for the
-- same office corrects its row. The web pages cannot delete rows.

create table if not exists public.app_thermal_printers (
  office_id        text primary key check (office_id ~ '^\d{6,10}$'),
  office_name      text not null check (char_length(office_name) between 1 and 100),
  so_name          text check (char_length(so_name) <= 100),
  supplied         int  not null check (supplied between 0 and 20),
  working          int  not null check (working >= 0),
  not_working      int  not null check (not_working >= 0),
  faulty_not_used  int  not null check (faulty_not_used >= 0),
  rolls_per_month  numeric(6,1) not null check (rolls_per_month between 0 and 500),
  remarks          text not null default '' check (char_length(remarks) <= 500),
  submitted_by     text not null check (char_length(submitted_by) between 1 and 80),
  updated_at_ms    bigint not null,
  created_at       timestamptz not null default now(),
  check (working + not_working <= supplied),
  check (faulty_not_used <= supplied)
);

alter table public.app_thermal_printers enable row level security;

drop policy if exists app_thermal_printers_select on public.app_thermal_printers;
create policy app_thermal_printers_select on public.app_thermal_printers
  for select to anon, authenticated using (true);

drop policy if exists app_thermal_printers_insert on public.app_thermal_printers;
create policy app_thermal_printers_insert on public.app_thermal_printers
  for insert to anon, authenticated with check (true);

drop policy if exists app_thermal_printers_update on public.app_thermal_printers;
create policy app_thermal_printers_update on public.app_thermal_printers
  for update to anon, authenticated using (true) with check (true);

revoke all on public.app_thermal_printers from anon, authenticated;
grant select, insert, update on public.app_thermal_printers to anon, authenticated;
