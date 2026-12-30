import { reserveGeneration, mediaHeader } from "../_shared/budget.ts";
// supabase/functions/generate-quiz-ai/index.ts
//
// Proxies a quiz-generation prompt (plus an optional PDF or up to a few photos) to an AI provider
// so no API key ever has to ship inside the Android (or web) client — they only ever live here,
// as server-side secrets. Nothing uploaded here is stored anywhere: the PDF/image bytes pass
// straight through to the provider as inline request data and are discarded once this request ends.
//
// Quiz generation is available to signed-in teachers. Provider and request-size limits still apply.
//
// Provider fallback chain (Gemini alone was hitting frequent per-minute/per-day rate limits and
// "model overloaded" errors): each request tries providers in this priority order, moving to the
// next only when one errors out, times out, or returns something unusable:
//   1. Groq        — fastest, tried first. Text-only requests use a JSON-mode-capable text model;
//                     photo requests use Groq's vision model. Groq has no PDF/document ingestion
//                     at all, so it's skipped entirely for PDF requests.
//   2. OpenRouter   — text uses a JSON-mode-capable text model; photos use a vision model; PDFs
//                     use OpenRouter's own file-parsing plugin (the only one of the three able to
//                     stand in for Gemini on PDFs) with the text model.
//   3. Cerebras     — text only (no vision/PDF support at all), tried last among the non-Gemini
//                     providers.
//   4. Gemini       — last resort, exactly as before (multimodal: text, PDF, and photos all work
//                      natively). If this also fails, the caller sees the same generic "high
//                      demand" message the app has always shown for a failed AI generation.
// Any provider whose API key isn't set in this function's secrets is skipped rather than erroring,
// so this works fine before all four keys are configured.
//
// Request body:  {
//   "prompt": string,               // topic, or extra context/instructions if pdf/images are attached
//   "questionCount": number,
//   "pdfBase64"?: string,           // base64 of a single PDF (mutually exclusive with images)
//   "images"?: [{ mimeType: string, data: string }]  // up to MAX_IMAGES photos, base64 each
// }
// Response includes quizTitle, quizDescription, and the generated questions.
//              | { "success": false, "error": string }

import { createClient } from "jsr:@supabase/supabase-js@2";
import { sourceRules, figureRules, figureSchema, isAdministrative, validFigure } from "./source.ts";
import { isPlanBlock } from "../_shared/quiz-generation-access.ts";

const GEMINI_MODEL = "gemini-flash-latest";
const GEMINI_URL = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`;

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";
const CEREBRAS_URL = "https://api.cerebras.ai/v1/chat/completions";

// Overridable via the function's env vars (Deno.env) without a code change/redeploy.
const DEFAULT_GROQ_TEXT_MODEL = "openai/gpt-oss-120b";
// Groq's vision docs currently list only qwen/qwen3.8-27b as image-capable (3.6 is no longer
// listed) — a stale default here silently sent every photo request past Groq to the much weaker
// OpenRouter 8B vision model, whose malformed output the app then rejected as "none were usable".
// Still overridable via the GROQ_VISION_MODEL env var without a redeploy when Groq rotates it again.
const DEFAULT_GROQ_VISION_MODEL = "qwen/qwen3.8-27b";
const DEFAULT_OPENROUTER_TEXT_MODEL = "meta-llama/llama-3.3-70b-instruct";
const DEFAULT_OPENROUTER_VISION_MODEL = "qwen/qwen3-vl-8b-instruct";
const DEFAULT_CEREBRAS_MODEL = "gpt-oss-120b";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

const MIN_QUESTIONS = 1;
const MAX_QUESTIONS = 15; // hard cap so a single request can't run away in cost

// Server-side safety nets — enforced here regardless of what the client already limited,
// since anyone with the anon key could otherwise call this function directly.
const MAX_PDF_BASE64_CHARS = 11_000_000; // ~8MB raw PDF
const MAX_IMAGES = 5;
const MAX_IMAGE_BASE64_CHARS = 2_800_000; // ~2MB raw per photo (client compresses well below this)

function buildPrompt(topic: string, questionCount: number, hasAttachment: boolean, figures: boolean): string {
  const source = hasAttachment
    ? `Use the attached document/photo(s) as the source material. ${topic ? `Additional instructions: "${topic}".` : ""}`
    : `The topic is: "${topic}".`;

  return `You are a quiz question generator for a teacher's app. Generate exactly ${questionCount} quiz questions. ${source}

