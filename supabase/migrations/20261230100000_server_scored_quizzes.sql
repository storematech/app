-- Workspace database. Server grading is opt-in for standalone public exams.
-- Do not activate on paid series, shared question sets or gated quizzes.
begin;
create schema if not exists yuno_private;
revoke all on schema yuno_private from public,anon,authenticated;
alter table public.quizzes add column server_scored boolean not null default false;
create table yuno_private.exam_sessions (
  token uuid primary key default gen_random_uuid(),
  quiz_id uuid not null references public.quizzes on delete cascade,
  started_at timestamptz not null default now(),
  deadline timestamptz not null,
  identity_email text not null,
  version_at timestamptz,
  result jsonb
);
alter table yuno_private.exam_sessions enable row level security;
create index on yuno_private.exam_sessions(deadline);
create index on yuno_private.exam_sessions(quiz_id,identity_email);
revoke all on yuno_private.exam_sessions from public,anon,authenticated;

-- Only a migration administrator can switch grading modes. Do not silently
-- downgrade a protected exam or change its owner from a participant client.
create function yuno_private.guard_exam() returns trigger language plpgsql set search_path='' as $$
begin
  if current_user in ('anon','authenticated') and
     (new.server_scored or (tg_op='UPDATE' and old.server_scored)) then
    raise exception 'Protected exams are managed by the server';
  end if;
  if new.server_scored then
    if not exists(select 1 from public.quiz_questions where quiz_id=new.id) then
      raise exception 'Select questions before enabling server grading'; end if;
    if new.visibility_type is distinct from 'public' or new.require_otp_verification is true
       or new.time_limit_type='per_question' or new.show_answer_immediately is true
       or new.send_result_email is not false or new.show_leaderboard is true
       or (new.allow_multiple_attempts is false and new.collect_email is false)
       or coalesce((to_jsonb(new)->>'issue_certificate')::boolean,false)
       or new.share_id is null or new.is_public is not true then
      raise exception 'Unsupported protected exam settings';
    end if;
    if exists(select 1 from public.quiz_questions l join public.questions q on q.id=l.question_id
      where l.quiz_id=new.id and (q.created_by is distinct from new.created_by or q.show_answer_immediately
      or exists(select 1 from public.quiz_questions other where other.question_id=q.id and other.quiz_id<>new.id))) then
      raise exception 'Use a dedicated question set without immediate answers';
    end if;
    if to_regclass('public.paid_test_series') is not null then
      if exists(select 1 from public.paid_test_series s, jsonb_array_elements(s.quizzes) item
                where item->>'id'=new.id::text) then raise exception 'Paid series excluded'; end if;
    end if;
  end if;
  return new;
end $$;
create trigger guard_exam before insert or update on public.quizzes
for each row execute function yuno_private.guard_exam();

-- Restrictive policies narrow existing grants. Refuse to install if the
-- expected tables do not already have RLS enabled.
do $$
declare t text;
begin
  foreach t in array array['quizzes','quiz_questions','questions','options','quiz_responses','quiz_attempts','quiz_answer_details'] loop
    if not (select relrowsecurity from pg_class where oid=('public.'||t)::regclass)
      then raise exception 'Review RLS before activation: %',t; end if;
  end loop;
end $$;
create function yuno_private.protected_quiz(qid uuid) returns boolean
language sql stable security definer set search_path='' as $$
  select exists(select 1 from public.quizzes where id=qid and server_scored)
$$;
create function yuno_private.allowed_quiz(qid uuid) returns boolean
language sql stable security definer set search_path='' as $$
  select not exists(select 1 from public.quizzes where id=qid and server_scored and created_by is distinct from auth.uid())
$$;
create function yuno_private.allowed_question(qid uuid) returns boolean
language sql stable security definer set search_path='' as $$
  select not exists(select 1 from public.quiz_questions l join public.quizzes q on q.id=l.quiz_id
    where l.question_id=qid and q.server_scored and q.created_by is distinct from auth.uid())
$$;
create function yuno_private.allowed_detail(rid uuid, writing boolean) returns boolean
language sql stable security definer set search_path='' as $$
  select not exists(select 1 from public.quiz_responses r join public.quizzes q on q.id=r.quiz_id
    where r.id=rid and q.server_scored and (writing or q.created_by is distinct from auth.uid()))
$$;
create policy protected_questions on public.questions as restrictive for all to anon,authenticated
  using(yuno_private.allowed_question(id)) with check(yuno_private.allowed_question(id));
