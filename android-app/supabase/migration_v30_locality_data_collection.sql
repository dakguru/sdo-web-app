-- migration_v30_locality_data_collection.sql
-- Staff data collection page /locality/data (public, not linked from the portal).
-- Run once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto), after v28 and v29.
--
-- Postmen / BPMs / office staff pick Sub Division → HO/SO/BO → Office and add each
-- delivery area or addressee. Every entry is an ordinary app_locality_requests row
-- (kind 'new' for an area, 'firm' for an addressee), so it lands in the existing
-- review queue on /locality#/admin and is published only after approval.
--
-- The page already refuses an area that is listed, or awaiting approval, under the
-- same office. This index makes the database refuse it too, so two staff adding the
-- same area at the same moment cannot both get through.

-- 1. Close duplicates that are already open (keeps the earliest of each office + area).
with ranked as (
  select id,
         row_number() over (partition by coalesce(proposed_office_id, ''), loc_key
                            order by created_at_ms, id) as rn
  from public.app_locality_requests
  where kind in ('new', 'firm', 'missing')
    and status in ('Submitted', 'Under Review', 'Clarification Required')
)
update public.app_locality_requests r
   set status = 'Rejected',
       review_note = 'Duplicate — the same area was already submitted for this office',
       reviewed_by = 'System (migration v30)',
       reviewed_at_ms = (extract(epoch from now()) * 1000)::bigint,
       updated_at_ms  = (extract(epoch from now()) * 1000)::bigint
  from ranked
 where r.id = ranked.id and ranked.rn > 1;

-- 2. At most one open "add" request per office + area.
create unique index if not exists app_locality_requests_open_add_uq
  on public.app_locality_requests (proposed_office_id, loc_key)
  where kind in ('new', 'firm', 'missing')
    and status in ('Submitted', 'Under Review', 'Clarification Required');
