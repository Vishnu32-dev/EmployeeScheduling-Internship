-- Auto-create public.profiles when a new auth.users row is inserted (email/password sign-up).
-- Safe default role for self-service sign-up: dealer. Optional metadata: role (non-admin), role_id, name.

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  meta_role text;
  meta_rid text;
  meta_name text;
  assigned_role text;
begin
  meta_role := nullif(trim(lower(coalesce(new.raw_user_meta_data->>'role', ''))), '');
  meta_rid := nullif(trim(coalesce(new.raw_user_meta_data->>'role_id', '')), '');
  meta_name := nullif(trim(coalesce(new.raw_user_meta_data->>'name', '')), '');

  if meta_role is not null and meta_role in ('admin', 'asm', 'rsm', 'ch', 'zd', 'dealer', 'champion') then
    assigned_role := meta_role;
  else
    assigned_role := 'dealer';
  end if;

  -- Never self-assign admin via client metadata
  if assigned_role = 'admin' then
    assigned_role := 'dealer';
  end if;

  insert into public.profiles (id, role, role_id, name, email)
  values (
    new.id,
    assigned_role,
    coalesce(meta_rid, new.id::text),
    coalesce(meta_name, split_part(coalesce(new.email, ''), '@', 1), 'User'),
    new.email
  )
  on conflict (id) do nothing;

  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;

create trigger on_auth_user_created
  after insert on auth.users
  for each row
  execute function public.handle_new_user();
