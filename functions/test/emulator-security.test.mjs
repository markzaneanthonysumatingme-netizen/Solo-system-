/**
 * Isolated runtime security test suite for Firebase Local Emulator Suite ONLY.
 *
 * SAFETY:
 * - Strictly refuses to run unless project ID starts with `demo-` and emulator hosts point to loopback.
 * - Uses only synthetic emulator users and fake placeholder secrets.
 * - Never logs raw ID tokens or real credentials.
 *
 * Modes (via TEST_MODE env var):
 *   missing_admin      -> Case 5 (missing ADMIN_UID -> 503)
 *   placeholder_gemini -> Cases 1-4 (401/403), Admin aiAccess (200), Case 6 (missing GEMINI_API_KEY -> 503),
 *                         and Firestore Security Rules denial for ai_internal/**
 *   quotas             -> Cases 7-9 (daily quota -> 429, burst quota -> 429, concurrent stream lock -> 429)
 *   extended           -> Daily token budget (150k/atomicity/fail-closed), aiSessions endpoints & auth,
 *                         emergency kill switch & backup rule unaffected, revoked ID tokens,
 *                         and App Check helper rejection checks
 */

const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT || "demo-system-admin-ai";
const REGION = "asia-southeast1";
const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099";
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const FUNCTIONS_HOST = process.env.FUNCTIONS_EMULATOR_HOST || "127.0.0.1:5001";
const TEST_MODE = process.env.TEST_MODE || "placeholder_gemini";

const DEMO_API_KEY = "demo-emulator-api-key";
const FAKE_ADMIN_UID = process.env.TEST_FAKE_ADMIN_UID || "fake-emu-admin-001";
const FAKE_NON_ADMIN_SUB = "fake-emu-user-002";

const FUNCTIONS_BASE = `http://${FUNCTIONS_HOST}/${PROJECT_ID}/${REGION}`;
const AUTH_BASE = `http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1`;
const FIRESTORE_DOCS_BASE = `http://${FIRESTORE_HOST}/v1/projects/${PROJECT_ID}/databases/(default)/documents`;

// Safety guard: refuse any non-demo project or non-local endpoint.
if (!PROJECT_ID.startsWith("demo-")) {
  throw new Error(`Refusing to run against non-demo project: ${PROJECT_ID}`);
}
for (const [label, host] of [
  ["AUTH", AUTH_HOST],
  ["FIRESTORE", FIRESTORE_HOST],
  ["FUNCTIONS", FUNCTIONS_HOST]
]) {
  if (!host.startsWith("127.0.0.1:") && !host.startsWith("localhost:")) {
    throw new Error(`Refusing to run ${label} tests against non-local host: ${host}`);
  }
}

const results = [];

async function runCase(name, fn) {
  try {
    const detail = await fn();
    results.push({ name, status: "PASS", detail: detail || "" });
    console.log(`PASS | ${name}${detail ? ` (${detail})` : ""}`);
  } catch (err) {
    const detail = err instanceof Error ? err.message : String(err);
    results.push({ name, status: "FAIL", detail });
    console.error(`FAIL | ${name} -> ${detail}`);
  }
}

function assertEq(actual, expected, msg) {
  if (actual !== expected) {
    throw new Error(`${msg}: expected ${expected}, got ${actual}`);
  }
}

async function signInFakeGoogleUser(sub, email, displayName, explicitUid = null) {
  if (explicitUid) {
    // Seed the synthetic user in the Auth Emulator with a deterministic localId so
    // the temporary fake ADMIN_UID secret matches the emulator-issued ID token.
    const createRes = await fetch(
      `http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/accounts`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: "Bearer owner"
        },
        body: JSON.stringify({
          localId: explicitUid,
          email,
          emailVerified: true,
          displayName,
          providerUserInfo: [
            {
              providerId: "google.com",
              rawId: sub,
              email,
              displayName
            }
          ]
        })
      }
    );
    if (!createRes.ok) {
      const errText = await createRes.text();
      if (!errText.includes("DUPLICATE_LOCAL_ID") && !errText.includes("EMAIL_EXISTS")) {
        throw new Error(`Failed to seed fake Google admin user (HTTP ${createRes.status}): ${errText}`);
      }
    }
  }

  const claims = JSON.stringify({
    sub,
    email,
    email_verified: true,
    name: displayName
  });
  const res = await fetch(`${AUTH_BASE}/accounts:signInWithIdp?key=${DEMO_API_KEY}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      postBody: `id_token=${encodeURIComponent(claims)}&providerId=google.com`,
      requestUri: "http://127.0.0.1",
      returnSecureToken: true
    })
  });
  const body = await res.json();
  if (!res.ok || !body.idToken) {
    throw new Error(`Failed to create fake Google user in Auth emulator (HTTP ${res.status}): ${JSON.stringify(body.error || body)}`);
  }
  return { uid: body.localId, idToken: body.idToken };
}

async function signUpFakeEmailUser(email, password) {
  const res = await fetch(`${AUTH_BASE}/accounts:signUp?key=${DEMO_API_KEY}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      email,
      password,
      returnSecureToken: true
    })
  });
  const body = await res.json();
  if (!res.ok || !body.idToken) {
    throw new Error(`Failed to create fake Email/Password user in Auth emulator (HTTP ${res.status})`);
  }
  return { uid: body.localId, idToken: body.idToken };
}

async function setEmulatorDoc(relativePath, fields) {
  // Emulator-only admin bypass header (`owner`) — strictly refused outside loopback above.
  const res = await fetch(`${FIRESTORE_DOCS_BASE}/${relativePath}`, {
    method: "PATCH",
    headers: {
      "Content-Type": "application/json",
      Authorization: "Bearer owner"
    },
    body: JSON.stringify({ fields })
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(`Failed to seed emulator doc ${relativePath} (HTTP ${res.status}): ${text}`);
  }
}

async function clearEmulatorFirestore() {
  const res = await fetch(
    `http://${FIRESTORE_HOST}/emulator/v1/projects/${PROJECT_ID}/databases/(default)/documents`,
    { method: "DELETE" }
  );
  if (!res.ok) {
    throw new Error(`Failed to clear emulator Firestore (HTTP ${res.status})`);
  }
}

async function postChat(token, body) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  return fetch(`${FUNCTIONS_BASE}/aiChatStream`, {
    method: "POST",
    headers,
    body: JSON.stringify(body)
  });
}

async function getAccess(token) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  return fetch(`${FUNCTIONS_BASE}/aiAccess`, { method: "GET", headers });
}

function makeSampleBody(sessionId = "emu_session_1") {
  return {
    sessionId,
    message: "Hello from emulator security test",
    includeSystemContext: false
  };
}

function utcDayKey() {
  return new Date().toISOString().slice(0, 10);
}

async function runMissingAdminSuite() {
  const adminUser = await signInFakeGoogleUser(
    FAKE_ADMIN_UID,
    "fake-admin@example.test",
    "Fake Admin",
    FAKE_ADMIN_UID
  );

  await runCase("Case 5a: Missing ADMIN_UID on GET /aiAccess -> 503", async () => {
    const res = await getAccess(adminUser.idToken);
    const data = await res.json();
    assertEq(res.status, 503, "aiAccess status");
    assertEq(data.authorized, false, "authorized flag");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 5b: Missing ADMIN_UID on POST /aiChatStream -> 503", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_missing_admin"));
    assertEq(res.status, 503, "aiChatStream status");
    return `HTTP ${res.status}`;
  });
}