Rules:${hasAttachment ? sourceRules : ""}${figures ? figureRules : ""}
- Give the quiz a short title and a one-sentence description of the topic and scope in the source language.
- Return at most ${questionCount} items in this response, even if the teacher mentions a larger total for the whole quiz.
- Each question has exactly 4 options.
- Almost every question should have exactly one option marked correct (single-choice). For topics involving math, physics, or multi-part reasoning, you may occasionally (at most 1 in every 10 questions) mark MORE THAN ONE option correct when the content genuinely calls for it — the "which of the following statements is/are true" style used in exams like JEE Advanced. Do not force this; most questions must stay single-correct.
- For questions that genuinely involve mathematical notation (fractions, exponents, integrals, complex numbers, set notation, etc.), write it as LaTeX wrapped in $...$ for inline math or $$...$$ for a standalone equation — e.g. "Evaluate $\\int_0^1 x^2\\,dx$." Only use this when the subject actually calls for such notation; never force LaTeX into plain topics.
- Keep question and option text concise.
- Base every question strictly on the given source material or topic — do not invent unrelated content.
- Do not include explanations, numbering, or markdown formatting (no **bold**, no bullet lists) — only the JSON described by the response schema. LaTeX math delimiters ($...$, $$...$$) are not markdown and are fine to use where relevant.`;
}

const responseSchema = {
  type: "object",
  properties: {
    quizTitle: { type: "string" },
    quizDescription: { type: "string" },
    questions: {
      type: "array",
      items: {
        type: "object",
        properties: {
          text: { type: "string" },
          options: {
            type: "array",
            items: {
              type: "object",
              properties: {
                text: { type: "string" },
                isCorrect: { type: "boolean" },
              },
              required: ["text", "isCorrect"],
            },
          },
        },
        required: ["text", "options"],
      },
    },
  },
  required: ["quizTitle", "quizDescription", "questions"],
};

const questionSchema = responseSchema.properties.questions;
const figureResponseSchema = {
  ...responseSchema,
  properties: {
    ...responseSchema.properties,
    questions: {
      ...questionSchema,
      items: { ...questionSchema.items, properties: { ...questionSchema.items.properties, figure: figureSchema } },
    },
  },
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

interface QuizResult {
  quizTitle: string;
  quizDescription: string;
  questions: { text: string; options: { text: string; isCorrect: boolean }[]; figure?: unknown }[];
}

type AuthCheckResult =
  | { ok: true; userId: string }
  | { ok: false; status: number; error: string };

async function checkQuizAccess(
  req: Request,
  supabaseUrl: string,
  serviceRoleKey: string,
): Promise<AuthCheckResult> {
  const authHeader = req.headers.get("Authorization") ?? "";
  const jwt = authHeader.replace(/^Bearer\s+/i, "").trim();
  if (!jwt) {
    return { ok: false, status: 401, error: "Please sign in and try again." };
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    global: { fetch: (input, init) => fetch(input, { ...init, signal: AbortSignal.timeout(6_000) }) },
  });

  const { data: userData, error: userError } = await admin.auth.getUser(jwt);
  if (userError || !userData?.user || userData.user.is_anonymous) {
    return { ok: false, status: 401, error: "Please sign in and try again." };
  }
  const userId = userData.user.id;

  const { data: block, error: blockError } = await admin
    .from("blocked_users").select("reason").eq("user_id", userId).maybeSingle();
  if (blockError) return { ok: false, status: 503, error: "Could not check your account. Try again shortly." };
  if (block && !isPlanBlock(block.reason)) {
    return { ok: false, status: 403, error: "Your account is paused. Contact support for help." };
  }

  const { error: logError } = await admin.from("ai_generation_log").insert({ user_id: userId });
  if (logError) console.error("ai_generation_log insert failed:");

  return { ok: true, userId };
}

async function fetchWithTimeout(url: string, init: RequestInit, timeoutMs: number): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...init, signal: controller.signal });
  } catch (err) {
    if (err instanceof Error && err.name === "AbortError") {
      throw new Error(`Request timed out after ${timeoutMs}ms`);
    }
    throw err;
  } finally {
    clearTimeout(timer);
  }
}

// Groq/OpenRouter/Cerebras models are asked nicely (via the prompt) to return only JSON, but
// open-weight models frequently wrap it in a ```json fence anyway despite instructions not to —
// this recovers the object either way instead of failing the whole provider attempt over it.
function extractJsonObject(text: string): string {
  const fenced = text.match(/```(?:json)?\s*([\s\S]*?)```/i);
  if (fenced) return fenced[1].trim();
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start !== -1 && end !== -1 && end > start) return text.slice(start, end + 1);
  return text.trim();
}

