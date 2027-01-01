import { timingSafeEqual } from "node:crypto";
import { getAppCheck } from "firebase-admin/app-check";
import { getAuth, type DecodedIdToken } from "firebase-admin/auth";
import type { Request } from "firebase-functions/v2/https";

/**
 * Clearly marked placeholder value. Never replace this constant with a real UID or API key.
 * Real values must be injected via Google Cloud Secret Manager (Blaze) or local emulator env vars.
 */
export const ADMIN_UID_PLACEHOLDER = "REPLACE_WITH_ADMIN_FIREBASE_UID_IN_SECRET_MANAGER";
export const GEMINI_API_KEY_PLACEHOLDER = "REPLACE_WITH_GEMINI_API_KEY_IN_SECRET_MANAGER";

export type AuthFailureReason =
  | "missing_token"
  | "invalid_token"
  | "wrong_provider"
  | "not_admin"
  | "server_not_configured"
  | "app_check_failed";

export type AuthVerificationResult =
  | {
      ok: true;
      /** Verified internally for backend-only session scoping; never log or return in responses. */
      uid: string;
    }
  | {
      ok: false;
      httpStatus: 401 | 403 | 503;
      reason: AuthFailureReason;
      publicMessage: string;
    };

export type SecretKind = "admin_uid" | "gemini_api_key";

const PLACEHOLDER_EXACT = new Set([
  "REPLACE_ME",
  "CHANGEME",
  "CHANGE_ME",
  "TODO",
  "DUMMY",
  "TEST",
  "PLACEHOLDER",
  "NONE",
  "NULL",
  "UNDEFINED",
  "N/A"
]);

const PLACEHOLDER_PREFIXES = [
  "REPLACE_WITH_",
  "YOUR_",
  "PLACEHOLDER_",
  "TODO_",
  "CHANGEME_"
];

const MAX_ADMIN_UID_LENGTH = 128;
const ADMIN_UID_CHARS_REGEX = /^[A-Za-z0-9._:-]+$/;
const MIN_GEMINI_API_KEY_LENGTH = 20;
const MAX_GEMINI_API_KEY_LENGTH = 256;
const GEMINI_API_KEY_CHARS_REGEX = /^[A-Za-z0-9._-]+$/;

/**
 * Returns true when a secret value is missing, blank, a common placeholder,
 * or structurally invalid for the specified secret kind. Never logs secret values.
 */
export function isUnconfiguredSecret(
  value: string | undefined,
  placeholder: string,
  kind?: SecretKind
): boolean {
  const trimmed = value?.trim() ?? "";
  if (!trimmed) return true;
  if (/[\s\u0000-\u001F\u007F]/.test(trimmed)) return true;
  if (/^<[^>]+>$/.test(trimmed)) return true;

  const upper = trimmed.toUpperCase();
  if (upper === placeholder.toUpperCase()) return true;
  if (PLACEHOLDER_EXACT.has(upper)) return true;
  if (PLACEHOLDER_PREFIXES.some((prefix) => upper.startsWith(prefix))) return true;

  if (kind === "admin_uid") {
    if (trimmed.length > MAX_ADMIN_UID_LENGTH) return true;
    if (!ADMIN_UID_CHARS_REGEX.test(trimmed)) return true;
  } else if (kind === "gemini_api_key") {
    if (trimmed.length < MIN_GEMINI_API_KEY_LENGTH || trimmed.length > MAX_GEMINI_API_KEY_LENGTH) {
      return true;
    }
    if (!GEMINI_API_KEY_CHARS_REGEX.test(trimmed)) return true;
  }

  return false;
}

/**
 * Constant-time UTF-8 string comparison so UID verification does not leak match length/prefix timing.
 */
export function constantTimeEquals(a: string, b: string): boolean {
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) {
    // Perform a dummy equal-length comparison to keep branch work uniform.
    timingSafeEqual(bufA, bufA);
    return false;
  }
  return timingSafeEqual(bufA, bufB);
}

/**
 * Extracts a Bearer token from the Authorization header without logging or storing it.
 */
