import { randomUUID } from "node:crypto";
import { getApps, initializeApp } from "firebase-admin/app";
import {
  FieldValue,
  getFirestore,
  type CollectionReference,
  type Firestore
} from "firebase-admin/firestore";
import { defineSecret } from "firebase-functions/params";
import { onRequest, type HttpsOptions, type Request } from "firebase-functions/v2/https";
import {
  GEMINI_API_KEY_PLACEHOLDER,
  isUnconfiguredSecret,
  verifyAdminRequest
} from "./auth";
import {
  ADMIN_SESSIONS_DOC_ID,
  CONFIG_DOC_ID,
  INTERNAL_ROOT_COLLECTION,
  LIMITS,
  MESSAGES_SUBCOLLECTION,
  SESSIONS_SUBCOLLECTION,
  type StoredChatMessage,
  estimateInputTokens,
  isValidSessionId,
  releaseAndReconcileQuota,
  reserveRequestQuota,
  trimHistoryWindow,
  validateChatRequest
} from "./limits";

if (getApps().length === 0) {
  initializeApp();
}

interface HttpResponse {
  headersSent: boolean;
  writableEnded: boolean;
  status(code: number): HttpResponse;
  set(field: string, value: string): HttpResponse;
  setHeader(name: string, value: string): void;
  flushHeaders?(): void;
  json(body: Record<string, unknown>): void;
  write(chunk: string): boolean;
  end(): void;
  on(event: "close", listener: () => void): unknown;
  off(event: "close", listener: () => void): unknown;
}

export const UPSTREAM_FETCH_TIMEOUT_MS = 50_000;

export type StreamAbortReason = "client_disconnect" | "upstream_timeout" | null;

export interface StreamAbortTarget {
  writableEnded: boolean;
  on(event: "close", listener: () => void): unknown;
  off(event: "close", listener: () => void): unknown;
}

export interface StreamAbortGuard {
  signal: AbortSignal;
  getAbortReason(): StreamAbortReason;
  cleanup(): void;
}

/**
 * Tracks true client disconnects via `res.on("close")` (ignoring normal completion
 * when `res.writableEnded` is true) and enforces an explicit upstream timeout so
 * stalled Gemini calls abort cleanly before Cloud Run force-kills the instance.
 */
export function createStreamAbortGuard(
  res: StreamAbortTarget,
  timeoutMs: number = UPSTREAM_FETCH_TIMEOUT_MS
): StreamAbortGuard {
  const abortController = new AbortController();
  let abortReason: StreamAbortReason = null;
  let cleanedUp = false;

  const onResponseClose = (): void => {
    if (!res.writableEnded && !abortController.signal.aborted) {
      abortReason = "client_disconnect";
      abortController.abort();
    }
  };

  res.on("close", onResponseClose);

  const timeoutHandle = setTimeout(() => {
    if (!abortController.signal.aborted) {
      abortReason = "upstream_timeout";
      abortController.abort();
    }
  }, timeoutMs);

  return {
    signal: abortController.signal,
    getAbortReason: () => abortReason,
    cleanup: () => {
      if (cleanedUp) return;
      cleanedUp = true;
      clearTimeout(timeoutHandle);
      res.off("close", onResponseClose);
    }
  };
}

const db = getFirestore();

/**
 * Secret Manager bindings (Blaze required when deployed).
 * Do NOT hardcode real values here or commit them to source control.
 * For local emulator testing only, pass values via local environment variables:
 *   ADMIN_UID=... GEMINI_API_KEY=...
 */
const ADMIN_UID_SECRET = defineSecret("ADMIN_UID");
const GEMINI_API_KEY_SECRET = defineSecret("GEMINI_API_KEY");

/**
 * Explicit allowlist of approved cost-efficient Gemini models (pinned IDs only).
 * Floating aliases (`-latest`), preview/experimental builds, and higher-cost tiers
 * (`pro`, `ultra`, media generation) are intentionally excluded.
 */
export const ALLOWED_GEMINI_MODELS = Object.freeze([
  "gemini-2.5-flash",
  "gemini-2.5-flash-lite"
] as const);

export type AllowedGeminiModel = (typeof ALLOWED_GEMINI_MODELS)[number];

export const DEFAULT_GEMINI_MODEL: AllowedGeminiModel = "gemini-2.5-flash";