function toBool(value: unknown): boolean {
  return value === true || value === "true" || value === 1;
}

/**
 * Coerces whatever question shape a provider returned into the exact {text, options[{text,
 * isCorrect}]} shape the app requires, and drops anything the app would reject anyway (fewer than 2
 * options, or no option marked correct — see AiQuizRepository.generate()'s own filter). Smaller/
 * open-weight vision models in particular often return options as bare strings with a separate
 * "answer" field (a letter, index, or the answer text), or use snake_case/alternate keys, instead
 * of following the schema — rescuing those here is far better than discarding them, and dropping
 * the genuinely unusable ones server-side (rather than shipping them to the app to be filtered
 * there) is what lets [generate]'s provider chain fall through to the next provider instead of
 * ending in the app's "none were usable" error.
 */
function normalizeQuestions(rawQuestions: unknown[]): QuizResult["questions"] {
  const out: QuizResult["questions"] = [];
  for (const raw of rawQuestions) {
    if (!raw || typeof raw !== "object") continue;
    const q = raw as Record<string, unknown>;
    const text = String(q.text ?? q.question ?? "").trim();
    if (!text) continue;

    const rawOptions = Array.isArray(q.options) ? q.options : Array.isArray(q.choices) ? q.choices : [];
    const options = rawOptions
      .map((o: unknown) => {
        if (typeof o === "string") return { text: o.trim(), isCorrect: false };
        const obj = (o ?? {}) as Record<string, unknown>;
        return {
          text: String(obj.text ?? obj.option ?? "").trim(),
          isCorrect: toBool(obj.isCorrect ?? obj.is_correct ?? obj.correct),
        };
      })
      .filter((o) => o.text.length > 0);

    if (!options.some((o) => o.isCorrect)) {
      const answer = q.answer ?? q.correctAnswer ?? q.correct_answer ?? q.correctOption ?? q.correct_option;
      if (typeof answer === "number" && options[answer]) {
        options[answer].isCorrect = true;
      } else if (typeof answer === "string") {
        const trimmed = answer.trim();
        const letterIndex = /^[A-Da-d]$/.test(trimmed) ? trimmed.toUpperCase().charCodeAt(0) - 65 : -1;
        if (letterIndex >= 0 && options[letterIndex]) {
          options[letterIndex].isCorrect = true;
        } else {
          const match = options.find((o) => o.text.toLowerCase() === trimmed.toLowerCase());
          if (match) match.isCorrect = true;
        }
      }
    }

    if (options.length < 2 || !options.some((o) => o.isCorrect)) continue;
    out.push({ text, options, figure: q.figure });
  }
  return out;
}

/** [minValid] — how many usable questions this attempt must yield to count as a success at all;
 *  anything less throws so the caller's provider chain moves on to the next provider. */
function parseQuizJson(rawText: string, minValid: number): QuizResult {
  const parsed = JSON.parse(extractJsonObject(rawText));
  if (!Array.isArray(parsed?.questions) || parsed.questions.length === 0) {
    throw new Error("Response had no questions");
  }
  const questions = normalizeQuestions(parsed.questions);
  if (questions.length < minValid) {
    throw new Error(`Only ${questions.length} of ${parsed.questions.length} questions were usable`);
  }
  return {
    quizTitle: typeof parsed.quizTitle === "string" ? parsed.quizTitle : "",
    quizDescription: typeof parsed.quizDescription === "string" ? parsed.quizDescription.trim().slice(0, 400) : "",
    questions,
  };
}

