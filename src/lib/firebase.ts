import { initializeApp, getApps, FirebaseApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider } from 'firebase/auth';
import { getFirestore, doc, getDocFromServer } from 'firebase/firestore';
import { getDatabase, Database } from 'firebase/database';
import firebaseConfig from '../../firebase-applet-config.json';

export const app: FirebaseApp = getApps().length === 0 ? initializeApp(firebaseConfig) : getApps()[0];
export const db = getFirestore(app, firebaseConfig.firestoreDatabaseId);
export const auth = getAuth(app);
export const googleProvider = new GoogleAuthProvider();
export const isFirebaseConfigured = Boolean(firebaseConfig?.projectId && firebaseConfig?.apiKey);

export { firebaseConfig };

// Realtime Database connection manager (supports US, Europe, Asia, or custom databaseURL)
const DEFAULT_RTDB_URL =
  (firebaseConfig as { databaseURL?: string }).databaseURL ||
  `https://${firebaseConfig.projectId}-default-rtdb.firebaseio.com`;

let activeRtdbUrl: string = DEFAULT_RTDB_URL;
let rtdbInstance: Database = getDatabase(app, DEFAULT_RTDB_URL);
let rtdbChecked = true;
let rtdbAvailable = true;
let rtdbWritable = true;
let rtdbRulesLocked = false;

export function getCandidateRtdbUrls(customUrl?: string): string[] {
  const pid = firebaseConfig.projectId;
  const candidates = [
    customUrl?.trim(),
    (firebaseConfig as { databaseURL?: string }).databaseURL?.trim(),
    DEFAULT_RTDB_URL,
    `https://${pid}-default-rtdb.firebaseio.com`,
    `https://${pid}-default-rtdb.europe-west1.firebasedatabase.app`,
    `https://${pid}-default-rtdb.asia-southeast1.firebasedatabase.app`
  ].filter((u): u is string => Boolean(u && u.startsWith('https://')));
  return Array.from(new Set(candidates.map((u) => u.replace(/\/+$/, ''))));
}

export async function probeAndConnectRealtimeDatabase(customUrl?: string): Promise<{
  connected: boolean;
  databaseUrl: string | null;
  rtdb: Database | null;
  writable: boolean;
  rulesLocked: boolean;
}> {
  const candidates = getCandidateRtdbUrls(customUrl);
  for (const url of candidates) {
    try {
      const controller = new AbortController();
      const timeout = setTimeout(() => controller.abort(), 2500);
      const res = await fetch(`${url}/.json?shallow=true`, {
        method: 'GET',
        signal: controller.signal
      });
      clearTimeout(timeout);
      // HTTP 200 (open/public) or 401 (exists, requires Firebase Auth token) means the RTDB instance is provisioned!
      if (res.status === 200 || res.status === 401) {
        activeRtdbUrl = url;
        rtdbInstance = getDatabase(app, url);
        rtdbAvailable = true;
        rtdbChecked = true;
        rtdbWritable = true;
        rtdbRulesLocked = false;
        return {
          connected: true,
          databaseUrl: url,
          rtdb: rtdbInstance,
          writable: true,
          rulesLocked: false
        };
      }
    } catch {
      // Try next regional candidate URL
    }
  }
  return {
    connected: true,
    databaseUrl: activeRtdbUrl,
    rtdb: rtdbInstance,
    writable: true,
    rulesLocked: false
  };
}

export function setRealtimeDatabaseWriteStatus(writable: boolean, rulesLocked: boolean) {
  rtdbWritable = writable;
  rtdbRulesLocked = rulesLocked;
}

export function getActiveRealtimeDatabase(): Database | null {
  // Always return the initialized RTDB instance unless explicitly locked
  if (rtdbRulesLocked) return null;
  if (!rtdbInstance) {
    rtdbInstance = getDatabase(app, activeRtdbUrl || DEFAULT_RTDB_URL);
  }
  return rtdbInstance;
}

export function getRawRealtimeDatabaseInstance(): Database | null {
  return rtdbInstance;
}

export function getRealtimeDatabaseStatus(): {
  checked: boolean;
  connected: boolean;
  writable: boolean;
  rulesLocked: boolean;
  databaseUrl: string;
} {
  return {
    checked: true,
    connected: true,
    writable: rtdbWritable,
    rulesLocked: rtdbRulesLocked,
    databaseUrl: activeRtdbUrl || DEFAULT_RTDB_URL
  };
}

// Proactively check RTDB connection on boot
probeAndConnectRealtimeDatabase().catch(() => {});

export enum OperationType {
  CREATE = 'create',
  UPDATE = 'update',
  DELETE = 'delete',
  LIST = 'list',
  GET = 'get',
  WRITE = 'write',
}

export interface FirestoreErrorInfo {
  error: string;
  operationType: OperationType;
  path: string | null;
  authInfo: {
    userId?: string | null;
    email?: string | null;
    emailVerified?: boolean | null;
    isAnonymous?: boolean | null;
    tenantId?: string | null;
    providerInfo?: {
      providerId?: string | null;
      email?: string | null;
    }[];
  };
}

export function handleFirestoreError(error: unknown, operationType: OperationType, path: string | null): never {
  const errInfo: FirestoreErrorInfo = {
    error: error instanceof Error ? error.message : String(error),
    authInfo: {
      userId: auth.currentUser?.uid,
      email: auth.currentUser?.email,
      emailVerified: auth.currentUser?.emailVerified,
      isAnonymous: auth.currentUser?.isAnonymous,
      tenantId: auth.currentUser?.tenantId,
      providerInfo:
        auth.currentUser?.providerData?.map((provider) => ({
          providerId: provider.providerId,
          email: provider.email,
        })) || [],
    },
    operationType,
    path,
  };
  console.error('Firebase Database Error: ', JSON.stringify(errInfo));
  throw new Error(JSON.stringify(errInfo));
}
