import { reserveGeneration } from "../_shared/budget.ts";
// supabase/functions/generate-full-test/index.ts
//
// Backend for the AI Quiz screen's second mode, "Full Test" — as opposed to the existing "Quick
// Test" (generate-quiz-ai), which takes one prompt/attachment and returns a handful of questions,
// this builds practice tests around the structure of named exams. The client selects the phase:
//  "discover" — suggest exam names for the selected country.
//
//  1. "research" — given just an exam name (e.g. "NEET UG", "SSC-CGL"), asks the AI for that
//     exam's real-world structure: total questions/marks/duration, question types, negative
//     marking scheme, and a subject -> chapter breakdown with weightage + difficulty split. The
//     client shows this to the user as an editable configuration step (question count, per-chapter
//     counts, difficulty, format, negative marking) before actually generating anything.
//
//  2. "generate" — given the exam name plus the user's *finalized* config from that step (which
//     may differ from the AI's own suggestion — the user can override anything), generates the
//     actual test. Each chapter's requested question count is split into batches of at most
//     MAX_QUESTIONS_PER_BATCH (same reliable ceiling generate-quiz-ai uses) and generated with its
//     own AI call — a 200-question mock test in one single AI call would be unreliably large/slow
//     and would risk getting cut off mid-response; per-chapter batching also means one chapter's
//     provider failure doesn't sink the whole test — see runGenerateBatch's partial-failure
//     handling below. Batches share a request deadline and can fall back across the configured AI providers.
//
// Important honesty note: the "research" phase is the AI's own trained knowledge of the named
// exam, not a live web lookup — there's no search/browsing tool wired in here. For an exam whose
// pattern changed recently, or one the model has limited training data on, treat its numbers as a
// reasonable starting point the user can (and should be able to) edit, not an authoritative source.
//
// Generation is available to signed-in teachers. Successful runs are recorded for the Set number.
//
// Request body:
//   { "phase": "discover", "countryCode": string }
//   | { "phase": "research", "examName": string, "countryCode"?: string }
//   | { "phase": "generate", "examName": string, "countryCode"?: string, "config": GenerateConfig }
// Response body:
//   { "success": true, "phase": "discover", "suggestions": ExamSuggestion[] }
//   | { "success": true, "phase": "research", "exam": ExamPattern }
//   | { "success": true, "phase": "generate", "quizTitle": string, "questions": GeneratedQuestion[],
//       "failedChapters"?: string[] }
//   | { "success": false, "error": string }

import { createClient } from "jsr:@supabase/supabase-js@2";
import { isPlanBlock } from "../_shared/quiz-generation-access.ts";

const GEMINI_MODEL = "gemini-flash-latest";
const GEMINI_URL = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`;

const GROQ_URL = "https://api.groq.com/openai/v1/chat/completions";
const OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";
const CEREBRAS_URL = "https://api.cerebras.ai/v1/chat/completions";

// Same models generate-quiz-ai uses (text-only path) — overridable via env vars, no code change needed.
const DEFAULT_GROQ_TEXT_MODEL = "openai/gpt-oss-120b";
const DEFAULT_OPENROUTER_TEXT_MODEL = "meta-llama/llama-3.3-70b-instruct";
const DEFAULT_CEREBRAS_MODEL = "gpt-oss-120b";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
};

// Server-side safety nets, independent of whatever the client already limited to.
const MAX_TOTAL_QUESTIONS = 250; // generous ceiling for something like a full JEE/NEET mock
const MAX_CHAPTERS = 60;
const MAX_QUESTIONS_PER_BATCH = 15; // same proven-reliable ceiling as generate-quiz-ai's MAX_QUESTIONS

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function createFullTestAdmin(supabaseUrl: string, serviceRoleKey: string) {
  return createClient(supabaseUrl, serviceRoleKey, {
    global: { fetch: (input, init) => fetch(input, { ...init, signal: AbortSignal.timeout(6_000) }) },
  });
}

type FullTestAdmin = ReturnType<typeof createFullTestAdmin>;

type AuthCheckResult =
  | { ok: true; userId: string; admin: FullTestAdmin }
  | { ok: false; status: number; error: string };

async function resolveAuthorizedUser(
  req: Request,
  supabaseUrl: string,
  serviceRoleKey: string,
): Promise<AuthCheckResult> {
  const authHeader = req.headers.get("Authorization") ?? "";
  const jwt = authHeader.replace(/^Bearer\s+/i, "").trim();
  if (!jwt) {
    return { ok: false, status: 401, error: "Please sign in and try again." };
  }

  const admin = createFullTestAdmin(supabaseUrl, serviceRoleKey);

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

  return { ok: true, userId, admin };
}

async function recordGenerateUsage(admin: FullTestAdmin, userId: string, examName: string): Promise<void> {
  const { error } = await admin.from("full_test_generation_log").insert({ user_id: userId, exam_name: examName });
  if (error) console.error("full_test_generation_log insert failed:");
}

/** How many of this user's PAST successful full-test generations were for this same exam —
 *  so this generation can be titled "Set N"
 *  instead of every attempt getting an identical, indistinguishable quiz title. Call BEFORE
 *  recordGenerateUsage for this generation (so the count doesn't include itself); the result is
 *  this generation's set number minus one. */
async function countPriorGenerations(admin: FullTestAdmin, userId: string, examName: string): Promise<number> {
  const { count, error } = await admin
    .from("full_test_generation_log")
    .select("id", { count: "exact", head: true })
    .eq("user_id", userId)
    .ilike("exam_name", exactCaseInsensitive(examName));
  if (error) {
    console.error("full_test_generation_log set-count failed:");
    return 0;
  }
  return count ?? 0;
}

// Same "recover JSON even through a ```json fence" behavior as generate-quiz-ai — open-weight
// models frequently ignore "no markdown" instructions.
function extractJsonObject(text: string): string {
  const fenced = text.match(/```(?:json)?\s*([\s\S]*?)```/i);
  if (fenced) return fenced[1].trim();
  const start = text.indexOf("{");
  const end = text.lastIndexOf("}");
  if (start !== -1 && end !== -1 && end > start) return text.slice(start, end + 1);
  return text.trim();
}

