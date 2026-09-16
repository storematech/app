-- supabase/sql/student_push_notifications.sql
--
-- Push notification plumbing for the Student app (a separate Firebase project from the Teacher
-- app's own — see StudentFcmService.kt in c:\Project\student-app). Three pieces:
--
--   1. learners.fcm_token — the device token column, mirroring the Teacher app's profiles.fcm_token.
--      Written via a security definer RPC rather than a direct anon UPDATE, same reasoning as every
--      other learners access added in student_app_rpcs.sql: the Student app has no Supabase Auth
--      session at all, and learners carries PII, so it isn't anon-writable directly either.
--
--   2. student_push_notification_log — dedup table for the scheduled "quiz starting/closing soon"
--      reminder (see supabase/functions/quiz-schedule-reminder). Can't reuse the Teacher app's own
--      push_notification_log — that table FKs user_id to auth.users, and learners have no
--      auth.users row at all.
--
--   3. notify_quiz_assigned() — a pg_net trigger on quizzes INSERT, same hand-written
--      trigger-calls-net.http_post() pattern as notify_tool_submission_triggers.sql (this project's
--      Dashboard doesn't expose the built-in Database Webhooks UI). Only fires for quizzes actually
--      assigned to a group — a quiz with no assigned_group_id has no one to notify.
--
-- Run this once in the Supabase SQL Editor. Safe to re-run (create-or-replace / if-not-exists).

alter table public.learners add column if not exists fcm_token text;

create or replace function public.student_update_fcm_token(p_learner_id uuid, p_token text)
returns void
language sql
stable
security definer
set search_path = public
as $$
  update public.learners set fcm_token = p_token where id = p_learner_id;
$$;

grant execute on function public.student_update_fcm_token(uuid, text) to anon, authenticated;

create table if not exists public.student_push_notification_log (
  id uuid primary key default gen_random_uuid(),
  learner_id uuid not null references public.learners(id) on delete cascade,
  notification_key text not null,
  sent_at timestamptz not null default now(),
  unique (learner_id, notification_key)
);

create index if not exists student_push_notification_log_learner_id_idx
  on public.student_push_notification_log (learner_id);

-- No policies on purpose — only ever touched by edge functions via the service-role key, same
-- reasoning as the Teacher app's own push_notification_log.
alter table public.student_push_notification_log enable row level security;

create or replace function public.notify_quiz_assigned()
returns trigger
language plpgsql
security definer
as $function$
begin
  if NEW.visibility_type = 'group' and NEW.assigned_group_id is not null and coalesce(NEW.is_closed, false) = false then
    perform net.http_post(
      url := 'https://wybjydjifaahelwfzawj.supabase.co/functions/v1/notify-quiz-assigned',
      headers := jsonb_build_object(
        'Content-Type', 'application/json',
        'Authorization', 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Ind5Ymp5ZGppZmFhaGVsd2Z6YXdqIiwicm9sZSI6ImFub24iLCJpYXQiOjE3NDQzODk5NDUsImV4cCI6MjA1OTk2NTk0NX0.qAxPEfEU7EQlqlKAQZ1FF1Z926C_j6iUoa_2eqF2-dE'
      ),
      body := jsonb_build_object('type', 'INSERT', 'table', 'quizzes', 'record', to_jsonb(NEW))
    );
  end if;
  return NEW;
end;
$function$;

drop trigger if exists notify_quiz_assigned_trigger on public.quizzes;
create trigger notify_quiz_assigned_trigger
after insert on public.quizzes
for each row execute function public.notify_quiz_assigned();