const ALLOWED_GEMINI_MODEL_SET: ReadonlySet<string> = new Set(ALLOWED_GEMINI_MODELS);
const GEMINI_MODEL_FORMAT_REGEX = /^[a-z0-9][a-z0-9.-]{2,63}$/;

/**
 * Set to `true` once Firebase App Check (Play Integrity + Debug provider) is configured
 * for the Android app. App Check protects against unauthorized apps/scripts ONLY and
 * never replaces sole-administrator UID verification in `auth.ts`.
 */
const REQUIRE_APP_CHECK = false;

/**
 * Shared Gen 2 Cloud Function configuration.
 * - Region matches existing Firestore project region (`asia-southeast1`).
 * - Strict scaling, concurrency, memory, and timeout limits cap unexpected spend.
 * - NOTE: Deploying Gen 2 Cloud Functions and binding Secret Manager requires upgrading
 *   the Firebase project to Blaze (pay-as-you-go). This scaffold is NOT deployed.
 */
const BASE_FUNCTION_OPTIONS: HttpsOptions = {
  region: "asia-southeast1",
  maxInstances: 2,
  concurrency: 10,
  timeoutSeconds: 60,
  memory: "256MiB",
  cors: false,
  secrets: [ADMIN_UID_SECRET, GEMINI_API_KEY_SECRET]
};

const BASE_SYSTEM_INSTRUCTION = [
  "You are a capable, general-purpose private AI assistant inside the user's System app.",
  "Help with general conversations, explanations, writing, brainstorming, coding, and planning.",
  "Only reference System habits, tasks, goals, or progress when the user explicitly includes read-only System context.",
  "Never claim to have modified, created, completed, or deleted any System app data directly.",
  "When the user asks to change System data, clearly describe the proposed change so the app can require explicit user confirmation before executing anything locally."
].join(" ");

export function readSecretOrEnv(
  secret: { value(): string },
  envName: string,
  env: NodeJS.ProcessEnv = process.env
): string | undefined {
  // Permit plain environment variable overrides strictly inside the local Firebase emulator.
  if (env.FUNCTIONS_EMULATOR === "true") {
    const envValue = env[envName];
    if (typeof envValue === "string" && envValue.trim().length > 0) {
      return envValue.trim();
    }
  }
  try {
    const secretValue = secret.value();
    return typeof secretValue === "string" && secretValue.trim().length > 0
      ? secretValue.trim()
      : undefined;
  } catch {
    return undefined;
  }
}

export type GeminiModelResolution =
  | { ok: true; model: AllowedGeminiModel }
  | { ok: false; httpStatus: 503; publicMessage: string };

/**
 * Resolves and validates the server-configured `GEMINI_MODEL` environment variable.
 * - Unset (`undefined` / omitted): uses `DEFAULT_GEMINI_MODEL` (`gemini-2.5-flash`).
 * - Explicitly set: must match the exact format and explicit allowlist with no leading/trailing
 *   whitespace; otherwise fails closed with HTTP 503 without exposing the raw value.
 */
export function resolveGeminiModel(
  env: NodeJS.ProcessEnv = process.env
): GeminiModelResolution {
  if (!Object.prototype.hasOwnProperty.call(env, "GEMINI_MODEL") || env.GEMINI_MODEL === undefined) {
    return { ok: true, model: DEFAULT_GEMINI_MODEL };
  }

  const raw = env.GEMINI_MODEL;
  if (
    typeof raw !== "string" ||
    raw.length === 0 ||
    raw !== raw.trim() ||
    !GEMINI_MODEL_FORMAT_REGEX.test(raw) ||
    !ALLOWED_GEMINI_MODEL_SET.has(raw)
  ) {
    return {
      ok: false,
      httpStatus: 503,
      publicMessage: "AI model configuration is invalid."
    };
  }

  return { ok: true, model: raw as AllowedGeminiModel };
}

export type KillSwitchResult =
  | { ok: true }
  | { ok: false; httpStatus: 503; publicMessage: string };

/**
 * Early remote kill-switch check (`ai_internal/config`).
 * - Preserves existing optional semantics when the document does not exist.
 * - Fails closed with HTTP 503 when `enabled === false`, when an existing doc is
 *   malformed (`enabled` is not a strict boolean), or when Firestore read fails.
 */
