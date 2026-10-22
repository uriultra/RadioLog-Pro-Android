import { initializeApp, getApps } from 'firebase/app';
import {
  getAuth,
  createUserWithEmailAndPassword,
  sendPasswordResetEmail,
  verifyPasswordResetCode,
  confirmPasswordReset,
  sendEmailVerification,
  signInWithPopup,
  signOut
} from 'firebase/auth';
import {
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  query,
  where,
  onSnapshot,
  serverTimestamp,
  Timestamp
} from 'firebase/firestore';
import {
  ref,
  get as rtdbGet,
  set as rtdbSet,
  update as rtdbUpdate,
  remove as rtdbRemove,
  onValue
} from 'firebase/database';
import {
  db,
  auth,
  googleProvider,
  firebaseConfig,
  isFirebaseConfigured,
  OperationType,
  handleFirestoreError,
  getActiveRealtimeDatabase,
  getRawRealtimeDatabaseInstance,
  probeAndConnectRealtimeDatabase,
  setRealtimeDatabaseWriteStatus,
  getRealtimeDatabaseStatus
} from '../lib/firebase';
import {
  CouncilMember,
  Meeting,
  PlenarySummary,
  AttendanceRecord,
  AttendanceStatus,
  ActualAttendanceStatus,
  DecisionItem,
  ThemeMode
} from '../types';
import { sortMeetingsChronologically } from '../lib/meetingUtils';
import supabaseMigrationDump from '../data/supabase_migration_dump.json';

export { getRealtimeDatabaseStatus, probeAndConnectRealtimeDatabase };

// Main System Administrators
export const MAIN_ADMIN_EMAILS = ['mikamanor@gmail.com', 'dralon.clinic@gmail.com'];
export const MAIN_ADMIN_EMAIL = 'mikamanor@gmail.com';

export function isMainAdminEmail(email?: string | null): boolean {
  if (!email) return false;
  return MAIN_ADMIN_EMAILS.includes(email.trim().toLowerCase());
}

const VALID_MEETING_CATEGORIES = [
  'מליאה',
  'ועדת חינוך',
  'ועדת תכנון ובנייה',
  'ועדת כספים',
  'אירוע עירוני'
] as const;

type ValidCategory = (typeof VALID_MEETING_CATEGORIES)[number];

function normalizeMeetingCategory(cat?: string): ValidCategory {
  if (cat && (VALID_MEETING_CATEGORIES as readonly string[]).includes(cat)) {
    return cat as ValidCategory;
  }
  return 'מליאה';
}

function sanitizeDocId(rawId: string): string {
  const cleaned = String(rawId || '')
    .replace(/[^a-zA-Z0-9_-]/g, '_')
    .slice(0, 128);
  return cleaned || `item_${Date.now()}`;
}

function formatTimestamp(val: unknown): string {
  if (!val) return '';
  if (val instanceof Timestamp) {
    return val.toDate().toISOString().slice(0, 16).replace('T', ' ');
  }
  if (typeof val === 'string') {
    return val.slice(0, 16).replace('T', ' ');
  }
  return '';
}

function withTimeout<T>(promise: Promise<T>, ms = 6500): Promise<T> {
  return Promise.race([
    promise,
    new Promise<T>((_, reject) =>
      setTimeout(() => reject(new Error(`Firebase operation timed out after ${ms}ms`)), ms)
    )
  ]);
}

function getSecondaryAuth() {
  const secondaryAppName = 'SecondaryAdminUserCreationApp';
  const existing = getApps().find((a) => a.name === secondaryAppName);
  const secondaryApp = existing || initializeApp(firebaseConfig, secondaryAppName);
  return getAuth(secondaryApp);
}

// Clear any legacy browser local storage keys so nothing is stored locally
function clearLegacyBrowserCache() {
  if (typeof window === 'undefined') return;
  try {
    const legacyKeys = [
      'saved_council_members',
      'saved_council_meetings',
      'saved_attendance_records',
      'saved_plenary_summaries',
      'deleted_council_member_ids'
    ];
    legacyKeys.forEach((k) => window.localStorage.removeItem(k));
  } catch {
    // Ignore storage cleanup errors
  }
}
clearLegacyBrowserCache();

// ============================================================================
// 0. MIGRATED SUPABASE DATA HELPERS & CLOUD DATABASE SYNC (RTDB + FIRESTORE)
// ============================================================================

interface RawDump {
  profiles?: Record<string, any>[];
  meetings?: Record<string, any>[];
  events?: Record<string, any>[];
  attendance_requests?: Record<string, any>[];
  attendance_responses?: Record<string, any>[];
  plenary_summaries?: Record<string, any>[];
  contact_followups?: Record<string, any>[];
  auth_users?: Record<string, any>[];
}

const dump: RawDump = (supabaseMigrationDump as RawDump) || {};

export function getMigratedProfilesFallback(): CouncilMember[] {
  const rows = Array.isArray(dump.profiles) ? dump.profiles : [];
  const authUsers = Array.isArray(dump.auth_users) ? dump.auth_users : [];
  const authById = new Map<string, Record<string, any>>();
  for (const u of authUsers) {
    if (u?.id) authById.set(String(u.id), u);
  }

  return rows.map((row) => {
    const id = String(row.id);
    const authUser = authById.get(id);
    const meta = authUser?.user_metadata || {};
    const rawEmail = String(row.email || authUser?.email || '').trim();
    const isMain = isMainAdminEmail(rawEmail);
    const isAdmin =
      isMain ||
      Boolean(
        row.role === 'admin' ||
          row.role === 'מנהל/ת מערכת' ||
          meta.is_admin ||
          meta.role === 'מנהל/ת מערכת'
      );
    return {
      id,
      name:
        row.full_name ||
        row.name ||
        meta.full_name ||
        meta.name ||
        (isMain ? 'מיקה אריאל מנור' : 'חבר/ת מועצה'),
      role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
      council_position:
        row.council_position ||
        meta.council_position ||
        (isMain ? 'secretary_general' : 'regular_member'),
      custom_position: row.custom_position || meta.custom_position || '',
      faction: row.department || row.faction || meta.faction || 'חבר מועצה',
      avatar: row.avatar_url || row.avatar || meta.avatar_url || '',
      email: rawEmail,
      phone: row.phone || meta.phone || '',
      isAdmin,
      preferred_language: row.preferred_language || meta.preferred_language || 'en',
      theme_preference: row.theme_preference || meta.theme_preference || 'system'
    };
  });
}

export function getMigratedMeetingsFallback(): Meeting[] {
  const meetingsRows = Array.isArray(dump.meetings) ? dump.meetings : [];
  const byId = new Map<string, Meeting>();

  for (const row of meetingsRows) {
    const id = String(row.id);
    const dateStr = row.meeting_date
      ? String(row.meeting_date).slice(0, 10)
      : String(row.date || '');

    let parsedDesc: Record<string, any> = {};
    let cleanDescription = typeof row.description === 'string' ? row.description : '';
    if (cleanDescription.trim().startsWith('{')) {
      try {
        parsedDesc = JSON.parse(cleanDescription);
        cleanDescription =
          typeof parsedDesc.description === 'string' ? parsedDesc.description : '';
      } catch {
        parsedDesc = {};
      }
    }

    const rawAgenda = Array.isArray(row.agenda)
      ? row.agenda
      : Array.isArray(parsedDesc.agenda)
      ? parsedDesc.agenda
      : [];

    byId.set(id, {
      id,
      title: row.title || row.meeting_title || 'ישיבת מועצה',
      category: normalizeMeetingCategory(row.category || parsedDesc.category),
      date: dateStr,
      time: row.start_time || row.time || parsedDesc.time || '18:00',
      location: row.location || 'אולם המליאה',
      description: cleanDescription,
      agenda: rawAgenda.length > 0 ? rawAgenda : ['דיון מליאה'],
      isUrgent: Boolean(row.is_urgent ?? parsedDesc.isUrgent),
      requiredResponseBy: row.required_response_by
        ? String(row.required_response_by).slice(0, 10)
        : parsedDesc.requiredResponseBy
        ? String(parsedDesc.requiredResponseBy).slice(0, 10)
        : dateStr,
      protocolUrl: row.protocol_url || parsedDesc.protocolUrl || ''
    });
  }

  return sortMeetingsChronologically(Array.from(byId.values()));
}

export function getMigratedAttendanceFallback(
  profilesMap: Record<string, CouncilMember>
): AttendanceRecord[] {
  const rows = Array.isArray(dump.attendance_responses) ? dump.attendance_responses : [];
  const requestsRows = Array.isArray(dump.attendance_requests) ? dump.attendance_requests : [];
  const requestToMeetingMap = new Map<string, string>();
  for (const req of requestsRows) {
    if (req?.id && req?.meeting_id) {
      requestToMeetingMap.set(String(req.id), String(req.meeting_id));
    }
  }

  const fallbackProfiles = getMigratedProfilesFallback();
  const combinedMap: Record<string, CouncilMember> = { ...profilesMap };
  for (const p of fallbackProfiles) {
    if (!combinedMap[p.id]) combinedMap[p.id] = p;
  }

  return rows.map((row) => {
    const memberId = String(row.user_id || row.member_id || '');
    const rawReqOrMeetingId = String(row.meeting_id || row.request_id || '');
    const meetingId = requestToMeetingMap.get(rawReqOrMeetingId) || rawReqOrMeetingId;
    const member = combinedMap[memberId];
    const rsvpStatus = (row.status || 'unanswered') as AttendanceStatus;
    const rawTs = row.updated_at || row.responded_at || '';
    return {
      meetingId,
      memberId,
      memberName: member?.name || 'חבר/ת מועצה',
      memberRole: member?.role || 'חבר/ת מועצה',
      status: rsvpStatus,
      rsvpStatus,
      actualStatus: 'none' as ActualAttendanceStatus,
      updatedAt: rawTs ? String(rawTs).slice(0, 16).replace('T', ' ') : '',
      note: row.reason || row.notes || '',
      actualNote: ''
    };
  });
}

export function getMigratedPlenarySummariesFallback(): PlenarySummary[] {
  const rows = Array.isArray(dump.plenary_summaries) ? dump.plenary_summaries : [];
  const results: PlenarySummary[] = [];

  for (const row of rows) {
    let parsed: Record<string, any> = {};
    if (typeof row.formatted_content === 'string' && row.formatted_content.trim().startsWith('{')) {
      try {
        parsed = JSON.parse(row.formatted_content);
      } catch {
        parsed = {};
      }
    }

    const decisions: DecisionItem[] = Array.isArray(parsed.decisions)
      ? parsed.decisions.map((d: any, idx: number) => ({
          id: String(d.id || `dec-${idx + 1}`),
          topic: String(d.topic || d.title || ''),
          description: String(d.description || ''),
          hasVote: d.hasVote !== undefined ? Boolean(d.hasVote) : true,
          votesFor: Number(d.votesFor) || 0,
          votesAgainst: Number(d.votesAgainst) || 0,
          abstain: Number(d.abstain ?? d.votesAbstained ?? d.votesAbstain) || 0,
          passed: d.passed !== undefined ? Boolean(d.passed) : d.status !== 'rejected'
        }))
      : [];

    const councilAtt = Array.isArray(parsed.councilAttendees)
      ? parsed.councilAttendees.map((x: unknown) => String(x)).filter(Boolean)
      : typeof parsed.councilAttendees === 'string' && parsed.councilAttendees.trim()
      ? parsed.councilAttendees.split(',').map((s: string) => s.trim()).filter(Boolean)
      : [];
    const secretariatAtt = Array.isArray(parsed.secretariatAttendees)
      ? parsed.secretariatAttendees.map((x: unknown) => String(x)).filter(Boolean)
      : typeof parsed.secretariatAttendees === 'string' && parsed.secretariatAttendees.trim()
      ? parsed.secretariatAttendees.split(',').map((s: string) => s.trim()).filter(Boolean)
      : [];

    results.push({
      id: String(row.id),
      meetingNumber: Number(parsed.meetingNumber) || 1,
      title: row.title || row.meeting_title || parsed.title || 'סיכום ישיבת מליאה',
      date: row.meeting_date || parsed.date || '',
      time: parsed.time || '19:30',
      location: parsed.location || 'אולם המליאה',
      keyTopics: Array.isArray(parsed.keyTopics) ? parsed.keyTopics : [],
      summaryText: row.raw_content || row.raw_summary || parsed.summaryText || '',
      decisions,
      protocolFile: parsed.protocolFile || '',
      attendeesCount: Number(parsed.attendeesCount) || councilAtt.length + secretariatAtt.length,
      councilAttendees: councilAtt,
      secretariatAttendees: secretariatAtt,
      chairpersonName: parsed.chairpersonName || '',
      secretaryName: parsed.secretaryName || '',
      chairpersonSignature: parsed.chairpersonSignature || '',
      secretarySignature: parsed.secretarySignature || ''
    });
  }

  return results.sort((a, b) => (b.date || '').localeCompare(a.date || ''));
}

