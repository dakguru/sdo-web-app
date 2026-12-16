-- migration_v29_locality_area_entry.sql
-- Locality directory (/locality) — office-wise "Add / Modify Area" data entry.
-- Run once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto), after v28.
--
-- Any user (beat postman, BPM, office staff) picks a Post Office and sends:
--   new     add a delivery area / village / street
--   firm    add an addressee / office / firm name served by that office
--   modify  rename an existing area (old name kept as an alternative name)
--   delete  remove an area from that office
-- Nothing is published until a registered portal user approves it.

alter table public.app_locality_requests drop constraint if exists app_locality_requests_kind_check;
alter table public.app_locality_requests add constraint app_locality_requests_kind_check
  check (kind in ('correction','new','missing','alias','firm','modify','delete'));

alter table public.app_locality_requests add column if not exists new_name   text;   -- modify: the corrected name
alter table public.app_locality_requests add column if not exists entry_type text;   -- 'area' | 'firm'
alter table public.app_locality_requests add column if not exists beat       text;   -- optional beat, e.g. 'Beat 2'

alter table public.app_locality_records  add column if not exists beat       text;

create index if not exists app_locality_requests_office_idx
  on public.app_locality_requests (proposed_office_id, current_office_id, status);