export async function checkAiKillSwitch(firestore: Firestore): Promise<KillSwitchResult> {
  try {
    const configSnap = await firestore
      .collection(INTERNAL_ROOT_COLLECTION)
      .doc(CONFIG_DOC_ID)
      .get();
    if (!configSnap.exists) {
      return { ok: true };
    }
    const enabled = configSnap.data()?.enabled;
    if (enabled === false) {
      return {
        ok: false,
        httpStatus: 503,
        publicMessage: "AI assistant is temporarily paused."
      };
    }
    if (typeof enabled !== "boolean") {
      return {
        ok: false,
        httpStatus: 503,
        publicMessage: "Unable to verify AI service status right now."
      };
    }
    return { ok: true };
  } catch {
    return {
      ok: false,
      httpStatus: 503,
      publicMessage: "Unable to verify AI service status right now."
    };
  }
}

function sendJson(res: HttpResponse, status: number, payload: Record<string, unknown>): void {
  res.status(status).set("Cache-Control", "no-store").json(payload);
}

function sendSseEvent(res: HttpResponse, event: string, data: Record<string, unknown>): void {
  res.write(`event: ${event}\n`);
  res.write(`data: ${JSON.stringify(data)}\n\n`);
}

export interface QuotaSettlementDecision {
  settledTokens: number | null;
  refundRequestCount: boolean;
}

/**
 * Determines how to reconcile a quota reservation when `aiChatStream` exits.
 * - Pre-upstream exit (`!upstreamStarted`): refund reserved tokens and daily request count.
 * - Completed upstream stream with valid `usageMetadata`: settle to exact actual usage.
 * - Interrupted/failed/timed-out stream with partial `usageMetadata`: retain at least the
 *   conservative reservation, while settling upward if observed usage already exceeded it.
 * - Missing/invalid `usageMetadata` after upstream started: retain the conservative reservation.
 */
export function resolveQuotaSettlement(params: {
  upstreamStarted: boolean;
  upstreamStreamCompleted: boolean;
  reservedTokens: number;
  actualTotalTokens: number | null;
}): QuotaSettlementDecision {
  if (!params.upstreamStarted) {
    return { settledTokens: 0, refundRequestCount: true };
  }
  if (
    params.actualTotalTokens === null ||
    typeof params.actualTotalTokens !== "number" ||
    !Number.isFinite(params.actualTotalTokens) ||
    params.actualTotalTokens < 0
  ) {
    return { settledTokens: null, refundRequestCount: false };
  }
  const roundedActual = Math.ceil(params.actualTotalTokens);
  if (!Number.isSafeInteger(roundedActual)) {
    return { settledTokens: null, refundRequestCount: false };
  }
  if (params.upstreamStreamCompleted) {
    return { settledTokens: roundedActual, refundRequestCount: false };
  }
  const safeReserved =
    typeof params.reservedTokens === "number" &&
    Number.isFinite(params.reservedTokens) &&
    Number.isSafeInteger(params.reservedTokens) &&
    params.reservedTokens >= 0
      ? params.reservedTokens
      : 0;
  return {
    settledTokens: Math.max(safeReserved, roundedActual),
    refundRequestCount: false
  };
}

export interface ParsedSseChunk {
  texts: string[];
  totalTokenCount: number | null;
}

export interface UpstreamSseParser {
  push(chunk: Uint8Array): ParsedSseChunk;
  flush(): ParsedSseChunk;
}

/**
 * Stateful incremental parser for Gemini upstream Server-Sent Events (SSE).
 * Handles UTF-8 chunk boundaries, LF and CRLF line endings (including CRLF split
 * across chunks), trailing buffered events without a final newline, empty buffers,
 * and malformed/incomplete final payloads without duplicate delivery.
 */