interface ProviderKeys {
  groqKey?: string;
  openRouterKey?: string;
  cerebrasKey?: string;
  geminiKey?: string;
  unavailable: Set<string>;
}

class ProviderHttpError extends Error {
  constructor(provider: string, readonly status: number) {
    super(`${provider} HTTP ${status}`);
  }
}

async function fetchProviderJson(url: string, init: RequestInit, timeoutMs: number, provider: string) {
  // Leave the timeout armed while reading the body. A provider can send headers early and stall.
  const res = await fetch(url, { ...init, signal: AbortSignal.timeout(timeoutMs) });
  if (!res.ok) {
    void res.body?.cancel().catch(() => undefined);
    throw new ProviderHttpError(provider, res.status);
  }
  return res.json();
}

/** Try each configured provider until one produces a usable response. Cerebras and OpenRouter
 * go first so bulk tests share less of Quick Test's Groq quota. */
async function callWithFallback<T>(
  keys: ProviderKeys,
  prompt: string,
  maxOutputTokens: number,
  deadline: number,
  parse: (text: string) => T,
): Promise<T> {
  const attempts: Array<{ name: string; timeoutMs: number; call: (timeoutMs: number) => Promise<string> }> = [];

  if (keys.cerebrasKey) {
    const configured = Deno.env.get("CEREBRAS_MODEL");
    const model = !configured || configured === "llama-3.3-70b" ? DEFAULT_CEREBRAS_MODEL : configured;
    attempts.push({ name: "Cerebras", timeoutMs: 20_000, call: timeout => callChatCompletion(CEREBRAS_URL, keys.cerebrasKey!, model, prompt, maxOutputTokens, timeout, "Cerebras") });
  }
  if (keys.openRouterKey) {
    attempts.push({ name: "OpenRouter", timeoutMs: 25_000, call: timeout => callChatCompletion(OPENROUTER_URL, keys.openRouterKey!, Deno.env.get("OPENROUTER_TEXT_MODEL") || DEFAULT_OPENROUTER_TEXT_MODEL, prompt, maxOutputTokens, timeout, "OpenRouter") });
  }
  if (keys.groqKey) {
    attempts.push({ name: "Groq", timeoutMs: 20_000, call: timeout => callChatCompletion(GROQ_URL, keys.groqKey!, Deno.env.get("GROQ_TEXT_MODEL") || DEFAULT_GROQ_TEXT_MODEL, prompt, maxOutputTokens, timeout, "Groq") });
  }
  if (keys.geminiKey) {
    attempts.push({ name: "Gemini", timeoutMs: 45_000, call: timeout => callGemini(keys.geminiKey!, prompt, maxOutputTokens, timeout) });
  }

  if (attempts.length === 0) {
    throw new Error("AI is not configured on the server.");
  }

  let lastError: unknown = null;
  for (const attempt of attempts) {
    const timeLeft = deadline - Date.now();
    if (timeLeft <= 0) break;
    if (keys.unavailable.has(attempt.name)) continue;
    try {
      return parse(await attempt.call(Math.min(attempt.timeoutMs, timeLeft)));
    } catch (err) {
      lastError = err;
      if (err instanceof ProviderHttpError && [401, 402, 403, 404].includes(err.status)) {
        keys.unavailable.add(attempt.name);
      }
      console.error("Full-test provider attempt failed:", attempt.name,
        err instanceof ProviderHttpError ? err.status : err instanceof Error ? err.name : "unexpected error");
    }
  }
  throw lastError instanceof Error ? lastError : new Error("Every AI provider failed.");
}

