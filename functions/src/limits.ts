import type { Firestore } from "firebase-admin/firestore";

/**
 * Centralized server-side quota, token, payload, history, and abuse-protection caps.
 * Clients cannot override any of these ceilings.
 */
export const LIMITS = {
  DAILY_REQUEST_LIMIT: 100,
  DAILY_TOKEN_LIMIT: 150_000,
  MINUTE_BURST_LIMIT: 10,
  MAX_OUTPUT_TOKENS: 2_048,
  MAX_MESSAGE_CHARS: 8_000,
  MAX_SYSTEM_CONTEXT_CHARS: 6_000,
  MAX_HISTORY_MESSAGES: 16,
  MAX_HISTORY_TOTAL_CHARS: 8_000,
  MAX_REQUEST_BODY_BYTES: 64 * 1024,
  MAX_SESSIONS: 100,
  SESSION_PAGE_SIZE: 30,
  STREAM_LOCK_TTL_MS: 90_000,
  MINUTE_WINDOW_MS: 60_000
} as const;

export const INTERNAL_ROOT_COLLECTION = "ai_internal";
export const CONFIG_DOC_ID = "config";
export const USAGE_DOC_ID = "usage";
export const DAILY_SUBCOLLECTION = "daily";
export const RECONCILED_SUBCOLLECTION = "reconciled";
export const RUNTIME_SUBCOLLECTION = "runtime";
export const RUNTIME_STATE_DOC_ID = "state";
export const ADMIN_SESSIONS_DOC_ID = "admin_sessions";
export const SESSIONS_SUBCOLLECTION = "sessions";
export const MESSAGES_SUBCOLLECTION = "messages";

export interface StoredChatMessage {
  role: "user" | "model";
  content: string;
}

export interface ValidatedChatRequest {
  sessionId: string;
  message: string;
  includeSystemContext: boolean;
  systemContextSnapshot: string;
}

export type ValidationResult<T> =
  | { ok: true; value: T }
  | { ok: false; message: string };

export interface QuotaReservation {
  dayKey: string;
  reservedTokens: number;
  lockId: string;
}

export type QuotaReservationResult =
  | { ok: true; reservation: QuotaReservation }
  | { ok: false; httpStatus: 429 | 503; publicMessage: string };

const SESSION_ID_REGEX = /^[a-zA-Z0-9_-]{1,64}$/;
const ALLOWED_CHAT_KEYS = new Set([
  "sessionId",
  "message",
  "includeSystemContext",
  "systemContextSnapshot"
]);

/**
 * Computes UTC day bucket key (YYYY-MM-DD) used for daily request/token counters.
 */
export function getUtcDayKey(nowMs: number = Date.now()): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

/**
 * Strictly validates that a stored Firestore counter or timestamp is a finite,
 * non-negative safe integer. Rejects missing/undefined, null, strings, booleans,
 * NaN, Infinity, floats, negative numbers, and unsafe integers.
 */
function parseStrictNonNegativeInt(value: unknown): number | null {
  if (typeof value !== "number" || !Number.isFinite(value) || !Number.isSafeInteger(value) || value < 0) {
    return null;
  }
  return value;
}

/**
 * Either raw text (preferred: enables exact UTF-8 byte counting and dense-code
 * symbol adjustment) or a precomputed character count (estimated conservatively).
 */
export type TokenEstimateInput = string | number;

