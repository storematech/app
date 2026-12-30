-- Apply to the workspace project before publishing AI function changes.
begin;
create schema if not exists yuno_private;
revoke all on schema yuno_private from public, anon, authenticated;
create table yuno_private.ai_meter (
  owner_id uuid not null, day date not null, feature text not null,
  minute timestamptz not null, burst int not null, used int not null,
  primary key(owner_id,day,feature)
);
alter table yuno_private.ai_meter enable row level security;
create table yuno_private.ai_limits (
  feature text primary key, per_minute int not null check(per_minute>=0),
  per_day int not null check(per_day>=0), per_month int not null check(per_month>=0)
);
alter table yuno_private.ai_limits enable row level security;
insert into yuno_private.ai_limits values
  ('quick',30,300,4500),('full',30,250,3750),('import',20,200,3000),
  ('studio',60,600,9000),('marking',60,600,9000);

-- One reservation per authenticated request, serialized per account and feature.
create function public.reserve_ai_request(p_feature text,p_user uuid default null)
returns boolean language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := auth.uid();
  minute_start timestamptz := date_trunc('minute',now());
  today date := (now() at time zone 'UTC')::date;
  limits yuno_private.ai_limits%rowtype;
  accepted boolean;
begin
  if auth.role()='service_role' then uid := p_user;
  elsif p_user is not null or coalesce((auth.jwt()->>'is_anonymous')::boolean,false) then return false;
  end if;
  if uid is null then return false; end if;
  select * into limits from yuno_private.ai_limits where feature=p_feature;
  if not found or least(limits.per_day,limits.per_minute,limits.per_month)=0 then return false; end if;
  perform pg_advisory_xact_lock(hashtextextended(uid::text||p_feature, 0));
  if (select coalesce(sum(used),0) from yuno_private.ai_meter where owner_id=uid and feature=p_feature
      and day>=date_trunc('month',today::timestamp)::date) >= limits.per_month then return false; end if;
  insert into yuno_private.ai_meter as meter values(uid,today,p_feature,minute_start,1,1)
  on conflict(owner_id,day,feature) do update set
    burst=case when meter.minute=minute_start then meter.burst+1 else 1 end,
    minute=minute_start, used=meter.used+1
  where meter.used<limits.per_day and (meter.minute<>minute_start or meter.burst<limits.per_minute)
  returning true into accepted;
  return coalesce(accepted,false);
end $$;
revoke all on function public.reserve_ai_request(text,uuid) from public,anon;
grant execute on function public.reserve_ai_request(text,uuid) to authenticated,service_role;
commit;