async function callChatCompletion(
  url: string,
  apiKey: string,
  model: string,
  prompt: string,
  maxTokens: number,
  timeoutMs: number,
  providerName: string,
): Promise<string> {
  const data = await fetchProviderJson(
    url,
    {
      method: "POST",
      headers: { "Content-Type": "application/json", Authorization: `Bearer ${apiKey}` },
      body: JSON.stringify({
        model,
        messages: [{ role: "user", content: prompt }],
        temperature: 0.4,
        max_tokens: maxTokens,
        response_format: { type: "json_object" },
      }),
    },
    timeoutMs,
    providerName,
  );
  const text = data?.choices?.[0]?.message?.content;
  if (typeof text !== "string" || !text.trim()) throw new Error(`${providerName} returned no content`);
  return text;
}

async function callGemini(apiKey: string, prompt: string, maxOutputTokens: number, timeoutMs: number): Promise<string> {
  const data = await fetchProviderJson(
    GEMINI_URL,
    {
      method: "POST",
      headers: { "Content-Type": "application/json", "X-goog-api-key": apiKey },
      body: JSON.stringify({
        contents: [{ parts: [{ text: prompt }] }],
        generationConfig: { responseMimeType: "application/json", maxOutputTokens, temperature: 0.4 },
      }),
    },
    timeoutMs,
    "Gemini",
  );
  const text = data?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!text) throw new Error("Gemini returned no content");
  return text;
}

// ---- Phase 1: research ------------------------------------------------------------------------

const regionNames = new Intl.DisplayNames(["en"], { type: "region", fallback: "none" });
type ExamCountry = { code: string; name: string };
type ExamContext = { name: string; country: ExamCountry };
type ExamSuggestion = { name: string; category: "exam_prep" | "job_prep" | "schools" };
const suggestionCategories = new Set<ExamSuggestion["category"]>(["exam_prep", "job_prep", "schools"]);

function readExamCountry(value: unknown): ExamCountry | undefined {
  // Clients predating country selection use the original Indian catalog and caches.
  const code = value === undefined ? "IN" : value;
  if (typeof code !== "string" || !/^[A-Z]{2}$/.test(code)) return;
  const name = regionNames.of(code);
  if (name) return { code, name };
}

function examStorageKey({ name, country }: ExamContext) {
  return country.code === "IN" ? name : `[${country.code}] ${name}`;
}

function exactCaseInsensitive(value: string) {
  return value.replace(/[\\%_]/g, "\\$&");
}

function parseExamSuggestions(text: string): ExamSuggestion[] {
  const { suggestions } = JSON.parse(extractJsonObject(text));
  if (!Array.isArray(suggestions)) throw new Error("Exam suggestions missing");
  const seen = new Set<string>();
  return suggestions.flatMap((item): ExamSuggestion[] => {
    const name = typeof item?.name === "string" ? item.name.trim() : "";
    const category = item?.category as ExamSuggestion["category"];
    const key = name.toLowerCase();
    if (!name || name.length > 120 || !suggestionCategories.has(category) || seen.has(key)) return [];
    seen.add(key);
    return [{ name, category }];
  }).slice(0, 15);
}

function discoverExams(country: ExamCountry, keys: ProviderKeys, deadline: number) {
  const prompt = `List widely recognized exams run in ${country.name} (${country.code}). Use official exam names and include the relevant board or institution where the name alone would be ambiguous. Include up to five per category: exam_prep for admissions and professional qualification, job_prep for recruitment, schools for standardized school assessments. Include only exams you know exist in that country. An empty list is valid when local examinations are unknown. Return JSON {"suggestions":[{"name":"Exam name","category":"exam_prep"}]}.`;
  return callWithFallback(keys, prompt, 1400, deadline, parseExamSuggestions);
}