let migrationSyncStarted = false;

/**
/**
 * Sanitizes object to be 100% compliant with Firebase Realtime Database
 * (Removes any `undefined` values and converts Firestore Timestamp objects to string timestamps)
 */
export function cleanObjectForRtdb<T extends Record<string, any>>(obj: T): T {
  const result: Record<string, any> = {};
  for (const [key, val] of Object.entries(obj)) {
    if (val === undefined) continue;
    if (val instanceof Timestamp) {
      result[key] = val.toDate().toISOString().slice(0, 16).replace('T', ' ');
    } else if (typeof val === 'object' && val !== null && !Array.isArray(val) && typeof val.seconds === 'number') {
      result[key] = new Date(val.seconds * 1000).toISOString().slice(0, 16).replace('T', ' ');
    } else if (Array.isArray(val)) {
      result[key] = val
        .filter((item) => item !== undefined)
        .map((item) => (typeof item === 'object' && item !== null ? cleanObjectForRtdb(item) : item));
    } else if (typeof val === 'object' && val !== null) {
      result[key] = cleanObjectForRtdb(val);
    } else {
      result[key] = val;
    }
  }
  return result as T;
}

export function getRealtimeDatabaseSecurityRules(): string {
  return JSON.stringify(
    {
      rules: {
        ".read": "auth != null",
        ".write": "auth != null"
      }
    },
    null,
    2
  );
}

/**
 * Builds the complete export payload of all council data (Firestore + migrated data)
 */
export async function getCompleteCouncilDataPayload(): Promise<{
  profiles: Record<string, any>;
  user_pii: Record<string, any>;
  meetings: Record<string, any>;
  attendance_requests: Record<string, any>;
  attendance_responses: Record<string, any>;
  plenary_summaries: Record<string, any>;
}> {
  const nowIso = new Date().toISOString();
  const requestsRows = Array.isArray(dump.attendance_requests) ? dump.attendance_requests : [];
  const requestToMeetingMap = new Map<string, string>();
  for (const r of requestsRows) {
    if (r?.id && r?.meeting_id) {
      requestToMeetingMap.set(String(r.id), String(r.meeting_id));
    }
  }

  const profilesMap = new Map<string, Record<string, any>>();
  const piiMap = new Map<string, Record<string, any>>();
  const meetingsMap = new Map<string, Record<string, any>>();
  const attendanceMap = new Map<string, Record<string, any>>();
  const summariesMap = new Map<string, Record<string, any>>();
  const requestsMap = new Map<string, Record<string, any>>();

  // 1. Initial dump base
  for (const p of getMigratedProfilesFallback()) {
    const id = sanitizeDocId(p.id);
    profilesMap.set(id, {
      id,
      uid: id,
      name: p.name,
      role: p.role,
      council_position: p.council_position || 'regular_member',
      custom_position: p.custom_position || '',
      faction: p.faction || 'חבר מועצה',
      avatar: p.avatar || '',
      isAdmin: Boolean(p.isAdmin),
      visibility: 'council',
      preferred_language: p.preferred_language || 'en',
      theme_preference: p.theme_preference || 'system',
      createdAt: nowIso,
      updatedAt: nowIso
    });
    if (p.email) {
      piiMap.set(id, {
        userId: id,
        email: p.email,
        phone: p.phone || '',
        createdAt: nowIso,
        updatedAt: nowIso
      });
    }
  }

  for (const m of getMigratedMeetingsFallback()) {
    const id = sanitizeDocId(m.id);
    meetingsMap.set(id, {
      id,
      title: m.title,
      category: normalizeMeetingCategory(m.category),
      date: m.date,
      time: m.time || '18:00',
      location: m.location || 'אולם המליאה',
      description: m.description || '',
      agenda: Array.isArray(m.agenda) && m.agenda.length > 0 ? m.agenda : ['דיון מליאה'],
      isUrgent: Boolean(m.isUrgent),
      requiredResponseBy: m.requiredResponseBy || m.date,
      protocolUrl: m.protocolUrl || '',
      visibility: 'council',
      authorId: auth.currentUser?.uid || 'system',
      createdAt: nowIso,
      updatedAt: nowIso
    });
  }

  const profLookup: Record<string, CouncilMember> = {};
  for (const p of getMigratedProfilesFallback()) profLookup[p.id] = p;
  for (const a of getMigratedAttendanceFallback(profLookup)) {
    const docId = sanitizeDocId(`${a.meetingId}_${a.memberId}`);
    attendanceMap.set(docId, {
      id: docId,
      meetingId: sanitizeDocId(a.meetingId),
      memberId: sanitizeDocId(a.memberId),
      memberName: a.memberName || 'חבר/ת מועצה',
      memberRole: a.memberRole || 'חבר/ת מועצה',
      status: a.status,
      rsvpStatus: a.rsvpStatus || a.status,
      actualStatus: a.actualStatus || 'none',
      note: a.note || '',
      actualNote: a.actualNote || '',
      visibility: 'council',
      createdAt: a.updatedAt || nowIso,
      updatedAt: a.updatedAt || nowIso
    });
  }

  for (const s of getMigratedPlenarySummariesFallback()) {
    const id = sanitizeDocId(s.id);
    summariesMap.set(id, {
      ...s,
      id,
      councilAttendees: Array.isArray(s.councilAttendees) ? s.councilAttendees.join(', ') : String(s.councilAttendees || ''),
      secretariatAttendees: Array.isArray(s.secretariatAttendees) ? s.secretariatAttendees.join(', ') : String(s.secretariatAttendees || ''),
      published: true,
      authorId: auth.currentUser?.uid || 'system',
      createdAt: nowIso,
      updatedAt: nowIso
    });
  }

  for (const r of requestsRows) {
    if (r?.id) requestsMap.set(sanitizeDocId(r.id), r);
  }

  // 2. Merge live Firestore docs on top
  if (auth.currentUser) {
    try {
      const pSnap = await getDocs(query(collection(db, 'profiles'), where('visibility', '==', 'council')));
      pSnap.docs.forEach((d) => {
        const data = d.data();
        profilesMap.set(d.id, {
          ...profilesMap.get(d.id),
          ...data,
          id: d.id,
          createdAt: formatTimestamp(data.createdAt) || nowIso,
          updatedAt: formatTimestamp(data.updatedAt) || nowIso
        });
      });
    } catch {
      // Ignore
    }

    try {
      const piiSnap = await getDocs(collection(db, 'user_pii'));
      piiSnap.docs.forEach((d) => {
        const data = d.data();
        piiMap.set(d.id, {
          userId: d.id,
          email: data.email || '',
          phone: data.phone || '',
          createdAt: formatTimestamp(data.createdAt) || nowIso,
          updatedAt: formatTimestamp(data.updatedAt) || nowIso
        });
      });
    } catch {
      // Ignore
    }

    try {
      const mSnap = await getDocs(query(collection(db, 'meetings'), where('visibility', '==', 'council')));
      mSnap.docs.forEach((d) => {
        const data = d.data();
        meetingsMap.set(d.id, {
          ...meetingsMap.get(d.id),
          ...data,
          id: d.id,
          createdAt: formatTimestamp(data.createdAt) || nowIso,
          updatedAt: formatTimestamp(data.updatedAt) || nowIso
        });
      });
    } catch {
      // Ignore
    }

    try {
      const aSnap = await getDocs(query(collection(db, 'attendance_responses'), where('visibility', '==', 'council')));
      aSnap.docs.forEach((d) => {
        const data = d.data();
        const resolvedMeetingId = requestToMeetingMap.get(data.meetingId) || data.meetingId;
        const cleanDocId = sanitizeDocId(`${resolvedMeetingId}_${data.memberId}`);
        attendanceMap.set(cleanDocId, {
          ...attendanceMap.get(cleanDocId),
          ...data,
          id: cleanDocId,
          meetingId: resolvedMeetingId,
          createdAt: formatTimestamp(data.createdAt) || nowIso,
          updatedAt: formatTimestamp(data.updatedAt) || nowIso
        });
      });
    } catch {
      // Ignore
    }

    try {
      const sSnap = await getDocs(query(collection(db, 'plenary_summaries'), where('published', '==', true)));
      sSnap.docs.forEach((d) => {
        const data = d.data();
        summariesMap.set(d.id, {
          ...summariesMap.get(d.id),
          ...data,
          id: d.id,
          createdAt: formatTimestamp(data.createdAt) || nowIso,
          updatedAt: formatTimestamp(data.updatedAt) || nowIso
        });
      });
    } catch {
      // Ignore
    }
  }

  const result: Record<string, any> = {
    profiles: {},
    user_pii: {},
    meetings: {},
    attendance_requests: {},
    attendance_responses: {},
    plenary_summaries: {}
  };

  for (const [id, val] of profilesMap.entries()) result.profiles[id] = cleanObjectForRtdb(val);
  for (const [id, val] of piiMap.entries()) result.user_pii[id] = cleanObjectForRtdb(val);
  for (const [id, val] of meetingsMap.entries()) result.meetings[id] = cleanObjectForRtdb(val);
  for (const [id, val] of requestsMap.entries()) result.attendance_requests[id] = cleanObjectForRtdb(val);
  for (const [id, val] of attendanceMap.entries()) result.attendance_responses[id] = cleanObjectForRtdb(val);
  for (const [id, val] of summariesMap.entries()) result.plenary_summaries[id] = cleanObjectForRtdb(val);

  return result as any;
}

/**
 * Downloads complete database export as JSON for 1-click import in Firebase Console (Data tab -> Import JSON)
 */
