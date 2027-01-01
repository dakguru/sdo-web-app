-- migration_v33_page_views.sql
-- Page view counts for the PIN Code Directory (/locality), shown to
-- administrators under Administration > Page views.
-- Run once in the Supabase SQL editor (project hfzbvqpxraeoqmvhtjto).
--
-- Totals only, one row per day, hour (India time) and page. No name, IP address or device
-- detail is stored. The web page can add one view at a time through the
-- function below; it cannot edit or delete the totals.

create table if not exists public.app_page_views (
  day       date not null,
  hour      smallint not null check (hour between 0 and 23),
  page      text not null,
  views     int  not null default 0,
  visitors  int  not null default 0,   -- devices whose first page that day was this one
  primary key (day, hour, page)
);

alter table public.app_page_views enable row level security;

drop policy if exists app_page_views_read on public.app_page_views;
create policy app_page_views_read on public.app_page_views
  for select to anon, authenticated using (true);

revoke all on public.app_page_views from anon, authenticated;
grant select on public.app_page_views to anon, authenticated;

create or replace function public.app_page_view(p_page text, p_first boolean default false)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  ist timestamp := now() at time zone 'Asia/Kolkata';
begin
  if p_page is null or p_page not in
     ('home','loc','office','pin','offices','pins','report','area','updates','profile') then
    return;
  end if;
  insert into public.app_page_views as v (day, hour, page, views, visitors)
  values (ist::date, extract(hour from ist)::smallint, p_page, 1,
          case when p_first then 1 else 0 end)
  on conflict (day, hour, page) do update
    set views = v.views + 1, visitors = v.visitors + excluded.visitors;
end;
$$;

revoke all on function public.app_page_view(text, boolean) from public;
grant execute on function public.app_page_view(text, boolean) to anon, authenticated;

notify pgrst, 'reload schema';