function buildResearchPrompt(exam: ExamContext): string {
  return `Describe the practice-test structure for the named examination in ${exam.country.name} (${exam.country.code}). Exam name: ${JSON.stringify(exam.name)}.
Use the selected country's boards, curriculum, and exam conventions. For an ambiguous name, select the relevant exam in that country. Do not substitute an exam with the same acronym from another country.

Include:
- Total number of questions, total marks, and duration in minutes.
- Question types actually used (choose from: "mcq", "numerical", "descriptive").
- The real negative marking scheme, if any (marks awarded for a correct answer, marks deducted for a wrong one).
- Every subject in this exam, and for each subject every major chapter/topic actually tested, with:
  - Its approximate weightage as a percentage of that subject's questions.
  - Its approximate difficulty split (easy/medium/hard) as percentages that sum to 100.
- Ignore purely image-based/diagram-based question types — this system only generates text questions.
- Use your best real knowledge of this exam. If you are not confident about an exact number, give your best realistic estimate rather than refusing.

Respond with ONLY a single JSON object — no markdown code fences, no commentary before or after — matching exactly this shape:
{
  "examName": string,
  "totalQuestions": number,
  "totalMarks": number,
  "durationMinutes": number,
  "questionTypes": string[],
  "negativeMarking": { "enabled": boolean, "correctMarks": number, "incorrectMarks": number } | null,
  "subjects": [
    {
      "name": string,
      "chapters": [
        { "name": string, "weightagePercent": number, "easyPercent": number, "mediumPercent": number, "hardPercent": number }
      ]
    }
  ]
}`;
}

interface ExamChapter {
  name: string;
  weightagePercent: number;
  easyPercent: number;
  mediumPercent: number;
  hardPercent: number;
}
interface ExamSubject {
  name: string;
  chapters: ExamChapter[];
}
interface ExamPattern {
  examName: string;
  totalQuestions: number;
  totalMarks: number;
  durationMinutes: number;
  questionTypes: string[];
  negativeMarking: { enabled: boolean; correctMarks: number; incorrectMarks: number } | null;
  subjects: ExamSubject[];
}

function parseExamPattern(rawText: string): ExamPattern {
  const parsed = JSON.parse(extractJsonObject(rawText));
  if (!Array.isArray(parsed?.subjects) || parsed.subjects.length === 0) {
    throw new Error("Research response had no subjects");
  }
  return parsed as ExamPattern;
}

async function runResearch(exam: ExamContext, keys: ProviderKeys, deadline: number): Promise<ExamPattern> {
  return callWithFallback(keys, buildResearchPrompt(exam), 4000, deadline, parseExamPattern);
}

/** Checked BEFORE ever calling an AI provider — see supabase/sql/exam_patterns.sql. A hit here is
 *  instant, free, and can never fail with "high demand"; only an exam nobody's researched yet
 *  falls through to runResearch. Case-insensitive since the user can type any casing. */
async function fetchCachedPattern(
  admin: FullTestAdmin,
  examName: string,
): Promise<ExamPattern | null> {
  const { data, error } = await admin
    .from("exam_patterns")
    .select("exam_name, total_questions, total_marks, duration_minutes, question_types, negative_marking, subjects")
    .ilike("exam_name", exactCaseInsensitive(examName))
    .maybeSingle();
  if (error) {
    console.error("exam_patterns lookup failed:");
    return null;
  }
  if (!data) return null;
  return {
    examName: data.exam_name.replace(/^\[[A-Z]{2}\] /, ""),
    totalQuestions: data.total_questions,
    totalMarks: data.total_marks,
    durationMinutes: data.duration_minutes,
    questionTypes: data.question_types ?? [],
    negativeMarking: data.negative_marking ?? null,
    subjects: data.subjects ?? [],
  };
}

/** Fire-and-forget cache write after a live AI research call, so the SAME exam name is never
 *  AI-researched twice. Never overwrites a hand-curated row (e.g. JEE Main's seed data) — only
 *  ever inserts, or updates a previous AI-generated cache entry for the same exam. */
async function cacheAiResearchedPattern(admin: FullTestAdmin, storageKey: string, exam: ExamPattern): Promise<void> {
  const { data: existing } = await admin
    .from("exam_patterns")
    .select("source")
    .ilike("exam_name", exactCaseInsensitive(storageKey))
    .maybeSingle();
  if (existing?.source === "curated") return;

  const { error } = await admin.from("exam_patterns").upsert(
    {
      exam_name: storageKey,
      total_questions: exam.totalQuestions,
      total_marks: exam.totalMarks,
      duration_minutes: exam.durationMinutes,
      question_types: exam.questionTypes,
      negative_marking: exam.negativeMarking,
      subjects: exam.subjects,
      source: "ai_generated",
      updated_at: new Date().toISOString(),
    },
    { onConflict: "exam_name" },
  );
  if (error) console.error("exam_patterns cache write failed:");
}

// ---- Phase 2: generate -------------------------------------------------------------------------

interface ChapterConfig {
  subject: string;
  chapter: string;
  questionCount: number;
  easyCount: number;
  mediumCount: number;
  hardCount: number;
}
interface NegativeMarkingConfig {
  enabled: boolean;
  correctMarks: number;
  incorrectMarks: number;
}
interface GenerateConfig {
  totalQuestions: number;
  chapters: ChapterConfig[];
  formats: string[]; // subset of "mcq" | "numerical" | "descriptive"
  negativeMarking: NegativeMarkingConfig | null;
}