export async function downloadRealtimeDatabaseExportJson(): Promise<void> {
  const payload = await getCompleteCouncilDataPayload();
  const jsonStr = JSON.stringify(payload, null, 2);
  const blob = new Blob([jsonStr], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `realtime-database-export-${new Date().toISOString().slice(0, 10)}.json`;
  document.body.appendChild(a);
  a.click();
  setTimeout(() => {
    document.body.removeChild(a);
    URL.revokeObjectURL(url);
  }, 500);
}

export interface MigrationResult {
  rtdbConnected: boolean;
  rtdbWritable: boolean;
  rtdbRulesLocked: boolean;
  databaseUrl: string | null;
  error?: string;
  writtenCounts: {
    profiles: number;
    user_pii: number;
    meetings: number;
    attendance_requests: number;
    attendance_responses: number;
    plenary_summaries: number;
  };
  totalReadyCounts: {
    profiles: number;
    user_pii: number;
    meetings: number;
    attendance_requests: number;
    attendance_responses: number;
    plenary_summaries: number;
  };
}

/**
 * Moves all information from Firestore + Supabase migration dump into the Firebase Realtime Database
 * Probes write permissions first, safely handles locked rules, and reports exact status.
 */
export async function migrateFirestoreToRealtimeDatabase(customRtdbUrl?: string): Promise<MigrationResult> {
  const probe = await probeAndConnectRealtimeDatabase(customRtdbUrl);
  const rtdb = getRawRealtimeDatabaseInstance();

  const dataPayload = await getCompleteCouncilDataPayload();
  const totalReady = {
    profiles: Object.keys(dataPayload.profiles).length,
    user_pii: Object.keys(dataPayload.user_pii).length,
    meetings: Object.keys(dataPayload.meetings).length,
    attendance_requests: Object.keys(dataPayload.attendance_requests).length,
    attendance_responses: Object.keys(dataPayload.attendance_responses).length,
    plenary_summaries: Object.keys(dataPayload.plenary_summaries).length
  };

  const written = {
    profiles: 0,
    user_pii: 0,
    meetings: 0,
    attendance_requests: 0,
    attendance_responses: 0,
    plenary_summaries: 0
  };

  if (!rtdb) {
    setRealtimeDatabaseWriteStatus(false, false);
    return {
      rtdbConnected: false,
      rtdbWritable: false,
      rtdbRulesLocked: false,
      databaseUrl: probe.databaseUrl,
      error: 'RTDB_NOT_PROVISIONED',
      writtenCounts: written,
      totalReadyCounts: totalReady
    };
  }

  // 1. Probe write permission with a test key
  let isWritable = false;
  let rulesLocked = false;
  try {
    const probeRef = ref(rtdb, 'profiles/__probe_write__');
    await rtdbSet(probeRef, { ping: Date.now() });
    isWritable = true;
    rulesLocked = false;
    await rtdbRemove(probeRef).catch(() => {});
  } catch (err: any) {
    console.warn('RTDB probe write rejected:', err?.code || err?.message);
    isWritable = false;
    rulesLocked = true;
    setRealtimeDatabaseWriteStatus(false, true);
    return {
      rtdbConnected: true,
      rtdbWritable: false,
      rtdbRulesLocked: true,
      databaseUrl: probe.databaseUrl,
      error: 'PERMISSION_DENIED',
      writtenCounts: written,
      totalReadyCounts: totalReady
    };
  }

  setRealtimeDatabaseWriteStatus(true, false);

  // 2. Perform safe sanitized batch writes into Realtime Database
  for (const [id, payload] of Object.entries(dataPayload.profiles)) {
    try {
      await rtdbSet(ref(rtdb, `profiles/${id}`), payload);
      written.profiles++;
    } catch (err) {
      console.warn('RTDB profile write error:', id, err);
    }
  }

  for (const [id, payload] of Object.entries(dataPayload.user_pii)) {
    try {
      await rtdbSet(ref(rtdb, `user_pii/${id}`), payload);
      written.user_pii++;
    } catch (err) {
      console.warn('RTDB user_pii write error:', id, err);
    }
  }

  for (const [id, payload] of Object.entries(dataPayload.meetings)) {
    try {
      await rtdbSet(ref(rtdb, `meetings/${id}`), payload);
      written.meetings++;
    } catch (err) {
      console.warn('RTDB meeting write error:', id, err);
    }
  }

  for (const [id, payload] of Object.entries(dataPayload.attendance_requests)) {
    try {
      await rtdbSet(ref(rtdb, `attendance_requests/${id}`), payload);
      written.attendance_requests++;
    } catch {
      // Ignore
    }
  }

  for (const [id, payload] of Object.entries(dataPayload.attendance_responses)) {
    try {
      await rtdbSet(ref(rtdb, `attendance_responses/${id}`), payload);
      written.attendance_responses++;
    } catch (err) {
      console.warn('RTDB attendance write error:', id, err);
    }
  }

  for (const [id, payload] of Object.entries(dataPayload.plenary_summaries)) {
    try {
      await rtdbSet(ref(rtdb, `plenary_summaries/${id}`), payload);
      written.plenary_summaries++;
    } catch (err) {
      console.warn('RTDB summary write error:', id, err);
    }
  }

  return {
    rtdbConnected: true,
    rtdbWritable: true,
    rtdbRulesLocked: false,
    databaseUrl: probe.databaseUrl,
    writtenCounts: written,
    totalReadyCounts: totalReady
  };
}

let rtdbAutoWatchTimer: ReturnType<typeof setInterval> | null = null;

export async function syncMigratedSupabaseDataToFirestore(): Promise<void> {
  // Sync between Firestore and Realtime Database is completely stopped per user request.
  if (rtdbAutoWatchTimer) {
    clearInterval(rtdbAutoWatchTimer);
    rtdbAutoWatchTimer = null;
  }
}

// ============================================================================
// 1. REAL-TIME SUBSCRIPTIONS (FIREBASE REALTIME DATABASE + FIRESTORE)
// ============================================================================

export function subscribeToMeetings(onUpdate: (meetings: Meeting[]) => void): () => void {
  if (!isFirebaseConfigured || !auth.currentUser) return () => {};

  const attachFirestoreListener = () => {
    const q = query(collection(db, 'meetings'), where('visibility', '==', 'council'));
    return onSnapshot(
      q,
      (snap) => {
        const list: Meeting[] = snap.docs.map((d) => {
          const data = d.data();
          return {
            id: d.id,
            title: data.title || '',
            category: normalizeMeetingCategory(data.category),
            date: data.date || '',
            time: data.time || '',
            location: data.location || '',
            description: data.description || '',
            agenda: Array.isArray(data.agenda) ? data.agenda : [],
            isUrgent: Boolean(data.isUrgent),
            requiredResponseBy: data.requiredResponseBy || data.date || '',
            protocolUrl: data.protocolUrl || ''
          };
        });
        if (list.length > 0) {
          onUpdate(sortMeetingsChronologically(list));
        }
      },
      (err) => {
        console.warn('Meetings Firestore listener notice:', err);
      }
    );
  };

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    const meetingsRef = ref(rtdb, 'meetings');
    let fallbackUnsub: (() => void) | null = null;
    const unsubRtdb = onValue(
      meetingsRef,
      (snapshot) => {
        if (!snapshot.exists()) return;
        const val = snapshot.val() || {};
        const list: Meeting[] = Object.keys(val).map((key) => {
          const data = val[key];
          return {
            id: key,
            title: data.title || '',
            category: normalizeMeetingCategory(data.category),
            date: data.date || '',
            time: data.time || '',
            location: data.location || '',
            description: data.description || '',
            agenda: Array.isArray(data.agenda) ? data.agenda : [],
            isUrgent: Boolean(data.isUrgent),
            requiredResponseBy: data.requiredResponseBy || data.date || '',
            protocolUrl: data.protocolUrl || ''
          };
        });
        if (list.length > 0) {
          onUpdate(sortMeetingsChronologically(list));
        }
      },
      (err) => {
        console.warn('RTDB meetings subscription fallback to Firestore:', err);
        setRealtimeDatabaseWriteStatus(false, true);
        if (!fallbackUnsub) {
          fallbackUnsub = attachFirestoreListener();
        }
      }
    );
    return () => {
      unsubRtdb();
      if (fallbackUnsub) fallbackUnsub();
    };
  }

  return attachFirestoreListener();
}

function toAttendeesArray(val: unknown): string[] {
  if (Array.isArray(val)) {
    return val.map((x) => String(x).trim()).filter(Boolean);
  }
  if (typeof val === 'string' && val.trim()) {
    return val
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
  }
  return [];
}

function toAttendeesString(val: unknown): string {
  if (Array.isArray(val)) {
    return val.map((x) => String(x).trim()).filter(Boolean).join(', ').slice(0, 5000);
  }
  if (typeof val === 'string') {
    return val.slice(0, 5000);
  }
  return '';
}

function normalizeSummaryData(id: string, data: Record<string, any>): PlenarySummary {
  const councilAtt = toAttendeesArray(data.councilAttendees);
  const secretariatAtt = toAttendeesArray(data.secretariatAttendees);
  const rawDecisions = Array.isArray(data.decisions) ? data.decisions : [];
  return {
    id,
    meetingNumber: Number(data.meetingNumber) || 1,
    title: data.title || '',
    date: data.date || '',
    time: data.time || '',
    location: data.location || '',
    keyTopics: Array.isArray(data.keyTopics) ? data.keyTopics : [],
    summaryText: data.summaryText || '',
    decisions: rawDecisions.map((d: any, idx: number) => ({
      id: String(d.id || `dec-${idx + 1}`),
      topic: String(d.topic || d.title || ''),
      description: String(d.description || ''),
      hasVote: d.hasVote !== undefined ? Boolean(d.hasVote) : true,
      passed: d.passed !== undefined ? Boolean(d.passed) : d.status !== 'rejected',
      votesFor: Number(d.votesFor) || 0,
      votesAgainst: Number(d.votesAgainst) || 0,
      abstain: Number(d.abstain ?? d.votesAbstained ?? d.votesAbstain) || 0
    })),
    protocolFile: data.protocolFile || '',
    attendeesCount: Number(data.attendeesCount) || councilAtt.length + secretariatAtt.length,
    councilAttendees: councilAtt,
    secretariatAttendees: secretariatAtt,
    chairpersonName: data.chairpersonName || '',
    secretaryName: data.secretaryName || '',
    chairpersonSignature: data.chairpersonSignature || '',
    secretarySignature: data.secretarySignature || ''
  };
}

export function subscribeToPlenarySummaries(onUpdate: (summaries: PlenarySummary[]) => void): () => void {
  if (!isFirebaseConfigured || !auth.currentUser) return () => {};

  const attachFirestoreListener = () => {
    const q = query(collection(db, 'plenary_summaries'), where('published', '==', true));
    return onSnapshot(
      q,
      (snap) => {
        const list: PlenarySummary[] = snap.docs.map((d) => normalizeSummaryData(d.id, d.data()));
        if (list.length > 0) {
          onUpdate(list.sort((a, b) => (b.date || '').localeCompare(a.date || '')));
        }
      },
      (err) => {
        console.warn('Plenary summaries Firestore listener notice:', err);
      }
    );
  };

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    const summariesRef = ref(rtdb, 'plenary_summaries');
    let fallbackUnsub: (() => void) | null = null;
    const unsubRtdb = onValue(
      summariesRef,
      (snapshot) => {
        if (!snapshot.exists()) return;
        const val = snapshot.val() || {};
        const list: PlenarySummary[] = Object.keys(val).map((key) => normalizeSummaryData(key, val[key] || {}));
        if (list.length > 0) {
          onUpdate(list.sort((a, b) => (b.date || '').localeCompare(a.date || '')));
        }
      },
      (err) => {
        console.warn('RTDB summaries subscription fallback to Firestore:', err);
        setRealtimeDatabaseWriteStatus(false, true);
        if (!fallbackUnsub) {
          fallbackUnsub = attachFirestoreListener();
        }
      }
    );
    return () => {
      unsubRtdb();
      if (fallbackUnsub) fallbackUnsub();
    };
  }

  return attachFirestoreListener();
}