create policy protected_options on public.options as restrictive for all to anon,authenticated
  using(yuno_private.allowed_question(question_id)) with check(yuno_private.allowed_question(question_id));
create policy protected_link_read on public.quiz_questions as restrictive for select to anon,authenticated
  using(yuno_private.allowed_quiz(quiz_id));
create policy protected_link_add on public.quiz_questions as restrictive for insert to anon,authenticated
  with check(not yuno_private.protected_quiz(quiz_id) and yuno_private.allowed_question(question_id));
create policy protected_link_edit on public.quiz_questions as restrictive for update to anon,authenticated
  using(not yuno_private.protected_quiz(quiz_id))
  with check(not yuno_private.protected_quiz(quiz_id) and yuno_private.allowed_question(question_id));
create policy protected_link_remove on public.quiz_questions as restrictive for delete to anon,authenticated
  using(not yuno_private.protected_quiz(quiz_id));
create policy protected_quiz_delete on public.quizzes as restrictive for delete to anon,authenticated using(not server_scored);
do $$
declare t text;
begin
  foreach t in array array['quiz_responses','quiz_attempts'] loop
    execute format('create policy exam_read on public.%I as restrictive for select to anon,authenticated using(yuno_private.allowed_quiz(quiz_id))',t);
    execute format('create policy exam_add on public.%I as restrictive for insert to anon,authenticated with check(not yuno_private.protected_quiz(quiz_id))',t);
    execute format('create policy exam_edit on public.%I as restrictive for update to anon,authenticated using(not yuno_private.protected_quiz(quiz_id)) with check(not yuno_private.protected_quiz(quiz_id))',t);
    execute format('create policy exam_remove on public.%I as restrictive for delete to anon,authenticated using(not yuno_private.protected_quiz(quiz_id))',t);
  end loop;
end $$;
create policy detail_read on public.quiz_answer_details as restrictive for select to anon,authenticated
using(yuno_private.allowed_detail(response_id,false) and yuno_private.allowed_question(question_id));
create policy detail_add on public.quiz_answer_details as restrictive for insert to anon,authenticated
with check(yuno_private.allowed_detail(response_id,true) and yuno_private.allowed_question(question_id));
create policy detail_edit on public.quiz_answer_details as restrictive for update to anon,authenticated
using(yuno_private.allowed_detail(response_id,true)) with check(yuno_private.allowed_detail(response_id,true) and yuno_private.allowed_question(question_id));
create policy detail_remove on public.quiz_answer_details as restrictive for delete to anon,authenticated
using(yuno_private.allowed_detail(response_id,true));

create function yuno_private.open_exam(link text) returns public.quizzes
language plpgsql security definer set search_path='' as $$
declare exam public.quizzes;
begin
  select * into strict exam from public.quizzes where share_id=link and server_scored and is_public
    and visibility_type='public' and not coalesce(require_otp_verification,false)
    and not coalesce(is_closed,false) and (starts_at is null or starts_at<=now())
    and (ends_at is null or ends_at>now());
  return exam;
end $$;

create function public.exam_paper(p_link text) returns jsonb language plpgsql security definer set search_path='' as $$
declare exam public.quizzes := yuno_private.open_exam(p_link);
begin
  return (select jsonb_agg(jsonb_build_object(
    'id',q.id,'text',q.text,'type',q.type,'points',q.points,'negative_points',q.negative_points,
    'image_url',q.image_url,'is_ungraded',q.is_ungraded,'options',coalesce((
      select jsonb_agg(jsonb_build_object('id',o.id,'text',o.text) order by o.id)
      from public.options o where o.question_id=q.id),'[]'::jsonb)
    ) order by l.question_order,l.id)
    from public.quiz_questions l join public.questions q on q.id=l.question_id where l.quiz_id=exam.id);
end $$;