interface GeneratedQuestion {
  subject: string;
  chapter: string;
  difficulty: "easy" | "medium" | "hard";
  format: string;
  text: string;
  options?: Array<{ text: string; isCorrect: boolean }>;
  numericalAnswer?: string;
  explanation?: string;
}

function shuffle<T>(items: T[]): T[] {
  const arr = [...items];
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

/** Checked BEFORE any AI call for a chapter — see supabase/sql/exam_question_bank.sql. Every row
 *  that matches is free, instant, and never wrong the way an AI-hallucinated answer occasionally
 *  is; only whatever shortfall the bank can't cover for this chapter falls through to the AI
 *  batch loop below. Small result sets (a handful of rows per chapter), so shuffling in JS instead
 *  of pushing randomization into the query is simplest. */
interface BankRow {
  subject: string;
  chapter: string;
  difficulty: string;
  format: string;
  text: string;
  options: Array<{ text: string; isCorrect: boolean }> | null;
  numerical_answer: string | null;
  explanation: string | null;
}

async function fetchBankQuestions(
  admin: FullTestAdmin,
  examName: string,
  chapter: ChapterConfig,
  formats: string[],
): Promise<GeneratedQuestion[]> {
  const { data, error } = await admin
    .from("exam_question_bank")
    .select("subject, chapter, difficulty, format, text, options, numerical_answer, explanation")
    .ilike("exam_name", exactCaseInsensitive(examName))
    .eq("subject", chapter.subject)
    .eq("chapter", chapter.chapter)
    .in("format", formats);
  if (error) {
    console.error("exam_question_bank lookup failed:");
    return [];
  }
  const rows = (data ?? []) as unknown as BankRow[];
  return shuffle(rows).map((row) => ({
    subject: row.subject,
    chapter: row.chapter,
    difficulty: row.difficulty as "easy" | "medium" | "hard",
    format: row.format,
    text: row.text,
    options: row.options ?? undefined,
    numericalAnswer: row.numerical_answer ?? undefined,
    explanation: row.explanation ?? undefined,
  }));
}

function buildBatchPrompt(
  exam: ExamContext,
  chapter: ChapterConfig,
  batchCount: number,
  easyCount: number,
  mediumCount: number,
  hardCount: number,
  formats: string[],
): string {
  return `You are generating practice questions for ${JSON.stringify(exam.name)} in ${exam.country.name} (${exam.country.code}), subject ${JSON.stringify(chapter.subject)}, chapter ${JSON.stringify(chapter.chapter)}. Follow the selected country’s syllabus and exam conventions.

Generate exactly ${batchCount} questions that match this exam's real style and difficulty level for this chapter:
- ${easyCount} easy, ${mediumCount} medium, ${hardCount} hard.
- For each question, pick whichever format from this allowed list best suits it: ${formats.join(", ")}.
  - "mcq": exactly 4 options. Almost every mcq question should have exactly one option marked correct — but if this chapter is math/physics-heavy, you may occasionally (at most 1 in every 10 mcq questions) mark MORE THAN ONE option correct when the content genuinely supports it, matching the "which of the following statements is/are true" style used in exams like JEE Advanced. Do not force this; most mcq questions must stay single-correct.
  - "numerical": no options — the question expects a numeric final answer (put it in "numericalAnswer" as a string).
  - "descriptive": no options — a short-answer/explanation-style question (still include an "explanation" with the expected answer).
- For questions that genuinely involve mathematical notation (fractions, exponents, integrals, complex numbers, set notation, etc.), write it as LaTeX wrapped in $...$ for inline math or $$...$$ for a standalone equation — e.g. "Evaluate $\\int_0^1 x^2\\,dx$." Only use this when the subject actually calls for such notation.
- Base every question strictly on real concepts from this chapter — do not invent unrelated content.
- Do not include numbering or markdown formatting (no **bold**, no bullet lists) — only the JSON described below. LaTeX math delimiters ($...$, $$...$$) are not markdown and are fine to use where relevant.

Respond with ONLY a single JSON object — no markdown code fences, no commentary before or after — matching exactly this shape:
{"questions": [{"difficulty": "easy"|"medium"|"hard", "format": "mcq"|"numerical"|"descriptive", "text": string, "options"?: [{"text": string, "isCorrect": boolean}], "numericalAnswer"?: string, "explanation"?: string}]}`;
}

function parseBatchQuestions(rawText: string): Array<Omit<GeneratedQuestion, "subject" | "chapter">> {
  const parsed = JSON.parse(extractJsonObject(rawText));
  if (!Array.isArray(parsed?.questions) || parsed.questions.length === 0) {
    throw new Error("Batch response had no questions");
  }
  const questions = parsed.questions.filter((question: { text?: unknown } | null) =>
    typeof question?.text === "string" && question.text.trim());
  if (!questions.length) throw new Error("Batch response had no usable questions");
  return questions;
}

/** Splits one chapter's requested count into <= MAX_QUESTIONS_PER_BATCH chunks, generating each
 *  with its own provider-fallback call. A chunk that fails after every provider is dropped rather
 *  than failing the whole chapter — the caller still gets whatever chunks succeeded.
 *
 *  The curated exam_question_bank is checked FIRST (see fetchBankQuestions) — any questions it
 *  can supply for this chapter/format cost no AI call at all. Only the shortfall the bank can't
 *  cover falls through to the AI batch loop below, with the easy/medium/hard split scaled down
 *  proportionally to match how much of the chapter is still needed.
 *
 *  [deadline] bounds the batch loop itself, not just which chapters runGenerate starts (see its
 *  own deadline check) — a chapter needing >MAX_QUESTIONS_PER_BATCH questions runs its batches
 *  strictly sequentially, and each one can take up to ~110s worst-case (every provider timing out
 *  in turn). Two such batches back-to-back already approaches the ~150s wall-clock point Supabase
 *  hard-kills this function at with no response body at all — which the client can't tell apart
 *  from a real "every provider failed" 502, since both surface as the same generic message. Once
 *  the deadline has passed, stop starting new batches and just return whatever this chapter
 *  already has, so a single slow chapter can never sink questions every other chapter already
 *  generated. */
async function generateChapter(
  exam: ExamContext,
  chapter: ChapterConfig,
  formats: string[],
  keys: ProviderKeys,
  admin: FullTestAdmin,
  deadline: number,
): Promise<{ questions: GeneratedQuestion[]; fullyFailed: boolean }> {
  // A chapter configured with 0 questions (e.g. the user zeroed it out in the config step) isn't
  // a failure — just nothing to generate.
  if (chapter.questionCount <= 0) {
    return { questions: [], fullyFailed: false };
  }

  const banked = (await fetchBankQuestions(admin, examStorageKey(exam), chapter, formats)).slice(0, chapter.questionCount);
  if (banked.length >= chapter.questionCount) {
    return { questions: banked, fullyFailed: false };
  }

  const results: GeneratedQuestion[] = [...banked];
  // Scale the remaining easy/medium/hard split down to just the shortfall the bank didn't cover,
  // in the same proportion as the chapter's original mix.
  const coverageRatio = (chapter.questionCount - banked.length) / chapter.questionCount;
  let remaining = chapter.questionCount - banked.length;
  let remainingEasy = Math.round(chapter.easyCount * coverageRatio);
  let remainingHard = Math.round(chapter.hardCount * coverageRatio);
  let remainingMedium = Math.max(0, remaining - remainingEasy - remainingHard);

  while (remaining > 0) {
    if (Date.now() >= deadline) {
      console.info(`Full-test deadline reached with ${remaining} questions still unrequested in this chapter.`);
      break;
    }
    const batchCount = Math.min(MAX_QUESTIONS_PER_BATCH, remaining);
    // Proportionally slice this batch's difficulty mix off the chapter's remaining totals.
    const batchEasy = Math.min(remainingEasy, Math.round((remainingEasy / remaining) * batchCount));
    const batchHard = Math.min(batchCount - batchEasy, remainingHard, Math.round((remainingHard / remaining) * batchCount));
    const batchMedium = Math.max(0, batchCount - batchEasy - batchHard);

    try {
      const batchQuestions = await callWithFallback(
        keys,
        buildBatchPrompt(exam, chapter, batchCount, batchEasy, batchMedium, batchHard, formats),
        // Bumped from 1536 + batchCount*150 — that budget was too tight and several batches came
        // back as "max completion tokens reached before generating a valid document" (a truncated,
        // unparseable JSON body from Groq), silently dropping the whole batch even though the
        // model would have produced a valid answer given enough room.
        2048 + batchCount * 220,
        deadline,
        parseBatchQuestions,
      );
      for (const q of batchQuestions.slice(0, batchCount)) {
        results.push({ ...q, subject: chapter.subject, chapter: chapter.chapter });
      }
    } catch (err) {
      console.error(`Full-test batch of ${batchCount} failed:`, err instanceof Error ? err.name : "unexpected error");
      // This chunk is dropped — the rest of the chapter (and the rest of the test) still proceeds.
    }

    remaining -= batchCount;
    remainingEasy -= batchEasy;
    remainingMedium -= batchMedium;
    remainingHard -= batchHard;
  }

  // "Fully failed" means nothing at all came back for this chapter — banked questions alone
  // (even with a partially-failed AI shortfall) still count as a partial success, not a failure.
  return { questions: results, fullyFailed: results.length === 0 };
}

// A full test can mean dozens of chapters, each its own sequential-batch AI call with up to a
// 4-provider fallback chain (worst case ~110s if only the last provider answers) — run strictly
// one-at-a-time, a large exam's total wall time can blow past both this function's own execution
// limit and the client's request timeout well before every chapter gets a turn, which is what a
// real "We're facing high demand" (0 questions came back) or an outright client-side timeout looks
// like from the Configure screen. Bounded concurrency keeps each provider's per-minute rate limit
// respected while cutting total wall time roughly proportional to CHAPTER_CONCURRENCY.
const CHAPTER_CONCURRENCY = 4;

// Workers start this far apart from each other. Without it, all CHAPTER_CONCURRENCY workers begin
// their first chapter in the same instant, and since every chapter tries the SAME provider first
// (Cerebras — see callWithFallback's ordering), that's a burst of simultaneous requests hitting one
// provider at once. A per-minute rate limit tolerates that fine, but several providers also cap
// concurrent in-flight requests separately from their per-minute cap, and reject a burst almost
// immediately — which looks identical, from the outside, to "every provider is down": every chapter
// fails within a couple seconds, even though a single request made alone (e.g. Quick Test's
// generate-quiz-ai, which never bursts) works completely fine. Staggering the first request only —
// subsequent chapters within a worker naturally desync once they're running — costs at most
// (CHAPTER_CONCURRENCY - 1) * STAGGER_MS of wall time, trivial next to EXECUTION_BUDGET_MS.
const WORKER_STAGGER_MS = 400;

async function mapWithConcurrency<T, R>(items: T[], concurrency: number, fn: (item: T) => Promise<R>): Promise<R[]> {
  const results = new Array<R>(items.length);
  let nextIndex = 0;
  async function worker(workerIndex: number) {
    if (workerIndex > 0) {
      await new Promise((resolve) => setTimeout(resolve, workerIndex * WORKER_STAGGER_MS));
    }
    while (true) {
      const current = nextIndex++;
      if (current >= items.length) return;
      results[current] = await fn(items[current]);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, items.length) }, (_, i) => worker(i)));
  return results;
}