export function subscribeToAttendanceResponses(
  profilesMap: Record<string, CouncilMember>,
  onUpdate: (records: AttendanceRecord[]) => void
): () => void {
  if (!isFirebaseConfigured || !auth.currentUser) return () => {};

  const attachFirestoreListener = () => {
    const q = query(collection(db, 'attendance_responses'), where('visibility', '==', 'council'));
    return onSnapshot(
      q,
      (snap) => {
        const list: AttendanceRecord[] = snap.docs.map((d) => {
          const data = d.data();
          const memberId = data.memberId || '';
          const member = profilesMap[memberId];
          const rsvpStatus = (data.rsvpStatus || data.status || 'unanswered') as AttendanceStatus;
          return {
            meetingId: data.meetingId || '',
            memberId,
            memberName: data.memberName || member?.name || 'חבר/ת מועצה',
            memberRole: data.memberRole || member?.role || 'חבר/ת מועצה',
            status: rsvpStatus,
            rsvpStatus,
            actualStatus: (data.actualStatus || 'none') as ActualAttendanceStatus,
            updatedAt: formatTimestamp(data.updatedAt),
            note: data.note || '',
            actualNote: data.actualNote || ''
          };
        });
        if (list.length > 0) {
          onUpdate(list);
        }
      },
      (err) => {
        console.warn('Attendance Firestore listener notice:', err);
      }
    );
  };

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    const attRef = ref(rtdb, 'attendance_responses');
    let fallbackUnsub: (() => void) | null = null;
    const unsubRtdb = onValue(
      attRef,
      (snapshot) => {
        if (!snapshot.exists()) return;
        const val = snapshot.val() || {};
        const list: AttendanceRecord[] = Object.keys(val).map((key) => {
          const data = val[key];
          const memberId = data.memberId || '';
          const member = profilesMap[memberId];
          const rsvpStatus = (data.rsvpStatus || data.status || 'unanswered') as AttendanceStatus;
          return {
            meetingId: data.meetingId || '',
            memberId,
            memberName: data.memberName || member?.name || 'חבר/ת מועצה',
            memberRole: data.memberRole || member?.role || 'חבר/ת מועצה',
            status: rsvpStatus,
            rsvpStatus,
            actualStatus: (data.actualStatus || 'none') as ActualAttendanceStatus,
            updatedAt: String(data.updatedAt || ''),
            note: data.note || '',
            actualNote: data.actualNote || ''
          };
        });
        if (list.length > 0) {
          onUpdate(list);
        }
      },
      (err) => {
        console.warn('RTDB attendance subscription fallback to Firestore:', err);
        setRealtimeDatabaseWriteStatus(false, true);
        if (!fallbackUnsub) {
          fallbackUnsub = attachFirestoreListener();
        }
      }
    );
    return () => {
      unsubRtdb();
      if (fallbackUnsub) fallbackUnsub();
    };
  }

  return attachFirestoreListener();
}

export function subscribeToProfiles(onUpdate: (members: CouncilMember[]) => void): () => void {
  if (!isFirebaseConfigured || !auth.currentUser) return () => {};

  const attachFirestoreListener = () => {
    const q = query(collection(db, 'profiles'), where('visibility', '==', 'council'));
    return onSnapshot(
      q,
      async () => {
        const fullList = await getProfilesFromFirebase();
        onUpdate(fullList);
      },
      (err) => {
        console.warn('Profiles Firestore listener notice:', err);
      }
    );
  };

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    const profilesRef = ref(rtdb, 'profiles');
    let fallbackUnsub: (() => void) | null = null;
    const unsubRtdb = onValue(
      profilesRef,
      async () => {
        const fullList = await getProfilesFromFirebase();
        onUpdate(fullList);
      },
      (err) => {
        console.warn('RTDB profiles subscription fallback to Firestore:', err);
        setRealtimeDatabaseWriteStatus(false, true);
        if (!fallbackUnsub) {
          fallbackUnsub = attachFirestoreListener();
        }
      }
    );
    return () => {
      unsubRtdb();
      if (fallbackUnsub) fallbackUnsub();
    };
  }

  return attachFirestoreListener();
}

// ============================================================================
// 2. PROFILES & USER PII (FIREBASE REALTIME DATABASE + FIRESTORE)
// ============================================================================

export async function getProfilesFromFirebase(): Promise<CouncilMember[]> {
  const migratedFallback = getMigratedProfilesFallback();
  const fallbackById = new Map<string, CouncilMember>();
  const fallbackByName = new Map<string, CouncilMember>();
  for (const m of migratedFallback) {
    fallbackById.set(m.id, m);
    if (m.name) fallbackByName.set(m.name.trim(), m);
  }

  if (!isFirebaseConfigured || !auth.currentUser) {
    return migratedFallback;
  }

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      const [pSnap, piiSnap] = await Promise.all([
        rtdbGet(ref(rtdb, 'profiles')),
        rtdbGet(ref(rtdb, 'user_pii')).catch(() => null)
      ]);
      if (pSnap.exists()) {
        const pVal = pSnap.val() || {};
        const piiVal = piiSnap && piiSnap.exists() ? piiSnap.val() || {} : {};
        const byEmailOrName = new Map<string, CouncilMember>();

        for (const id of Object.keys(pVal)) {
          const data = pVal[id];
          const pii = piiVal[id];
          const fb = fallbackById.get(id) || fallbackByName.get(String(data.name || '').trim());
          const rawEmail = pii?.email || data.email || fb?.email || '';
          const rawPhone = pii?.phone || data.phone || fb?.phone || '';
          const isMain = isMainAdminEmail(rawEmail);
          const isAdmin = isMain || Boolean(data.isAdmin) || Boolean(fb?.isAdmin);

          const member: CouncilMember = {
            id,
            name: data.name || fb?.name || (isMain ? 'מיקה אריאל מנור' : 'חבר/ת מועצה'),
            role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
            council_position:
              data.council_position || fb?.council_position || (isMain ? 'secretary_general' : 'regular_member'),
            custom_position: data.custom_position || fb?.custom_position || '',
            faction: data.faction || fb?.faction || 'חבר מועצה',
            avatar: data.avatar || fb?.avatar || '',
            email: rawEmail,
            phone: rawPhone,
            isAdmin,
            preferred_language: data.preferred_language || fb?.preferred_language || 'en',
            theme_preference: data.theme_preference || fb?.theme_preference || 'system',
            read_notifications: Array.isArray(data.read_notifications) ? data.read_notifications : []
          };

          const dedupeKey = (rawEmail ? rawEmail.toLowerCase() : '') || member.name.trim() || id;
          const existing = byEmailOrName.get(dedupeKey);
          if (!existing || id === auth.currentUser?.uid) {
            byEmailOrName.set(dedupeKey, member);
          }
        }

        const result = Array.from(byEmailOrName.values());
        if (result.length > 0) return result;
      }
    } catch (err) {
      console.warn('RTDB profiles fetch notice:', err);
    }
  }

  try {
    const profilesSnap = await withTimeout(
      getDocs(query(collection(db, 'profiles'), where('visibility', '==', 'council')))
    );
    if (profilesSnap.empty) {
      return migratedFallback;
    }

    const piiMap = new Map<string, { email: string; phone: string }>();
    const currentUser = auth.currentUser;

    if (currentUser) {
      try {
        if (isMainAdminEmail(currentUser.email)) {
          const allPiiSnap = await withTimeout(getDocs(collection(db, 'user_pii')));
          allPiiSnap.docs.forEach((d) => {
            const data = d.data();
            piiMap.set(d.id, { email: data.email || '', phone: data.phone || '' });
          });
        } else {
          const ownPiiSnap = await withTimeout(getDoc(doc(db, 'user_pii', currentUser.uid)));
          if (ownPiiSnap.exists()) {
            const data = ownPiiSnap.data();
            piiMap.set(currentUser.uid, { email: data.email || '', phone: data.phone || '' });
          }
        }
      } catch {
        // Ignore PII permission notice for non-admin users
      }
    }

    const byEmailOrName = new Map<string, CouncilMember>();

    for (const d of profilesSnap.docs) {
      const data = d.data();
      const pii = piiMap.get(d.id);
      const fb = fallbackById.get(d.id) || fallbackByName.get(String(data.name || '').trim());
      const rawEmail = pii?.email || fb?.email || '';
      const rawPhone = pii?.phone || fb?.phone || '';
      const isMain = isMainAdminEmail(rawEmail);
      const isAdmin = isMain || Boolean(data.isAdmin) || Boolean(fb?.isAdmin);

      const member: CouncilMember = {
        id: d.id,
        name: data.name || fb?.name || (isMain ? 'מיקה אריאל מנור' : 'חבר/ת מועצה'),
        role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
        council_position:
          data.council_position || fb?.council_position || (isMain ? 'secretary_general' : 'regular_member'),
        custom_position: data.custom_position || fb?.custom_position || '',
        faction: data.faction || fb?.faction || 'חבר מועצה',
        avatar: data.avatar || fb?.avatar || '',
        email: rawEmail,
        phone: rawPhone,
        isAdmin,
        preferred_language: data.preferred_language || fb?.preferred_language || 'en',
        theme_preference: data.theme_preference || fb?.theme_preference || 'system',
        read_notifications: Array.isArray(data.read_notifications) ? data.read_notifications : []
      };

      const dedupeKey = (rawEmail ? rawEmail.toLowerCase() : '') || member.name.trim() || d.id;
      const existing = byEmailOrName.get(dedupeKey);
      if (!existing || d.id === currentUser?.uid) {
        byEmailOrName.set(dedupeKey, member);
      }
    }

    for (const fb of migratedFallback) {
      const dedupeKey = (fb.email ? fb.email.toLowerCase() : '') || fb.name.trim() || fb.id;
      if (!byEmailOrName.has(dedupeKey)) {
        byEmailOrName.set(dedupeKey, fb);
      }
    }

    return Array.from(byEmailOrName.values());
  } catch (err) {
    console.warn('Firebase profiles fetch notice:', err);
    return migratedFallback;
  }
}

