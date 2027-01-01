-- An welchen Tagen ein Gerät geloggt hat, für eine gemeinsame Streak auf allen Geräten.
-- Jedes Gerät schreibt nur seine eigene Zeile. So überschreibt keines die Tage eines anderen,
-- und ein gelöschter Eintrag zählt nicht weiter.
create table public.streaks (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  device_id uuid not null,
  -- Tag und Zeitpunkt des letzten Eintrags: {"2026-12-31": 1798750000123}. Keine Foods, keine Macros.
  days jsonb not null check (jsonb_typeof(days) = 'object' and octet_length(days::text) <= 200000),
  -- Der späteste Reset aller Geräte gilt.
  reset_at timestamptz,
  primary key (user_id, device_id)
);

alter table public.streaks enable row level security;

revoke all on public.streaks from anon, authenticated;
grant select, insert, update on public.streaks to authenticated;

create policy "Users read their own streaks" on public.streaks
  for select to authenticated using ((select auth.uid()) = user_id);

create policy "Users add their own streaks" on public.streaks
  for insert to authenticated with check ((select auth.uid()) = user_id);

create policy "Users change their own streaks" on public.streaks
  for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