create function public.exam_begin(p_link text,p_email text,p_resume uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
  exam public.quizzes := yuno_private.open_exam(p_link);
  mail text := lower(trim(coalesce(p_email,'')));
  s yuno_private.exam_sessions;
begin
  if length(mail)>254 or (coalesce(exam.collect_email,true) and mail !~ '^[^ @]+@[^ @]+$') then
    raise exception 'Enter a valid email'; end if;
  if exam.allow_multiple_attempts is false and exists(select 1 from public.quiz_responses where quiz_id=exam.id
     and lower(user_email)=mail and completed) then raise exception 'Already submitted'; end if;
  if p_resume is not null then
    select * into s from yuno_private.exam_sessions where token=p_resume and quiz_id=exam.id
      and identity_email=mail and deadline>now() and result is null;
  end if;
  if s.token is null then
    -- Keep expiry independent of the browser's tab lifecycle.
    delete from yuno_private.exam_sessions where token in (
      select token from yuno_private.exam_sessions where deadline < now()-interval '1 day'
      order by deadline limit 100 for update skip locked
    );
    perform pg_advisory_xact_lock(hashtextextended(exam.id::text||mail,1));
    if mail<>'' and (select count(*) from yuno_private.exam_sessions where quiz_id=exam.id and identity_email=mail
        and started_at>now()-interval '1 minute')>=6 then raise exception 'Try again later'; end if;
    if exam.allow_multiple_attempts is false and exists(select 1 from yuno_private.exam_sessions
      where quiz_id=exam.id and identity_email=mail and deadline>now() and result is null)
      then raise exception 'Attempt already active'; end if;
    insert into yuno_private.exam_sessions(quiz_id,identity_email,deadline,version_at)
    values(exam.id,mail,least(coalesce(exam.ends_at,'infinity'),now()+make_interval(mins=>coalesce(nullif(exam.time_limit,0),1440))),exam.updated_at)
    returning * into s;
  end if;
  return jsonb_build_object('token',s.token,'seconds',floor(extract(epoch from s.deadline-now())));
end $$;

-- Only raw choices and free text are accepted. Scores, timestamps, attempt
-- numbers and answer details are written in a single database transaction.
create function public.exam_submit(p_token uuid,p_name text,p_phone text,p_answers jsonb,p_switches int default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
  s yuno_private.exam_sessions;
  exam public.quizzes;
  q record;
  rid uuid := gen_random_uuid();
  attempt int;
  learner uuid;
  raw jsonb;
  chosen text[];
  correct text[];
  label text;
  solution text;
  ok boolean;
  status_text text;
  value numeric;
  penalty numeric;
  earned numeric := 0;
  possible numeric := 0;
  percent int;
  n int := 0;
  review jsonb := '[]';
  legacy jsonb := '{}';
  output jsonb;
  identity_text text;
begin
  select * into strict s from yuno_private.exam_sessions where token=p_token for update;
  if now()>s.deadline+interval '1 day' then raise exception 'Session expired'; end if;
  if s.result is not null then return s.result; end if;
  select * into strict exam from public.quizzes where id=s.quiz_id and server_scored and is_public
    and visibility_type='public' and not coalesce(is_closed,false) and updated_at is not distinct from s.version_at for share;
  if now()>s.deadline+interval '10 seconds' then raise exception 'Submission window closed'; end if;
  if length(trim(coalesce(p_name,''))) not between 1 and 200 or length(coalesce(p_phone,''))>40
     or jsonb_typeof(p_answers) is distinct from 'object' or octet_length(p_answers::text)>2000000
     then raise exception 'Invalid submission'; end if;
  identity_text := coalesce(nullif(s.identity_email,''),'anon_'||rid::text);
  perform pg_advisory_xact_lock(hashtextextended(s.quiz_id::text||identity_text,1));
  select count(*)+1 into attempt from public.quiz_responses
    where quiz_id=exam.id and lower(user_email)=identity_text and completed;
  if exam.allow_multiple_attempts is false and attempt>1 then raise exception 'Already submitted'; end if;

  if s.identity_email<>'' and to_regprocedure('public.auto_create_learner_if_enabled(uuid,text,text)') is not null then
    begin
      perform public.auto_create_learner_if_enabled(exam.created_by,p_name,s.identity_email);
    exception when unique_violation then null;
    end;
  end if;
  if s.identity_email<>'' and to_regclass('public.learners') is not null then
    select id into learner from public.learners where created_by=exam.created_by and lower(email)=s.identity_email limit 1;
  end if;
  insert into public.quiz_responses(id,quiz_id,learner_id,user_email,user_name,phone_number,score,completed,cancelled,
    started_at,completed_at,attempt_number,tab_switches,device)
  values(rid,exam.id,learner,identity_text,trim(p_name),nullif(trim(p_phone),''),0,false,false,s.started_at,now(),
    attempt,greatest(0,p_switches),'Server scored');

  for q in select item.* from public.quiz_questions l join public.questions item on item.id=l.question_id
      where l.quiz_id=exam.id order by l.question_order,l.id loop
    raw := p_answers->q.id::text;
    chosen := '{}'; correct := '{}'; label := ''; solution := ''; ok := false;
    if q.type in ('option','multi-choice') then
      if raw is not null then
        if jsonb_typeof(raw)<>'array' then raise exception 'Invalid selection'; end if;
        select coalesce(array_agg(distinct v order by v),'{}') into chosen from jsonb_array_elements_text(raw) v;
        if cardinality(chosen)<>jsonb_array_length(raw) or (q.type='option' and cardinality(chosen)>1)
           or exists(select from unnest(chosen) c where not exists(select from public.options o
           where o.question_id=q.id and o.id::text=c)) then raise exception 'Invalid selection'; end if;
      end if;
      select coalesce(array_agg(id::text order by id::text) filter(where is_correct),'{}'),
        coalesce(string_agg(text,', ' order by id) filter(where id::text=any(chosen)),''),
        coalesce(string_agg(text,', ' order by id) filter(where is_correct),'')
        into correct,label,solution from public.options where question_id=q.id;
      ok := cardinality(chosen)>0 and chosen=correct;
    else
      if raw is not null and jsonb_typeof(raw)<>'string' then raise exception 'Invalid text'; end if;
      label := coalesce(raw#>>'{}','');
      solution := coalesce(q.answer,'');
      ok := q.type='fill-in-the-blanks' and trim(solution)<>'' and lower(trim(label))=lower(trim(solution));
    end if;
    value := coalesce(nullif(q.points,0),1);
    penalty := case exam.negative_marking_mode
      when 'uniform' then abs(coalesce(nullif(q.negative_points,0),exam.negative_marking_value,0))
      when 'per_question' then abs(coalesce(q.negative_points,0)) else 0 end;
    if not q.is_ungraded then possible := possible+value; end if;
    if q.is_ungraded or q.type='free-text' or (q.type='fill-in-the-blanks' and trim(solution)='') then
      value:=0; status_text:='ungraded'; ok:=false;
    elsif ok then status_text:='correct';
    elsif trim(label)='' then value:=0; status_text:='skipped';
    else value:=-penalty; status_text:='incorrect'; end if;
    earned:=earned+value;
    insert into public.quiz_answer_details(response_id,question_id,question_text,question_type,answer,
      selected_option_id,selected_option_text,correct_option_id,correct_option_text,is_correct,points_earned,status)
    values(rid,q.id,q.text,q.type,label,nullif(array_to_string(chosen,','),''),nullif(label,''),
      correct[1]::uuid,nullif(solution,''),ok,value,case when status_text='skipped' then 'incorrect' else status_text end);
    legacy := legacy || jsonb_build_object(q.id::text,case when cardinality(chosen)>0 then array_to_string(chosen,',') else label end);
    if exam.show_results and exam.allow_result_pdf then
      review := review || jsonb_build_object('question',q.text,'answer',label,'correctAnswer',solution,
        'explanation',q.explanation,'status',status_text,'earned',value,'possible',coalesce(q.points,1));
    end if;
    n:=n+1;
  end loop;
  if n=0 then raise exception 'No questions'; end if;
  earned := greatest(0,earned);
  percent := case when possible>0 then round(100*earned/possible) else 0 end;
  update public.quiz_responses set score=percent, completed=true where id=rid;
  insert into public.quiz_attempts(quiz_id,learner_id,student_name,student_email,phone_number,score,total_questions,
    time_taken,answers,created_by)
    values(exam.id,learner,p_name,nullif(s.identity_email,''),nullif(p_phone,''),percent,n,
      floor(extract(epoch from now()-s.started_at)),legacy,exam.created_by);
  output:=jsonb_build_object('score',case when exam.show_results then percent end,
    'earned',case when exam.show_results then earned end,'startedAt',s.started_at,'completedAt',now());
  if exam.show_results and exam.allow_result_pdf then
    output:=output||jsonb_build_object('review',jsonb_build_object('earned',earned,'possible',possible,'questions',review));
  end if;
  update yuno_private.exam_sessions set result=output where token=s.token;
  return output;
end $$;
revoke all on function public.exam_paper(text),public.exam_begin(text,text,uuid),public.exam_submit(uuid,text,text,jsonb,int) from public;
grant execute on function public.exam_paper(text),public.exam_begin(text,text,uuid),public.exam_submit(uuid,text,text,jsonb,int) to anon,authenticated;
commit;