export function createUpstreamSseParser(): UpstreamSseParser {
  const decoder = new TextDecoder("utf-8");
  let sseBuffer = "";

  const processLine = (
    rawLine: string,
    texts: string[],
    state: { totalTokenCount: number | null }
  ): void => {
    const line = rawLine.endsWith("\r") ? rawLine.slice(0, -1) : rawLine;
    if (!line.startsWith("data:")) return;
    const jsonPart = line.slice(5).trim();
    if (!jsonPart || jsonPart === "[DONE]") return;

    try {
      const parsed = JSON.parse(jsonPart) as {
        candidates?: Array<{
          content?: { parts?: Array<{ text?: string }> };
        }>;
        usageMetadata?: { totalTokenCount?: number };
      };

      const totalFromMeta = parsed.usageMetadata?.totalTokenCount;
      if (typeof totalFromMeta === "number" && Number.isFinite(totalFromMeta)) {
        state.totalTokenCount = totalFromMeta;
      }

      const parts = parsed.candidates?.[0]?.content?.parts ?? [];
      for (const part of parts) {
        if (typeof part.text === "string" && part.text.length > 0) {
          texts.push(part.text);
        }
      }
    } catch {
      // Ignore malformed incremental SSE chunk without exposing payload contents.
    }
  };

  return {
    push(chunk: Uint8Array): ParsedSseChunk {
      sseBuffer += decoder.decode(chunk, { stream: true });
      const lines = sseBuffer.split(/\r?\n/);
      sseBuffer = lines.pop() ?? "";

      const texts: string[] = [];
      const state: { totalTokenCount: number | null } = { totalTokenCount: null };
      for (const line of lines) {
        processLine(line, texts, state);
      }
      return { texts, totalTokenCount: state.totalTokenCount };
    },

    flush(): ParsedSseChunk {
      sseBuffer += decoder.decode();
      const remaining = sseBuffer;
      sseBuffer = "";
      if (!remaining) {
        return { texts: [], totalTokenCount: null };
      }

      const texts: string[] = [];
      const state: { totalTokenCount: number | null } = { totalTokenCount: null };
      for (const line of remaining.split(/\r?\n/)) {
        if (line.length > 0) {
          processLine(line, texts, state);
        }
      }
      return { texts, totalTokenCount: state.totalTokenCount };
    }
  };
}

function sessionsCollection(): CollectionReference {
  return db
    .collection(INTERNAL_ROOT_COLLECTION)
    .doc(ADMIN_SESSIONS_DOC_ID)
    .collection(SESSIONS_SUBCOLLECTION);
}

function messagesCollection(sessionId: string): CollectionReference {
  return sessionsCollection().doc(sessionId).collection(MESSAGES_SUBCOLLECTION);
}

function isBodyWithinLimit(req: Request): boolean {
  const contentLengthHeader = req.headers["content-length"];
  if (typeof contentLengthHeader === "string") {
    const declared = Number(contentLengthHeader);
    if (Number.isFinite(declared) && declared > LIMITS.MAX_REQUEST_BODY_BYTES) {
      return false;
    }
  }
  const rawLength = req.rawBody ? req.rawBody.byteLength : 0;
  return rawLength <= LIMITS.MAX_REQUEST_BODY_BYTES;
}

function buildSystemInstruction(includeSystemContext: boolean, snapshot: string): string {
  if (!includeSystemContext || !snapshot) {
    return BASE_SYSTEM_INSTRUCTION;
  }
  return [
    BASE_SYSTEM_INSTRUCTION,
    "The user opted in to sharing the following read-only System summary for this message only:",
    snapshot
  ].join("\n\n");
}

function deriveSessionTitle(firstMessage: string): string {
  const cleaned = firstMessage.replace(/\s+/g, " ").trim();
  if (cleaned.length <= 48) return cleaned || "New Chat";
  return `${cleaned.slice(0, 45).trimEnd()}...`;
}

/**
 * Lightweight backend-driven access probe for Android UI visibility.
 * Returns only `{ authorized: true | false }` — never leaks UIDs, emails, or internal reasons.
 *
 * Route: GET /aiAccess
 */
export const aiAccess = onRequest(
  {
    ...BASE_FUNCTION_OPTIONS,
    secrets: [ADMIN_UID_SECRET]
  },
  async (req, res) => {
    if (req.method !== "GET") {
      sendJson(res, 405, { authorized: false, error: "Method not allowed." });
      return;
    }

    const auth = await verifyAdminRequest(req, {
      configuredAdminUid: readSecretOrEnv(ADMIN_UID_SECRET, "ADMIN_UID"),
      requireAppCheck: REQUIRE_APP_CHECK
    });

    if (!auth.ok) {
      sendJson(res, auth.httpStatus, { authorized: false });
      return;
    }

    sendJson(res, 200, { authorized: true });
  }
);