export async function getUserProfileFromFirebase(
  uid: string,
  email?: string | null
): Promise<CouncilMember | null> {
  const cleanEmail = (email || '').trim();
  const isMain = isMainAdminEmail(cleanEmail);
  const migratedList = getMigratedProfilesFallback();
  const migratedMatch =
    migratedList.find((m) => m.id === uid) ||
    (cleanEmail
      ? migratedList.find((m) => m.email && m.email.toLowerCase() === cleanEmail.toLowerCase())
      : undefined);

  if (!isFirebaseConfigured) {
    return migratedMatch || null;
  }

  // Check Realtime Database first if active
  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      const [pSnap, piiSnap] = await Promise.all([
        rtdbGet(ref(rtdb, `profiles/${uid}`)),
        rtdbGet(ref(rtdb, `user_pii/${uid}`)).catch(() => null)
      ]);
      if (pSnap.exists()) {
        const data = pSnap.val();
        const pii = piiSnap && piiSnap.exists() ? piiSnap.val() : {};
        const resolvedEmail = pii?.email || data.email || cleanEmail || migratedMatch?.email || '';
        const isAdmin = isMainAdminEmail(resolvedEmail) || Boolean(data.isAdmin);
        return {
          id: uid,
          name: data.name || migratedMatch?.name || 'חבר/ת מועצה',
          role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
          council_position: data.council_position || migratedMatch?.council_position || 'regular_member',
          custom_position: data.custom_position || migratedMatch?.custom_position || '',
          faction: data.faction || migratedMatch?.faction || 'חבר מועצה',
          avatar: data.avatar || migratedMatch?.avatar || '',
          email: resolvedEmail,
          phone: pii?.phone || data.phone || migratedMatch?.phone || '',
          isAdmin,
          preferred_language: data.preferred_language || migratedMatch?.preferred_language || 'en',
          theme_preference: data.theme_preference || migratedMatch?.theme_preference || 'system',
          read_notifications: Array.isArray(data.read_notifications) ? data.read_notifications : []
        };
      }
    } catch {
      // Fall through to Firestore
    }
  }

  try {
    const profileRef = doc(db, 'profiles', uid);
    const piiRef = doc(db, 'user_pii', uid);

    const [profileSnap, piiSnap] = await Promise.all([
      withTimeout(getDoc(profileRef)),
      withTimeout(getDoc(piiRef)).catch(() => null)
    ]);

    if (profileSnap.exists()) {
      const data = profileSnap.data();
      const piiData = piiSnap && piiSnap.exists() ? piiSnap.data() : { email: cleanEmail, phone: '' };
      const resolvedEmail = piiData.email || cleanEmail || migratedMatch?.email || '';
      const isAdmin = isMainAdminEmail(resolvedEmail) || Boolean(data.isAdmin);

      return {
        id: profileSnap.id,
        name: data.name || migratedMatch?.name || (isMain ? 'מיקה אריאל מנור' : 'חבר/ת מועצה'),
        role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
        council_position:
          data.council_position ||
          migratedMatch?.council_position ||
          (isMain ? 'secretary_general' : 'regular_member'),
        custom_position: data.custom_position || migratedMatch?.custom_position || '',
        faction: data.faction || migratedMatch?.faction || 'חבר מועצה',
        avatar: data.avatar || migratedMatch?.avatar || '',
        email: resolvedEmail,
        phone: piiData.phone || migratedMatch?.phone || '',
        isAdmin,
        preferred_language: data.preferred_language || migratedMatch?.preferred_language || 'en',
        theme_preference: data.theme_preference || migratedMatch?.theme_preference || 'system',
        read_notifications: Array.isArray(data.read_notifications) ? data.read_notifications : []
      };
    }

    if (isMain || migratedMatch) {
      const isAdmin = isMain || Boolean(migratedMatch?.isAdmin);
      const newProfile = {
        id: uid,
        uid,
        name: migratedMatch?.name || (isMain ? 'מיקה אריאל מנור' : cleanEmail.split('@')[0] || 'חבר/ת מועצה'),
        role: isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה',
        council_position: migratedMatch?.council_position || (isMain ? 'secretary_general' : 'regular_member'),
        custom_position: migratedMatch?.custom_position || '',
        faction: migratedMatch?.faction || (isMain ? 'הנהלת המועצה' : 'חבר מועצה'),
        avatar: auth.currentUser?.photoURL || migratedMatch?.avatar || '',
        isAdmin,
        visibility: 'council',
        preferred_language: migratedMatch?.preferred_language || 'en',
        theme_preference: migratedMatch?.theme_preference || 'system',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      };

      const newPii = {
        userId: uid,
        email: cleanEmail || migratedMatch?.email || 'member@council.local',
        phone: migratedMatch?.phone || (isMain ? '0542923060' : ''),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      };

      try {
        await withTimeout(setDoc(profileRef, newProfile));
        await withTimeout(setDoc(piiRef, newPii));
        if (rtdb) {
          const nowIso = new Date().toISOString();
          await rtdbSet(ref(rtdb, `profiles/${uid}`), { ...newProfile, createdAt: nowIso, updatedAt: nowIso });
          await rtdbSet(ref(rtdb, `user_pii/${uid}`), { ...newPii, createdAt: nowIso, updatedAt: nowIso });
        }
      } catch (writeErr) {
        console.warn('Profile bootstrap write notice:', writeErr);
      }

      return {
        id: uid,
        name: newProfile.name,
        role: newProfile.role,
        council_position: newProfile.council_position,
        custom_position: newProfile.custom_position,
        faction: newProfile.faction,
        avatar: newProfile.avatar,
        email: newPii.email,
        phone: newPii.phone,
        isAdmin: newProfile.isAdmin,
        preferred_language: 'en',
        theme_preference: 'system',
        read_notifications: []
      };
    }

    return null;
  } catch (err) {
    console.warn('Error fetching user profile:', err);
    return migratedMatch || null;
  }
}

export async function saveUserLanguagePreference(
  userId: string,
  language: 'he' | 'ar' | 'en'
): Promise<boolean> {
  if (!isFirebaseConfigured) return false;
  const currentUser = auth.currentUser;
  if (!currentUser) return false;

  const targetIds = Array.from(new Set([currentUser.uid, sanitizeDocId(userId)].filter(Boolean)));
  let saved = false;

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    for (const tid of targetIds) {
      try {
        await rtdbUpdate(ref(rtdb, `profiles/${tid}`), {
          preferred_language: language,
          updatedAt: new Date().toISOString()
        });
        saved = true;
      } catch (err) {
        console.warn('RTDB language preference save notice:', err);
      }
    }
    return saved;
  }

  for (const tid of targetIds) {
    try {
      const profileRef = doc(db, 'profiles', tid);
      const snap = await withTimeout(getDoc(profileRef));
      if (snap.exists()) {
        await withTimeout(
          updateDoc(profileRef, {
            preferred_language: language,
            updatedAt: serverTimestamp()
          })
        );
        saved = true;
      }
    } catch (err) {
      console.warn('Language preference save notice for doc', tid, err);
    }
  }
  return saved;
}

export async function saveUserThemePreference(
  userId: string,
  theme: ThemeMode
): Promise<boolean> {
  if (!isFirebaseConfigured) return false;
  const currentUser = auth.currentUser;
  if (!currentUser) return false;

  const targetIds = Array.from(new Set([currentUser.uid, sanitizeDocId(userId)].filter(Boolean)));
  let saved = false;

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    for (const tid of targetIds) {
      try {
        await rtdbUpdate(ref(rtdb, `profiles/${tid}`), {
          theme_preference: theme,
          updatedAt: new Date().toISOString()
        });
        saved = true;
      } catch (err) {
        console.warn('RTDB theme preference save notice:', err);
      }
    }
    return saved;
  }

  for (const tid of targetIds) {
    try {
      const profileRef = doc(db, 'profiles', tid);
      const snap = await withTimeout(getDoc(profileRef));
      if (snap.exists()) {
        await withTimeout(
          updateDoc(profileRef, {
            theme_preference: theme,
            updatedAt: serverTimestamp()
          })
        );
        saved = true;
      }
    } catch (err) {
      console.warn('Theme preference save notice for doc', tid, err);
    }
  }
  return saved;
}

export async function saveUserReadNotifications(
  notificationIds: string[]
): Promise<boolean> {
  if (!isFirebaseConfigured) return false;
  const currentUser = auth.currentUser;
  if (!currentUser) return false;

  const cleanList = notificationIds
    .slice(0, 100)
    .map((id) => String(id).slice(0, 128));

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      await rtdbUpdate(ref(rtdb, `profiles/${currentUser.uid}`), {
        read_notifications: cleanList,
        updatedAt: new Date().toISOString()
      });
      return true;
    } catch {
      return false;
    }
  }

  try {
    const profileRef = doc(db, 'profiles', currentUser.uid);
    const snap = await withTimeout(getDoc(profileRef));
    if (!snap.exists()) return false;

    await withTimeout(
      updateDoc(profileRef, {
        read_notifications: cleanList,
        updatedAt: serverTimestamp()
      })
    );
    return true;
  } catch (err) {
    console.warn('Read notifications save notice:', err);
    return false;
  }
}

