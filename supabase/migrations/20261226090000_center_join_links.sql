begin;
create table public.center_join_links (
  owner_id uuid primary key references auth.users(id) on delete cascade,
  username text not null unique check (username ~ '^[a-z0-9][a-z0-9-]{0,39}$')
);
alter table public.center_join_links enable row level security;
revoke all on public.center_join_links from anon, authenticated;

create function public.my_center_username(requested text default null) returns text
language plpgsql security definer set search_path = '' as $$
declare
  owner uuid := auth.uid();
  base text;
  candidate text;
  suffix integer := 0;
begin
  if owner is null then raise exception 'Sign in to manage a link'; end if;
  perform pg_advisory_xact_lock(hashtextextended(owner::text, 1));
  if requested is not null then
    candidate := lower(trim(requested));
    if candidate !~ '^[a-z0-9][a-z0-9-]{0,39}$' then raise exception 'Invalid username'; end if;
    insert into public.center_join_links values(owner,candidate)
      on conflict(owner_id) do update set username=excluded.username;
    return candidate;
  end if;
  select username into candidate from public.center_join_links where owner_id=owner;
  if found then return candidate; end if;
  select trim(both '-' from regexp_replace(lower(coalesce(p.name,u.raw_user_meta_data->>'full_name','')), '[^a-z0-9]+','-','g'))
    into base from auth.users u left join public.profiles p on p.id=u.id where u.id=owner;
  base := coalesce(nullif(left(base,30),''),'center');
  loop
    candidate := base || case when suffix=0 then '' else suffix::text end;
    insert into public.center_join_links values(owner,candidate) on conflict do nothing;
    if found then return candidate; end if;
    suffix := suffix+1;
  end loop;
end $$;

create function public.center_join_name(handle text) returns text
language sql stable security definer set search_path = '' as $$
 select coalesce(nullif(p.business_name,''),nullif(p.name,''),l.username)
 from public.center_join_links l left join public.profiles p on p.id=l.owner_id where l.username=handle
$$;

create function public.join_center(handle text, learner_name text) returns void
language plpgsql security definer set search_path = '' as $$
declare
  owner uuid;
  address text;
begin
  select lower(trim(email)) into address from auth.users where id=auth.uid() and email_confirmed_at is not null;
  if nullif(address,'') is null then raise exception 'Verify your email to join'; end if;
  if learner_name is null or length(trim(learner_name)) not between 1 and 120 then raise exception 'Enter your name'; end if;
  select owner_id into strict owner from public.center_join_links where username=handle for share;
  if exists(select 1 from public.learners where created_by=owner and lower(trim(email))=address) then return; end if;
  insert into public.learners(created_by,student_id,name,email)
    values(owner,'STU'||public.generate_student_id()::text,trim(learner_name),address)
    on conflict(email,created_by) do nothing;
end $$;
revoke all on function public.my_center_username(text), public.center_join_name(text), public.join_center(text,text) from public,anon,authenticated;
grant execute on function public.my_center_username(text), public.join_center(text,text) to authenticated;
grant execute on function public.center_join_name(text) to anon,authenticated;
commit;
