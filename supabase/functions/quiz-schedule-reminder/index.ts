// supabase/functions/quiz-schedule-reminder/index.ts
//
// Cron-driven (set up a Supabase Dashboard schedule — see the setup notes handed to the user; a
// 15-30 minute interval keeps the REMINDER_WINDOW_MINUTES check below from ever skipping a quiz).
// Each run checks for group-assigned quizzes about to start or about to close, and pushes every
// learner in that group who has a registered device token, via the Student app's own Firebase
// project (separate from the Teacher app's — see StudentFcmService.kt in c:\Project\student-app).
//
// Idempotent like scheduled-push's own campaign: dedup keyed (learner_id, notification_key) in
// student_push_notification_log, so overlapping/rerun cron invocations can never double-send the
// same quiz-start/quiz-end reminder to the same learner.
//
// Response body: { "success": true, "startingSoonSent": number, "closingSoonSent": number }

import { createClient, SupabaseClient } from "jsr:@supabase/supabase-js@2";

const REMINDER_WINDOW_MINUTES = 30;

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function base64url(bytes: Uint8Array): string {
  let str = "";
  bytes.forEach((b) => (str += String.fromCharCode(b)));
  return btoa(str).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function importPrivateKey(pem: string): Promise<CryptoKey> {
  const pemContents = pem
    .replace(/\\n/g, "\n")
    .replace("-----BEGIN PRIVATE KEY-----", "")
    .replace("-----END PRIVATE KEY-----", "")
    .replace(/\s/g, "");
  const binaryDer = Uint8Array.from(atob(pemContents), (c) => c.charCodeAt(0));
  return crypto.subtle.importKey(
    "pkcs8",
    binaryDer,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
}

async function getAccessToken(clientEmail: string, privateKeyPem: string): Promise<string> {
  const encoder = new TextEncoder();
  const now = Math.floor(Date.now() / 1000);

  const headerB64 = base64url(encoder.encode(JSON.stringify({ alg: "RS256", typ: "JWT" })));
  const claimB64 = base64url(
    encoder.encode(
      JSON.stringify({
        iss: clientEmail,
        scope: "https://www.googleapis.com/auth/firebase.messaging",
        aud: "https://oauth2.googleapis.com/token",
        iat: now,
        exp: now + 3600,
      }),
    ),
  );
  const signingInput = `${headerB64}.${claimB64}`;

  const key = await importPrivateKey(privateKeyPem);
  const signature = await crypto.subtle.sign({ name: "RSASSA-PKCS1-v1_5" }, key, encoder.encode(signingInput));
  const jwt = `${signingInput}.${base64url(new Uint8Array(signature))}`;

  const tokenResponse = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });
  const tokenJson = await tokenResponse.json();
  if (!tokenResponse.ok) {
    throw new Error(`FCM token exchange failed: ${JSON.stringify(tokenJson)}`);
  }
  return tokenJson.access_token as string;
}

