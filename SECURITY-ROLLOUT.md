# YunoLMS security rollout

These source changes span the Android repository and the Yuno website. They have only been tested locally. Paid test access and the seller approval rules are outside scope.

## Release order

1. Use a staging copy of the workspace schema with synthetic records. Verify the RLS policies, grants, triggers, views, existing functions, score types, response notifications, and owner, trainer and learner workflows there. The isolated test has a minimal schema. It cannot confirm production behavior.
2. Apply `supabase/migrations/20261230090000_ai_budgets.sql` in the workspace project and in the AI Marking project if that uses a separate database. Verify authenticated and service-role reservations. Confirm proposed limits before release. The new web and Edge handlers fail closed with HTTP 503 if the budget service is missing. Never deploy these handlers ahead of the migration.
3. Apply `supabase/migrations/20261230100000_server_scored_quizzes.sql` in the workspace project. It requires existing RLS and defaults every quiz to the current flow. Review generated database types before regenerating them. Check how your production database stores selected_option_id and multi-select values before enabling multi-select. Review new opt-in policies alongside existing policies for all roles.
4. Publish the two AI Edge functions together with their shared helper. Deploy the website and distribute the Android update. Test Android upgrades with existing sign-ins, a cold start while offline, token refresh, sign-out, account switching, keystore loss and a new sign-in on a real device. Do not downgrade a migrated device to a client relying on the old session store without expecting another sign-in.
5. Only after compatible clients are in use, enable server_scored for a dedicated staging quiz as a database administrator. Exercise submission, interruption, the deadline, repeat attempts, reports and manual grading. Confirm the author can read responses. Verify end-to-end support before any production activation. Old clients do not implement this protocol.
6. Before exposing a protected link, configure request limits for public paper and attempt requests at the gateway. Arrange scheduled cleanup using the retention guidance below. Monitor RPC errors, AI refusals and authentication errors without recording session tokens, answers or contact details.

## Scope of server grading

The new flow supports standalone public exams with dedicated, teacher-owned questions, an overall timer, and no immediate feedback. It does not handle OTP, private groups, per-question timers, immediate feedback, leaderboard, certificate or result-email workflows. Those modes remain on the original path. Keep course and paid series quizzes out of the pilot. Do not reuse a protected question set in another quiz. Protected exams should be treated as frozen during attempts. Changes to the quiz version invalidate pending submissions. The server returns review answers after submission only for quizzes configured to show results and permit result PDFs.

Scores come from stored questions and choices, with all-or-nothing multiple selection, case-insensitive trimmed fill-in answers, ungraded written responses, and uniform or question-specific penalties. The server floors earned points at zero. Each attempt uses an opaque random token. Submission retries return the first result. A single-attempt email identifies a registration, not verified ownership of an email address. Do not use this public mode for an exam requiring identity assurance. A participant who loses the tab or device may need to wait for the active attempt to expire. The untimed session cap is 24 hours. There is a 10-second submission grace period.

The new RLS policies apply to the opt-in quiz path only. They do not certify the rest of the tenant model, live storage policies or other deployed APIs. Authority for legacy scoring, certificates and leaderboards requires a separate coordinated migration before it can be retired.

## Proposed AI request budgets per authenticated account

| Feature | Per minute | UTC day | UTC month |
| --- | ---: | ---: | ---: |
| Quick AI | 30 | 300 | 4,500 |
| Full Test including discovery and research | 30 | 250 | 3,750 |
| Web question import | 20 | 200 | 3,000 |
| Presentation and transcription requests | 60 | 600 | 9,000 |
| AI marking queue requests | 60 | 600 | 9,000 |

These count requests, including accepted requests that subsequently fail. One request can involve several provider calls. They are not a monetary spending cap. Review with product owners and adjust yuno_private.ai_limits before enabling. The daily counters in yuno_private.ai_meter support per-user and per-feature reporting.

## Retention and rollback

Browser registration and review data is scoped to the tab. Quiz progress has a 24-hour validity check. New progress snapshots omit phones, name and address. Device completion flags remain persistent for single-attempt behavior. Existing browser records are handled when a quiz opens or the user signs out. No remote wipe has been performed.

The server checks the result retention window on retry and prunes up to 100 expired sessions during new starts. Schedule a daily job in the workspace to remove exam_sessions rows with deadline older than one day. Retain ai_meter aggregates through the current UTC month for quota calculation and set an approved deletion period for older rows. Keep assessment records under the school's separate retention policy.

If AI requests fail after release, restore earlier handlers before reverting any budget schema. For protected exams, pause new starts and drain outstanding submissions before reverting clients. Do not drop protections or disable server grading mid-exam. Keep a tested database backup and restore plan for production changes.

## Local checks

Run Android assembleDebug and testDebugUnitTest using Gradle 8.14.5 and JDK 17. In the website repository run npm run build:workspace and TypeScript checks. Use Deno check on both AI functions and Deno test on supabase/tests/media-headers.test.ts. Run supabase/tests/security-controls.mjs with Node and @electric-sql/pglite installed in a disposable directory, keeping the working directory at the Android repository root. It creates a synthetic in-memory database and needs no production credentials.