// Supabase Edge Functions get hard-killed at their own platform execution limit — observed in
// production logs as a 503 at exactly ~150_000ms wall time, with NO response body at all (not
// even our own error JSON), which the client can only see as a bare network failure. A large full
// test's chapter fan-out can genuinely take that long, especially once a shared-organization
// provider TPM cap (see callWithFallback's Groq 429s) forces slower fallback providers for many
// batches at once. Rather than risk that hard kill, runGenerate keeps its own deadline well inside
// the platform's and, once passed, stops starting new chapters and reports the rest as failed —
// so the client always gets a real, parseable response (a partial test) instead of nothing.
const EXECUTION_BUDGET_MS = 110_000;

async function runGenerate(
  exam: ExamContext,
  config: GenerateConfig,
  keys: ProviderKeys,
  admin: FullTestAdmin,
  deadline: number,
): Promise<{ questions: GeneratedQuestion[]; failedChapters: string[] }> {
  const formats = config.formats.length > 0 ? config.formats : ["mcq"];
  const allQuestions: GeneratedQuestion[] = [];
  const failedChapters: string[] = [];
  const perChapter = await mapWithConcurrency(config.chapters, CHAPTER_CONCURRENCY, (chapter) => {
    if (Date.now() > deadline) {
      return Promise.resolve({ questions: [], fullyFailed: true });
    }
    return generateChapter(exam, chapter, formats, keys, admin, deadline);
  });

  config.chapters.forEach((chapter, i) => {
    const { questions, fullyFailed } = perChapter[i];
    allQuestions.push(...questions);
    if (fullyFailed) failedChapters.push(`${chapter.subject} — ${chapter.chapter}`);
  });

  return { questions: allQuestions, failedChapters };
}