async function sendToToken(
  accessToken: string,
  fcmProjectId: string,
  token: string,
  title: string,
  body: string,
  quizId: string,
): Promise<boolean> {
  const response = await fetch(`https://fcm.googleapis.com/v1/projects/${fcmProjectId}/messages:send`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${accessToken}`,
    },
    body: JSON.stringify({
      message: {
        token,
        data: { title, body, quiz_id: quizId },
        android: { priority: "high" },
      },
    }),
  });
  if (!response.ok) {
    console.error("FCM send failed:", await response.text());
  }
  return response.ok;
}

type ReminderQuiz = { id: string; title: string; assigned_group_id: string };

/** Sends [title]/[body] to every learner in [quiz]'s group who has a token and hasn't already
 *  received this exact [notificationKeyPrefix]+quizId reminder, logging each successful send so a
 *  rerun/overlapping cron invocation never double-sends. Returns how many pushes actually went out. */
async function notifyGroup(
  supabase: SupabaseClient,
  accessToken: string,
  fcmProjectId: string,
  quiz: ReminderQuiz,
  notificationKeyPrefix: string,
  title: string,
  body: string,
): Promise<number> {
  const notificationKey = `${notificationKeyPrefix}_${quiz.id}`;

  const { data: learners } = await supabase
    .from("learners")
    .select("id, fcm_token")
    .eq("group_id", quiz.assigned_group_id)
    .not("fcm_token", "is", null);
  if (!learners?.length) return 0;

  const { data: alreadySent } = await supabase
    .from("student_push_notification_log")
    .select("learner_id")
    .eq("notification_key", notificationKey)
    .in("learner_id", learners.map((l: { id: string }) => l.id));
  const alreadySentIds = new Set((alreadySent ?? []).map((row: { learner_id: string }) => row.learner_id));

  const pending = learners.filter((l: { id: string }) => !alreadySentIds.has(l.id));
  if (!pending.length) return 0;

  let sent = 0;
  for (const learner of pending as { id: string; fcm_token: string }[]) {
    const ok = await sendToToken(accessToken, fcmProjectId, learner.fcm_token, title, body, quiz.id);
    if (ok) {
      sent++;
      await supabase.from("student_push_notification_log").insert({
        learner_id: learner.id,
        notification_key: notificationKey,
      });
    }
  }
  return sent;
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { headers: corsHeaders });
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    const fcmClientEmail = Deno.env.get("STUDENT_FCM_SERVICE_ACCOUNT_EMAIL");
    const fcmPrivateKey = Deno.env.get("STUDENT_FCM_SERVICE_ACCOUNT_PRIVATE_KEY");
    const fcmProjectId = Deno.env.get("STUDENT_FCM_PROJECT_ID");
    if (!supabaseUrl || !serviceRoleKey || !fcmClientEmail || !fcmPrivateKey || !fcmProjectId) {
      return jsonResponse({ success: false, error: "Server not configured." }, 500);
    }

    const supabase = createClient(supabaseUrl, serviceRoleKey);
    const accessToken = await getAccessToken(fcmClientEmail, fcmPrivateKey);

    const now = new Date();
    const windowEnd = new Date(now.getTime() + REMINDER_WINDOW_MINUTES * 60 * 1000).toISOString();
    const nowIso = now.toISOString();

    const { data: startingSoon } = await supabase
      .from("quizzes")
      .select("id, title, assigned_group_id")
      .eq("visibility_type", "group")
      .not("assigned_group_id", "is", null)
      .eq("is_closed", false)
      .gte("starts_at", nowIso)
      .lte("starts_at", windowEnd);

    const { data: closingSoon } = await supabase
      .from("quizzes")
      .select("id, title, assigned_group_id")
      .eq("visibility_type", "group")
      .not("assigned_group_id", "is", null)
      .eq("is_closed", false)
      .gte("ends_at", nowIso)
      .lte("ends_at", windowEnd);

    let startingSoonSent = 0;
    for (const quiz of (startingSoon ?? []) as ReminderQuiz[]) {
      startingSoonSent += await notifyGroup(
        supabase,
        accessToken,
        fcmProjectId,
        quiz,
        "quiz_start",
        "Quiz starting soon",
        `"${quiz.title}" opens within the next ${REMINDER_WINDOW_MINUTES} minutes`,
      );
    }

    let closingSoonSent = 0;
    for (const quiz of (closingSoon ?? []) as ReminderQuiz[]) {
      closingSoonSent += await notifyGroup(
        supabase,
        accessToken,
        fcmProjectId,
        quiz,
        "quiz_end",
        "Quiz closing soon",
        `"${quiz.title}" closes within the next ${REMINDER_WINDOW_MINUTES} minutes — don't miss it`,
      );
    }

    return jsonResponse({ success: true, startingSoonSent, closingSoonSent });
  } catch (error) {
    console.error("quiz-schedule-reminder error:", error);
    return jsonResponse({ success: false, error: "Something went wrong." }, 500);
  }
});
