create or replace function public.join_center(handle text, learner_name text) returns void
language plpgsql security definer set search_path = '' as $$
declare
  owner uuid;
  address text;
begin
  -- Password signup is auto-confirmed in this project. Enrollment requires the
  -- email OTP (including magic links) used by the learner invitation page.
  if not exists(select 1 from jsonb_array_elements(coalesce(auth.jwt()->'amr','[]'::jsonb)) method
                where method->>'method' in ('otp','magiclink')) then
    raise exception 'Verify your email using the learner invitation';
  end if;
  select lower(trim(email)) into address from auth.users where id=auth.uid() and email_confirmed_at is not null;
  if nullif(address,'') is null then raise exception 'Verify your email to join'; end if;
  if learner_name is null or length(trim(learner_name)) not between 1 and 120 then raise exception 'Enter your name'; end if;
  select owner_id into strict owner from public.center_join_links where username=handle for share;
  if exists(select 1 from public.learners where created_by=owner and lower(trim(email))=address) then return; end if;
  insert into public.learners(created_by,student_id,name,email)
    values(owner,'STU'||public.generate_student_id()::text,trim(learner_name),address)
    on conflict(email,created_by) do nothing;
end $$;
