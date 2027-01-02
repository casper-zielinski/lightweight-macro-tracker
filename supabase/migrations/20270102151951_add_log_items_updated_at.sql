-- Wann ein Item zuletzt hochgeladen wurde. Daran erkennen die Geräte, dass sich ein bekanntes Item online geändert hat,
-- ohne jedes Mal alle Inhalte zu laden. Setzt immer die Datenbank, die Uhr eines Geräts spielt keine Rolle.
alter table public.log_items add column updated_at timestamptz not null default now();

create function public.set_updated_at() returns trigger
  language plpgsql security invoker set search_path = ''
as $$
begin
  new.updated_at := pg_catalog.clock_timestamp();
  return new;
end;
$$;

revoke execute on function public.set_updated_at() from public, anon, authenticated;

create trigger set_updated_at before insert or update on public.log_items
  for each row execute function public.set_updated_at();