/**
 * Backend-only CRUD for admin AI chat sessions and paginated message history.
 * Direct client Firestore access remains denied by the unchanged catch-all rule in `firestore.rules`.
 *
 * Routes:
 * - GET    /aiSessions                 -> lists recent sessions (max 100)
 * - GET    /aiSessions?sessionId=<id>  -> lists latest paginated messages (default 30/page)
 * - DELETE /aiSessions?sessionId=<id>  -> deletes a single session and its messages
 */
export const aiSessions = onRequest(
  {
    ...BASE_FUNCTION_OPTIONS,
    secrets: [ADMIN_UID_SECRET]
  },
  async (req, res) => {
    const auth = await verifyAdminRequest(req, {
      configuredAdminUid: readSecretOrEnv(ADMIN_UID_SECRET, "ADMIN_UID"),
      requireAppCheck: REQUIRE_APP_CHECK
    });

    if (!auth.ok) {
      sendJson(res, auth.httpStatus, { error: auth.publicMessage });
      return;
    }

    try {
      if (req.method === "GET") {
        const rawSessionId = req.query.sessionId;
        if (rawSessionId === undefined) {
          const snap = await sessionsCollection()
            .orderBy("updatedAtMs", "desc")
            .limit(LIMITS.MAX_SESSIONS)
            .get();
          const sessions = snap.docs.map((doc) => {
            const d = doc.data();
            return {
              id: doc.id,
              title: String(d.title ?? "New Chat"),
              createdAtMs: Number(d.createdAtMs ?? 0),
              updatedAtMs: Number(d.updatedAtMs ?? 0),
              messageCount: Number(d.messageCount ?? 0)
            };
          });
          sendJson(res, 200, { sessions });
          return;
        }

        if (!isValidSessionId(rawSessionId)) {
          sendJson(res, 400, { error: "Invalid sessionId parameter." });
          return;
        }

        const sessionId = rawSessionId.trim();
        const beforeMs = Number(req.query.beforeMs ?? 0);
        let query = messagesCollection(sessionId)
          .orderBy("createdAtMs", "desc")
          .limit(LIMITS.SESSION_PAGE_SIZE);
        if (Number.isFinite(beforeMs) && beforeMs > 0) {
          query = query.where("createdAtMs", "<", beforeMs);
        }

        const snap = await query.get();
        const messages = snap.docs
          .map((doc) => {
            const d = doc.data();
            return {
              id: doc.id,
              role: d.role === "model" ? "model" : "user",
              content: String(d.content ?? ""),
              createdAtMs: Number(d.createdAtMs ?? 0)
            };
          })
          .reverse();

        sendJson(res, 200, { sessionId, messages });
        return;
      }

      if (req.method === "DELETE") {
        const rawSessionId = req.query.sessionId;
        if (!isValidSessionId(rawSessionId)) {
          sendJson(res, 400, { error: "Invalid sessionId parameter." });
          return;
        }
        const sessionId = rawSessionId.trim();
        const msgsRef = messagesCollection(sessionId);
        // Delete messages in bounded batches before removing session document.
        while (true) {
          const batchSnap = await msgsRef.limit(100).get();
          if (batchSnap.empty) break;
          const batch = db.batch();
          batchSnap.docs.forEach((doc) => batch.delete(doc.ref));
          await batch.commit();
        }
        await sessionsCollection().doc(sessionId).delete();
        sendJson(res, 200, { deleted: true });
        return;
      }

      sendJson(res, 405, { error: "Method not allowed." });
    } catch {
      sendJson(res, 500, { error: "Unable to process session request." });
    }
  }
);

/**
 * Sole-admin multi-turn streaming Gemini endpoint (Server-Sent Events).
 *
 * Route: POST /aiChatStream
 * Events:
 * - `token`: `{ text: string }`
 * - `done`:  `{ sessionId: string, totalTokens: number | null }`
 * - `error`: `{ message: string }`
 */