function jsonShapeInstructions(figures = false): string {
  const optional = figures ? ', "figure": {"page": integer, "bounds": [integer,integer,integer,integer]}' : "";
  return `

${figures ? "The figure field is optional. Omit it entirely for text-only questions." : ""}
Respond with ONLY a single JSON object — no markdown code fences, no commentary before or after — matching exactly this shape:
{"quizTitle": string, "quizDescription": string, "questions": [{"text": string, "options": [{"text": string, "isCorrect": boolean}]${optional}}]}`;
}

function buildTextMessages(promptText: string): unknown[] {
  return [{ role: "user", content: promptText + jsonShapeInstructions() }];
}

function buildImageMessages(promptText: string, images: Array<{ mimeType: string; data: string }>, figures: boolean): unknown[] {
  return [
    {
      role: "user",
      content: [
        { type: "text", text: promptText + jsonShapeInstructions(figures) },
        ...images.map((img) => ({
          type: "image_url",
          image_url: { url: `data:${img.mimeType};base64,${img.data}` },
        })),
      ],
    },
  ];
}

function buildPdfMessages(promptText: string, pdfBase64: string, figures: boolean): unknown[] {
  return [
    {
      role: "user",
      content: [
        { type: "text", text: promptText + jsonShapeInstructions(figures) },
        { type: "file", file: { filename: "document.pdf", file_data: `data:application/pdf;base64,${pdfBase64}` } },
      ],
    },
  ];
}

