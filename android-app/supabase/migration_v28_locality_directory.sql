-- migration_v28_locality_directory.sql
-- Karur Postal PIN Code & Locality Directory — public page /locality.
-- Run this once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto).
--
-- The master directory (offices, PIN Codes, localities and their source-backed
-- office mappings) is bundled with the page as Leave Orders/locality-data.json,
-- rebuilt from the official lists by "PINCODE Area/build-locality-data.js".
-- These tables hold what changes after that:
--
--   app_locality_requests  corrections / new localities / missing areas sent by
--                          staff. Never shown in search until an admin approves.
--   app_locality_records   the published, admin-approved layer on top of the
--                          bundled data: a source mapping marked VERIFIED, a new
--                          verified mapping, a retired (INACTIVE) mapping, or
--                          extra alternative names for a locality.
--   app_locality_audit     who did what, when — append-only history.
--
-- Review / approval happens on /locality for portal users signed in with the
-- ADMIN, ASP or PA role. RLS mirrors the rest of this app's open posture
-- (anon key, self-service pages): the page enforces the workflow, the
-- database does not. Tighten these policies if the anon key is ever rotated
-- into a less trusted context.

create table if not exists public.app_locality_requests (
  id                  text primary key,            -- client-generated, e.g. 'LR-7Q2K9C'
  kind                text not null check (kind in ('correction','new','missing','alias')),
  locality            text not null,
  loc_key             text not null,               -- normalised locality key
  current_office_id   text,
  current_pin         text,
  proposed_office_id  text,
  proposed_pin        text check (proposed_pin is null or proposed_pin ~ '^[0-9]{6}$'),
  aliases             jsonb not null default '[]'::jsonb,
  category            text,
  details             text,
  submitted_by        text not null,
  submitter_office    text,
  submitter_user      text,                        -- portal username when signed in
  status              text not null default 'Submitted'
                      check (status in ('Submitted','Under Review','Clarification Required','Approved','Rejected','Implemented')),
  review_note         text,
  reviewed_by         text,
  reviewed_at_ms      bigint,
  created_at_ms       bigint not null,
  updated_at_ms       bigint not null
);
create index if not exists app_locality_requests_status_idx on public.app_locality_requests (status, created_at_ms desc);
create index if not exists app_locality_requests_key_idx on public.app_locality_requests (loc_key);

create table if not exists public.app_locality_records (
  id                  text primary key,
  action              text not null check (action in ('verify','add','retire','alias')),
  locality            text not null,
  loc_key             text not null,
  office_id           text,                        -- the mapping this record is about
  aliases             jsonb not null default '[]'::jsonb,
  category            text,
  remarks             text,
  request_id          text references public.app_locality_requests(id) on delete set null,
  verified_by         text not null,
  verified_at_ms      bigint not null,
  active              boolean not null default true
);
create index if not exists app_locality_records_key_idx on public.app_locality_records (loc_key, office_id) where active;

create table if not exists public.app_locality_audit (
  id                  bigserial primary key,
  action              text not null,
  actor               text not null,
  loc_key             text,
  office_id           text,
  request_id          text,
  detail              jsonb,
  at_ms               bigint not null
);
create index if not exists app_locality_audit_at_idx on public.app_locality_audit (at_ms desc);

alter table public.app_locality_requests enable row level security;
alter table public.app_locality_records  enable row level security;
alter table public.app_locality_audit    enable row level security;

drop policy if exists app_locality_requests_all on public.app_locality_requests;
create policy app_locality_requests_all on public.app_locality_requests
  for all to anon, authenticated using (true) with check (true);

drop policy if exists app_locality_records_all on public.app_locality_records;
create policy app_locality_records_all on public.app_locality_records
  for all to anon, authenticated using (true) with check (true);

-- audit history: read + append only (no update / delete from the client)
drop policy if exists app_locality_audit_read on public.app_locality_audit;
create policy app_locality_audit_read on public.app_locality_audit
  for select to anon, authenticated using (true);
drop policy if exists app_locality_audit_insert on public.app_locality_audit;
create policy app_locality_audit_insert on public.app_locality_audit
  for insert to anon, authenticated with check (true);