export const aiChatStream = onRequest(BASE_FUNCTION_OPTIONS, async (req, res) => {
  if (req.method !== "POST") {
    sendJson(res, 405, { error: "Method not allowed." });
    return;
  }

  const auth = await verifyAdminRequest(req, {
    configuredAdminUid: readSecretOrEnv(ADMIN_UID_SECRET, "ADMIN_UID"),
    requireAppCheck: REQUIRE_APP_CHECK
  });

  if (!auth.ok) {
    sendJson(res, auth.httpStatus, { error: auth.publicMessage });
    return;
  }

  // Check remote kill-switch immediately after admin auth so paused/unhealthy traffic
  // never performs session, history, quota, or upstream Gemini operations.
  // The transactional check inside `reserveRequestQuota()` remains as TOCTOU defense-in-depth.
  const killSwitch = await checkAiKillSwitch(db);
  if (!killSwitch.ok) {
    sendJson(res, killSwitch.httpStatus, { error: killSwitch.publicMessage });
    return;
  }

  if (!isBodyWithinLimit(req)) {
    sendJson(res, 413, { error: "Request payload exceeds allowed size." });
    return;
  }

  const validation = validateChatRequest(req.body);
  if (!validation.ok) {
    sendJson(res, 400, { error: validation.message });
    return;
  }

  const geminiApiKey = readSecretOrEnv(GEMINI_API_KEY_SECRET, "GEMINI_API_KEY");
  if (isUnconfiguredSecret(geminiApiKey, GEMINI_API_KEY_PLACEHOLDER, "gemini_api_key")) {
    sendJson(res, 503, { error: "Gemini API secret is not configured yet." });
    return;
  }

  const modelResolution = resolveGeminiModel();
  if (!modelResolution.ok) {
    sendJson(res, modelResolution.httpStatus, { error: modelResolution.publicMessage });
    return;
  }

  const { sessionId, message, includeSystemContext, systemContextSnapshot } = validation.value;
  const sessionRef = sessionsCollection().doc(sessionId);

  // Enforce max session count before creating a new session document.
  let isNewSession = false;
  try {
    const existingSession = await sessionRef.get();
    isNewSession = !existingSession.exists;
    if (isNewSession) {
      const countSnap = await sessionsCollection().count().get();
      if (countSnap.data().count >= LIMITS.MAX_SESSIONS) {
        sendJson(res, 429, { error: "Maximum number of saved AI chat sessions reached." });
        return;
      }
    }
  } catch {
    sendJson(res, 503, { error: "Unable to verify session storage right now." });
    return;
  }

  // Load bounded prior history and trim to the server-enforced sliding window.
  let trimmedHistory: StoredChatMessage[] = [];
  if (!isNewSession) {
    try {
      const historySnap = await messagesCollection(sessionId)
        .orderBy("createdAtMs", "desc")
        .limit(LIMITS.MAX_HISTORY_MESSAGES)
        .get();
      const chronological: StoredChatMessage[] = historySnap.docs
        .map((doc) => {
          const d = doc.data();
          const role: "user" | "model" = d.role === "model" ? "model" : "user";
          return { role, content: String(d.content ?? "") };
        })
        .reverse();
      trimmedHistory = trimHistoryWindow(chronological);
    } catch {
      sendJson(res, 503, { error: "Unable to load conversation history." });
      return;
    }
  }

  const systemInstruction = buildSystemInstruction(includeSystemContext, systemContextSnapshot);
  const estimatedTokens = estimateInputTokens(
    systemInstruction,
    trimmedHistory,
    message
  );

  // Fail-closed quota reservation before invoking Gemini.
  const lockId = randomUUID();
  const quota = await reserveRequestQuota(db, estimatedTokens, lockId);
  if (!quota.ok) {
    sendJson(res, quota.httpStatus, { error: quota.publicMessage });
    return;
  }

  const abortGuard = createStreamAbortGuard(res, UPSTREAM_FETCH_TIMEOUT_MS);

  let upstreamStarted = false;
  let upstreamStreamCompleted = false;
  let actualTotalTokens: number | null = null;
  let assistantText = "";

  try {
    const nowMs = Date.now();
    // Write user message once before starting upstream streaming.
    const batch = db.batch();
    if (isNewSession) {
      batch.set(sessionRef, {
        title: deriveSessionTitle(message),
        createdAtMs: nowMs,
        updatedAtMs: nowMs,
        messageCount: 1
      });
    } else {
      batch.set(
        sessionRef,
        {
          updatedAtMs: nowMs,
          messageCount: FieldValue.increment(1)
        },
        { merge: true }
      );
    }
    batch.set(messagesCollection(sessionId).doc(), {
      role: "user",
      content: message,
      createdAtMs: nowMs
    });
    await batch.commit();

    const model = modelResolution.model;
    const endpoint =
      `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:streamGenerateContent?alt=sse`;

    const contents = [
      ...trimmedHistory.map((m) => ({ role: m.role, parts: [{ text: m.content }] })),
      { role: "user", parts: [{ text: message }] }
    ];

    // If the client disconnected or timeout fired before fetch(), skip upstream call so reservation refunds cleanly.
    if (abortGuard.signal.aborted) {
      const abortErr = new Error("AI stream aborted before upstream request.");
      abortErr.name = "AbortError";
      throw abortErr;
    }

    upstreamStarted = true;
    const upstreamResponse = await fetch(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        // Pass API key via header so it never appears in request URLs or logs.
        "x-goog-api-key": geminiApiKey as string
      },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemInstruction }] },
        contents,
        generationConfig: {
          maxOutputTokens: LIMITS.MAX_OUTPUT_TOKENS
        }
      }),
      signal: abortGuard.signal
    });

    if (!upstreamResponse.ok || !upstreamResponse.body) {
      sendJson(res, 502, { error: "AI service returned an error." });
      return;
    }

    res.status(200);
    res.setHeader("Content-Type", "text/event-stream; charset=utf-8");
    res.setHeader("Cache-Control", "no-store, no-transform");
    res.setHeader("Connection", "keep-alive");
    res.flushHeaders?.();

    const reader = upstreamResponse.body.getReader();
    const parser = createUpstreamSseParser();

    const emitParsedChunk = (parsed: ParsedSseChunk): void => {
      if (parsed.totalTokenCount !== null) {
        actualTotalTokens = parsed.totalTokenCount;
      }
      for (const text of parsed.texts) {
        assistantText += text;
        sendSseEvent(res, "token", { text });
      }
    };

    while (true) {
      if (abortGuard.signal.aborted) {
        const abortErr = new Error("AI stream aborted.");
        abortErr.name = "AbortError";
        throw abortErr;
      }
      const { value, done } = await reader.read();
      if (done) break;
      emitParsedChunk(parser.push(value));
    }

    if (abortGuard.signal.aborted) {
      const abortErr = new Error("AI stream aborted.");
      abortErr.name = "AbortError";
      throw abortErr;
    }

    // Flush any final buffered SSE event (and trailing UTF-8 bytes) if upstream ended without a newline.
    emitParsedChunk(parser.flush());
    upstreamStreamCompleted = true;

    // Persist final assistant message once after stream completes (never per token).
    if (assistantText.trim().length > 0) {
      const completedAtMs = Date.now();
      const saveBatch = db.batch();
      saveBatch.set(messagesCollection(sessionId).doc(), {
        role: "model",
        content: assistantText,
        createdAtMs: completedAtMs
      });
      saveBatch.set(
        sessionRef,
        {
          updatedAtMs: completedAtMs,
          messageCount: FieldValue.increment(1)
        },
        { merge: true }
      );
      await saveBatch.commit();
    }

    sendSseEvent(res, "done", { sessionId, totalTokens: actualTotalTokens });
    res.end();
  } catch (err) {
    const abortReason = abortGuard.getAbortReason();
    const aborted =
      abortReason !== null || (err instanceof Error && err.name === "AbortError");

    if (abortReason === "client_disconnect") {
      // Client disconnected before completion; avoid writing to a closed response.
    } else if (abortReason === "upstream_timeout") {
      if (!res.headersSent) {
        sendJson(res, 504, { error: "AI service timed out. Please try again." });
      } else if (!res.writableEnded) {
        sendSseEvent(res, "error", { message: "AI stream timed out." });
        res.end();
      }
    } else if (!aborted) {
      if (!res.headersSent) {
        sendJson(res, 502, { error: "Unable to complete AI response." });
      } else if (!res.writableEnded) {
        sendSseEvent(res, "error", { message: "AI stream interrupted." });
        res.end();
      }
    }
  } finally {
    abortGuard.cleanup();
    const settlement = resolveQuotaSettlement({
      upstreamStarted,
      upstreamStreamCompleted,
      reservedTokens: quota.reservation.reservedTokens,
      actualTotalTokens
    });
    await releaseAndReconcileQuota(
      db,
      quota.reservation,
      settlement.settledTokens,
      settlement.refundRequestCount
    );
  }
});