/** Shared caller for the three OpenAI-compatible providers (Groq, OpenRouter, Cerebras). */
async function callChatCompletion(opts: {
  providerName: string;
  url: string;
  apiKey: string;
  model: string;
  messages: unknown[];
  jsonMode: boolean;
  maxTokens: number;
  timeoutMs: number;
  minValid: number;
  /** OpenRouter-only — see the PDF attempt below for why it must be set explicitly. */
  plugins?: unknown[];
}): Promise<QuizResult> {
  const res = await fetchWithTimeout(
    opts.url,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${opts.apiKey}`,
      },
      body: JSON.stringify({
        model: opts.model,
        messages: opts.messages,
        temperature: 0.4,
        max_tokens: opts.maxTokens,
        ...(opts.jsonMode ? { response_format: { type: "json_object" } } : {}),
        ...(opts.plugins ? { plugins: opts.plugins } : {}),
      }),
    },
    opts.timeoutMs
  );

  if (!res.ok) {
    const errText = await res.text().catch(() => "");
    throw new Error(`${opts.providerName} HTTP ${res.status}: ${errText.slice(0, 300)}`);
  }

  const data = await res.json();
  const text = data?.choices?.[0]?.message?.content;
  if (typeof text !== "string" || !text.trim()) {
    throw new Error(`${opts.providerName} returned no content`);
  }
  return parseQuizJson(text, opts.minValid);
}

async function callGemini(opts: {
  apiKey: string;
  figures: boolean;
  promptText: string;
  pdfBase64: string | null;
  images: Array<{ mimeType?: string; data?: string }>;
  maxOutputTokens: number;
  timeoutMs: number;
  minValid: number;
}): Promise<QuizResult> {
  const parts: Array<Record<string, unknown>> = [{ text: opts.promptText }];
  if (opts.pdfBase64) {
    parts.push({ inlineData: { mimeType: "application/pdf", data: opts.pdfBase64 } });
  }
  for (const img of opts.images) {
    parts.push({ inlineData: { mimeType: img.mimeType, data: img.data } });
  }

  const res = await fetchWithTimeout(
    GEMINI_URL,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-goog-api-key": opts.apiKey,
      },
      body: JSON.stringify({
        contents: [{ parts }],
        generationConfig: {
          responseMimeType: "application/json",
          responseSchema: opts.figures ? figureResponseSchema : responseSchema,
          maxOutputTokens: opts.maxOutputTokens,
          temperature: 0.4,
        },
      }),
    },
    opts.timeoutMs
  );

  if (!res.ok) {
    console.error("Gemini error:", res.status);
    throw new Error(`Gemini HTTP ${res.status}`);
  }

  const data = await res.json();
  const finishReason = data?.candidates?.[0]?.finishReason;
  const text = data?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!text) {
    console.error("Gemini returned no text. finishReason:", finishReason);
    throw new Error("Gemini returned no content");
  }

  try {
    return parseQuizJson(text, opts.minValid);
  } catch (parseError) {
    console.error("Failed to parse Gemini JSON. finishReason:", finishReason);
    throw new Error("Gemini response was cut off");
  }
}

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { headers: corsHeaders });
  }

  try {
    const groqKey = Deno.env.get("GROQ_API_KEY");
    const openRouterKey = Deno.env.get("OPENROUTER_API_KEY");
    const cerebrasKey = Deno.env.get("CEREBRAS_API_KEY");
    const cerebrasModel = Deno.env.get("CEREBRAS_MODEL");
    const geminiKey = Deno.env.get("GEMINI_API_KEY");

    if (!groqKey && !openRouterKey && !cerebrasKey && !geminiKey) {
      return jsonResponse({ success: false, error: "AI is not configured on the server." }, 500);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ success: false, error: "Server not configured." }, 500);
    }

    const authCheck = await checkQuizAccess(req, supabaseUrl, serviceRoleKey);
    if (!authCheck.ok) {
      return jsonResponse({ success: false, error: authCheck.error }, authCheck.status);
    }

    const body = await req.json().catch(() => null);
    const prompt = typeof body?.prompt === "string" ? body.prompt.trim() : "";
    const requestedCount = Number(body?.questionCount) || 5;
    const questionCount = Math.min(MAX_QUESTIONS, Math.max(MIN_QUESTIONS, Math.round(requestedCount)));

    const pdfBase64: string | null = typeof body?.pdfBase64 === "string" ? body.pdfBase64 : null;
    const images: Array<{ mimeType?: string; data?: string }> = Array.isArray(body?.images) ? body.images : [];

    if (pdfBase64 && images.length > 0) {
      return jsonResponse({ success: false, error: "Send either a PDF or photos, not both." }, 400);
    }
    if (pdfBase64 && pdfBase64.length > MAX_PDF_BASE64_CHARS) {
      return jsonResponse({ success: false, error: "That PDF is too large. Please use a smaller file." }, 400);
    }
    if (images.length > MAX_IMAGES) {
      return jsonResponse({ success: false, error: `You can attach at most ${MAX_IMAGES} photos.` }, 400);
    }
    for (const img of images) {
      if (!img || typeof img.data !== "string" || typeof img.mimeType !== "string") {
        return jsonResponse({ success: false, error: "One of the photos couldn't be read. Please retake it." }, 400);
      }
      if (img.data.length > MAX_IMAGE_BASE64_CHARS) {
        return jsonResponse({ success: false, error: "One of the photos is too large. Please retake it." }, 400);
      }
    }

    if (prompt.length > 120_000 || (pdfBase64 && !mediaHeader(pdfBase64, "application/pdf")) ||
        images.some(img => !mediaHeader(img.data!, img.mimeType!))) {
      return jsonResponse({ success: false, error: "Check your prompt and upload a PDF, JPEG, PNG or WebP file." }, 400);
    }
    const documentText = typeof body?.documentText === "string" ? body.documentText.trim() : "";
    if (documentText.length > 120_000 || (documentText && (pdfBase64 || images.length))) {
      return jsonResponse({ success: false, error: "Choose one document with up to 120,000 characters." }, 400);
    }
    const hasAttachment = Boolean(pdfBase64 || documentText) || images.length > 0;
    if (!prompt && !hasAttachment) {
      return jsonResponse({ success: false, error: "Please describe the quiz you want to create." }, 400);
    }

    const budget = await reserveGeneration(supabaseUrl, serviceRoleKey, authCheck.userId, "quick");
    if (budget) return jsonResponse({ success: false, error: budget.error }, budget.status);

    const figures = hasAttachment && !documentText && body?.includeFigures === true;
    const promptText = buildPrompt(prompt, questionCount, hasAttachment, figures) +
      (documentText ? "\nUse the following extracted document as reference material. Skip questions requiring an unavailable illustration.\n" + documentText : "");
    const validImages = images as Array<{ mimeType: string; data: string }>;

    // gemini-flash-latest (and Groq's gpt-oss models) spend part of their token budget on
    // internal "thinking" before writing the actual JSON, so the budget needs enough headroom
    // for that hidden reasoning on top of the answer itself, or the JSON gets truncated
    // mid-string. Still bounded (not unlimited) to keep cost predictable per request.
    // Attachments (a whole PDF's or several photos' worth of content) make the hidden reasoning
    // step noticeably longer, so give them extra headroom on top — a truncated answer was one of the
    // reasons PDF/photo requests ended in the generic "high demand" error.
    const maxOutputTokens = 1536 + questionCount * (figures ? 180 : 120) + (hasAttachment ? 2048 : 0);

    // Non-final providers must return at least half the requested questions in usable shape, or the
    // attempt counts as a failure and the chain moves on (normalizeQuestions drops the rest) —
    // Gemini, always last, accepts any usable question rather than throwing away a partial result
    // there's no further fallback for.
    const minValidStrict = Math.max(1, Math.ceil(questionCount / 2));
    const minValidLast = 1;

    // Each entry is tried in order until one succeeds; a missing API key just means that
    // provider is skipped rather than attempted. See the file header for why the provider set
    // (and which model within it) differs by attachment type.
    const attempts: Array<() => Promise<QuizResult>> = [];

    if (pdfBase64) {
      // Only OpenRouter (via its own PDF-parsing plugin) can stand in for Gemini here — Groq has
      // no document ingestion at all, and Cerebras has neither vision nor document support.
      if (openRouterKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "OpenRouter",
            url: OPENROUTER_URL,
            apiKey: openRouterKey,
            model: Deno.env.get("OPENROUTER_TEXT_MODEL") || DEFAULT_OPENROUTER_TEXT_MODEL,
            messages: buildPdfMessages(buildPrompt(prompt, questionCount, true, false) + "\nUse only self-contained text questions. Skip visual questions.", pdfBase64, false),
            jsonMode: true,
            maxTokens: maxOutputTokens,
            // Parsing + generating a whole PDF takes far longer than a plain text prompt.
            timeoutMs: 35_000,
            minValid: minValidStrict,
            // Without this, OpenRouter routes a PDF for a text-only model (ours) through Mistral
            // OCR — a PAID engine (~$2 per 1,000 pages) — so the attempt just fails whenever that
            // account has no credit. cloudflare-ai is their free engine; scanned/image-only PDFs
            // it can't read fall through to Gemini (native PDF support) as before.
            plugins: [{ id: "file-parser", pdf: { engine: "cloudflare-ai" } }],
          })
        );
      }
    } else if (validImages.length > 0) {
      if (groqKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "Groq",
            url: GROQ_URL,
            apiKey: groqKey,
            model: Deno.env.get("GROQ_VISION_MODEL") || DEFAULT_GROQ_VISION_MODEL,
            messages: buildImageMessages(promptText, validImages, figures),
            jsonMode: true,
            maxTokens: maxOutputTokens,
            timeoutMs: 12_000,
            minValid: minValidStrict,
          })
        );
      }
      if (openRouterKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "OpenRouter",
            url: OPENROUTER_URL,
            apiKey: openRouterKey,
            model: Deno.env.get("OPENROUTER_VISION_MODEL") || DEFAULT_OPENROUTER_VISION_MODEL,
            messages: buildImageMessages(promptText, validImages, figures),
            jsonMode: false,
            maxTokens: maxOutputTokens,
            timeoutMs: 20_000,
            minValid: minValidStrict,
          })
        );
      }
      // Cerebras has no vision support — skipped entirely for photo requests.
    } else {
      if (groqKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "Groq",
            url: GROQ_URL,
            apiKey: groqKey,
            model: Deno.env.get("GROQ_TEXT_MODEL") || DEFAULT_GROQ_TEXT_MODEL,
            messages: buildTextMessages(promptText),
            jsonMode: true,
            maxTokens: maxOutputTokens,
            timeoutMs: 12_000,
            minValid: minValidStrict,
          })
        );
      }
      if (openRouterKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "OpenRouter",
            url: OPENROUTER_URL,
            apiKey: openRouterKey,
            model: Deno.env.get("OPENROUTER_TEXT_MODEL") || DEFAULT_OPENROUTER_TEXT_MODEL,
            messages: buildTextMessages(promptText),
            jsonMode: true,
            maxTokens: maxOutputTokens,
            timeoutMs: 20_000,
            minValid: minValidStrict,
          })
        );
      }
      if (cerebrasKey) {
        attempts.push(() =>
          callChatCompletion({
            providerName: "Cerebras",
            url: CEREBRAS_URL,
            apiKey: cerebrasKey,
            model: cerebrasModel && cerebrasModel !== "llama-3.3-70b" ? cerebrasModel : DEFAULT_CEREBRAS_MODEL,
            messages: buildTextMessages(promptText),
            jsonMode: true,
            maxTokens: maxOutputTokens,
            timeoutMs: 12_000,
            minValid: minValidStrict,
          })
        );
      }
    }

    // Prefer native vision for figure coordinates. The PDF text parser loses layout.
    if (geminiKey) {
      attempts.push(() =>
        callGemini({
          apiKey: geminiKey,
          promptText,
          figures,
          pdfBase64,
          images: validImages,
          maxOutputTokens,
          // A PDF or several photos routinely need more than the 40s a text prompt gets. Worst case
          // across the whole chain still stays under the app's 100s request timeout.
          timeoutMs: hasAttachment ? 55_000 : 40_000,
          minValid: minValidLast,
        })
      );
    }

    if (figures && geminiKey && attempts.length > 1) attempts.unshift(attempts.pop()!);

    if (attempts.length === 0) {
      // Every relevant provider for this request type is unconfigured (e.g. only CEREBRAS_API_KEY
      // is set but this is a photo request, which Cerebras can't handle at all).
      return jsonResponse({ success: false, error: "AI is not configured for this type of request." }, 500);
    }

    let result: QuizResult | null = null;
    let rateLimited = 0;
    for (const attempt of attempts) {
      try {
        const candidate = await attempt();
        const questions = candidate.questions.flatMap(({ text, options, figure }) => {
          if (hasAttachment && isAdministrative(text)) return [];
          const region = figures ? validFigure(figure, images.length) : undefined;
          if (figures && !region && (figure != null ||
            /\b(?:shown (?:below|above)|(?:given|following|this|the) (?:diagram|figure|graph|illustration|picture|image|map)\b)/i.test(text))) return [];
          return [{ text, options, figure: region }];
        });
        if (!questions.length) continue;
        result = { ...candidate, questions };
        break;
      } catch (err) {
        if (err instanceof Error && /HTTP 429\b/.test(err.message)) rateLimited++;
        console.error("AI provider attempt failed:", err instanceof Error ? err.name : "unexpected error");
      }
    }

    if (!result) {
      if (rateLimited === attempts.length) {
        return jsonResponse({ success: false, error: "Quiz generation is temporarily rate-limited. Please try again shortly." }, 429);
      }
      const detail = hasAttachment
        ? "Couldn’t generate usable questions from this file. Try a clearer page or a smaller section."
        : "Couldn’t complete this question batch. Please try again.";
      return jsonResponse({ success: false, error: detail }, 502);
    }

    return jsonResponse({
      success: true,
      quizTitle: result.quizTitle.trim() || prompt.slice(0, 60) || "AI Generated Quiz",
      quizDescription: result.quizDescription,
      questions: result.questions.slice(0, questionCount),
    });
  } catch (error) {
    console.error("generate-quiz-ai error:");
    return jsonResponse({ success: false, error: "Something went wrong generating the quiz." }, 500);
  }
});
