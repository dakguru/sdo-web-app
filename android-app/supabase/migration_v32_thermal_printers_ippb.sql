-- migration_v32_thermal_printers_ippb.sql
-- Thermal printer form (/thermal) now asks Yes / No questions, one printer per B.O,
-- and records whether a printer that is not working was given to IPPB for repair.
-- Run once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto), after v31.
--
-- supplied / working / not_working hold 1 for Yes and 0 for No.
-- faulty_not_used is written equal to not_working.

alter table public.app_thermal_printers
  add column if not exists ippb_given boolean,   -- null = question did not apply
  add column if not exists ippb_date  date;

alter table public.app_thermal_printers drop constraint if exists app_thermal_printers_one_ck;
alter table public.app_thermal_printers add constraint app_thermal_printers_one_ck
  check (supplied <= 1);

alter table public.app_thermal_printers drop constraint if exists app_thermal_printers_ippb_ck;
alter table public.app_thermal_printers add constraint app_thermal_printers_ippb_ck
  check ((ippb_given is null or not_working = 1)
     and ((ippb_date is not null) = coalesce(ippb_given, false)));

notify pgrst, 'reload schema';