export function extractBearerToken(req: Pick<Request, "headers">): string | null {
  const rawHeader = req.headers.authorization;
  if (typeof rawHeader !== "string") return null;
  const parts = rawHeader.trim().split(/\s+/);
  if (parts.length !== 2) return null;
  if (parts[0].toLowerCase() !== "bearer") return null;
  const token = parts[1].trim();
  return token.length > 0 ? token : null;
}

/**
 * Optional Firebase App Check verification helper.
 *
 * NOTE: App Check requires registering your Android app in Firebase Console
 * (Play Integrity for release APKs; Debug provider for local dev) and is an
 * app-integrity/abuse defense ONLY — it never replaces administrator UID authorization.
 */
export async function verifyAppCheckToken(
  req: Pick<Request, "headers">,
  requireAppCheck: boolean
): Promise<AuthVerificationResult | null> {
  if (!requireAppCheck) return null;
  const headerValue = req.headers["x-firebase-appcheck"];
  const token = typeof headerValue === "string" ? headerValue.trim() : "";
  if (!token) {
    return {
      ok: false,
      httpStatus: 401,
      reason: "app_check_failed",
      publicMessage: "App verification failed."
    };
  }
  try {
    await getAppCheck().verifyToken(token);
    return null;
  } catch {
    return {
      ok: false,
      httpStatus: 401,
      reason: "app_check_failed",
      publicMessage: "App verification failed."
    };
  }
}

export interface VerifyAdminOptions {
  /**
   * Secret value injected by Secret Manager (`defineSecret("ADMIN_UID").value()`) once deployed
   * on Blaze, or supplied locally via emulator environment variable (`process.env.ADMIN_UID`).
   */
  configuredAdminUid: string | undefined;
  /**
   * Enable once Firebase App Check is registered for the Android app.
   * Defaults to false for Spark/local emulator scaffold testing.
   */
  requireAppCheck?: boolean;
}

/**
 * Enforces strict sole-administrator authorization on the backend:
 * 1. Fails closed (503) if `ADMIN_UID` is missing or still a placeholder.
 * 2. Optionally verifies Firebase App Check token (abuse layer only).
 * 3. Extracts and cryptographically verifies Firebase ID token (`checkRevoked = true`).
 * 4. Requires `sign_in_provider === "google.com"` (blocks Email/Password, anonymous, Guest).
 * 5. Compares verified `uid` against `ADMIN_UID` in constant time (never email/displayName).
 *
 * Security rule: Never log UIDs, ID tokens, emails, or secret values here.
 */
export async function verifyAdminRequest(
  req: Pick<Request, "headers">,
  options: VerifyAdminOptions
): Promise<AuthVerificationResult> {
  const adminUid = options.configuredAdminUid?.trim() ?? "";
  if (isUnconfiguredSecret(adminUid, ADMIN_UID_PLACEHOLDER, "admin_uid")) {
    return {
      ok: false,
      httpStatus: 503,
      reason: "server_not_configured",
      publicMessage: "AI assistant service is not configured yet."
    };
  }

  const appCheckError = await verifyAppCheckToken(req, Boolean(options.requireAppCheck));
  if (appCheckError) {
    return appCheckError;
  }

  const idToken = extractBearerToken(req);
  if (!idToken) {
    return {
      ok: false,
      httpStatus: 401,
      reason: "missing_token",
      publicMessage: "Authentication required."
    };
  }

  let decoded: DecodedIdToken;
  try {
    decoded = await getAuth().verifyIdToken(idToken, true);
  } catch {
    return {
      ok: false,
      httpStatus: 401,
      reason: "invalid_token",
      publicMessage: "Invalid or expired authentication session."
    };
  }

  const provider = decoded.firebase?.sign_in_provider;
  if (provider !== "google.com") {
    return {
      ok: false,
      httpStatus: 403,
      reason: "wrong_provider",
      publicMessage: "Access denied."
    };
  }

  if (!decoded.uid || !constantTimeEquals(decoded.uid, adminUid)) {
    return {
      ok: false,
      httpStatus: 403,
      reason: "not_admin",
      publicMessage: "Access denied."
    };
  }

  return { ok: true, uid: decoded.uid };
}