const BASE_PROMPT_OVERHEAD_TOKENS = 64;
const HISTORY_ITEM_OVERHEAD_TOKENS = 16;
const BYTES_PER_TOKEN_BASE = 2.0;
const BYTES_PER_TOKEN_WITH_DENSITY = 2.5;
const DENSE_SYMBOL_TOKEN_WEIGHT = 0.5;
const NUMERIC_COUNT_TOKENS_PER_CHAR = 1.5;
const DENSE_TOKEN_CHAR_REGEX = /[{}()[\].,;:<>+\-*/%=&|!^~?@#\\`'"$\d\n\r\t]/g;

/**
 * Adds two non-negative integer token counts without ever overflowing `MAX_SAFE_INTEGER`.
 */
function safeAddTokens(a: number, b: number): number {
  if (!Number.isFinite(a) || !Number.isFinite(b)) {
    return Number.MAX_SAFE_INTEGER;
  }
  const left = Math.max(0, Math.min(Number.MAX_SAFE_INTEGER, Math.ceil(a)));
  const right = Math.max(0, Math.min(Number.MAX_SAFE_INTEGER, Math.ceil(b)));
  if (left > Number.MAX_SAFE_INTEGER - right) {
    return Number.MAX_SAFE_INTEGER;
  }
  return left + right;
}

/**
 * Conservatively estimates token count for a text string using UTF-8 byte length
 * (captures 2-byte non-Latin, 3-byte CJK, and 4-byte emoji sequences) combined with
 * dense code/punctuation/digit weighting so code-heavy prompts do not underestimate.
 */
function estimateTextTokens(text: string): number {
  if (typeof text !== "string" || text.length === 0) {
    return 0;
  }
  const utf8Bytes = Buffer.byteLength(text, "utf8");
  const denseMatches = text.match(DENSE_TOKEN_CHAR_REGEX);
  const denseCount = denseMatches ? denseMatches.length : 0;

  const byBytes = utf8Bytes / BYTES_PER_TOKEN_BASE;
  const byCodeDensity =
    utf8Bytes / BYTES_PER_TOKEN_WITH_DENSITY + denseCount * DENSE_SYMBOL_TOKEN_WEIGHT;
  const estimate = Math.ceil(Math.max(byBytes, byCodeDensity));

  if (!Number.isFinite(estimate) || !Number.isSafeInteger(estimate) || estimate < 0) {
    return Number.MAX_SAFE_INTEGER;
  }
  return estimate;
}

function estimateSingleInputTokens(input: TokenEstimateInput): number {
  if (typeof input === "string") {
    return estimateTextTokens(input);
  }
  if (typeof input !== "number" || Number.isNaN(input) || !Number.isFinite(input)) {
    // Fail closed conservatively on non-finite numeric lengths while keeping a safe integer.
    return Number.MAX_SAFE_INTEGER;
  }
  if (input <= 0) {
    return 0;
  }
  const maxSafeInput = Math.floor(Number.MAX_SAFE_INTEGER / NUMERIC_COUNT_TOKENS_PER_CHAR);
  if (input > maxSafeInput) {
    return Number.MAX_SAFE_INTEGER;
  }
  const estimate = Math.ceil(input * NUMERIC_COUNT_TOKENS_PER_CHAR);
  if (!Number.isFinite(estimate) || !Number.isSafeInteger(estimate) || estimate < 0) {
    return Number.MAX_SAFE_INTEGER;
  }
  return estimate;
}

/**
 * Conservative, overflow-safe pre-call token estimate used before invoking Gemini so
 * daily token budgets fail closed for code, CJK, emoji, mixed-language, and long-history
 * prompts even before exact `usageMetadata` reconciles.
 * Always returns a finite, non-negative safe integer.
 */
export function estimateInputTokens(
  systemPrompt: TokenEstimateInput,
  history: StoredChatMessage[],
  userMessage: TokenEstimateInput
): number {
  let total = safeAddTokens(
    BASE_PROMPT_OVERHEAD_TOKENS,
    estimateSingleInputTokens(systemPrompt)
  );
  total = safeAddTokens(total, estimateSingleInputTokens(userMessage));

  if (Array.isArray(history)) {
    for (const item of history) {
      const content = typeof item?.content === "string" ? item.content : "";
      const itemTokens = safeAddTokens(
        estimateTextTokens(content),
        HISTORY_ITEM_OVERHEAD_TOKENS
      );
      total = safeAddTokens(total, itemTokens);
      if (total === Number.MAX_SAFE_INTEGER) {
        return Number.MAX_SAFE_INTEGER;
      }
    }
  }

  return total;
}

/**
 * Validates and sanitizes an incoming chat request against an explicit key allowlist and size caps.
 */
export function validateChatRequest(rawBody: unknown): ValidationResult<ValidatedChatRequest> {
  if (rawBody === null || typeof rawBody !== "object" || Array.isArray(rawBody)) {
    return { ok: false, message: "Request body must be a JSON object." };
  }

  const record = rawBody as Record<string, unknown>;
  for (const key of Object.keys(record)) {
    if (!ALLOWED_CHAT_KEYS.has(key)) {
      return { ok: false, message: "Request contains unsupported fields." };
    }
  }

  const rawSessionId = record.sessionId;
  if (typeof rawSessionId !== "string" || !SESSION_ID_REGEX.test(rawSessionId.trim())) {
    return { ok: false, message: "Invalid sessionId format." };
  }

  const rawMessage = record.message;
  if (typeof rawMessage !== "string") {
    return { ok: false, message: "Message must be a string." };
  }
  const message = rawMessage.trim();
  if (message.length === 0) {
    return { ok: false, message: "Message cannot be empty." };
  }
  if (message.length > LIMITS.MAX_MESSAGE_CHARS) {
    return { ok: false, message: `Message exceeds ${LIMITS.MAX_MESSAGE_CHARS} character limit.` };
  }

  const rawInclude = record.includeSystemContext;
  if (rawInclude !== undefined && typeof rawInclude !== "boolean") {
    return { ok: false, message: "includeSystemContext must be a boolean." };
  }
  const includeSystemContext = rawInclude === true;

  let systemContextSnapshot = "";
  if (includeSystemContext) {
    const rawContext = record.systemContextSnapshot;
    if (rawContext !== undefined) {
      if (typeof rawContext !== "string") {
        return { ok: false, message: "systemContextSnapshot must be a string." };
      }
      if (rawContext.length > LIMITS.MAX_SYSTEM_CONTEXT_CHARS) {
        return {
          ok: false,
          message: `System context exceeds ${LIMITS.MAX_SYSTEM_CONTEXT_CHARS} character limit.`
        };
      }
      systemContextSnapshot = rawContext.trim();
    }
  }

  return {
    ok: true,
    value: {
      sessionId: rawSessionId.trim(),
      message,
      includeSystemContext,
      systemContextSnapshot
    }
  };
}

/**
 * Validates session ID path/query parameters safely.
 */
export function isValidSessionId(raw: unknown): raw is string {
  return typeof raw === "string" && SESSION_ID_REGEX.test(raw.trim());
}

/**
 * Trims conversation history to a bounded sliding window (newest messages kept, oldest dropped)
 * so multi-turn chats cannot cause unbounded input-token growth.
 */
export function trimHistoryWindow(
  messages: StoredChatMessage[],
  maxMessages: number = LIMITS.MAX_HISTORY_MESSAGES,
  maxTotalChars: number = LIMITS.MAX_HISTORY_TOTAL_CHARS
): StoredChatMessage[] {
  const valid = messages.filter(
    (m) => (m.role === "user" || m.role === "model") && typeof m.content === "string" && m.content.trim().length > 0
  );
  const tail = valid.slice(-maxMessages);
  const keptReversed: StoredChatMessage[] = [];
  let charSum = 0;

  for (let i = tail.length - 1; i >= 0; i--) {
    const entry = tail[i];
    const nextSum = charSum + entry.content.length;
    if (keptReversed.length > 0 && nextSum > maxTotalChars) {
      break;
    }
    if (nextSum > maxTotalChars) {
      // Truncate a single oversized trailing entry rather than exceeding the budget.
      keptReversed.push({ role: entry.role, content: entry.content.slice(-maxTotalChars) });
      break;
    }
    keptReversed.push(entry);
    charSum = nextSum;
  }

  return keptReversed.reverse();
}

/**
 * Atomically checks the kill-switch, concurrent stream lock, per-minute burst cap,
 * daily request cap, and daily token budget inside a Firestore transaction.
 *
 * FAIL-CLOSED: Any Firestore error denies the request rather than allowing uncounted AI usage.
 */
export async function reserveRequestQuota(
  db: Firestore,
  estimatedInputTokens: number,
  lockId: string,
  nowMs: number = Date.now()
): Promise<QuotaReservationResult> {
  const validEstimatedInputTokens = parseStrictNonNegativeInt(estimatedInputTokens);
  const validNowMs = parseStrictNonNegativeInt(nowMs);
  if (validEstimatedInputTokens === null || validNowMs === null) {
    return {
      ok: false,
      httpStatus: 503,
      publicMessage: "Unable to verify usage quota right now. Request blocked."
    };
  }

  const dayKey = getUtcDayKey(validNowMs);
  const tokensToReserve = validEstimatedInputTokens + LIMITS.MAX_OUTPUT_TOKENS;
  if (!Number.isFinite(tokensToReserve) || !Number.isSafeInteger(tokensToReserve)) {
    return {
      ok: false,
      httpStatus: 503,
      publicMessage: "Unable to verify usage quota right now. Request blocked."
    };
  }

  const configRef = db.collection(INTERNAL_ROOT_COLLECTION).doc(CONFIG_DOC_ID);
  const dailyRef = db
    .collection(INTERNAL_ROOT_COLLECTION)
    .doc(USAGE_DOC_ID)
    .collection(DAILY_SUBCOLLECTION)
    .doc(dayKey);
  const runtimeRef = db
    .collection(INTERNAL_ROOT_COLLECTION)
    .doc(USAGE_DOC_ID)
    .collection(RUNTIME_SUBCOLLECTION)
    .doc(RUNTIME_STATE_DOC_ID);

  try {
    return await db.runTransaction<QuotaReservationResult>(async (tx) => {
      const [configSnap, dailySnap, runtimeSnap] = await Promise.all([
        tx.get(configRef),
        tx.get(dailyRef),
        tx.get(runtimeRef)
      ]);

      // Optional remote kill-switch (set `enabled: false` in `ai_internal/config` to halt AI calls).
      if (configSnap.exists && configSnap.data()?.enabled === false) {
        return {
          ok: false,
          httpStatus: 503,
          publicMessage: "AI assistant is temporarily paused."
        };
      }

      const runtimeData = runtimeSnap.data() ?? {};
      const activeStreamUntilMs = runtimeSnap.exists
        ? parseStrictNonNegativeInt(runtimeData.activeStreamUntilMs)
        : 0;
      const windowStartMs = runtimeSnap.exists
        ? parseStrictNonNegativeInt(runtimeData.minuteWindowStartMs)
        : 0;
      const rawMinuteCount = runtimeSnap.exists
        ? parseStrictNonNegativeInt(runtimeData.minuteRequestCount)
        : 0;

      if (
        activeStreamUntilMs === null ||
        windowStartMs === null ||
        rawMinuteCount === null
      ) {
        // Fail closed on corrupted runtime quota state without resetting stored values.
        return {
          ok: false,
          httpStatus: 503,
          publicMessage: "Unable to verify usage quota right now. Request blocked."
        };
      }

      if (activeStreamUntilMs > validNowMs) {
        return {
          ok: false,
          httpStatus: 429,
          publicMessage: "Another AI response is currently in progress. Please wait."
        };
      }

      const isSameWindow = validNowMs - windowStartMs < LIMITS.MINUTE_WINDOW_MS;
      const currentMinuteCount = isSameWindow ? rawMinuteCount : 0;
      if (currentMinuteCount >= LIMITS.MINUTE_BURST_LIMIT) {
        return {
          ok: false,
          httpStatus: 429,
          publicMessage: "Rate limit reached. Please wait a minute before trying again."
        };
      }

      const dailyData = dailySnap.data() ?? {};
      const requestCount = dailySnap.exists
        ? parseStrictNonNegativeInt(dailyData.requestCount)
        : 0;
      const reservedAndUsedTokens = dailySnap.exists
        ? parseStrictNonNegativeInt(dailyData.reservedAndUsedTokens)
        : 0;

      if (requestCount === null || reservedAndUsedTokens === null) {
        // Fail closed on missing or corrupted daily quota fields without resetting stored values.
        return {
          ok: false,
          httpStatus: 503,
          publicMessage: "Unable to verify usage quota right now. Request blocked."
        };
      }

      if (requestCount >= LIMITS.DAILY_REQUEST_LIMIT) {
        return {
          ok: false,
          httpStatus: 429,
          publicMessage: "Daily AI request limit reached."
        };
      }

      const nextReservedTokens = reservedAndUsedTokens + tokensToReserve;
      const nextRequestCount = requestCount + 1;
      if (
        !Number.isFinite(nextReservedTokens) ||
        !Number.isSafeInteger(nextReservedTokens) ||
        !Number.isFinite(nextRequestCount) ||
        !Number.isSafeInteger(nextRequestCount)
      ) {
        return {
          ok: false,
          httpStatus: 503,
          publicMessage: "Unable to verify usage quota right now. Request blocked."
        };
      }

      if (nextReservedTokens > LIMITS.DAILY_TOKEN_LIMIT) {
        return {
          ok: false,
          httpStatus: 429,
          publicMessage: "Daily AI token budget reached."
        };
      }

      tx.set(
        dailyRef,
        {
          requestCount: nextRequestCount,
          reservedAndUsedTokens: nextReservedTokens,
          updatedAtMs: validNowMs
        },
        { merge: true }
      );

      tx.set(
        runtimeRef,
        {
          minuteWindowStartMs: isSameWindow ? windowStartMs : validNowMs,
          minuteRequestCount: currentMinuteCount + 1,
          activeStreamUntilMs: validNowMs + LIMITS.STREAM_LOCK_TTL_MS,
          activeStreamLockId: lockId,
          updatedAtMs: validNowMs
        },
        { merge: true }
      );

      return {
        ok: true,
        reservation: {
          dayKey,
          reservedTokens: tokensToReserve,
          lockId
        }
      };
    });
  } catch {
    // Fail closed if Firestore quota state cannot be verified.
    return {
      ok: false,
      httpStatus: 503,
      publicMessage: "Unable to verify usage quota right now. Request blocked."
    };
  }
}

const DAY_KEY_REGEX = /^\d{4}-\d{2}-\d{2}$/;
const LOCK_ID_REGEX = /^[a-zA-Z0-9._-]{1,128}$/;

/**
 * Releases the concurrent stream lock and reconciles reserved tokens against actual token usage.
 * Uses a per-reservation marker document (`ai_internal/usage/daily/{dayKey}/reconciled/{lockId}`)
 * inside the same Firestore transaction so retries or duplicate cleanups can never double-subtract
 * reserved tokens or double-refund request counts.
 * Pass `actualTotalTokens = 0` (and `refundRequestCount = true`) if an upstream call never started.
 */
export async function releaseAndReconcileQuota(
  db: Firestore,
  reservation: QuotaReservation,
  actualTotalTokens: number | null,
  refundRequestCount: boolean = false
): Promise<void> {
  const hasValidDayKey =
    typeof reservation.dayKey === "string" && DAY_KEY_REGEX.test(reservation.dayKey);
  const hasValidLockId =
    typeof reservation.lockId === "string" && LOCK_ID_REGEX.test(reservation.lockId);
  const validReservedTokens = parseStrictNonNegativeInt(reservation.reservedTokens);

  if (!hasValidDayKey) {
    return;
  }

  const dailyRef = db
    .collection(INTERNAL_ROOT_COLLECTION)
    .doc(USAGE_DOC_ID)
    .collection(DAILY_SUBCOLLECTION)
    .doc(reservation.dayKey);
  const reconciledRef = hasValidLockId
    ? dailyRef.collection(RECONCILED_SUBCOLLECTION).doc(reservation.lockId)
    : null;
  const runtimeRef = db
    .collection(INTERNAL_ROOT_COLLECTION)
    .doc(USAGE_DOC_ID)
    .collection(RUNTIME_SUBCOLLECTION)
    .doc(RUNTIME_STATE_DOC_ID);

  try {
    await db.runTransaction(async (tx) => {
      const [dailySnap, runtimeSnap, reconciledSnap] = await Promise.all([
        tx.get(dailyRef),
        tx.get(runtimeRef),
        reconciledRef ? tx.get(reconciledRef) : Promise.resolve(null)
      ]);

      if (
        hasValidLockId &&
        runtimeSnap.exists &&
        runtimeSnap.data()?.activeStreamLockId === reservation.lockId
      ) {
        tx.set(
          runtimeRef,
          {
            activeStreamUntilMs: 0,
            activeStreamLockId: "",
            updatedAtMs: Date.now()
          },
          { merge: true }
        );
      }

      // Fail closed against duplicate reconciliation, missing lockId, or invalid reservation size.
      if (!reconciledRef || reconciledSnap?.exists || validReservedTokens === null) {
        return;
      }

      if (actualTotalTokens === null) {
        // Upstream outcome unknown with no usageMetadata: retain conservative reservation
        // and record settlement so duplicate cleanups cannot release or refund it later.
        tx.set(reconciledRef, {
          status: "retained",
          reservedTokens: validReservedTokens,
          actualTotalTokens: null,
          refundedRequest: false,
          reconciledAtMs: Date.now()
        });
        return;
      }

      if (!dailySnap.exists) {
        return;
      }

      const dailyData = dailySnap.data() ?? {};
      const currentTokens = parseStrictNonNegativeInt(dailyData.reservedAndUsedTokens);
      const currentRequests = parseStrictNonNegativeInt(dailyData.requestCount);
      const validActualTokens = parseStrictNonNegativeInt(actualTotalTokens);

      // Never overwrite or reset corrupted daily counters during cleanup.
      if (currentTokens === null || currentRequests === null || validActualTokens === null) {
        return;
      }

      const baseTokens = Math.max(0, currentTokens - validReservedTokens);
      const adjustedTokens = baseTokens + validActualTokens;
      const adjustedRequests = refundRequestCount
        ? Math.max(0, currentRequests - 1)
        : currentRequests;

      if (Number.isSafeInteger(adjustedTokens) && Number.isSafeInteger(adjustedRequests)) {
        tx.set(
          dailyRef,
          {
            requestCount: adjustedRequests,
            reservedAndUsedTokens: adjustedTokens,
            updatedAtMs: Date.now()
          },
          { merge: true }
        );
        tx.set(reconciledRef, {
          status: refundRequestCount ? "refunded" : "reconciled",
          reservedTokens: validReservedTokens,
          actualTotalTokens: validActualTokens,
          refundedRequest: refundRequestCount,
          reconciledAtMs: Date.now()
        });
      }
    });
  } catch {
    // Stream lock expires automatically via STREAM_LOCK_TTL_MS if cleanup fails transiently.
  }
}
