// supabase/functions/notify-quiz-submission/index.ts
//
// Called by a Supabase Database Webhook on INSERT into quiz_responses (configured in the
// dashboard, not in code — see the setup notes handed to the user). Fires up to two independent
// pushes off the same row, via two DIFFERENT Firebase projects (the Teacher app and Student app
// each have their own — see StudentFcmService.kt in c:\Project\student-app):
//   1. The quiz creator's stored FCM device token (profiles.fcm_token, Teacher app project) — "new
//      submission" — same as always.
//   2. When the row carries a learner_id (only Student-app submissions do — the Teacher app's own
//      anonymous quiz-takers never set it), that learner's stored token (learners.fcm_token,
//      Student app project) — "your result is ready". Either push can fail/no-op independently
//      without affecting the other.
//
// FCM HTTP v1 requires a service-account-signed OAuth2 access token, not a flat server key (the
// old Legacy API is disabled for Firebase projects created after June 2024) — getAccessToken()
// below hand-signs that JWT with Deno's native Web Crypto so no extra npm dependency is needed,
// matching the rest of this project's edge functions.
//
// Webhook payload: { type: "INSERT", table: "quiz_responses", record: {...} }
// Response body:   { "success": true, "teacherSent": boolean, "studentSent": boolean } | { "success": false, "error": string }

import { createClient } from "jsr:@supabase/supabase-js@2";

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

/** Exchanges the service account key for a short-lived (1hr) FCM-scoped OAuth2 access token. */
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

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { headers: corsHeaders });
  }

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ success: false, error: "Server not configured." }, 500);
    }

    const payload = await req.json().catch(() => null);
    const record = payload?.record;
    if (!record || record.completed !== true) {
      // Webhook fires on every insert, not just finished attempts — quietly no-op the rest.
      return jsonResponse({ success: true, teacherSent: false, studentSent: false, reason: "not a completed response" });
    }

    const supabase = createClient(supabaseUrl, serviceRoleKey);
    const score = record.score ?? 0;

    const { data: quiz } = await supabase
      .from("quizzes")
      .select("title, created_by")
      .eq("id", record.quiz_id)
      .maybeSingle();

    const teacherSent = await notifyTeacher(supabase, quiz, record, score);
    const studentSent = await notifyStudent(supabase, quiz, record, score);

    return jsonResponse({ success: true, teacherSent, studentSent });
  } catch (error) {
    console.error("notify-quiz-submission error:", error);
    return jsonResponse({ success: false, error: "Something went wrong." }, 500);
  }
});

/** The quiz creator's own "new submission" push — Teacher app's Firebase project. */
async function notifyTeacher(
  supabase: ReturnType<typeof createClient>,
  quiz: { title: string; created_by: string } | null,
  record: Record<string, unknown>,
  score: number,
): Promise<boolean> {
  const fcmClientEmail = Deno.env.get("FCM_SERVICE_ACCOUNT_EMAIL");
  const fcmPrivateKey = Deno.env.get("FCM_SERVICE_ACCOUNT_PRIVATE_KEY");
  const fcmProjectId = Deno.env.get("FCM_PROJECT_ID");
  if (!quiz?.created_by || !fcmClientEmail || !fcmPrivateKey || !fcmProjectId) return false;

  const { data: creatorProfile } = await supabase
    .from("profiles")
    .select("fcm_token")
    .eq("id", quiz.created_by)
    .maybeSingle();
  if (!creatorProfile?.fcm_token) return false;

  const submitterName = (record.user_name as string | null)?.trim() || record.user_email || "Someone";
  const accessToken = await getAccessToken(fcmClientEmail, fcmPrivateKey);

  const response = await fetch(`https://fcm.googleapis.com/v1/projects/${fcmProjectId}/messages:send`, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${accessToken}` },
    body: JSON.stringify({
      message: {
        token: creatorProfile.fcm_token,
        data: {
          title: `New submission on ${quiz.title}`,
          body: `${submitterName} scored ${score}%`,
          response_id: String(record.id),
        },
        android: { priority: "high" },
      },
    }),
  });
  if (!response.ok) console.error("FCM send failed (teacher):", await response.text());
  return response.ok;
}

/** The submitting learner's own "your result is ready" push — Student app's separate Firebase
 *  project. Only fires for Student-app submissions (record.learner_id is null for the Teacher
 *  app's own anonymous quiz-takers). */
async function notifyStudent(
  supabase: ReturnType<typeof createClient>,
  quiz: { title: string } | null,
  record: Record<string, unknown>,
  score: number,
): Promise<boolean> {
  const learnerId = record.learner_id as string | null;
  const fcmClientEmail = Deno.env.get("STUDENT_FCM_SERVICE_ACCOUNT_EMAIL");
  const fcmPrivateKey = Deno.env.get("STUDENT_FCM_SERVICE_ACCOUNT_PRIVATE_KEY");
  const fcmProjectId = Deno.env.get("STUDENT_FCM_PROJECT_ID");
  if (!learnerId || !fcmClientEmail || !fcmPrivateKey || !fcmProjectId) return false;

  const { data: learner } = await supabase
    .from("learners")
    .select("fcm_token")
    .eq("id", learnerId)
    .maybeSingle();
  if (!learner?.fcm_token) return false;

  const accessToken = await getAccessToken(fcmClientEmail, fcmPrivateKey);

  const response = await fetch(`https://fcm.googleapis.com/v1/projects/${fcmProjectId}/messages:send`, {
    method: "POST",
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${accessToken}` },
    body: JSON.stringify({
      message: {
        token: learner.fcm_token,
        data: {
          title: "Your result is ready",
          body: `You scored ${score}% on "${quiz?.title ?? "your quiz"}"`,
          quiz_id: String(record.quiz_id),
        },
        android: { priority: "high" },
      },
    }),
  });
  if (!response.ok) console.error("FCM send failed (student):", await response.text());
  return response.ok;
}
