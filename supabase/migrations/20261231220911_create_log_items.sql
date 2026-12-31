-- Geloggte Items zum Austausch zwischen Handy und Web App.
-- Jede Zeile ist eine vollständige Kopie: Foods stehen mit ihren Werten in portions,
-- die Section nur mit ihrem Namen. So hängt kein Gerät von den Daten eines anderen ab.
create table public.log_items (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  -- Vergibt das Gerät, auf dem das Item entstanden ist.
  id uuid not null,
  date date not null,
  logged_at timestamptz not null,
  source text not null check (source in ('PHONE', 'WEB')),
  section text check (char_length(section) between 1 and 200),
  name text check (char_length(name) between 1 and 500),
  portions jsonb not null check (jsonb_typeof(portions) = 'array' and octet_length(portions::text) <= 50000),
  -- user_id zuerst: Der Index trägt auch die Zugriffsregeln, und fremde ids lassen sich nicht erraten.
  primary key (user_id, id)
);

alter table public.log_items enable row level security;

revoke all on public.log_items from anon, authenticated;
grant select, insert, update, delete on public.log_items to authenticated;

create policy "Users read their own items" on public.log_items
  for select to authenticated using ((select auth.uid()) = user_id);

create policy "Users add their own items" on public.log_items
  for insert to authenticated with check ((select auth.uid()) = user_id);

create policy "Users change their own items" on public.log_items
  for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

create policy "Users delete their own items" on public.log_items
  for delete to authenticated using ((select auth.uid()) = user_id);
