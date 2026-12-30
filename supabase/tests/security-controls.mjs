// Run with Node and @electric-sql/pglite in a disposable development directory.
// No network or production credentials. Rebuild a small, isolated schema in RAM.
import { PGlite } from '@electric-sql/pglite'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
const db = new PGlite()
const id = () => crypto.randomUUID()
const teacher=id(), quiz=id(), question=id(), other=id(), correct=id(), wrong=id()
const scalar=async (sql,args=[])=>Object.values((await db.query(sql,args)).rows[0])[0]
try {
await db.exec(`
create role authenticated; create role anon; create role service_role;
create schema auth;
create function auth.uid() returns uuid language sql as $$select nullif(current_setting('test.owner',true),'')::uuid$$;
create function auth.role() returns text language sql as $$select 'authenticated'::text$$;
create function auth.jwt() returns jsonb language sql as $$select '{}'::jsonb$$;
create table quizzes(id uuid primary key,share_id text,created_by uuid,is_public boolean default true,
  visibility_type text default 'public',require_otp_verification bool default false,is_closed bool default false,
  starts_at timestamptz,ends_at timestamptz,updated_at timestamptz default now(),allow_multiple_attempts bool default false,
  collect_email bool default true,time_limit int default 60,time_limit_type text default 'overall',show_answer_immediately bool default false,
  send_result_email bool default false,show_leaderboard bool default false,show_results bool default true,allow_result_pdf bool default true,
  negative_marking_mode text default 'none',negative_marking_value numeric default 0);
create table questions(id uuid primary key,text text,type text,created_by uuid,answer text,explanation text,points numeric,
  negative_points numeric,image_url text,is_ungraded bool default false,show_answer_immediately bool default false);
create table options(id uuid primary key,question_id uuid,text text,is_correct bool);
create table quiz_questions(id uuid default gen_random_uuid(),question_id uuid,quiz_id uuid,question_order int);
create table quiz_responses(id uuid primary key,quiz_id uuid,learner_id uuid,user_email text,user_name text,phone_number text,score numeric,
  completed bool,cancelled bool,started_at timestamptz,completed_at timestamptz,attempt_number int,tab_switches int,device text);
create table quiz_answer_details(response_id uuid,question_id uuid,question_text text,question_type text,answer text,
  selected_option_id text,selected_option_text text,correct_option_id uuid,correct_option_text text,is_correct bool,points_earned numeric,status text);
create table quiz_attempts(quiz_id uuid,learner_id uuid,student_name text,student_email text,phone_number text,score numeric,total_questions int,time_taken int,answers jsonb,created_by uuid);
insert into quizzes(id,share_id,created_by) values('${quiz}','sample','${teacher}');
insert into questions(id,text,type,created_by,points) values('${question}','Question','option','${teacher}',2),('${other}','Text','fill-in-the-blanks','${teacher}',2);
update questions set answer='word' where id='${other}';
insert into quiz_questions(question_id,quiz_id,question_order) values('${question}','${quiz}',1),('${other}','${quiz}',2);
insert into options values('${correct}','${question}','One',true),('${wrong}','${question}','Two',false);
grant usage on schema auth to anon,authenticated;
grant select,insert,update,delete on all tables in schema public to anon,authenticated;
`)
for (const table of ['quizzes','questions','options','quiz_questions','quiz_responses','quiz_answer_details','quiz_attempts']) {
  await db.exec('alter table '+table+' enable row level security;create policy baseline on '+table+' for all using(true) with check(true)')
}
for (const f of ['20261230090000_ai_budgets','20261230100000_server_scored_quizzes']) {
  await db.exec(readFileSync('supabase/migrations/'+f+'.sql','utf8'))
}
await db.exec("update quizzes set server_scored=true;set role anon")
assert.equal(await scalar('select count(*) from options'),0)
assert.equal(await scalar('select count(*) from questions'),0)
const paper=await scalar("select exam_paper('sample')")
assert.equal(paper.length,2)
assert(!JSON.stringify(paper).match(/is_correct|explanation|answer/))
const begin=()=>scalar("select exam_begin('sample','guest@example.org')")
const {token}=await begin()
assert.equal((await scalar("select exam_begin('sample','guest@example.org',$1)",[token])).token,token)
await assert.rejects(begin,/Attempt already active/)
const submit=()=>scalar("select exam_submit($1,'Learner','',$2)",[token,JSON.stringify({[question]:[correct],[other]:'not correct'})])
const result=await submit()
assert.equal(result.score,50)
assert.equal(result.earned,2)
assert.deepEqual(await submit(),result)
assert.equal(await scalar('select count(*) from quiz_responses'),0)
await assert.rejects(begin,/Already submitted/)
await db.exec("reset role;set test.owner='"+teacher+"';set role authenticated")
assert.equal(await scalar('select count(*) from options'),2)
assert.equal(await scalar('select count(*) from quiz_responses'),1)
assert.equal(await scalar('select count(*) from quiz_answer_details'),2)
assert.equal(await scalar('select count(*) from quiz_attempts'),1)
await db.exec('reset role;update yuno_private.ai_limits set per_minute=1;set role authenticated')
assert.equal(await scalar("select reserve_ai_request('quick')"),true)
assert.equal(await scalar("select reserve_ai_request('quick')"),false)
await db.exec("set test.owner='"+id()+"'")
assert.equal(await scalar("select reserve_ai_request('quick')"),true)
assert.equal(await scalar('select count(*) from quiz_responses'),0)
await db.exec("reset role;update quizzes set allow_multiple_attempts=true,show_results=false,negative_marking_mode='uniform',negative_marking_value=1;set role anon")
const hidden=await begin()
const hiddenResult=await scalar("select exam_submit($1,'Learner','',$2)",[hidden.token,JSON.stringify({[question]:[wrong],[other]:' Word '})])
assert.equal(hiddenResult.score,null)
assert.equal(hiddenResult.review,undefined)
await db.exec('reset role')
assert.equal(await scalar('select score::int from quiz_responses where attempt_number=2'),25)
await db.exec("set role anon")
const expired=await begin()
await db.exec("reset role;update yuno_private.exam_sessions set deadline=now()-interval '1 hour' where result is null;set role anon")
await assert.rejects(()=>scalar("select exam_submit($1,'Learner','','{}')",[expired.token]),/Submission window closed/)
console.log('PASS: grading, retry, single submission, role isolation, AI reservations')
} catch(e) {console.error(e.message,e.detail,e.where,e.position);process.exitCode=1} finally {await db.close()}