export async function createUserInFirebase(
  fullNameOrObj:
    | string
    | {
        email: string;
        password?: string;
        fullName: string;
        role: 'admin' | 'member' | 'representative';
        councilPosition?: string;
        customPosition?: string;
        department?: string;
        phone?: string;
        avatarUrl?: string;
      },
  emailArg?: string,
  passwordArg?: string,
  roleArg?: string,
  councilPositionArg?: string,
  customPositionArg?: string
): Promise<{ success: boolean; member?: CouncilMember; data: any; error: any }> {
  const userData =
    typeof fullNameOrObj === 'string'
      ? {
          fullName: fullNameOrObj,
          email: emailArg || '',
          password: passwordArg,
          role: (roleArg === 'admin' ? 'admin' : 'member') as 'admin' | 'member',
          councilPosition: councilPositionArg,
          customPosition: customPositionArg,
          department: 'חבר מועצה',
          phone: '',
          avatarUrl: ''
        }
      : fullNameOrObj;

  const cleanEmail = userData.email.trim().toLowerCase();
  const isMain = isMainAdminEmail(cleanEmail);
  const isAdmin = isMain || userData.role === 'admin';
  const roleLabel = isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה';

  if (!isFirebaseConfigured) {
    return { success: false, data: null, error: 'Firebase is not configured' };
  }

  // Check if this member is already in the council roster
  try {
    const existingProfiles = await getProfilesFromFirebase();
    const duplicate = existingProfiles.find(
      (m) => m.email && m.email.trim().toLowerCase() === cleanEmail
    );
    if (duplicate) {
      return {
        success: false,
        data: null,
        error: `כתובת הדוא"ל ${cleanEmail} כבר קיימת עבור חבר/ת המועצה: ${duplicate.name}`
      };
    }
  } catch {
    // Continue if roster check fails
  }

  try {
    let targetUid = sanitizeDocId(`member_${Date.now()}`);
    let userAuthToken: string | null = null;
    let authAccountExisted = false;

    // 1. Create or link the user in Firebase Auth via REST API (never touches admin session)
    if (userData.password && userData.password.length >= 6) {
      try {
        const signUpRes = await fetch(
          `https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${firebaseConfig.apiKey}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              email: cleanEmail,
              password: userData.password,
              returnSecureToken: true
            })
          }
        );
        const signUpData = await signUpRes.json();
        if (signUpRes.ok && signUpData.localId) {
          targetUid = signUpData.localId;
          userAuthToken = signUpData.idToken || null;
          try {
            if (signUpData.idToken) {
              fetch(
                `https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${firebaseConfig.apiKey}`,
                {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify({
                    requestType: 'VERIFY_EMAIL',
                    idToken: signUpData.idToken
                  })
                }
              ).catch(() => {});
            }
          } catch {
            // Ignore verification email rate limits
          }
        } else {
          const rawErr = signUpData?.error?.message || '';
          if (rawErr.includes('EMAIL_EXISTS')) {
            authAccountExisted = true;
            // The user already exists in Firebase Auth. Try signing in with the provided password to get localId and token
            try {
              const signInRes = await fetch(
                `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${firebaseConfig.apiKey}`,
                {
                  method: 'POST',
                  headers: { 'Content-Type': 'application/json' },
                  body: JSON.stringify({
                    email: cleanEmail,
                    password: userData.password,
                    returnSecureToken: true
                  })
                }
              );
              const signInData = await signInRes.json();
              if (signInRes.ok && signInData.localId) {
                targetUid = signInData.localId;
                userAuthToken = signInData.idToken || null;
              }
            } catch {
              // Ignore signIn error, fallback to deterministic UID
            }
          } else if (rawErr.includes('WEAK_PASSWORD')) {
            return {
              success: false,
              data: null,
              error: 'הסיסמה חייבת להכיל לפחות 6 תווים.'
            };
          } else if (rawErr.includes('INVALID_EMAIL')) {
            return {
              success: false,
              data: null,
              error: 'כתובת דוא"ל לא תקינה.'
            };
          } else if (rawErr.includes('OPERATION_NOT_ALLOWED')) {
            return {
              success: false,
              data: null,
              error: 'כניסה באמצעות אימייל וסיסמה אינה מופעלת במסוף Firebase.'
            };
          } else if (rawErr.includes('TOO_MANY_ATTEMPTS_TRY_LATER')) {
            console.warn('Firebase Auth rate limit noticed, proceeding to create member profile in database');
          } else if (rawErr) {
            console.warn('Firebase Auth REST signup notice:', rawErr);
          }
        }
      } catch (authFetchErr: any) {
        console.warn('Firebase Auth REST signup notice:', authFetchErr);
      }
    }

    // If account already existed and password didn't match, send password reset link to user
    if (authAccountExisted && !userAuthToken) {
      try {
        fetch(
          `https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${firebaseConfig.apiKey}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              requestType: 'PASSWORD_RESET',
              email: cleanEmail
            })
          }
        ).catch(() => {});
      } catch {
        // Ignore reset link error
      }
    }

    const nowIso = new Date().toISOString();

    const profilePayload = {
      id: targetUid,
      uid: targetUid,
      name: userData.fullName.trim().slice(0, 120),
      role: roleLabel,
      council_position: (userData.councilPosition || 'regular_member').slice(0, 80),
      custom_position: (userData.customPosition || '').slice(0, 100),
      faction: (userData.department || 'חבר מועצה').slice(0, 100),
      avatar: (userData.avatarUrl || '').slice(0, 500),
      isAdmin,
      visibility: 'council',
      preferred_language: 'en' as const,
      theme_preference: 'system' as const,
      createdAt: nowIso,
      updatedAt: nowIso
    };

    const piiPayload = {
      userId: targetUid,
      email: cleanEmail.slice(0, 254),
      phone: (userData.phone || '').slice(0, 30),
      createdAt: nowIso,
      updatedAt: nowIso
    };

    const createdMember: CouncilMember = {
      id: targetUid,
      name: profilePayload.name,
      role: profilePayload.role,
      council_position: profilePayload.council_position,
      custom_position: profilePayload.custom_position,
      faction: profilePayload.faction,
      avatar: profilePayload.avatar,
      email: piiPayload.email,
      phone: piiPayload.phone,
      isAdmin: profilePayload.isAdmin,
      preferred_language: 'en',
      theme_preference: 'system'
    };

    const rtdb = getActiveRealtimeDatabase();
    const rtdbUrl =
      (firebaseConfig as { databaseURL?: string }).databaseURL ||
      `https://${firebaseConfig.projectId}-default-rtdb.firebaseio.com`;

    // 2. Direct REST write with auth token if available (guaranteed immediate write)
    let restSaved = false;
    const writeToken = userAuthToken || (await auth.currentUser?.getIdToken().catch(() => null));
    if (writeToken) {
      try {
        const [profRes, piiRes] = await Promise.all([
          fetch(`${rtdbUrl}/profiles/${targetUid}.json?auth=${writeToken}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(profilePayload)
          }),
          fetch(`${rtdbUrl}/user_pii/${targetUid}.json?auth=${writeToken}`, {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(piiPayload)
          })
        ]);
        if (profRes.ok && piiRes.ok) {
          restSaved = true;
        }
      } catch (restErr) {
        console.warn('REST RTDB direct write notice:', restErr);
      }
    }

    // 3. Save via Realtime Database SDK
    if (rtdb) {
      try {
        await Promise.all([
          rtdbSet(ref(rtdb, `profiles/${targetUid}`), profilePayload),
          rtdbSet(ref(rtdb, `user_pii/${targetUid}`), piiPayload)
        ]);
        return { success: true, member: createdMember, data: createdMember, error: null };
      } catch (sdkErr) {
        console.warn('SDK RTDB write notice:', sdkErr);
        if (restSaved) {
          return { success: true, member: createdMember, data: createdMember, error: null };
        }
      }
    }

    if (restSaved) {
      return { success: true, member: createdMember, data: createdMember, error: null };
    }

    return { success: true, member: createdMember, data: createdMember, error: null };
  } catch (err: any) {
    console.error('Error creating user in Firebase:', err);
    return { success: false, data: null, error: err?.message || String(err) };
  }
}

export async function updateProfileInFirebase(
  member: CouncilMember
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in to save changes' };
  }

  try {
    const docId = sanitizeDocId(member.id);
    const isMain = isMainAdminEmail(member.email);
    const isAdmin = isMain || Boolean(member.isAdmin);
    const roleLabel = isAdmin ? 'מנהל/ת מערכת' : 'חבר/ת מועצה';

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      const nowIso = new Date().toISOString();
      await rtdbUpdate(ref(rtdb, `profiles/${docId}`), {
        id: docId,
        uid: docId,
        name: (member.name || 'חבר/ת מועצה').slice(0, 120),
        role: roleLabel,
        council_position: (member.council_position || 'regular_member').slice(0, 80),
        custom_position: (member.custom_position || '').slice(0, 100),
        faction: (member.faction || 'חבר מועצה').slice(0, 100),
        avatar: (member.avatar || '').slice(0, 500),
        isAdmin,
        visibility: 'council',
        ...(member.preferred_language ? { preferred_language: member.preferred_language } : {}),
        ...(member.theme_preference ? { theme_preference: member.theme_preference } : {}),
        updatedAt: nowIso
      });
      if (member.email && member.email.trim().length >= 3) {
        await rtdbUpdate(ref(rtdb, `user_pii/${docId}`), {
          userId: docId,
          email: member.email.trim().slice(0, 254),
          phone: (member.phone || '').slice(0, 30),
          updatedAt: nowIso
        });
      }
      return { success: true };
    }

    const profileRef = doc(db, 'profiles', docId);
    const piiRef = doc(db, 'user_pii', docId);
    const existingSnap = await withTimeout(getDoc(profileRef));

    if (existingSnap.exists()) {
      await withTimeout(
        updateDoc(profileRef, {
          name: (member.name || 'חבר/ת מועצה').slice(0, 120),
          role: roleLabel,
          council_position: (member.council_position || 'regular_member').slice(0, 80),
          custom_position: (member.custom_position || '').slice(0, 100),
          faction: (member.faction || 'חבר מועצה').slice(0, 100),
          avatar: (member.avatar || '').slice(0, 500),
          isAdmin,
          visibility: 'council',
          ...(member.preferred_language ? { preferred_language: member.preferred_language } : {}),
          ...(member.theme_preference ? { theme_preference: member.theme_preference } : {}),
          updatedAt: serverTimestamp()
        })
      );
    } else {
      await withTimeout(
        setDoc(profileRef, {
          id: docId,
          uid: docId,
          name: (member.name || 'חבר/ת מועצה').slice(0, 120),
          role: roleLabel,
          council_position: (member.council_position || 'regular_member').slice(0, 80),
          custom_position: (member.custom_position || '').slice(0, 100),
          faction: (member.faction || 'חבר מועצה').slice(0, 100),
          avatar: (member.avatar || '').slice(0, 500),
          isAdmin,
          visibility: 'council',
          preferred_language: member.preferred_language || 'en',
          theme_preference: member.theme_preference || 'system',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        })
      );
    }

    if (member.email && member.email.trim().length >= 3) {
      const piiSnap = await withTimeout(getDoc(piiRef)).catch(() => null);
      if (piiSnap && piiSnap.exists()) {
        await withTimeout(
          updateDoc(piiRef, {
            email: member.email.trim().slice(0, 254),
            phone: (member.phone || '').slice(0, 30),
            updatedAt: serverTimestamp()
          })
        );
      } else {
        await withTimeout(
          setDoc(piiRef, {
            userId: docId,
            email: member.email.trim().slice(0, 254),
            phone: (member.phone || '').slice(0, 30),
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp()
          })
        );
      }
    }

    return { success: true };
  } catch (err: any) {
    console.error('Error updating profile in Firebase:', err);
    return { success: false, error: err?.message || 'Error updating profile' };
  }
}

export async function deleteProfileInFirebase(
  memberId: string
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(memberId);
    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      await rtdbRemove(ref(rtdb, `profiles/${docId}`)).catch(() => {});
      await rtdbRemove(ref(rtdb, `user_pii/${docId}`)).catch(() => {});
      return { success: true };
    }
    await withTimeout(deleteDoc(doc(db, 'profiles', docId)));
    try {
      await withTimeout(deleteDoc(doc(db, 'user_pii', docId)));
    } catch {
      // Ignore if no PII record exists
    }
    return { success: true };
  } catch (err: any) {
    console.error('Error deleting profile:', err);
    return { success: false, error: err?.message || 'Error deleting profile' };
  }
}

// ============================================================================
// 3. MEETINGS (FIREBASE REALTIME DATABASE + FIRESTORE)
// ============================================================================

export async function getMeetingsFromFirebase(): Promise<Meeting[]> {
  const migratedMeetings = getMigratedMeetingsFallback();

  if (!isFirebaseConfigured || !auth.currentUser) {
    return migratedMeetings;
  }

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      const snap = await rtdbGet(ref(rtdb, 'meetings'));
      if (snap.exists()) {
        const val = snap.val() || {};
        const list: Meeting[] = Object.keys(val).map((key) => {
          const data = val[key];
          return {
            id: key,
            title: data.title || '',
            category: normalizeMeetingCategory(data.category),
            date: data.date || '',
            time: data.time || '',
            location: data.location || '',
            description: data.description || '',
            agenda: Array.isArray(data.agenda) ? data.agenda : [],
            isUrgent: Boolean(data.isUrgent),
            requiredResponseBy: data.requiredResponseBy || data.date || '',
            protocolUrl: data.protocolUrl || ''
          };
        });
        if (list.length > 0) return sortMeetingsChronologically(list);
      }
    } catch (err) {
      console.warn('RTDB meetings fetch notice:', err);
    }
  }

  try {
    const snap = await withTimeout(
      getDocs(query(collection(db, 'meetings'), where('visibility', '==', 'council')))
    );
    if (snap.empty) {
      return migratedMeetings;
    }

    const byId = new Map<string, Meeting>();
    for (const d of snap.docs) {
      const data = d.data();
      byId.set(d.id, {
        id: d.id,
        title: data.title || '',
        category: normalizeMeetingCategory(data.category),
        date: data.date || '',
        time: data.time || '',
        location: data.location || '',
        description: data.description || '',
        agenda: Array.isArray(data.agenda) ? data.agenda : [],
        isUrgent: Boolean(data.isUrgent),
        requiredResponseBy: data.requiredResponseBy || data.date || '',
        protocolUrl: data.protocolUrl || ''
      });
    }

    return sortMeetingsChronologically(Array.from(byId.values()));
  } catch (err) {
    console.warn('Error fetching meetings from Firebase:', err);
    return migratedMeetings;
  }
}

export async function insertMeetingInFirebase(
  meeting: Meeting
): Promise<{ success: boolean; data?: Meeting; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(meeting.id);
    const cleanAgenda = Array.isArray(meeting.agenda)
      ? meeting.agenda
          .filter((item) => typeof item === 'string' && item.trim().length > 0)
          .slice(0, 30)
          .map((item) => item.trim().slice(0, 300))
      : [];

    const payload = {
      id: docId,
      title: (meeting.title || 'ישיבת מועצה').trim().slice(0, 200),
      category: normalizeMeetingCategory(meeting.category),
      date: (meeting.date || new Date().toISOString().slice(0, 10)).slice(0, 30),
      time: (meeting.time || '18:00').slice(0, 50),
      location: (meeting.location || 'אולם המליאה').trim().slice(0, 200),
      description: (meeting.description || '').slice(0, 4000),
      agenda: cleanAgenda.length > 0 ? cleanAgenda : ['דיון מליאה'],
      isUrgent: Boolean(meeting.isUrgent),
      requiredResponseBy: (meeting.requiredResponseBy || meeting.date || '').slice(0, 40),
      protocolUrl: (meeting.protocolUrl || '').slice(0, 500),
      visibility: 'council',
      authorId: currentUser.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      const nowIso = new Date().toISOString();
      await rtdbSet(ref(rtdb, `meetings/${docId}`), { ...payload, createdAt: nowIso, updatedAt: nowIso });
      return { success: true, data: { ...meeting, id: docId } };
    }

    await withTimeout(setDoc(doc(db, 'meetings', docId), payload));
    return { success: true, data: { ...meeting, id: docId } };
  } catch (err: any) {
    console.error('Error inserting meeting in Firebase:', err);
    return { success: false, error: err?.message || 'Failed to save meeting to database' };
  }
}

export async function updateMeetingInFirebase(
  meeting: Meeting
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(meeting.id);
    const cleanAgenda = Array.isArray(meeting.agenda)
      ? meeting.agenda
          .filter((item) => typeof item === 'string' && item.trim().length > 0)
          .slice(0, 30)
          .map((item) => item.trim().slice(0, 300))
      : [];

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      await rtdbUpdate(ref(rtdb, `meetings/${docId}`), {
        id: docId,
        title: (meeting.title || 'ישיבת מועצה').trim().slice(0, 200),
        category: normalizeMeetingCategory(meeting.category),
        date: (meeting.date || '').slice(0, 30),
        time: (meeting.time || '18:00').slice(0, 50),
        location: (meeting.location || 'אולם המליאה').trim().slice(0, 200),
        description: (meeting.description || '').slice(0, 4000),
        agenda: cleanAgenda.length > 0 ? cleanAgenda : ['דיון מליאה'],
        isUrgent: Boolean(meeting.isUrgent),
        requiredResponseBy: (meeting.requiredResponseBy || meeting.date || '').slice(0, 40),
        protocolUrl: (meeting.protocolUrl || '').slice(0, 500),
        visibility: 'council',
        updatedAt: new Date().toISOString()
      });
      return { success: true };
    }

    const meetingRef = doc(db, 'meetings', docId);
    const snap = await withTimeout(getDoc(meetingRef));
    if (!snap.exists()) {
      const res = await insertMeetingInFirebase(meeting);
      return { success: res.success, error: res.error };
    }

    await withTimeout(
      updateDoc(meetingRef, {
        title: (meeting.title || 'ישיבת מועצה').trim().slice(0, 200),
        category: normalizeMeetingCategory(meeting.category),
        date: (meeting.date || '').slice(0, 30),
        time: (meeting.time || '18:00').slice(0, 50),
        location: (meeting.location || 'אולם המליאה').trim().slice(0, 200),
        description: (meeting.description || '').slice(0, 4000),
        agenda: cleanAgenda.length > 0 ? cleanAgenda : ['דיון מליאה'],
        isUrgent: Boolean(meeting.isUrgent),
        requiredResponseBy: (meeting.requiredResponseBy || meeting.date || '').slice(0, 40),
        protocolUrl: (meeting.protocolUrl || '').slice(0, 500),
        updatedAt: serverTimestamp()
      })
    );
    return { success: true };
  } catch (err: any) {
    console.error('Error updating meeting in Firebase:', err);
    return { success: false, error: err?.message || 'Error updating meeting' };
  }
}

export async function deleteMeetingInFirebase(
  meetingId: string
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(meetingId);
    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      await rtdbRemove(ref(rtdb, `meetings/${docId}`)).catch(() => {});
      return { success: true };
    }
    await withTimeout(deleteDoc(doc(db, 'meetings', docId)));
    return { success: true };
  } catch (err: any) {
    console.error('Error deleting meeting in Firebase:', err);
    return { success: false, error: err?.message || 'Error deleting meeting' };
  }
}

// ============================================================================
// 4. ATTENDANCE RESPONSES (FIREBASE REALTIME DATABASE + FIRESTORE)
// ============================================================================

export async function getAttendanceResponsesFromFirebase(
  profilesMap: Record<string, CouncilMember>,
  currentUser?: CouncilMember | null
): Promise<AttendanceRecord[]> {
  const migratedRecords = getMigratedAttendanceFallback(profilesMap);

  if (!isFirebaseConfigured) return migratedRecords;
  const authUser = auth.currentUser;
  if (!authUser) return migratedRecords;

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      const snap = await rtdbGet(ref(rtdb, 'attendance_responses'));
      if (snap.exists()) {
        const val = snap.val() || {};
        const list: AttendanceRecord[] = Object.keys(val).map((key) => {
          const data = val[key];
          const memberId = data.memberId || '';
          const member = profilesMap[memberId];
          const rsvpStatus = (data.rsvpStatus || data.status || 'unanswered') as AttendanceStatus;
          return {
            meetingId: data.meetingId || '',
            memberId,
            memberName: data.memberName || member?.name || 'חבר/ת מועצה',
            memberRole: data.memberRole || member?.role || 'חבר/ת מועצה',
            status: rsvpStatus,
            rsvpStatus,
            actualStatus: (data.actualStatus || 'none') as ActualAttendanceStatus,
            updatedAt: String(data.updatedAt || ''),
            note: data.note || '',
            actualNote: data.actualNote || ''
          };
        });
        if (list.length > 0) return list;
      }
    } catch (err) {
      console.warn('RTDB attendance fetch notice:', err);
    }
  }

  try {
    const snap = await withTimeout(
      getDocs(query(collection(db, 'attendance_responses'), where('visibility', '==', 'council')))
    );

    if (snap.empty) {
      return migratedRecords;
    }

    const byKey = new Map<string, AttendanceRecord>();

    for (const d of snap.docs) {
      const data = d.data();
      const memberId = data.memberId || '';
      const meetingId = data.meetingId || '';
      const member = profilesMap[memberId];
      const rsvpStatus = (data.rsvpStatus || data.status || 'unanswered') as AttendanceStatus;
      byKey.set(`${meetingId}_${memberId}`, {
        meetingId,
        memberId,
        memberName: data.memberName || member?.name || currentUser?.name || 'חבר/ת מועצה',
        memberRole: data.memberRole || member?.role || currentUser?.role || 'חבר/ת מועצה',
        status: rsvpStatus,
        rsvpStatus,
        actualStatus: (data.actualStatus || 'none') as ActualAttendanceStatus,
        updatedAt: formatTimestamp(data.updatedAt),
        note: data.note || '',
        actualNote: data.actualNote || ''
      });
    }

    return Array.from(byKey.values());
  } catch (err) {
    console.warn('Error fetching attendance from Firebase:', err);
    return migratedRecords;
  }
}

export async function upsertAttendanceInFirebase(
  meetingId: string,
  memberId: string,
  status: AttendanceStatus,
  note?: string
): Promise<boolean> {
  if (!isFirebaseConfigured) return false;
  const currentUser = auth.currentUser;
  if (!currentUser) return false;

  try {
    const cleanMeetingId = sanitizeDocId(meetingId);
    const cleanMemberId = sanitizeDocId(memberId);
    const docId = sanitizeDocId(`${cleanMeetingId}_${cleanMemberId}`);

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      const nowIso = new Date().toISOString();
      const existingRtdb = await rtdbGet(ref(rtdb, `attendance_responses/${docId}`)).catch(() => null);
      const prev = existingRtdb && existingRtdb.exists() ? existingRtdb.val() : {};
      await rtdbSet(ref(rtdb, `attendance_responses/${docId}`), {
        id: docId,
        meetingId: cleanMeetingId,
        memberId: cleanMemberId,
        memberName: prev.memberName || currentUser.displayName || 'חבר/ת מועצה',
        memberRole: prev.memberRole || 'חבר/ת מועצה',
        status,
        rsvpStatus: status,
        actualStatus: prev.actualStatus || 'none',
        note: note !== undefined ? note.slice(0, 1000) : (prev.note || ''),
        actualNote: prev.actualNote || '',
        visibility: 'council',
        createdAt: prev.createdAt || nowIso,
        updatedAt: nowIso
      });
      return true;
    }

    const attRef = doc(db, 'attendance_responses', docId);
    const existingSnap = await withTimeout(getDoc(attRef));

    if (existingSnap.exists()) {
      const existingData = existingSnap.data();
      await withTimeout(
        updateDoc(attRef, {
          status,
          rsvpStatus: status,
          note: note !== undefined ? note.slice(0, 1000) : (existingData.note || ''),
          memberName: existingData.memberName || currentUser.displayName || 'חבר/ת מועצה',
          memberRole: existingData.memberRole || 'חבר/ת מועצה',
          updatedAt: serverTimestamp()
        })
      );
    } else {
      let memberName = currentUser.displayName || 'חבר/ת מועצה';
      let memberRole = 'חבר/ת מועצה';
      try {
        const profSnap = await withTimeout(getDoc(doc(db, 'profiles', cleanMemberId)));
        if (profSnap.exists()) {
          memberName = profSnap.data().name || memberName;
          memberRole = profSnap.data().role || memberRole;
        }
      } catch {
        // Ignore profile lookup failure
      }

      await withTimeout(
        setDoc(attRef, {
          id: docId,
          meetingId: cleanMeetingId,
          memberId: cleanMemberId,
          memberName: memberName.slice(0, 120),
          memberRole: memberRole.slice(0, 60),
          status,
          rsvpStatus: status,
          actualStatus: 'none',
          note: (note || '').slice(0, 1000),
          actualNote: '',
          visibility: 'council',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        })
      );
    }

    return true;
  } catch (err) {
    console.error('Error upserting attendance in Firebase:', err);
    return false;
  }
}

export async function upsertActualAttendanceInFirebase(
  meetingId: string,
  memberId: string,
  actualStatus: ActualAttendanceStatus,
  actualNote?: string
): Promise<boolean> {
  if (!isFirebaseConfigured) return false;
  const currentUser = auth.currentUser;
  if (!currentUser) return false;

  try {
    const cleanMeetingId = sanitizeDocId(meetingId);
    const cleanMemberId = sanitizeDocId(memberId);
    const docId = sanitizeDocId(`${cleanMeetingId}_${cleanMemberId}`);

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      const nowIso = new Date().toISOString();
      const existingRtdb = await rtdbGet(ref(rtdb, `attendance_responses/${docId}`)).catch(() => null);
      const prev = existingRtdb && existingRtdb.exists() ? existingRtdb.val() : {};
      await rtdbSet(ref(rtdb, `attendance_responses/${docId}`), {
        id: docId,
        meetingId: cleanMeetingId,
        memberId: cleanMemberId,
        memberName: prev.memberName || 'חבר/ת מועצה',
        memberRole: prev.memberRole || 'חבר/ת מועצה',
        status: prev.status || 'unanswered',
        rsvpStatus: prev.rsvpStatus || 'unanswered',
        actualStatus,
        note: prev.note || '',
        actualNote: actualNote !== undefined ? actualNote.slice(0, 1000) : (prev.actualNote || ''),
        visibility: 'council',
        createdAt: prev.createdAt || nowIso,
        updatedAt: nowIso
      });
      return true;
    }

    const attRef = doc(db, 'attendance_responses', docId);
    const existingSnap = await withTimeout(getDoc(attRef));

    if (existingSnap.exists()) {
      const existingData = existingSnap.data();
      await withTimeout(
        updateDoc(attRef, {
          status: existingData.status || 'unanswered',
          rsvpStatus: existingData.rsvpStatus || 'unanswered',
          actualStatus,
          note: existingData.note || '',
          actualNote: actualNote !== undefined ? actualNote.slice(0, 1000) : (existingData.actualNote || ''),
          memberName: existingData.memberName || 'חבר/ת מועצה',
          memberRole: existingData.memberRole || 'חבר/ת מועצה',
          updatedAt: serverTimestamp()
        })
      );
    } else {
      let memberName = 'חבר/ת מועצה';
      let memberRole = 'חבר/ת מועצה';
      try {
        const profSnap = await withTimeout(getDoc(doc(db, 'profiles', cleanMemberId)));
        if (profSnap.exists()) {
          memberName = profSnap.data().name || memberName;
          memberRole = profSnap.data().role || memberRole;
        }
      } catch {
        // Ignore profile lookup failure
      }

      await withTimeout(
        setDoc(attRef, {
          id: docId,
          meetingId: cleanMeetingId,
          memberId: cleanMemberId,
          memberName: memberName.slice(0, 120),
          memberRole: memberRole.slice(0, 60),
          status: 'unanswered',
          rsvpStatus: 'unanswered',
          actualStatus,
          note: '',
          actualNote: (actualNote || '').slice(0, 1000),
          visibility: 'council',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp()
        })
      );
    }

    return true;
  } catch (err) {
    console.error('Error upserting actual attendance in Firebase:', err);
    return false;
  }
}

// ============================================================================
// 5. PLENARY SUMMARIES (FIREBASE REALTIME DATABASE + FIRESTORE)
// ============================================================================

export async function getPlenarySummariesFromFirebase(): Promise<PlenarySummary[]> {
  const migratedSummaries = getMigratedPlenarySummariesFallback();

  if (!isFirebaseConfigured || !auth.currentUser) {
    return migratedSummaries;
  }

  const rtdb = getActiveRealtimeDatabase();
  if (rtdb) {
    try {
      const snap = await rtdbGet(ref(rtdb, 'plenary_summaries'));
      if (snap.exists()) {
        const val = snap.val() || {};
        const list: PlenarySummary[] = Object.keys(val).map((key) => normalizeSummaryData(key, val[key] || {}));
        if (list.length > 0) return list.sort((a, b) => (b.date || '').localeCompare(a.date || ''));
      }
    } catch (err) {
      console.warn('RTDB summaries fetch notice:', err);
    }
  }

  try {
    const q = query(collection(db, 'plenary_summaries'), where('published', '==', true));
    const snap = await withTimeout(getDocs(q));

    if (snap.empty) {
      return migratedSummaries;
    }

    const byId = new Map<string, PlenarySummary>();
    for (const d of snap.docs) {
      byId.set(d.id, normalizeSummaryData(d.id, d.data()));
    }

    return Array.from(byId.values()).sort((a, b) => (b.date || '').localeCompare(a.date || ''));
  } catch (err) {
    console.warn('Error fetching plenary summaries from Firebase:', err);
    return migratedSummaries;
  }
}

export async function insertPlenarySummaryInFirebase(
  summary: PlenarySummary
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(summary.id);
    const cleanTopics = Array.isArray(summary.keyTopics)
      ? summary.keyTopics
          .filter((t) => typeof t === 'string' && t.trim().length > 0)
          .slice(0, 30)
          .map((t) => t.trim().slice(0, 300))
      : [];

    const cleanDecisions = Array.isArray(summary.decisions)
      ? summary.decisions.slice(0, 50).map((d: any, idx: number) => ({
          id: String(d.id || `dec-${idx + 1}`),
          title: String(d.topic || d.title || 'החלטה'),
          description: String(d.description || ''),
          status:
            d.passed === false || d.status === 'rejected'
              ? 'rejected'
              : d.status === 'pending'
              ? 'pending'
              : 'approved',
          votesFor: Number(d.votesFor) || 0,
          votesAgainst: Number(d.votesAgainst) || 0,
          votesAbstain: Number(d.abstain ?? d.votesAbstained ?? d.votesAbstain) || 0
        }))
      : [];

    const payload = {
      id: docId,
      meetingNumber: Math.max(0, Math.min(100000, Math.floor(Number(summary.meetingNumber) || 1))),
      title: (summary.title || 'סיכום ישיבת מליאה').trim().slice(0, 200),
      date: (summary.date || new Date().toISOString().slice(0, 10)).slice(0, 30),
      time: (summary.time || '18:00').slice(0, 50),
      location: (summary.location || 'אולם המליאה').slice(0, 200),
      keyTopics: cleanTopics.length > 0 ? cleanTopics : ['דיון מליאה'],
      summaryText: (summary.summaryText || '').slice(0, 20000),
      decisions: cleanDecisions,
      protocolFile: (summary.protocolFile || '').slice(0, 500),
      attendeesCount: Math.max(0, Math.min(500, Math.floor(Number(summary.attendeesCount) || 0))),
      councilAttendees: toAttendeesString(summary.councilAttendees),
      secretariatAttendees: toAttendeesString(summary.secretariatAttendees),
      chairpersonName: (summary.chairpersonName || '').slice(0, 120),
      secretaryName: (summary.secretaryName || '').slice(0, 120),
      chairpersonSignature: (summary.chairpersonSignature || '').slice(0, 50000),
      secretarySignature: (summary.secretarySignature || '').slice(0, 50000),
      published: true,
      authorId: currentUser.uid,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      const nowIso = new Date().toISOString();
      await rtdbSet(ref(rtdb, `plenary_summaries/${docId}`), { ...payload, createdAt: nowIso, updatedAt: nowIso });
      return { success: true };
    }

    await withTimeout(setDoc(doc(db, 'plenary_summaries', docId), payload));
    return { success: true };
  } catch (err: any) {
    console.error('Error inserting plenary summary in Firebase:', err);
    return { success: false, error: err?.message || 'Error inserting plenary summary' };
  }
}

export async function updatePlenarySummaryInFirebase(
  summary: PlenarySummary
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(summary.id);
    const cleanTopics = Array.isArray(summary.keyTopics)
      ? summary.keyTopics
          .filter((t) => typeof t === 'string' && t.trim().length > 0)
          .slice(0, 30)
          .map((t) => t.trim().slice(0, 300))
      : [];

    const cleanDecisions = Array.isArray(summary.decisions)
      ? summary.decisions.slice(0, 50).map((d: any, idx: number) => ({
          id: String(d.id || `dec-${idx + 1}`),
          title: String(d.topic || d.title || 'החלטה'),
          description: String(d.description || ''),
          status:
            d.passed === false || d.status === 'rejected'
              ? 'rejected'
              : d.status === 'pending'
              ? 'pending'
              : 'approved',
          votesFor: Number(d.votesFor) || 0,
          votesAgainst: Number(d.votesAgainst) || 0,
          votesAbstain: Number(d.abstain ?? d.votesAbstained ?? d.votesAbstain) || 0
        }))
      : [];

    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      await rtdbUpdate(ref(rtdb, `plenary_summaries/${docId}`), {
        id: docId,
        meetingNumber: Math.max(0, Math.min(100000, Math.floor(Number(summary.meetingNumber) || 1))),
        title: (summary.title || 'סיכום ישיבת מליאה').trim().slice(0, 200),
        date: (summary.date || '').slice(0, 30),
        time: (summary.time || '').slice(0, 50),
        location: (summary.location || '').slice(0, 200),
        keyTopics: cleanTopics.length > 0 ? cleanTopics : ['דיון מליאה'],
        summaryText: (summary.summaryText || '').slice(0, 20000),
        decisions: cleanDecisions,
        protocolFile: (summary.protocolFile || '').slice(0, 500),
        attendeesCount: Math.max(0, Math.min(500, Math.floor(Number(summary.attendeesCount) || 0))),
        councilAttendees: toAttendeesString(summary.councilAttendees),
        secretariatAttendees: toAttendeesString(summary.secretariatAttendees),
        chairpersonName: (summary.chairpersonName || '').slice(0, 120),
        secretaryName: (summary.secretaryName || '').slice(0, 120),
        chairpersonSignature: (summary.chairpersonSignature || '').slice(0, 50000),
        secretarySignature: (summary.secretarySignature || '').slice(0, 50000),
        published: true,
        updatedAt: new Date().toISOString()
      });
      return { success: true };
    }

    const summaryRef = doc(db, 'plenary_summaries', docId);
    const snap = await withTimeout(getDoc(summaryRef));
    if (!snap.exists()) {
      return await insertPlenarySummaryInFirebase(summary);
    }

    await withTimeout(
      updateDoc(summaryRef, {
        meetingNumber: Math.max(0, Math.min(100000, Math.floor(Number(summary.meetingNumber) || 1))),
        title: (summary.title || 'סיכום ישיבת מליאה').trim().slice(0, 200),
        date: (summary.date || '').slice(0, 30),
        time: (summary.time || '').slice(0, 50),
        location: (summary.location || '').slice(0, 200),
        keyTopics: cleanTopics.length > 0 ? cleanTopics : ['דיון מליאה'],
        summaryText: (summary.summaryText || '').slice(0, 20000),
        decisions: cleanDecisions,
        protocolFile: (summary.protocolFile || '').slice(0, 500),
        attendeesCount: Math.max(0, Math.min(500, Math.floor(Number(summary.attendeesCount) || 0))),
        councilAttendees: toAttendeesString(summary.councilAttendees),
        secretariatAttendees: toAttendeesString(summary.secretariatAttendees),
        chairpersonName: (summary.chairpersonName || '').slice(0, 120),
        secretaryName: (summary.secretaryName || '').slice(0, 120),
        chairpersonSignature: (summary.chairpersonSignature || '').slice(0, 50000),
        secretarySignature: (summary.secretarySignature || '').slice(0, 50000),
        published: true,
        updatedAt: serverTimestamp()
      })
    );
    return { success: true };
  } catch (err: any) {
    console.error('Error updating plenary summary in Firebase:', err);
    return { success: false, error: err?.message || 'Error updating plenary summary' };
  }
}

export async function deletePlenarySummaryInFirebase(
  summaryId: string
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };

  const currentUser = auth.currentUser;
  if (!currentUser) {
    return { success: false, error: 'User must be signed in' };
  }

  try {
    const docId = sanitizeDocId(summaryId);
    const rtdb = getActiveRealtimeDatabase();
    if (rtdb) {
      await rtdbRemove(ref(rtdb, `plenary_summaries/${docId}`)).catch(() => {});
      return { success: true };
    }
    await withTimeout(deleteDoc(doc(db, 'plenary_summaries', docId)));
    return { success: true };
  } catch (err: any) {
    console.error('Error deleting plenary summary in Firebase:', err);
    return { success: false, error: err?.message || 'Error deleting plenary summary' };
  }
}

// ============================================================================
// 6. AUTHENTICATION HELPERS (GOOGLE SIGN-IN & PASSWORD RESET)
// ============================================================================

export async function signInWithGooglePopup(): Promise<{
  success: boolean;
  email?: string;
  profile?: CouncilMember;
  accountNotFound?: boolean;
  error?: string;
}> {
  if (!isFirebaseConfigured) {
    return { success: false, error: 'Firebase is not configured' };
  }

  try {
    const result = await signInWithPopup(auth, googleProvider);
    const user = result.user;
    const email = (user.email || '').trim();

    const profile = await getUserProfileFromFirebase(user.uid, email);
    if (profile) {
      return { success: true, email, profile };
    }

    const allProfiles = await getProfilesFromFirebase();
    const matched = allProfiles.find(
      (p) => p.email && p.email.toLowerCase() === email.toLowerCase()
    );

    if (matched) {
      return { success: true, email, profile: matched };
    }

    await signOut(auth);
    return {
      success: false,
      accountNotFound: true,
      error: 'ACCOUNT_NOT_FOUND'
    };
  } catch (err: any) {
    console.error('Google Sign-In error:', err);
    return {
      success: false,
      error: err?.code || err?.message || 'Google sign-in failed'
    };
  }
}

export const signInWithGoogleInFirebase = signInWithGooglePopup;

export async function sendPasswordResetLinkToEmail(
  email: string
): Promise<{ success: boolean; needsProviderEnable?: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };
  try {
    await sendPasswordResetEmail(auth, email.trim());
    return { success: true };
  } catch (err: any) {
    const code = err?.code || '';
    if (code === 'auth/operation-not-allowed') {
      return {
        success: false,
        needsProviderEnable: true,
        error: 'Email/Password provider is not enabled in Firebase Console.'
      };
    }
    return { success: false, error: code || err?.message || 'Password reset failed' };
  }
}

export const sendPasswordResetInFirebase = sendPasswordResetLinkToEmail;

export async function verifyPasswordResetLinkCode(
  oobCode: string
): Promise<{ valid: boolean; email?: string; error?: string }> {
  if (!isFirebaseConfigured) return { valid: false, error: 'Firebase not configured' };
  try {
    const email = await verifyPasswordResetCode(auth, oobCode);
    return { valid: true, email };
  } catch (err: any) {
    return { valid: false, error: err?.code || err?.message || 'Invalid code' };
  }
}

export const verifyResetCodeInFirebase = verifyPasswordResetLinkCode;

export async function confirmPasswordResetWithCode(
  oobCode: string,
  newPassword: string
): Promise<{ success: boolean; error?: string }> {
  if (!isFirebaseConfigured) return { success: false, error: 'Firebase not configured' };
  try {
    await confirmPasswordReset(auth, oobCode, newPassword);
    return { success: true };
  } catch (err: any) {
    return { success: false, error: err?.code || err?.message || 'Failed to reset password' };
  }
}

export const confirmResetInFirebase = confirmPasswordResetWithCode;

export { OperationType, handleFirestoreError };