async function runPlaceholderGeminiSuite() {
  const adminUser = await signInFakeGoogleUser(
    FAKE_ADMIN_UID,
    "fake-admin@example.test",
    "Fake Admin",
    FAKE_ADMIN_UID
  );
  const nonAdminGoogle = await signInFakeGoogleUser(
    FAKE_NON_ADMIN_SUB,
    "fake-user@example.test",
    "Fake Google User"
  );
  const emailUser = await signUpFakeEmailUser(
    "fake-email-user@example.test",
    "SyntheticPass!234"
  );

  // Confirm Auth emulator assigned our expected synthetic admin UID (never log real UIDs).
  assertEq(adminUser.uid, FAKE_ADMIN_UID, "synthetic admin UID match");

  await runCase("Case 1a: Missing token on GET /aiAccess -> 401", async () => {
    const res = await getAccess(null);
    assertEq(res.status, 401, "aiAccess missing token status");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 1b: Missing token on POST /aiChatStream -> 401", async () => {
    const res = await postChat(null, makeSampleBody("emu_no_token"));
    assertEq(res.status, 401, "aiChatStream missing token status");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 2a: Invalid token on GET /aiAccess -> 401", async () => {
    const res = await getAccess("not-a-valid-firebase-jwt");
    assertEq(res.status, 401, "aiAccess invalid token status");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 2b: Invalid/expired token on POST /aiChatStream -> 401", async () => {
    // Syntactically shaped JWT with expired payload and bogus signature.
    const expiredLike =
      "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJleHAiOjE1MDAwMDAwMDB9.invalid_signature";
    const res = await postChat(expiredLike, makeSampleBody("emu_expired_token"));
    assertEq(res.status, 401, "aiChatStream expired/invalid token status");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 3a: Non-admin Google account on GET /aiAccess -> 403", async () => {
    const res = await getAccess(nonAdminGoogle.idToken);
    const data = await res.json();
    assertEq(res.status, 403, "aiAccess non-admin status");
    assertEq(data.authorized, false, "authorized flag");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 3b: Non-admin Google account on POST /aiChatStream -> 403", async () => {
    const res = await postChat(nonAdminGoogle.idToken, makeSampleBody("emu_non_admin"));
    assertEq(res.status, 403, "aiChatStream non-admin status");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 4a: Email/Password account on GET /aiAccess -> 403", async () => {
    const res = await getAccess(emailUser.idToken);
    const data = await res.json();
    assertEq(res.status, 403, "aiAccess email user status");
    assertEq(data.authorized, false, "authorized flag");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 4b: Email/Password account on POST /aiChatStream -> 403", async () => {
    const res = await postChat(emailUser.idToken, makeSampleBody("emu_email_user"));
    assertEq(res.status, 403, "aiChatStream email user status");
    return `HTTP ${res.status}`;
  });

  await runCase("Positive control: Fake admin Google account on GET /aiAccess -> 200", async () => {
    const res = await getAccess(adminUser.idToken);
    const data = await res.json();
    assertEq(res.status, 200, "aiAccess admin status");
    assertEq(data.authorized, true, "authorized flag");
    return `HTTP ${res.status}`;
  });

  await runCase("Case 6: Missing/placeholder GEMINI_API_KEY on POST /aiChatStream -> 503", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_missing_key"));
    assertEq(res.status, 503, "aiChatStream missing key status");
    return `HTTP ${res.status}`;
  });

  // Firestore Security Rules check: ai_internal/** must reject direct client access (even for fake admin!).
  await runCase("Rules 1: Unauthenticated direct read of ai_internal/config -> 403", async () => {
    const res = await fetch(`${FIRESTORE_DOCS_BASE}/ai_internal/config`);
    assertEq(res.status, 403, "unauth read ai_internal/config");
    return `HTTP ${res.status}`;
  });

  await runCase("Rules 2: Fake admin direct read of ai_internal/admin_sessions/sessions/s1 -> 403", async () => {
    const res = await fetch(`${FIRESTORE_DOCS_BASE}/ai_internal/admin_sessions/sessions/s1`, {
      headers: { Authorization: `Bearer ${adminUser.idToken}` }
    });
    assertEq(res.status, 403, "admin direct read ai_internal session");
    return `HTTP ${res.status}`;
  });

  await runCase("Rules 3: Fake admin direct write to ai_internal/usage/daily/test -> 403", async () => {
    const res = await fetch(`${FIRESTORE_DOCS_BASE}/ai_internal/usage/daily/test`, {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${adminUser.idToken}`
      },
      body: JSON.stringify({ fields: { requestCount: { integerValue: "0" } } })
    });
    assertEq(res.status, 403, "admin direct write ai_internal usage");
    return `HTTP ${res.status}`;
  });
}

async function runQuotasSuite() {
  const adminUser = await signInFakeGoogleUser(
    FAKE_ADMIN_UID,
    "fake-admin@example.test",
    "Fake Admin",
    FAKE_ADMIN_UID
  );
  const today = utcDayKey();

  // Case 7: Daily request quota exceeded (100/100) -> 429 before any upstream call.
  await clearEmulatorFirestore();
  await setEmulatorDoc(`ai_internal/usage/daily/${today}`, {
    requestCount: { integerValue: "100" },
    reservedAndUsedTokens: { integerValue: "0" }
  });
  await runCase("Case 7: Daily request quota exceeded -> 429", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_quota_daily"));
    const data = await res.json();
    assertEq(res.status, 429, "daily quota status");
    if (!String(data.error || "").toLowerCase().includes("daily")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    return `HTTP ${res.status}: ${data.error}`;
  });

  // Case 8: Burst quota exceeded (10/10 in current minute window) -> 429 before any upstream call.
  await clearEmulatorFirestore();
  await setEmulatorDoc("ai_internal/usage/runtime/state", {
    minuteWindowStartMs: { integerValue: String(Date.now()) },
    minuteRequestCount: { integerValue: "10" },
    activeStreamUntilMs: { integerValue: "0" },
    activeStreamLockId: { stringValue: "" }
  });
  await runCase("Case 8: Burst quota exceeded -> 429", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_quota_burst"));
    const data = await res.json();
    assertEq(res.status, 429, "burst quota status");
    if (!String(data.error || "").toLowerCase().includes("rate limit")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    return `HTTP ${res.status}: ${data.error}`;
  });

  // Case 9: Concurrent stream lock active -> 429 before any upstream call.
  await clearEmulatorFirestore();
  await setEmulatorDoc("ai_internal/usage/runtime/state", {
    minuteWindowStartMs: { integerValue: String(Date.now()) },
    minuteRequestCount: { integerValue: "1" },
    activeStreamUntilMs: { integerValue: String(Date.now() + 60_000) },
    activeStreamLockId: { stringValue: "synthetic-active-lock" }
  });
  await runCase("Case 9: Concurrent stream restriction -> 429", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_quota_concurrent"));
    const data = await res.json();
    assertEq(res.status, 429, "concurrent stream status");
    if (!String(data.error || "").toLowerCase().includes("in progress")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    return `HTTP ${res.status}: ${data.error}`;
  });
}

async function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function sessionsRequest(method, token, query = "") {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  const suffix = query ? `?${query}` : "";
  return fetch(`${FUNCTIONS_BASE}/aiSessions${suffix}`, { method, headers });
}

async function getEmulatorDocRaw(relativePath) {
  return fetch(`${FIRESTORE_DOCS_BASE}/${relativePath}`, {
    method: "GET",
    headers: { Authorization: "Bearer owner" }
  });
}

async function runExtendedSuite() {
  // Enforce that firebase-admin inside this process targets local emulators only.
  if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
    throw new Error("Extended suite requires FIRESTORE_EMULATOR_HOST and FIREBASE_AUTH_EMULATOR_HOST.");
  }

  const { getApps, initializeApp } = await import("firebase-admin/app");
  const { getFirestore } = await import("firebase-admin/firestore");
  const { getAuth } = await import("firebase-admin/auth");
  const {
    LIMITS,
    estimateInputTokens,
    reserveRequestQuota,
    releaseAndReconcileQuota
  } = await import("../lib/limits.js");
  const {
    ADMIN_UID_PLACEHOLDER,
    GEMINI_API_KEY_PLACEHOLDER,
    isUnconfiguredSecret,
    verifyAppCheckToken,
    verifyAdminRequest
  } = await import("../lib/auth.js");

  if (getApps().length === 0) {
    initializeApp({ projectId: PROJECT_ID });
  }
  const { EventEmitter } = await import("node:events");
  const http = await import("node:http");
  const {
    ALLOWED_GEMINI_MODELS,
    DEFAULT_GEMINI_MODEL,
    UPSTREAM_FETCH_TIMEOUT_MS,
    checkAiKillSwitch,
    createStreamAbortGuard,
    createUpstreamSseParser,
    readSecretOrEnv,
    resolveGeminiModel,
    resolveQuotaSettlement
  } = await import("../lib/index.js");
  const db = getFirestore();
  const adminAuth = getAuth();

  const adminUser = await signInFakeGoogleUser(
    FAKE_ADMIN_UID,
    "fake-admin@example.test",
    "Fake Admin",
    FAKE_ADMIN_UID
  );
  const nonAdminGoogle = await signInFakeGoogleUser(
    FAKE_NON_ADMIN_SUB,
    "fake-user@example.test",
    "Fake Google User"
  );
  const emailUser = await signUpFakeEmailUser(
    "fake-email-user-ext@example.test",
    "SyntheticPass!234"
  );

  assertEq(adminUser.uid, FAKE_ADMIN_UID, "synthetic admin UID match");
  const today = utcDayKey();
  const dailyPath = `ai_internal/usage/daily/${today}`;

  // ---------------------------------------------------------------------------
  // 1. Daily token budget (150,000), remaining-budget rejection, atomicity, fail-closed
  // ---------------------------------------------------------------------------
  await clearEmulatorFirestore();
  await setEmulatorDoc(dailyPath, {
    requestCount: { integerValue: "0" },
    reservedAndUsedTokens: { integerValue: String(LIMITS.DAILY_TOKEN_LIMIT) }
  });
  await runCase("Token 1a: HTTP /aiChatStream rejects at exact 150,000 token cap -> 429", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_tok_cap"));
    const data = await res.json();
    assertEq(res.status, 429, "exact token cap status");
    if (!String(data.error || "").toLowerCase().includes("token budget")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 0, "requestCount unchanged");
    assertEq(snap.data()?.reservedAndUsedTokens, LIMITS.DAILY_TOKEN_LIMIT, "token counter unchanged");
    return `HTTP ${res.status}: ${data.error}`;
  });

  await clearEmulatorFirestore();
  await setEmulatorDoc(dailyPath, {
    requestCount: { integerValue: "0" },
    reservedAndUsedTokens: { integerValue: "148000" }
  });
  await runCase("Token 1b: HTTP /aiChatStream rejects when remaining budget < reservation -> 429", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_tok_partial"));
    const data = await res.json();
    assertEq(res.status, 429, "partial token budget status");
    if (!String(data.error || "").toLowerCase().includes("token budget")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 0, "requestCount unchanged");
    assertEq(snap.data()?.reservedAndUsedTokens, 148000, "token counter unchanged");
    return `HTTP ${res.status}: ${data.error}`;
  });

  await clearEmulatorFirestore();
  await setEmulatorDoc(dailyPath, {
    requestCount: { integerValue: "0" },
    reservedAndUsedTokens: { integerValue: "148500" }
  });
  await runCase("Token 1c: reserveRequestQuota rejects 148,500 + (100 + 2,048) > 150,000 -> 429", async () => {
    const result = await reserveRequestQuota(db, 100, "lock-over-budget");
    assertEq(result.ok, false, "should reject");
    assertEq(result.httpStatus, 429, "status 429");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 0, "requestCount unchanged");
    assertEq(snap.data()?.reservedAndUsedTokens, 148500, "token counter unchanged");
    return `ok=false, httpStatus=${result.httpStatus}: ${result.publicMessage}`;
  });

  await clearEmulatorFirestore();
  await setEmulatorDoc(dailyPath, {
    requestCount: { integerValue: "0" },
    reservedAndUsedTokens: { integerValue: "147500" }
  });
  let savedReservation = null;
  await runCase("Token 1d: reserveRequestQuota accepts 147,500 + (100 + 2,048) <= 150,000", async () => {
    const result = await reserveRequestQuota(db, 100, "lock-fit-budget");
    assertEq(result.ok, true, "should succeed");
    savedReservation = result.reservation;
    assertEq(savedReservation.reservedTokens, 100 + LIMITS.MAX_OUTPUT_TOKENS, "reserved tokens");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 1, "requestCount incremented");
    assertEq(snap.data()?.reservedAndUsedTokens, 147500 + 2148, "tokens reserved atomically");
    return `reserved=${savedReservation.reservedTokens}, total=${snap.data()?.reservedAndUsedTokens}`;
  });

  await runCase("Token 1e: releaseAndReconcileQuota unlocks and reconciles actual usage", async () => {
    if (!savedReservation) throw new Error("No reservation from Token 1d");
    await releaseAndReconcileQuota(db, savedReservation, 320, false);
    const dailySnap = await db.doc(dailyPath).get();
    const runtimeSnap = await db.doc("ai_internal/usage/runtime/state").get();
    assertEq(dailySnap.data()?.requestCount, 1, "requestCount kept");
    assertEq(dailySnap.data()?.reservedAndUsedTokens, 147500 + 320, "reconciled to actual 320 tokens");
    assertEq(runtimeSnap.data()?.activeStreamUntilMs, 0, "stream lock released");
    return `reconciledTotal=${dailySnap.data()?.reservedAndUsedTokens}, lockUntil=${runtimeSnap.data()?.activeStreamUntilMs}`;
  });

  await clearEmulatorFirestore();
  await setEmulatorDoc(dailyPath, {
    requestCount: { integerValue: "0" },
    reservedAndUsedTokens: { integerValue: "146000" }
  });
  await runCase("Token 1f: Concurrent reserveRequestQuota is atomic (1 succeeds, 4 rejected)", async () => {
    const attempts = await Promise.all([
      reserveRequestQuota(db, 100, "race-1"),
      reserveRequestQuota(db, 100, "race-2"),
      reserveRequestQuota(db, 100, "race-3"),
      reserveRequestQuota(db, 100, "race-4"),
      reserveRequestQuota(db, 100, "race-5")
    ]);
    const okCount = attempts.filter((a) => a.ok).length;
    const rejCount = attempts.filter((a) => !a.ok && a.httpStatus === 429).length;
    assertEq(okCount, 1, "exactly one winner");
    assertEq(rejCount, 4, "four 429 rejections");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 1, "requestCount strictly 1");
    assertEq(snap.data()?.reservedAndUsedTokens, 146000 + 2148, "no double-counting");
    return `succeeded=${okCount}, rejected429=${rejCount}, total=${snap.data()?.reservedAndUsedTokens}`;
  });

  await runCase("Token 1g: reserveRequestQuota fails closed (503) on Firestore error", async () => {
    const brokenDb = {
      collection() {
        return {
          doc() {
            return {
              collection() {
                return { doc() { return {}; } };
              }
            };
          }
        };
      },
      async runTransaction() {
        throw new Error("Simulated Firestore outage");
      }
    };
    const result = await reserveRequestQuota(brokenDb, 50, "lock-err");
    assertEq(result.ok, false, "must fail closed");
    assertEq(result.httpStatus, 503, "503 on quota verification failure");
    return `ok=false, httpStatus=${result.httpStatus}: ${result.publicMessage}`;
  });

  // 1b. Corrupted quota counters must fail closed (HTTP 503) and NEVER be auto-reset.
  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: 0,
    reservedAndUsedTokens: Number.NaN
  });
  await runCase("Corrupt 1h: NaN token counter fails closed (503) on HTTP & direct call without reset", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_nan_tok"));
    assertEq(httpRes.status, 503, "HTTP status on NaN token counter");
    const directRes = await reserveRequestQuota(db, 100, "lock-nan-tok");
    assertEq(directRes.ok, false, "direct must reject");
    assertEq(directRes.httpStatus, 503, "direct 503");
    const snap = await db.doc(dailyPath).get();
    assertEq(Number.isNaN(snap.data()?.reservedAndUsedTokens), true, "NaN preserved (not reset)");
    return `HTTP=${httpRes.status}, direct=${directRes.httpStatus}, preservedNaN=true`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: 0,
    reservedAndUsedTokens: Number.POSITIVE_INFINITY
  });
  await runCase("Corrupt 1i: Infinity token counter fails closed (503) without reset", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_inf_tok"));
    assertEq(httpRes.status, 503, "HTTP status on Infinity token counter");
    const directRes = await reserveRequestQuota(db, 100, "lock-inf-tok");
    assertEq(directRes.ok, false, "direct must reject");
    assertEq(directRes.httpStatus, 503, "direct 503");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.reservedAndUsedTokens, Number.POSITIVE_INFINITY, "Infinity preserved");
    return `HTTP=${httpRes.status}, direct=${directRes.httpStatus}, preservedInf=true`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: 0,
    reservedAndUsedTokens: "50"
  });
  await runCase("Corrupt 1j: String-valued token counter fails closed (503) without reset", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_str_tok"));
    assertEq(httpRes.status, 503, "HTTP status on string token counter");
    const directRes = await reserveRequestQuota(db, 100, "lock-str-tok");
    assertEq(directRes.ok, false, "direct must reject");
    assertEq(directRes.httpStatus, 503, "direct 503");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.reservedAndUsedTokens, "50", "string value preserved");
    return `HTTP=${httpRes.status}, direct=${directRes.httpStatus}, preserved="50"`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: Number.NaN,
    reservedAndUsedTokens: 0
  });
  await runCase("Corrupt 1k: NaN request counter fails closed (503) without reset", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_nan_req"));
    assertEq(httpRes.status, 503, "HTTP status on NaN request counter");
    const directRes = await reserveRequestQuota(db, 100, "lock-nan-req");
    assertEq(directRes.ok, false, "direct must reject");
    assertEq(directRes.httpStatus, 503, "direct 503");
    const snap = await db.doc(dailyPath).get();
    assertEq(Number.isNaN(snap.data()?.requestCount), true, "NaN preserved (not reset)");
    return `HTTP=${httpRes.status}, direct=${directRes.httpStatus}, preservedNaN=true`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: -1,
    reservedAndUsedTokens: -100
  });
  await runCase("Corrupt 1l: Negative counters fail closed (503) without reset", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_neg"));
    assertEq(httpRes.status, 503, "HTTP status on negative counters");
    const directRes = await reserveRequestQuota(db, 100, "lock-neg");
    assertEq(directRes.ok, false, "direct must reject");
    assertEq(directRes.httpStatus, 503, "direct 503");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, -1, "negative requestCount preserved");
    assertEq(snap.data()?.reservedAndUsedTokens, -100, "negative token counter preserved");
    return `HTTP=${httpRes.status}, direct=${directRes.httpStatus}, preserved=(-1,-100)`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    updatedAtMs: 1_700_000_000_000
  });
  await runCase("Corrupt 1m: Existing daily doc with missing counter fields fails closed (503)", async () => {
    const httpRes = await postChat(adminUser.idToken, makeSampleBody("emu_corrupt_missing_both"));
    assertEq(httpRes.status, 503, "HTTP status on missing both fields");

    await db.doc(dailyPath).set({ requestCount: 0 });
    const missingTokensRes = await reserveRequestQuota(db, 100, "lock-missing-tok");
    assertEq(missingTokensRes.ok, false, "missing tokens must reject");
    assertEq(missingTokensRes.httpStatus, 503, "missing tokens 503");
    const snap1 = await db.doc(dailyPath).get();
    assertEq("reservedAndUsedTokens" in (snap1.data() ?? {}), false, "missing token field not auto-filled");

    await db.doc(dailyPath).set({ reservedAndUsedTokens: 0 });
    const missingReqRes = await reserveRequestQuota(db, 100, "lock-missing-req");
    assertEq(missingReqRes.ok, false, "missing requestCount must reject");
    assertEq(missingReqRes.httpStatus, 503, "missing requestCount 503");
    const snap2 = await db.doc(dailyPath).get();
    assertEq("requestCount" in (snap2.data() ?? {}), false, "missing requestCount not auto-filled");
    return `missingBothHTTP=${httpRes.status}, missingTok=${missingTokensRes.httpStatus}, missingReq=${missingReqRes.httpStatus}`;
  });

  await clearEmulatorFirestore();
  await db.doc(dailyPath).set({
    requestCount: 5,
    reservedAndUsedTokens: 10_000
  });
  await runCase("Corrupt 1n: Normal valid counters still approve and increment atomically", async () => {
    const res = await reserveRequestQuota(db, 100, "lock-valid");
    assertEq(res.ok, true, "valid counters should succeed");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 6, "requestCount incremented to 6");
    assertEq(snap.data()?.reservedAndUsedTokens, 10_000 + 2148, "tokens incremented accurately");
    await releaseAndReconcileQuota(db, res.reservation, 250, false);
    const after = await db.doc(dailyPath).get();
    assertEq(after.data()?.reservedAndUsedTokens, 10_250, "reconciled accurately");
    return `approved=true, req=6, reserved=12148, reconciled=10250`;
  });

  // Also confirm a brand-new UTC day (no doc yet) initializes normally to 1 / reservedTokens.
  await clearEmulatorFirestore();
  await runCase("Corrupt 1o: Missing daily doc (new UTC day) initializes normally", async () => {
    const res = await reserveRequestQuota(db, 100, "lock-new-day");
    assertEq(res.ok, true, "new day should succeed");
    const snap = await db.doc(dailyPath).get();
    assertEq(snap.data()?.requestCount, 1, "initialized requestCount=1");
    assertEq(snap.data()?.reservedAndUsedTokens, 2148, "initialized tokens=2148");
    return `initialized=true, req=1, reserved=2148`;
  });

  // ---------------------------------------------------------------------------
  // 2. AI session endpoints (/aiSessions)
  // ---------------------------------------------------------------------------
  await clearEmulatorFirestore();
  await runCase("Sessions 2a: POST /aiSessions -> 405 (no standalone create endpoint)", async () => {
    const res = await sessionsRequest("POST", adminUser.idToken);
    assertEq(res.status, 405, "POST /aiSessions status");
    return `HTTP ${res.status}`;
  });

  // Seed two synthetic sessions and three messages directly in Firestore Emulator.
  const t1 = 1_700_000_001_000;
  const t2 = 1_700_000_002_000;
  const t3 = 1_700_000_003_000;
  await db.doc("ai_internal/admin_sessions/sessions/s_old").set({
    title: "Old Session",
    createdAtMs: t1 - 5000,
    updatedAtMs: t1 - 1000,
    messageCount: 0
  });
  await db.doc("ai_internal/admin_sessions/sessions/s_new").set({
    title: "New Session",
    createdAtMs: t1,
    updatedAtMs: t3,
    messageCount: 3
  });
  await db.doc("ai_internal/admin_sessions/sessions/s_new/messages/m1").set({
    role: "user",
    content: "First message",
    createdAtMs: t1
  });
  await db.doc("ai_internal/admin_sessions/sessions/s_new/messages/m2").set({
    role: "model",
    content: "Second message",
    createdAtMs: t2
  });
  await db.doc("ai_internal/admin_sessions/sessions/s_new/messages/m3").set({
    role: "user",
    content: "Third message",
    createdAtMs: t3
  });

  await runCase("Sessions 2b: Admin GET /aiSessions lists sessions newest-first -> 200", async () => {
    const res = await sessionsRequest("GET", adminUser.idToken);
    const data = await res.json();
    assertEq(res.status, 200, "list sessions status");
    assertEq(data.sessions.length, 2, "session count");
    assertEq(data.sessions[0].id, "s_new", "newest first");
    assertEq(data.sessions[1].id, "s_old", "older second");
    return `HTTP ${res.status}, ids=${data.sessions.map((s) => s.id).join(",")}`;
  });

  await runCase("Sessions 2c: Admin GET /aiSessions?sessionId=s_new returns chronological messages", async () => {
    const res = await sessionsRequest("GET", adminUser.idToken, "sessionId=s_new");
    const data = await res.json();
    assertEq(res.status, 200, "messages status");
    assertEq(data.messages.length, 3, "message count");
    assertEq(data.messages[0].content, "First message", "msg 1");
    assertEq(data.messages[1].content, "Second message", "msg 2");
    assertEq(data.messages[2].content, "Third message", "msg 3");
    return `HTTP ${res.status}, count=${data.messages.length}`;
  });

  await runCase("Sessions 2d: Admin GET /aiSessions pagination with beforeMs works", async () => {
    const res = await sessionsRequest("GET", adminUser.idToken, `sessionId=s_new&beforeMs=${t3}`);
    const data = await res.json();
    assertEq(res.status, 200, "paginated status");
    assertEq(data.messages.length, 2, "paginated count");
    assertEq(data.messages[1].content, "Second message", "stops before t3");
    return `HTTP ${res.status}, count=${data.messages.length}`;
  });

  await runCase("Sessions 2e: Admin GET /aiSessions invalid sessionId -> 400", async () => {
    const res = await sessionsRequest("GET", adminUser.idToken, "sessionId=..%2Fbad");
    assertEq(res.status, 400, "invalid sessionId status");
    return `HTTP ${res.status}`;
  });

  await runCase("Sessions 2f: Unauthorized GET/DELETE /aiSessions blocked (401/403) without deleting", async () => {
    const rUnauthGet = await sessionsRequest("GET", null);
    const rUnauthDel = await sessionsRequest("DELETE", null, "sessionId=s_new");
    const rNonAdminGet = await sessionsRequest("GET", nonAdminGoogle.idToken);
    const rNonAdminMsgs = await sessionsRequest("GET", nonAdminGoogle.idToken, "sessionId=s_new");
    const rNonAdminDel = await sessionsRequest("DELETE", nonAdminGoogle.idToken, "sessionId=s_new");
    const rEmailGet = await sessionsRequest("GET", emailUser.idToken);
    const rEmailDel = await sessionsRequest("DELETE", emailUser.idToken, "sessionId=s_new");

    assertEq(rUnauthGet.status, 401, "unauth GET");
    assertEq(rUnauthDel.status, 401, "unauth DELETE");
    assertEq(rNonAdminGet.status, 403, "non-admin GET");
    assertEq(rNonAdminMsgs.status, 403, "non-admin msgs GET");
    assertEq(rNonAdminDel.status, 403, "non-admin DELETE");
    assertEq(rEmailGet.status, 403, "email GET");
    assertEq(rEmailDel.status, 403, "email DELETE");

    const stillExists = await db.doc("ai_internal/admin_sessions/sessions/s_new").get();
    assertEq(stillExists.exists, true, "session must still exist");
    return "unauth=401, nonAdminGoogle=403, emailUser=403, session intact";
  });

  await runCase("Sessions 2g: Admin DELETE /aiSessions invalid sessionId -> 400", async () => {
    const res = await sessionsRequest("DELETE", adminUser.idToken, "sessionId=..%2Fbad");
    assertEq(res.status, 400, "invalid delete sessionId status");
    return `HTTP ${res.status}`;
  });

  await runCase("Sessions 2h: Admin DELETE /aiSessions?sessionId=s_new deletes session and messages", async () => {
    const res = await sessionsRequest("DELETE", adminUser.idToken, "sessionId=s_new");
    const data = await res.json();
    assertEq(res.status, 200, "delete status");
    assertEq(data.deleted, true, "deleted flag");

    const docSnap = await db.doc("ai_internal/admin_sessions/sessions/s_new").get();
    const msgsSnap = await db.collection("ai_internal/admin_sessions/sessions/s_new/messages").get();
    assertEq(docSnap.exists, false, "session doc deleted");
    assertEq(msgsSnap.empty, true, "messages deleted");

    const listRes = await sessionsRequest("GET", adminUser.idToken);
    const listData = await listRes.json();
    assertEq(listData.sessions.length, 1, "only s_old remains");
    assertEq(listData.sessions[0].id, "s_old", "remaining session is s_old");
    return `HTTP ${res.status}, docExists=false, msgsEmpty=true`;
  });

  // ---------------------------------------------------------------------------
  // 3. Emergency kill switch (ai_internal/config enabled = false)
  // ---------------------------------------------------------------------------
  await clearEmulatorFirestore();
  await setEmulatorDoc("ai_internal/config", {
    enabled: { booleanValue: false }
  });
  await runCase("KillSwitch 3a: POST /aiChatStream rejected when enabled=false -> 503", async () => {
    const res = await postChat(adminUser.idToken, makeSampleBody("emu_kill_switch"));
    const data = await res.json();
    assertEq(res.status, 503, "kill switch status");
    if (!String(data.error || "").toLowerCase().includes("paused")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(data)}`);
    }
    const rawCheck = await getEmulatorDocRaw("ai_internal/admin_sessions/sessions/emu_kill_switch");
    assertEq(rawCheck.status, 404, "no session created while paused");
    return `HTTP ${res.status}: ${data.error}`;
  });

  await runCase("KillSwitch 3b: GET /aiAccess still returns 200 while paused", async () => {
    const res = await getAccess(adminUser.idToken);
    const data = await res.json();
    assertEq(res.status, 200, "aiAccess status while paused");
    assertEq(data.authorized, true, "authorized flag");
    return `HTTP ${res.status}`;
  });

  await runCase("KillSwitch 3c: Existing /users/{uid}/backups/latest backup rules unaffected", async () => {
    const backupUrl = `${FIRESTORE_DOCS_BASE}/users/${nonAdminGoogle.uid}/backups/latest`;
    const nowIso = new Date().toISOString();
    const writeRes = await fetch(backupUrl, {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${nonAdminGoogle.idToken}`
      },
      body: JSON.stringify({
        fields: {
          data: { stringValue: "{\"habits\":[]}" },
          createdAt: { timestampValue: nowIso },
          updatedAt: { timestampValue: nowIso },
          version: { integerValue: "1" }
        }
      })
    });
    assertEq(writeRes.status, 200, "owner backup write");

    const readRes = await fetch(backupUrl, {
      headers: { Authorization: `Bearer ${nonAdminGoogle.idToken}` }
    });
    assertEq(readRes.status, 200, "owner backup read");

    const crossRes = await fetch(backupUrl, {
      headers: { Authorization: `Bearer ${emailUser.idToken}` }
    });
    assertEq(crossRes.status, 403, "cross-user backup read blocked");
    return `ownerWrite=${writeRes.status}, ownerRead=${readRes.status}, crossUser=${crossRes.status}`;
  });

  await runCase("KillSwitch 3d: Auth and admin authorization still enforced when enabled=false", async () => {
    const rUnauth = await postChat(null, makeSampleBody("emu_ks_unauth"));
    const rNonAdmin = await postChat(nonAdminGoogle.idToken, makeSampleBody("emu_ks_nonadmin"));
    const rEmail = await postChat(emailUser.idToken, makeSampleBody("emu_ks_email"));
    assertEq(rUnauth.status, 401, "unauthenticated while paused");
    assertEq(rNonAdmin.status, 403, "non-admin Google while paused");
    assertEq(rEmail.status, 403, "email/password while paused");
    return `unauth=${rUnauth.status}, nonAdmin=${rNonAdmin.status}, email=${rEmail.status}`;
  });

  await runCase("KillSwitch 3e: Runs before body validation with zero session/quota/message writes", async () => {
    const invalidRes = await postChat(adminUser.idToken, { invalidField: 1 });
    const invalidData = await invalidRes.json();
    assertEq(invalidRes.status, 503, "invalid payload paused before 400 validation");
    if (!String(invalidData.error || "").toLowerCase().includes("paused")) {
      throw new Error(`Unexpected error message: ${JSON.stringify(invalidData)}`);
    }

    const dailyCheck = await getEmulatorDocRaw(dailyPath);
    const runtimeCheck = await getEmulatorDocRaw("ai_internal/usage/runtime/state");
    const sessionCheck = await getEmulatorDocRaw("ai_internal/admin_sessions/sessions/emu_kill_switch");
    assertEq(dailyCheck.status, 404, "daily quota doc untouched while paused");
    assertEq(runtimeCheck.status, 404, "runtime quota doc untouched while paused");
    assertEq(sessionCheck.status, 404, "session doc untouched while paused");
    return `invalidPayload=HTTP ${invalidRes.status}, daily=404, runtime=404, session=404`;
  });

  await runCase("KillSwitch 3f: Malformed ai_internal/config fails closed -> 503 without writes", async () => {
    const malformedDocs = [
      { label: "string enabled", fields: { enabled: { stringValue: "false" } } },
      { label: "int enabled", fields: { enabled: { integerValue: "0" } } },
      { label: "missing enabled", fields: { note: { stringValue: "missing-enabled" } } }
    ];
    const statuses = [];
    for (const sample of malformedDocs) {
      await setEmulatorDoc("ai_internal/config", sample.fields);
      const res = await postChat(adminUser.idToken, makeSampleBody("emu_ks_malformed"));
      const data = await res.json();
      assertEq(res.status, 503, `${sample.label} status`);
      if (!String(data.error || "").toLowerCase().includes("verify ai service status")) {
        throw new Error(`Unexpected malformed-config message for ${sample.label}: ${JSON.stringify(data)}`);
      }
      statuses.push(`${sample.label}=${res.status}`);
    }
    const dailyCheck = await getEmulatorDocRaw(dailyPath);
    const runtimeCheck = await getEmulatorDocRaw("ai_internal/usage/runtime/state");
    const sessionCheck = await getEmulatorDocRaw("ai_internal/admin_sessions/sessions/emu_ks_malformed");
    assertEq(dailyCheck.status, 404, "no daily doc on malformed config");
    assertEq(runtimeCheck.status, 404, "no runtime doc on malformed config");
    assertEq(sessionCheck.status, 404, "no session doc on malformed config");
    return statuses.join(", ");
  });

  await runCase("KillSwitch 3g: checkAiKillSwitch handles unreadable, enabled, disabled, and missing docs", async () => {
    const makeStubFirestore = (getImpl) => ({
      collection: () => ({
        doc: () => ({
          get: getImpl
        })
      })
    });

    const unreadable = await checkAiKillSwitch(
      makeStubFirestore(async () => {
        throw new Error("simulated firestore outage");
      })
    );
    assertEq(unreadable.ok, false, "unreadable fails closed");
    if (!unreadable.ok) {
      assertEq(unreadable.httpStatus, 503, "unreadable httpStatus");
    }

    const enabled = await checkAiKillSwitch(
      makeStubFirestore(async () => ({ exists: true, data: () => ({ enabled: true }) }))
    );
    assertEq(enabled.ok, true, "explicit enabled=true allowed");

    const disabled = await checkAiKillSwitch(
      makeStubFirestore(async () => ({ exists: true, data: () => ({ enabled: false }) }))
    );
    assertEq(disabled.ok, false, "explicit enabled=false blocked");
    if (!disabled.ok) {
      assertEq(disabled.httpStatus, 503, "disabled httpStatus");
    }

    const missing = await checkAiKillSwitch(
      makeStubFirestore(async () => ({ exists: false, data: () => undefined }))
    );
    assertEq(missing.ok, true, "missing doc preserves optional semantics");

    const malformed = await checkAiKillSwitch(
      makeStubFirestore(async () => ({ exists: true, data: () => ({ enabled: "yes" }) }))
    );
    assertEq(malformed.ok, false, "malformed enabled fails closed");
    if (!malformed.ok) {
      assertEq(malformed.httpStatus, 503, "malformed httpStatus");
    }

    return "unreadable=503, disabled=503, malformed=503, enabled=ok, missing=ok";
  });

  // ---------------------------------------------------------------------------
  // 4. Revoked Firebase ID tokens (checkRevoked = true)
  // ---------------------------------------------------------------------------
  await clearEmulatorFirestore();
  await runCase("Revoked 4a: Fresh fake admin token accepted before revocation -> 200", async () => {
    const res = await getAccess(adminUser.idToken);
    assertEq(res.status, 200, "pre-revoke aiAccess");
    return `HTTP ${res.status}`;
  });

  // Wait >1s so tokensValidAfterTime (second precision) is strictly > token.iat.
  await sleep(1500);
  await adminAuth.revokeRefreshTokens(adminUser.uid);

  await runCase("Revoked 4b: Revoked token rejected on /aiAccess, /aiSessions, /aiChatStream -> 401", async () => {
    const rAccess = await getAccess(adminUser.idToken);
    const rAccessData = await rAccess.json();
    const rSessions = await sessionsRequest("GET", adminUser.idToken);
    const rChat = await postChat(adminUser.idToken, makeSampleBody("emu_revoked"));
    assertEq(rAccess.status, 401, "revoked /aiAccess");
    assertEq(rAccessData.authorized, false, "revoked authorized=false");
    assertEq(rSessions.status, 401, "revoked /aiSessions");
    assertEq(rChat.status, 401, "revoked /aiChatStream");
    return `aiAccess=${rAccess.status}, aiSessions=${rSessions.status}, aiChatStream=${rChat.status}`;
  });

  await runCase("Revoked 4c: Newly issued token after revocation accepted again -> 200", async () => {
    await sleep(1100);
    const freshAdmin = await signInFakeGoogleUser(
      FAKE_ADMIN_UID,
      "fake-admin@example.test",
      "Fake Admin",
      FAKE_ADMIN_UID
    );
    const res = await getAccess(freshAdmin.idToken);
    const data = await res.json();
    assertEq(res.status, 200, "post-reauth aiAccess");
    assertEq(data.authorized, true, "post-reauth authorized=true");
    return `HTTP ${res.status}`;
  });

  // ---------------------------------------------------------------------------
  // 5. App Check helper inspection (production REQUIRE_APP_CHECK remains false)
  // ---------------------------------------------------------------------------
  await runCase("AppCheck 5a: verifyAppCheckToken rejects missing header when required -> 401", async () => {
    const res = await verifyAppCheckToken({ headers: {} }, true);
    assertEq(Boolean(res && !res.ok), true, "expected failure result");
    assertEq(res.httpStatus, 401, "status 401");
    assertEq(res.reason, "app_check_failed", "reason");
    return `httpStatus=${res.httpStatus}, reason=${res.reason}`;
  });

  await runCase("AppCheck 5b: verifyAppCheckToken rejects invalid token when required -> 401", async () => {
    const res = await verifyAppCheckToken({ headers: { "x-firebase-appcheck": "invalid-appcheck-jwt" } }, true);
    assertEq(Boolean(res && !res.ok), true, "expected failure result");
    assertEq(res.httpStatus, 401, "status 401");
    assertEq(res.reason, "app_check_failed", "reason");
    return `httpStatus=${res.httpStatus}, reason=${res.reason}`;
  });

  await runCase("AppCheck 5c: verifyAdminRequest with requireAppCheck=true blocks valid auth without header -> 401", async () => {
    const freshAdmin = await signInFakeGoogleUser(
      FAKE_ADMIN_UID,
      "fake-admin@example.test",
      "Fake Admin",
      FAKE_ADMIN_UID
    );
    const res = await verifyAdminRequest(
      { headers: { authorization: `Bearer ${freshAdmin.idToken}` } },
      { configuredAdminUid: FAKE_ADMIN_UID, requireAppCheck: true }
    );
    assertEq(res.ok, false, "should fail App Check before accepting token");
    assertEq(res.httpStatus, 401, "status 401");
    assertEq(res.reason, "app_check_failed", "reason");
    return `httpStatus=${res.httpStatus}, reason=${res.reason}`;
  });

  await runCase("AppCheck 5d: verifyAppCheckToken allows pass-through when requireAppCheck=false", async () => {
    const res = await verifyAppCheckToken({ headers: {} }, false);
    assertEq(res, null, "expected null when disabled");
    return "null (disabled, matching REQUIRE_APP_CHECK = false)";
  });

  // ---------------------------------------------------------------------------
  // 6. Secret validation (M1) & env fallback restriction (M2)
  // ---------------------------------------------------------------------------
  await runCase("Secret 6a (M1): isUnconfiguredSecret rejects placeholders, blank, and whitespace", async () => {
    const badValues = [
      undefined,
      "",
      "   ",
      "REPLACE_ME",
      "replace_me",
      "REPLACE_WITH_ANYTHING",
      "TODO",
      "todo",
      "CHANGEME",
      "changeme",
      "DUMMY",
      "dummy",
      "TEST",
      "YOUR_API_KEY",
      "your_secret_value",
      "<YOUR_KEY>",
      "<ADMIN_UID>"
    ];
    for (const val of badValues) {
      assertEq(
        isUnconfiguredSecret(val, GEMINI_API_KEY_PLACEHOLDER, "gemini_api_key"),
        true,
        `gemini rejected ${JSON.stringify(val)}`
      );
      assertEq(
        isUnconfiguredSecret(val, ADMIN_UID_PLACEHOLDER, "admin_uid"),
        true,
        `admin_uid rejected ${JSON.stringify(val)}`
      );
    }
    return `rejected=${badValues.length} placeholders for both secret kinds`;
  });

  await runCase("Secret 6b (M1): isUnconfiguredSecret rejects malformed Gemini keys & invalid UIDs", async () => {
    const badKeys = [
      "short",
      "1234567890123456789",
      "has space inside key 1234567890",
      "bad\"quote123456789012345",
      "key<with>brackets1234567890"
    ];
    for (const key of badKeys) {
      assertEq(isUnconfiguredSecret(key, GEMINI_API_KEY_PLACEHOLDER, "gemini_api_key"), true, `bad key ${key}`);
    }
    const badUids = [
      "uid with space",
      "uid/with/slash",
      "a".repeat(129)
    ];
    for (const uid of badUids) {
      assertEq(isUnconfiguredSecret(uid, ADMIN_UID_PLACEHOLDER, "admin_uid"), true, `bad uid len=${uid.length}`);
    }
    return `badKeys=${badKeys.length}, badUids=${badUids.length}`;
  });

  await runCase("Secret 6c (M1): isUnconfiguredSecret accepts valid-looking keys and varied valid UID lengths", async () => {
    assertEq(
      isUnconfiguredSecret("emulator-only-sample-key-0123456789", GEMINI_API_KEY_PLACEHOLDER, "gemini_api_key"),
      false,
      "valid synthetic key accepted"
    );
    const validUids = ["uid123", "fake-emu-admin-001", "A1b2C3d4E5f6G7h8I9j0K1l2M3n4"];
    for (const uid of validUids) {
      assertEq(isUnconfiguredSecret(uid, ADMIN_UID_PLACEHOLDER, "admin_uid"), false, `valid uid ${uid}`);
    }
    return `validKey=accepted, validUids=${validUids.length}`;
  });

  await runCase("Secret 6d (M2): readSecretOrEnv allows process.env fallback ONLY when FUNCTIONS_EMULATOR=true", async () => {
    const fakeSecret = { value: () => "from-secret-manager-value" };
    const emuVal = readSecretOrEnv(fakeSecret, "ADMIN_UID", {
      FUNCTIONS_EMULATOR: "true",
      ADMIN_UID: "from-local-emulator-env"
    });
    assertEq(emuVal, "from-local-emulator-env", "emulator env fallback allowed");
    return `emulator=${emuVal}`;
  });

  await runCase("Secret 6e (M2): Production env vars CANNOT override Secret Manager binding", async () => {
    const fakeSecret = { value: () => "from-secret-manager-value" };
    const prodUnset = readSecretOrEnv(fakeSecret, "ADMIN_UID", {
      ADMIN_UID: "plain-prod-env-override"
    });
    const prodFalse = readSecretOrEnv(fakeSecret, "ADMIN_UID", {
      FUNCTIONS_EMULATOR: "false",
      ADMIN_UID: "plain-prod-env-override"
    });
    assertEq(prodUnset, "from-secret-manager-value", "unset FUNCTIONS_EMULATOR uses Secret Manager");
    assertEq(prodFalse, "from-secret-manager-value", "false FUNCTIONS_EMULATOR uses Secret Manager");
    return "prodUnset=secretManager, prodFalse=secretManager";
  });

  await runCase("Secret 6f (M2): Missing production secret fails closed (undefined -> 503)", async () => {
    const throwingSecret = {
      value: () => {
        throw new Error("Secret unavailable");
      }
    };
    const blankSecret = { value: () => "   " };
    const valThrow = readSecretOrEnv(throwingSecret, "ADMIN_UID", {
      ADMIN_UID: "should-not-be-used-in-prod"
    });
    const valBlank = readSecretOrEnv(blankSecret, "ADMIN_UID", {
      ADMIN_UID: "should-not-be-used-in-prod"
    });
    assertEq(valThrow, undefined, "throwing secret returns undefined");
    assertEq(valBlank, undefined, "blank secret returns undefined");

    const authCheck = await verifyAdminRequest(
      { headers: { authorization: "Bearer ignored" } },
      { configuredAdminUid: valThrow }
    );
    assertEq(authCheck.ok, false, "verifyAdminRequest must fail closed");
    assertEq(authCheck.httpStatus, 503, "503 when secret missing");
    assertEq(authCheck.reason, "server_not_configured", "server_not_configured reason");
    return `throwing=undefined, blank=undefined, verifyAdminRequest=${authCheck.httpStatus}`;
  });

  // ---------------------------------------------------------------------------
  // 7. Streaming safety (M3): res.on("close"), 50s timeout, cleanup, lock recovery
  // ---------------------------------------------------------------------------
  await runCase("Stream 7a (M3): Normal completed stream & req body close do not abort", async () => {
    assertEq(UPSTREAM_FETCH_TIMEOUT_MS, 50_000, "configured timeout is 50,000 ms");
    const mockReq = new EventEmitter();
    const mockRes = new EventEmitter();
    mockRes.writableEnded = false;
    const guard = createStreamAbortGuard(mockRes, 2_000);

    // Request body completion must NOT abort legitimate streams.
    mockReq.emit("close");
    assertEq(guard.signal.aborted, false, "req close ignored");
    assertEq(guard.getAbortReason(), null, "reason stays null after req close");

    // Normal response end followed by close must NOT abort.
    mockRes.writableEnded = true;
    mockRes.emit("close");
    assertEq(guard.signal.aborted, false, "normal res end not aborted");
    assertEq(guard.getAbortReason(), null, "reason stays null after normal end");

    guard.cleanup();
    assertEq(mockRes.listenerCount("close"), 0, "close listener removed");
    return `timeoutMs=${UPSTREAM_FETCH_TIMEOUT_MS}, aborted=false, listeners=0`;
  });

  await runCase("Stream 7b (M3): Client disconnect before completion aborts with client_disconnect", async () => {
    const mockRes = new EventEmitter();
    mockRes.writableEnded = false;
    const guard = createStreamAbortGuard(mockRes, 5_000);

    mockRes.emit("close");
    assertEq(guard.signal.aborted, true, "signal aborted on early client close");
    assertEq(guard.getAbortReason(), "client_disconnect", "distinguished client_disconnect");

    guard.cleanup();
    assertEq(mockRes.listenerCount("close"), 0, "close listener cleaned up");
    return `aborted=true, reason=${guard.getAbortReason()}, listeners=0`;
  });

  await runCase("Stream 7c (M3): Upstream timeout aborts stalled loopback fetch with upstream_timeout", async () => {
    // Local loopback server that never completes its response (zero external network).
    const stalledServer = http.createServer((_req, res) => {
      res.writeHead(200, { "Content-Type": "text/event-stream" });
      res.write(": keep-alive\n\n");
      // Intentionally leave response open to trigger AbortController timeout.
    });
    await new Promise((resolve) => stalledServer.listen(0, "127.0.0.1", resolve));
    const addr = stalledServer.address();
    const localUrl = `http://127.0.0.1:${addr.port}/stalled`;

    const mockRes = new EventEmitter();
    mockRes.writableEnded = false;
    const guard = createStreamAbortGuard(mockRes, 80);

    let caughtAbort = false;
    try {
      const fetchRes = await fetch(localUrl, { signal: guard.signal });
      const reader = fetchRes.body.getReader();
      while (true) {
        const { done } = await reader.read();
        if (done) break;
      }
    } catch (err) {
      caughtAbort = err instanceof Error && err.name === "AbortError";
    } finally {
      guard.cleanup();
      stalledServer.closeAllConnections?.();
      await new Promise((resolve) => stalledServer.close(resolve));
    }

    assertEq(caughtAbort, true, "loopback fetch aborted with AbortError");
    assertEq(guard.signal.aborted, true, "signal aborted on timeout");
    assertEq(guard.getAbortReason(), "upstream_timeout", "distinguished upstream_timeout");
    assertEq(mockRes.listenerCount("close"), 0, "listener removed after timeout");
    return `caughtAbort=${caughtAbort}, reason=${guard.getAbortReason()}`;
  });

  await runCase("Stream 7d (M3): cleanup() clears timeout timer and close listener idempotently", async () => {
    const mockRes = new EventEmitter();
    mockRes.writableEnded = false;
    const guard = createStreamAbortGuard(mockRes, 60);

    guard.cleanup();
    guard.cleanup(); // idempotent second call
    assertEq(mockRes.listenerCount("close"), 0, "close listener removed");

    await sleep(120);
    assertEq(guard.signal.aborted, false, "cleared timer did not fire");
    assertEq(guard.getAbortReason(), null, "reason stayed null");
    return "timerCleared=true, listeners=0, idempotent=true";
  });

  await runCase("Stream 7e (M3): Stream lock releases after failure and recovers after TTL expiry", async () => {
    await clearEmulatorFirestore();
    const lock1 = await reserveRequestQuota(db, 100, "lock-m3-fail");
    assertEq(lock1.ok, true, "initial lock acquired");

    // Concurrent call blocked while active.
    const blocked = await reserveRequestQuota(db, 100, "lock-m3-blocked");
    assertEq(blocked.ok, false, "concurrent call blocked");
    assertEq(blocked.httpStatus, 429, "429 while locked");

    // Simulate `finally` after upstream timeout/abort (`actualTotalTokens = null, refund = false`).
    await releaseAndReconcileQuota(db, lock1.reservation, null, false);
    const runtimeAfterRelease = await db.doc("ai_internal/usage/runtime/state").get();
    assertEq(runtimeAfterRelease.data()?.activeStreamUntilMs, 0, "lock released immediately");

    // Next request succeeds after failure cleanup.
    const afterRelease = await reserveRequestQuota(db, 100, "lock-m3-after-release");
    assertEq(afterRelease.ok, true, "lock re-acquired after cleanup");
    assertEq(afterRelease.reservation.reservedTokens, 2148, "worst-case tokens retained on prior failure");

    // Simulate hard crash leaving an expired lock past STREAM_LOCK_TTL_MS.
    await db.doc("ai_internal/usage/runtime/state").set(
      {
        activeStreamUntilMs: Date.now() - 1_000,
        activeStreamLockId: "crashed-lock"
      },
      { merge: true }
    );
    const ttlRecovered = await reserveRequestQuota(db, 100, "lock-m3-ttl-recover");
    assertEq(ttlRecovered.ok, true, "recovered automatically after TTL expiry");
    await releaseAndReconcileQuota(db, ttlRecovered.reservation, 0, true);
    return "releasedOnFailure=true, ttlRecovered=true";
  });

  // ---------------------------------------------------------------------------
  // 8. Conservative token estimation (M4)
  // ---------------------------------------------------------------------------
  const assertSafeNonNegativeInt = (value, label) => {
    if (typeof value !== "number" || !Number.isFinite(value) || !Number.isSafeInteger(value) || value < 0) {
      throw new Error(`${label} returned unsafe/invalid token estimate: ${String(value)}`);
    }
  };

  await runCase("Estimate 8a (M4): Empty input returns safe base framing overhead", async () => {
    const emptyEst = estimateInputTokens("", [], "");
    assertSafeNonNegativeInt(emptyEst, "empty input");
    assertEq(emptyEst, 64, "base framing overhead for empty input");
    return `empty=${emptyEst}`;
  });

  await runCase("Estimate 8b (M4): Ordering English < denseCode < CJK < emoji and mixed between English/CJK", async () => {
    const english = "The quick brown fox jumps over the lazy dog while enjoying a calm sunny afternoon in the quiet park."; // 100 chars
    const denseCode = "function f(a,b){return (a[0]+b[1])*((a[2]-b[3])/(c?.d??1))===0?{ok:true,v:[1,2,3]}:{ok:false,e:42};}"; // 100 chars
    const cjk = "你好世界测试文本".repeat(12) + "你好世界"; // 100 CJK chars (300 UTF-8 bytes)
    const emojis = "😀🚀🔥✨".repeat(25); // 100 emojis (400 UTF-8 bytes)
    const mixed = "The quick brown fox jumps over the lazy dog again!".slice(0, 50) + "你好世界测试文本".repeat(6) + "你好"; // 50 ASCII + 50 CJK

    const estEnglish = estimateInputTokens("", [], english);
    const estCode = estimateInputTokens("", [], denseCode);
    const estCjk = estimateInputTokens("", [], cjk);
    const estEmoji = estimateInputTokens("", [], emojis);
    const estMixed = estimateInputTokens("", [], mixed);

    for (const [label, val] of [
      ["english", estEnglish],
      ["code", estCode],
      ["cjk", estCjk],
      ["emoji", estEmoji],
      ["mixed", estMixed]
    ]) {
      assertSafeNonNegativeInt(val, label);
    }

    if (!(estEnglish < estCode)) {
      throw new Error(`Expected dense code (${estCode}) > English (${estEnglish})`);
    }
    if (!(estCode < estCjk)) {
      throw new Error(`Expected CJK (${estCjk}) > dense code (${estCode})`);
    }
    if (!(estCjk < estEmoji)) {
      throw new Error(`Expected emoji (${estEmoji}) > CJK (${estCjk})`);
    }
    if (!(estEnglish < estMixed && estMixed < estCjk)) {
      throw new Error(`Expected English (${estEnglish}) < mixed (${estMixed}) < CJK (${estCjk})`);
    }

    // Confirm substantial safety improvement over legacy Math.ceil((chars + 64) / 3.5) for CJK & emoji.
    const legacyCjk = Math.ceil((cjk.length + 64) / 3.5);
    const legacyEmoji = Math.ceil((emojis.length + 64) / 3.5);
    if (!(estCjk > legacyCjk * 3 && estEmoji > legacyEmoji * 3)) {
      throw new Error(`Expected >3x legacy estimate for CJK (${estCjk} vs ${legacyCjk}) & emoji (${estEmoji} vs ${legacyEmoji})`);
    }

    return `english=${estEnglish}, code=${estCode}, mixed=${estMixed}, cjk=${estCjk}, emoji=${estEmoji}`;
  });

  await runCase("Estimate 8c (M4): Long conversation history scales conservatively with per-turn overhead", async () => {
    const history = Array.from({ length: LIMITS.MAX_HISTORY_MESSAGES }, (_, i) => ({
      role: i % 2 === 0 ? "user" : "model",
      content: i % 3 === 0 ? "你好世界测试代码{a:1};".repeat(20) : "Detailed planning note step 123.".repeat(12)
    }));
    const withoutHistory = estimateInputTokens("System prompt.", [], "Follow up question.");
    const withHistory = estimateInputTokens("System prompt.", history, "Follow up question.");
    assertSafeNonNegativeInt(withoutHistory, "withoutHistory");
    assertSafeNonNegativeInt(withHistory, "withHistory");
    if (!(withHistory > withoutHistory + LIMITS.MAX_HISTORY_MESSAGES * 16)) {
      throw new Error(`History overhead not applied properly: with=${withHistory}, without=${withoutHistory}`);
    }
    return `withoutHistory=${withoutHistory}, withHistory=${withHistory}`;
  });

  await runCase("Estimate 8d (M4): Very long input and extreme numeric boundaries stay finite safe integers", async () => {
    const hugeCjk = "漢".repeat(20_000);
    const estHuge = estimateInputTokens(hugeCjk, [], "🚀".repeat(5_000));
    assertSafeNonNegativeInt(estHuge, "huge Unicode prompt");

    const estNumeric = estimateInputTokens(1_000, [], 1_000);
    assertSafeNonNegativeInt(estNumeric, "numeric lengths");
    assertEq(estNumeric, 3064, "conservative numeric char count fallback (1.5 tok/char + 64)");

    const boundaryCases = [
      ["negative", estimateInputTokens(-100, [], -50)],
      ["NaN", estimateInputTokens(Number.NaN, [], 10)],
      ["posInfinity", estimateInputTokens(Number.POSITIVE_INFINITY, [], 0)],
      ["negInfinity", estimateInputTokens(Number.NEGATIVE_INFINITY, [], 0)],
      ["maxSafeInt", estimateInputTokens(Number.MAX_SAFE_INTEGER, [], Number.MAX_SAFE_INTEGER)]
    ];
    for (const [label, val] of boundaryCases) {
      assertSafeNonNegativeInt(val, label);
    }

    assertEq(boundaryCases[0][1], 64, "negative counts clamped to 0 plus overhead");
    assertEq(boundaryCases[1][1], Number.MAX_SAFE_INTEGER, "NaN fails closed to MAX_SAFE_INTEGER");
    assertEq(boundaryCases[4][1], Number.MAX_SAFE_INTEGER, "overflow clamped to MAX_SAFE_INTEGER");

    // Verify failing-closed behavior when an overflowing estimate hits reserveRequestQuota.
    await clearEmulatorFirestore();
    const blocked = await reserveRequestQuota(db, Number.MAX_SAFE_INTEGER, "lock-overflow-est");
    assertEq(blocked.ok, false, "overflow estimate must never approve");
    assertEq(blocked.httpStatus, 503, "overflow estimate fails closed 503");

    return `huge=${estHuge}, numeric=${estNumeric}, maxSafeBlocked=${blocked.httpStatus}`;
  });

  // ---------------------------------------------------------------------------
  // 9. Trailing SSE buffer handling (M8)
  // ---------------------------------------------------------------------------
  const encoder = new TextEncoder();
  const makeSseDataLine = (text, totalTokenCount = undefined) => {
    const payload = {
      candidates: [{ content: { parts: [{ text }] } }]
    };
    if (typeof totalTokenCount === "number") {
      payload.usageMetadata = { totalTokenCount };
    }
    return `data: ${JSON.stringify(payload)}`;
  };
  const drainChunks = (chunks) => {
    const parser = createUpstreamSseParser();
    const pushedTexts = [];
    let totalTokenCount = null;
    for (const chunk of chunks) {
      const res = parser.push(chunk);
      pushedTexts.push(...res.texts);
      if (res.totalTokenCount !== null) totalTokenCount = res.totalTokenCount;
    }
    const flushed = parser.flush();
    if (flushed.totalTokenCount !== null) totalTokenCount = flushed.totalTokenCount;
    const secondFlush = parser.flush();
    return {
      pushedTexts,
      flushedTexts: flushed.texts,
      allTexts: [...pushedTexts, ...flushed.texts],
      secondFlush,
      totalTokenCount
    };
  };

  await runCase("Sse 9a (M8): Final event ending with LF emitted once without duplicate flush", async () => {
    const raw = `${makeSseDataLine("hello lf", 12)}\n`;
    const r = drainChunks([encoder.encode(raw)]);
    assertEq(r.pushedTexts.join("|"), "hello lf", "emitted during push");
    assertEq(r.flushedTexts.length, 0, "no duplicate on flush");
    assertEq(r.secondFlush.texts.length, 0, "idempotent second flush");
    assertEq(r.totalTokenCount, 12, "usageMetadata captured");
    return `pushed=${r.pushedTexts.length}, flushed=${r.flushedTexts.length}, tokens=${r.totalTokenCount}`;
  });

  await runCase("Sse 9b (M8): Final event ending with CRLF, split CRLF, and bare CR handled safely", async () => {
    const crlf = `${makeSseDataLine("one crlf", 10)}\r\n${makeSseDataLine("two crlf", 20)}\r\n`;
    const r1 = drainChunks([encoder.encode(crlf)]);
    assertEq(r1.pushedTexts.join("|"), "one crlf|two crlf", "CRLF push");
    assertEq(r1.flushedTexts.length, 0, "CRLF no duplicate flush");
    assertEq(r1.totalTokenCount, 20, "CRLF latest token count");

    const splitA = encoder.encode(`${makeSseDataLine("split a")}\r`);
    const splitB = encoder.encode(`\n${makeSseDataLine("split b")}\r`);
    const r2 = drainChunks([splitA, splitB]);
    assertEq(r2.allTexts.join("|"), "split a|split b", "split CRLF + bare trailing CR");
    assertEq(r2.secondFlush.texts.length, 0, "second flush empty");
    return `crlf=${r1.allTexts.length}, split=${r2.allTexts.length}, tokens=${r1.totalTokenCount}`;
  });

  await runCase("Sse 9c (M8): Final event without trailing newline flushed once with usageMetadata", async () => {
    const raw = makeSseDataLine("final no newline", 77);
    const r = drainChunks([encoder.encode(raw)]);
    assertEq(r.pushedTexts.length, 0, "held in buffer before EOF");
    assertEq(r.flushedTexts.join("|"), "final no newline", "flushed on EOF");
    assertEq(r.secondFlush.texts.length, 0, "no duplicate on repeated flush");
    assertEq(r.secondFlush.totalTokenCount, null, "repeated flush token count null");
    assertEq(r.totalTokenCount, 77, "usageMetadata from final event preserved");
    return `pushed=${r.pushedTexts.length}, flushed=${r.flushedTexts.length}, tokens=${r.totalTokenCount}`;
  });

  await runCase("Sse 9d (M8): Multiple events with missing final newline and split UTF-8 bytes", async () => {
    const fullBytes = encoder.encode(
      `${makeSseDataLine("first", 5)}\r\n${makeSseDataLine("second 🚀")}\n${makeSseDataLine("third final", 42)}`
    );
    const rocketIdx = fullBytes.indexOf(0xf0);
    if (rocketIdx < 0) {
      throw new Error("Expected UTF-8 rocket lead byte in test fixture");
    }
    const r = drainChunks([
      fullBytes.subarray(0, rocketIdx + 2),
      fullBytes.subarray(rocketIdx + 2)
    ]);
    assertEq(r.pushedTexts.join("|"), "first|second 🚀", "earlier events emitted during push");
    assertEq(r.flushedTexts.join("|"), "third final", "final event emitted on flush");
    assertEq(r.allTexts.join("|"), "first|second 🚀|third final", "exact order and no duplicates");
    assertEq(r.totalTokenCount, 42, "final usageMetadata reconciled");
    return `pushed=${r.pushedTexts.length}, flushed=${r.flushedTexts.length}, tokens=${r.totalTokenCount}`;
  });

  await runCase("Sse 9e (M8): Empty final buffers and [DONE] markers safely produce no events", async () => {
    const cases = [
      ["empty", []],
      ["emptyChunk", [encoder.encode("")]],
      ["whitespace", [encoder.encode("   \r\n  ")]],
      ["newlinesOnly", [encoder.encode("\n\r\n\r")]],
      ["doneOnly", [encoder.encode("data: [DONE]")]],
      ["doneWithCr", [encoder.encode("data: [DONE]\r")]]
    ];
    for (const [label, chunks] of cases) {
      const r = drainChunks(chunks);
      assertEq(r.allTexts.length, 0, `${label} produces no texts`);
      assertEq(r.totalTokenCount, null, `${label} produces no token count`);
    }
    return `checked=${cases.length} empty/done cases`;
  });

  await runCase("Sse 9f (M8): Malformed/incomplete final event ignored while preserving prior events", async () => {
    const raw =
      `${makeSseDataLine("valid before", 19)}\n` +
      `data: {"candidates":[{"content":{"parts":[{"text":"truncated`;
    const r = drainChunks([encoder.encode(raw)]);
    assertEq(r.pushedTexts.join("|"), "valid before", "prior valid event emitted");
    assertEq(r.flushedTexts.length, 0, "malformed final event ignored");
    assertEq(r.totalTokenCount, 19, "prior valid token count preserved");
    assertEq(r.secondFlush.texts.length, 0, "repeated flush still empty");
    return `valid=${r.allTexts.length}, tokens=${r.totalTokenCount}`;
  });

  // ---------------------------------------------------------------------------
  // 10. Failed upstream request quota reconciliation & idempotency (M9)
  // ---------------------------------------------------------------------------
  await runCase("Reconcile 10a (M9): Pre-upstream failure/disconnect refunds once and releases lock", async () => {
    await clearEmulatorFirestore();
    const res = await reserveRequestQuota(db, 200, "lock-m9-refund");
    assertEq(res.ok, true, "reservation succeeded");
    if (!res.ok) throw new Error("reservation failed");

    const settlement = resolveQuotaSettlement({
      upstreamStarted: false,
      upstreamStreamCompleted: false,
      reservedTokens: res.reservation.reservedTokens,
      actualTotalTokens: null
    });
    assertEq(settlement.settledTokens, 0, "unstarted settles 0 tokens");
    assertEq(settlement.refundRequestCount, true, "unstarted refunds request count");

    await releaseAndReconcileQuota(
      db,
      res.reservation,
      settlement.settledTokens,
      settlement.refundRequestCount
    );
    // Duplicate repeated cleanup must be a complete no-op.
    await releaseAndReconcileQuota(
      db,
      res.reservation,
      settlement.settledTokens,
      settlement.refundRequestCount
    );

    const dailySnap = await db.doc(dailyPath).get();
    const runtimeSnap = await db.doc("ai_internal/usage/runtime/state").get();
    const markerSnap = await db.doc(`${dailyPath}/reconciled/lock-m9-refund`).get();
    assertEq(dailySnap.data()?.reservedAndUsedTokens, 0, "tokens refunded exactly once");
    assertEq(dailySnap.data()?.requestCount, 0, "requestCount refunded exactly once");
    assertEq(runtimeSnap.data()?.activeStreamUntilMs, 0, "stream lock released");
    assertEq(runtimeSnap.data()?.minuteRequestCount, 1, "burst limit retained against abuse");
    assertEq(markerSnap.data()?.status, "refunded", "marker recorded");
    return `tokens=0, requests=0, minuteCount=1, status=${markerSnap.data()?.status}`;
  });

  await runCase("Reconcile 10b (M9): Upstream error/timeout/disconnect without usageMetadata retains reservation", async () => {
    await clearEmulatorFirestore();
    const res = await reserveRequestQuota(db, 300, "lock-m9-retain");
    assertEq(res.ok, true, "reservation succeeded");
    if (!res.ok) throw new Error("reservation failed");
    const expectedReserved = 300 + LIMITS.MAX_OUTPUT_TOKENS;

    const settlement = resolveQuotaSettlement({
      upstreamStarted: true,
      upstreamStreamCompleted: false,
      reservedTokens: res.reservation.reservedTokens,
      actualTotalTokens: null
    });
    assertEq(settlement.settledTokens, null, "missing usage retains reservation");
    assertEq(settlement.refundRequestCount, false, "no request refund after upstream start");

    await releaseAndReconcileQuota(
      db,
      res.reservation,
      settlement.settledTokens,
      settlement.refundRequestCount
    );
    // Even a subsequent mistaken refund call with same lockId must be blocked by retained marker.
    await releaseAndReconcileQuota(db, res.reservation, 0, true);

    const dailySnap = await db.doc(dailyPath).get();
    const runtimeSnap = await db.doc("ai_internal/usage/runtime/state").get();
    const markerSnap = await db.doc(`${dailyPath}/reconciled/lock-m9-retain`).get();
    assertEq(dailySnap.data()?.reservedAndUsedTokens, expectedReserved, "reserved tokens retained");
    assertEq(dailySnap.data()?.requestCount, 1, "requestCount retained");
    assertEq(runtimeSnap.data()?.activeStreamUntilMs, 0, "stream lock released immediately");
    assertEq(markerSnap.data()?.status, "retained", "retained marker blocks later refund");
    return `retained=${expectedReserved}, requests=1, status=${markerSnap.data()?.status}`;
  });

  await runCase("Reconcile 10c (M9): Partial usageMetadata on interrupted stream never under-counts", async () => {
    const lowPartial = resolveQuotaSettlement({
      upstreamStarted: true,
      upstreamStreamCompleted: false,
      reservedTokens: 2500,
      actualTotalTokens: 120
    });
    assertEq(lowPartial.settledTokens, 2500, "partial lower usage retains reserved tokens");
    assertEq(lowPartial.refundRequestCount, false, "no request refund on partial stream");

    const highPartial = resolveQuotaSettlement({
      upstreamStarted: true,
      upstreamStreamCompleted: false,
      reservedTokens: 2500,
      actualTotalTokens: 3100
    });
    assertEq(highPartial.settledTokens, 3100, "partial higher usage reconciles upward");
    assertEq(highPartial.refundRequestCount, false, "no request refund on high partial usage");

    const invalidMeta = [
      resolveQuotaSettlement({ upstreamStarted: true, upstreamStreamCompleted: true, reservedTokens: 2500, actualTotalTokens: -5 }),
      resolveQuotaSettlement({ upstreamStarted: true, upstreamStreamCompleted: true, reservedTokens: 2500, actualTotalTokens: Number.NaN }),
      resolveQuotaSettlement({ upstreamStarted: true, upstreamStreamCompleted: true, reservedTokens: 2500, actualTotalTokens: Number.POSITIVE_INFINITY })
    ];
    for (const d of invalidMeta) {
      assertEq(d.settledTokens, null, "invalid usageMetadata fails closed to retain");
      assertEq(d.refundRequestCount, false, "invalid usageMetadata never refunds");
    }

    const completed = resolveQuotaSettlement({
      upstreamStarted: true,
      upstreamStreamCompleted: true,
      reservedTokens: 2500,
      actualTotalTokens: 412.2
    });
    assertEq(completed.settledTokens, 413, "completed fractional usage rounds up conservatively");
    return `low=${lowPartial.settledTokens}, high=${highPartial.settledTokens}, completed=${completed.settledTokens}`;
  });

  await runCase("Reconcile 10d (M9): Concurrent and repeated reconciliation apply exactly once", async () => {
    await clearEmulatorFirestore();
    const res1 = await reserveRequestQuota(db, 400, "lock-m9-once-1");
    assertEq(res1.ok, true, "res1 succeeded");
    if (!res1.ok) throw new Error("res1 failed");
    await releaseAndReconcileQuota(db, res1.reservation, 250, false);

    const res2 = await reserveRequestQuota(db, 500, "lock-m9-once-2");
    assertEq(res2.ok, true, "res2 succeeded");
    if (!res2.ok) throw new Error("res2 failed");

    // Fire 3 concurrent reconciliations for res2; exactly one must apply.
    await Promise.all([
      releaseAndReconcileQuota(db, res2.reservation, 100, false),
      releaseAndReconcileQuota(db, res2.reservation, 100, false),
      releaseAndReconcileQuota(db, res2.reservation, 100, false)
    ]);

    const dailySnap = await db.doc(dailyPath).get();
    assertEq(dailySnap.data()?.reservedAndUsedTokens, 350, "250 + 100 with zero double-subtraction");
    assertEq(dailySnap.data()?.requestCount, 2, "both requests counted accurately");

    // Confirm another call with stale reservation does not disturb daily counters or a new active lock.
    const res3 = await reserveRequestQuota(db, 100, "lock-m9-active-3");
    assertEq(res3.ok, true, "res3 acquired lock");
    if (!res3.ok) throw new Error("res3 failed");
    await releaseAndReconcileQuota(db, res2.reservation, 0, true);
    const runtimeAfter = await db.doc("ai_internal/usage/runtime/state").get();
    const dailyAfter = await db.doc(dailyPath).get();
    assertEq(runtimeAfter.data()?.activeStreamLockId, "lock-m9-active-3", "active lock preserved");
    assertEq(dailyAfter.data()?.reservedAndUsedTokens, 350 + 100 + LIMITS.MAX_OUTPUT_TOKENS, "daily tokens untouched by stale cleanup");
    assertEq(dailyAfter.data()?.requestCount, 3, "daily requestCount untouched by stale cleanup");
    await releaseAndReconcileQuota(db, res3.reservation, 50, false);
    return `reconciledOnce=350, finalRequests=3, activeLockProtected=true`;
  });

  await runCase("Reconcile 10e (M9): Invalid reservation metadata and corrupted daily counters fail closed", async () => {
    await clearEmulatorFirestore();
    await setEmulatorDoc(dailyPath, {
      requestCount: { stringValue: "corrupted" },
      reservedAndUsedTokens: { integerValue: "500" }
    });
    await releaseAndReconcileQuota(
      db,
      { dayKey: today, reservedTokens: 200, lockId: "lock-m9-corrupt" },
      50,
      false
    );
    const afterCorrupt = await db.doc(dailyPath).get();
    assertEq(afterCorrupt.data()?.requestCount, "corrupted", "corrupted requestCount untouched");
    assertEq(afterCorrupt.data()?.reservedAndUsedTokens, 500, "tokens untouched when doc corrupted");
    const corruptMarker = await db.doc(`${dailyPath}/reconciled/lock-m9-corrupt`).get();
    assertEq(corruptMarker.exists, false, "no marker written when cleanup aborted on corruption");

    // Invalid dayKey and invalid lockId must fail closed without throwing or writing.
    await releaseAndReconcileQuota(
      db,
      { dayKey: "bad-day", reservedTokens: 200, lockId: "lock-m9-bad-day" },
      0,
      true
    );
    await releaseAndReconcileQuota(
      db,
      { dayKey: today, reservedTokens: 200, lockId: "bad/lock/id" },
      0,
      true
    );
    const afterInvalid = await db.doc(dailyPath).get();
    assertEq(afterInvalid.data()?.reservedAndUsedTokens, 500, "invalid metadata did not alter counters");
    return "corruptedPreserved=true, invalidMetaIgnored=true";
  });

  // ---------------------------------------------------------------------------
  // 11. Explicit Gemini model allowlist & client isolation (M10)
  // ---------------------------------------------------------------------------
  await runCase("Model 11a (M10): Allowlist is frozen, pins default gemini-2.5-flash, excludes costly/preview IDs", async () => {
    if (!Object.isFrozen(ALLOWED_GEMINI_MODELS)) {
      throw new Error("ALLOWED_GEMINI_MODELS must be frozen");
    }
    assertEq(DEFAULT_GEMINI_MODEL, "gemini-2.5-flash", "default model stays gemini-2.5-flash");
    if (!ALLOWED_GEMINI_MODELS.includes(DEFAULT_GEMINI_MODEL)) {
      throw new Error("DEFAULT_GEMINI_MODEL must be inside ALLOWED_GEMINI_MODELS");
    }
    for (const model of ALLOWED_GEMINI_MODELS) {
      if (/(pro|ultra|preview|latest|exp|imagen|veo)/i.test(model)) {
        throw new Error(`Unexpected expensive/floating/preview model in allowlist: ${model}`);
      }
    }
    return `models=[${ALLOWED_GEMINI_MODELS.join(", ")}]`;
  });

  await runCase("Model 11b (M10): Unset GEMINI_MODEL defaults safely; allowlisted models accepted", async () => {
    const omitted = resolveGeminiModel({});
    const undef = resolveGeminiModel({ GEMINI_MODEL: undefined });
    assertEq(omitted.ok, true, "omitted accepted");
    assertEq(undef.ok, true, "undefined accepted");
    if (omitted.ok) assertEq(omitted.model, "gemini-2.5-flash", "omitted uses default");
    if (undef.ok) assertEq(undef.model, "gemini-2.5-flash", "undefined uses default");

    for (const allowed of ALLOWED_GEMINI_MODELS) {
      const r = resolveGeminiModel({ GEMINI_MODEL: allowed });
      assertEq(r.ok, true, `${allowed} accepted`);
      if (r.ok) assertEq(r.model, allowed, `${allowed} exact match`);
    }
    return `accepted=${ALLOWED_GEMINI_MODELS.length} allowlisted + default`;
  });

  await runCase("Model 11c (M10): Empty, whitespace-only, and padded GEMINI_MODEL fail closed -> 503", async () => {
    const badWhitespace = ["", " ", "   ", "\t\n", " gemini-2.5-flash", "gemini-2.5-flash ", " gemini-2.5-flash "];
    for (const value of badWhitespace) {
      const r = resolveGeminiModel({ GEMINI_MODEL: value });
      assertEq(r.ok, false, `rejected whitespace value ${JSON.stringify(value)}`);
      if (!r.ok) {
        assertEq(r.httpStatus, 503, `503 for ${JSON.stringify(value)}`);
        assertEq(r.publicMessage, "AI model configuration is invalid.", "safe static error message");
      }
    }
    return `rejected=${badWhitespace.length} empty/whitespace variants`;
  });

  await runCase("Model 11d (M10): Unsupported, expensive, alias, and malformed GEMINI_MODEL fail closed -> 503", async () => {
    const rejected = [
      "gemini-2.5-pro",
      "gemini-1.5-pro",
      "gemini-1.5-flash",
      "gemini-2.5-flash-latest",
      "gemini-2.5-flash-preview-04-17",
      "gemini-2.0-flash-exp",
      "imagen-3.0-generate-002",
      "gpt-4o",
      "GEMINI-2.5-FLASH",
      "../gemini-2.5-flash",
      "gemini-2.5-flash?key=secret",
      "gemini-2.5-flash/extra",
      "gemini-2.5-flash\n",
      "a",
      "a".repeat(80),
      "sk-fake-secret-value"
    ];
    for (const value of rejected) {
      const r = resolveGeminiModel({ GEMINI_MODEL: value });
      assertEq(r.ok, false, `rejected ${value}`);
      if (!r.ok) {
        assertEq(r.httpStatus, 503, `503 for ${value}`);
        assertEq(r.publicMessage, "AI model configuration is invalid.", "safe static error message");
      }
    }
    return `rejected=${rejected.length} unsupported/malformed values`;
  });

  await runCase("Model 11e (M10): Client body cannot override model; auth still enforced", async () => {
    await clearEmulatorFirestore();
    const freshAdmin = await signInFakeGoogleUser(
      FAKE_ADMIN_UID,
      "fake-admin@example.test",
      "Fake Admin",
      FAKE_ADMIN_UID
    );

    const rModelField = await postChat(freshAdmin.idToken, {
      ...makeSampleBody("emu_model_override"),
      model: "gemini-2.5-pro"
    });
    const dModelField = await rModelField.json();
    assertEq(rModelField.status, 400, "client model field rejected -> 400");
    if (!String(dModelField.error || "").toLowerCase().includes("unsupported")) {
      throw new Error(`Unexpected body error: ${JSON.stringify(dModelField)}`);
    }

    const rGeminiModelField = await postChat(freshAdmin.idToken, {
      ...makeSampleBody("emu_model_override_2"),
      geminiModel: "gemini-2.5-flash-lite"
    });
    assertEq(rGeminiModelField.status, 400, "client geminiModel field rejected -> 400");

    const rUnauth = await postChat(null, {
      ...makeSampleBody("emu_model_unauth"),
      model: "gemini-2.5-pro"
    });
    const rNonAdmin = await postChat(nonAdminGoogle.idToken, {
      ...makeSampleBody("emu_model_nonadmin"),
      model: "gemini-2.5-pro"
    });
    assertEq(rUnauth.status, 401, "unauth still 401");
    assertEq(rNonAdmin.status, 403, "non-admin still 403");

    const dailyCheck = await getEmulatorDocRaw(dailyPath);
    const sessionCheck = await getEmulatorDocRaw("ai_internal/admin_sessions/sessions/emu_model_override");
    assertEq(dailyCheck.status, 404, "no quota doc created");
    assertEq(sessionCheck.status, 404, "no session doc created");
    return `model=${rModelField.status}, geminiModel=${rGeminiModelField.status}, unauth=${rUnauth.status}, nonAdmin=${rNonAdmin.status}`;
  });
}

async function main() {
  console.log(`Running emulator security suite | project=${PROJECT_ID} | mode=${TEST_MODE}`);
  if (TEST_MODE === "missing_admin") {
    await runMissingAdminSuite();
  } else if (TEST_MODE === "placeholder_gemini") {
    await runPlaceholderGeminiSuite();
  } else if (TEST_MODE === "quotas") {
    await runQuotasSuite();
  } else if (TEST_MODE === "extended") {
    await runExtendedSuite();
  } else {
    throw new Error(`Unknown TEST_MODE: ${TEST_MODE}`);
  }

  const passed = results.filter((r) => r.status === "PASS").length;
  const failed = results.filter((r) => r.status === "FAIL").length;
  console.log(`SUMMARY [${TEST_MODE}]: passed=${passed} failed=${failed}`);
  if (failed > 0 || passed === 0) {
    process.exit(1);
  }
}

main().catch((err) => {
  console.error("FATAL TEST ERROR:", err instanceof Error ? err.message : String(err));
  process.exit(1);
});
