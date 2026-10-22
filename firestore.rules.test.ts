/**
 * Security Rules Verification Suite (Phase 0 TDD Runner)
 * Verifies that all "Dirty Dozen" adversarial payloads are rejected with PERMISSION_DENIED.
 */

export interface SecurityTestCase {
  id: number;
  name: string;
  collectionPath: string;
  operation: 'get' | 'list' | 'create' | 'update' | 'delete';
  expectedOutcome: 'PERMISSION_DENIED';
}

export const DIRTY_DOZEN_TESTS: SecurityTestCase[] = [
  {
    id: 1,
    name: 'Rejects self-assigned admin role during profile creation',
    collectionPath: '/profiles/user_1',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 2,
    name: 'Rejects shadow field injection on profile update via hasOnly()',
    collectionPath: '/profiles/user_1',
    operation: 'update',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 3,
    name: 'Rejects unverified admin email spoofing (email_verified == false)',
    collectionPath: '/meetings/meeting_1',
    operation: 'delete',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 4,
    name: 'Rejects cross-user PII read on /user_pii/{userId}',
    collectionPath: '/user_pii/user_2',
    operation: 'get',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 5,
    name: 'Rejects orphaned attendance response when parent meeting does not exist',
    collectionPath: '/attendance_responses/ghost_meeting_user_1',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 6,
    name: 'Rejects Tier 2 member modifying admin-only actualStatus field',
    collectionPath: '/attendance_responses/meeting_1_user_1',
    operation: 'update',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 7,
    name: 'Rejects identity spoofing when creating attendance response for another memberId',
    collectionPath: '/attendance_responses/meeting_1_user_2',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 8,
    name: 'Rejects Denial of Wallet oversized string (>1000 chars) in attendance note',
    collectionPath: '/attendance_responses/meeting_1_user_1',
    operation: 'update',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 9,
    name: 'Rejects ID poisoning with invalid characters in document path variable',
    collectionPath: '/profiles/bad_id$!',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 10,
    name: 'Rejects mutation of immutable createdAt field during update',
    collectionPath: '/profiles/user_1',
    operation: 'update',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 11,
    name: 'Rejects unbounded agenda array (>30 items) on meeting creation',
    collectionPath: '/meetings/meeting_2',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  },
  {
    id: 12,
    name: 'Rejects non-admin attempting to create a plenary summary',
    collectionPath: '/plenary_summaries/sum_1',
    operation: 'create',
    expectedOutcome: 'PERMISSION_DENIED'
  }
];
