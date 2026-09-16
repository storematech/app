// supabase/functions/notify-quiz-assigned/index.ts
//
// Called by the notify_quiz_assigned() pg_net trigger on INSERT into quizzes (see
// supabase/sql/student_push_notifications.sql) — only fires for quizzes actually assigned to a
// group. Pushes every learner in that group who has a registered device token, via the Student
// app's own Firebase project (a separate project from the Teacher app's — see StudentFcmService.kt
// in c:\Project\student-app), using FCM's HTTP v1 API.
//
// Same hand-signed-JWT approach as notify-quiz-submission/notify-tool-submission/scheduled-push —
// FCM HTTP v1 requires a service-account-signed OAuth2 access token, not a flat server key.
//
// Trigger payload: { type: "INSERT", table: "quizzes", record: {...} }
// Response body:   { "success": true, "sent": number, "total": number } | { "success": false, "error": string }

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

    const payload = await req.json().catch(() => null);
    const record = payload?.record;
    if (!record?.assigned_group_id || !record?.id) {
      return jsonResponse({ success: true, sent: 0, total: 0 });
    }

    const supabase = createClient(supabaseUrl, serviceRoleKey);

    const { data: learners, error: learnersError } = await supabase
      .from("learners")
      .select("fcm_token")
      .eq("group_id", record.assigned_group_id)
      .not("fcm_token", "is", null);

    if (learnersError || !learners?.length) {
      return jsonResponse({ success: true, sent: 0, total: 0 });
    }

    const accessToken = await getAccessToken(fcmClientEmail, fcmPrivateKey);
    const title = "New quiz assigned";
    const body = `"${record.title ?? "A new quiz"}" is ready for you to take`;

    const results = await Promise.allSettled(
      learners.map((learner: { fcm_token: string }) =>
        sendToToken(accessToken, fcmProjectId, learner.fcm_token, title, body, String(record.id))
      ),
    );
    const sent = results.filter((r) => r.status === "fulfilled" && r.value === true).length;

    return jsonResponse({ success: true, sent, total: learners.length });
  } catch (error) {
    console.error("notify-quiz-assigned error:", error);
    return jsonResponse({ success: false, error: "Something went wrong." }, 500);
  }
});
