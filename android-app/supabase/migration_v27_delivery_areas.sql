-- migration_v27_delivery_areas.sql
-- Postman Beats & Delivery Areas — data collection from the Karur H.O and its
-- 13 Sub Offices (Karur Sub Division web app).
-- Run this once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto).
--
-- Public page /deliveryareas (no login). Each office opens the shared link,
-- selects its office, then for every Postman Beat enters:
--   * the Beat No.
--   * the Postman's name
--   * the Delivery Areas covered by the beat, one by one
-- Beats (and their areas) can be edited, re-ordered, deleted or completed later.
-- Admin / ASP / PA users signed in to the portal can download the data as
-- Excel and PDF from the same page.
--
-- One row per beat. Delivery areas are an ordered JSON array of strings.
-- RLS mirrors the rest of this app's open posture (anon key, self-service page).

create table if not exists public.app_delivery_beats (
  id              text primary key,                 -- client-generated id
  office_name     text    not null,                 -- e.g. 'Karur H.O', 'Vangal S.O'
  beat_no         integer not null check (beat_no between 1 and 99),
  postman_name    text    not null,
  areas           jsonb   not null default '[]'::jsonb,
  updated_by      text,
  created_at_ms   bigint,
  updated_at_ms   bigint,
  constraint app_delivery_beats_office_beat_uq unique (office_name, beat_no)
);

create index if not exists app_delivery_beats_office_idx on public.app_delivery_beats (office_name, beat_no);

alter table public.app_delivery_beats enable row level security;

drop policy if exists app_delivery_beats_all on public.app_delivery_beats;
create policy app_delivery_beats_all on public.app_delivery_beats
  for all to anon, authenticated
  using (true) with check (true);