// ---- HTTP handler -------------------------------------------------------------------------------

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") {
    return new Response(null, { headers: corsHeaders });
  }

  const deadline = Date.now() + EXECUTION_BUDGET_MS;
  try {
    const keys: ProviderKeys = {
      groqKey: Deno.env.get("GROQ_API_KEY") ?? undefined,
      openRouterKey: Deno.env.get("OPENROUTER_API_KEY") ?? undefined,
      cerebrasKey: Deno.env.get("CEREBRAS_API_KEY") ?? undefined,
      geminiKey: Deno.env.get("GEMINI_API_KEY") ?? undefined,
      unavailable: new Set(),
    };
    if (!keys.groqKey && !keys.openRouterKey && !keys.cerebrasKey && !keys.geminiKey) {
      return jsonResponse({ success: false, error: "AI is not configured on the server." }, 500);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceRoleKey) {
      return jsonResponse({ success: false, error: "Server not configured." }, 500);
    }

    const authCheck = await resolveAuthorizedUser(req, supabaseUrl, serviceRoleKey);
    if (!authCheck.ok) {
      return jsonResponse({ success: false, error: authCheck.error }, authCheck.status);
    }

    const body = await req.json().catch(() => null);
    const phase = body?.phase;
    const country = readExamCountry(body?.countryCode);
    if (!country) return jsonResponse({ success: false, error: "Please select a country." }, 400);

    const budget = await reserveGeneration(supabaseUrl, serviceRoleKey, authCheck.userId, "full");
    if (budget) return jsonResponse({ success: false, error: budget.error }, budget.status);

    if (phase === "discover") {
      try {
        const suggestions = await discoverExams(country, keys, deadline);
        return jsonResponse({ success: true, phase, suggestions });
      } catch (err) {
        console.error("Full-test exam discovery failed:", err instanceof Error ? err.name : "unexpected error");
        return jsonResponse({ success: false, error: "Could not load exam suggestions. Enter an exam name or try again." }, 502);
      }
    }

    const examName = typeof body?.examName === "string" ? body.examName.trim() : "";
    if (!examName || examName.length > 160) {
      return jsonResponse({ success: false, error: "Enter an exam name of up to 160 characters." }, 400);
    }
    const examContext = { name: examName, country };
    const storageKey = examStorageKey(examContext);

    if (phase === "research") {
      const cached = await fetchCachedPattern(authCheck.admin, storageKey);
      if (cached) {
        return jsonResponse({ success: true, phase: "research", exam: cached });
      }
      try {
        const exam = await runResearch(examContext, keys, deadline);
        // Don't block the response on this — the user gets their result either way, and a failed
        // cache write just means this exam gets AI-researched again next time.
        cacheAiResearchedPattern(authCheck.admin, storageKey, exam).catch((err) => console.error("cacheAiResearchedPattern failed:"));
        return jsonResponse({ success: true, phase: "research", exam });
      } catch (err) {
        console.error("Full-test research failed:", err instanceof Error ? err.name : "unexpected error");
        return jsonResponse({ success: false, error: "Couldn't research that exam right now. Please try again." }, 502);
      }
    }

    if (phase === "generate") {
      const config = body?.config as GenerateConfig | undefined;
      if (!config || !Array.isArray(config.chapters) || config.chapters.length === 0) {
        return jsonResponse({ success: false, error: "Please set up at least one chapter first." }, 400);
      }
      if (config.chapters.length > MAX_CHAPTERS) {
        return jsonResponse({ success: false, error: `Please select at most ${MAX_CHAPTERS} chapters.` }, 400);
      }
      const totalRequested = config.chapters.reduce((sum, c) => sum + Math.max(0, c.questionCount), 0);
      if (totalRequested === 0) {
        return jsonResponse({ success: false, error: "Please request at least one question." }, 400);
      }
      if (totalRequested > MAX_TOTAL_QUESTIONS) {
        return jsonResponse({ success: false, error: `Please request at most ${MAX_TOTAL_QUESTIONS} questions in one test.` }, 400);
      }

      const { questions, failedChapters } = await runGenerate(examContext, config, keys, authCheck.admin, deadline);
      if (questions.length === 0) {
        if (Date.now() >= deadline) {
          return jsonResponse({ success: false, error: "Full Test ran out of time. Try again with fewer questions or chapters." }, 504);
        }
        return jsonResponse({ success: false, error: "We're facing high demand. Please try again." }, 502);
      }

      // Counted BEFORE recordGenerateUsage inserts this generation's own row, so "Set N" reflects
      // this attempt correctly (1st successful generation of this exam -> Set 1, and so on).
      const priorCount = await countPriorGenerations(authCheck.admin, authCheck.userId, storageKey);
      const setNumber = priorCount + 1;
      await recordGenerateUsage(authCheck.admin, authCheck.userId, storageKey);

      return jsonResponse({
        success: true,
        phase: "generate",
        quizTitle: `${examName} - Set ${setNumber}`,
        questions,
        ...(failedChapters.length > 0 ? { failedChapters } : {}),
      });
    }

    return jsonResponse({ success: false, error: `Unknown phase: ${phase}` }, 400);
  } catch (error) {
    console.error("generate-full-test error:");
    return jsonResponse({ success: false, error: "Something went wrong generating the test." }, 500);
  }
});
