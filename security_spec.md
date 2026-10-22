# Security Specification (Phase 0: Payload-First Security TDD)

## 1. Data Invariants & Relationship Mapping
1. **Default-Deny Catch-All**: All paths under `/databases/{database}/documents/{document=**}` deny read and write by default.
2. **Admin Identity Invariant**: Admin privileges are never trusted from client-supplied profile fields or unverified claims. `isAdmin()` requires `request.auth != null && request.auth.token.email_verified == true` AND either `exists(/databases/$(database)/documents/admins/$(request.auth.uid))` or a verified bootstrapped admin email (`mikamanor@gmail.com` or `dralon.clinic@gmail.com`).
3. **PII Isolation Invariant (Split Collection Strategy)**:
   - Public council directory profiles reside in `/profiles/{profileId}` and NEVER contain `email` or `phone`.
   - Sensitive PII (`email`, `phone`) is strictly isolated in `/user_pii/{userId}`, where `get` is restricted to `request.auth.uid == userId || isAdmin()` and `list` is restricted to `resource.data.userId == request.auth.uid`.
4. **Privilege Escalation Guard**: Regular council members creating their own `/profiles/{profileId}` must have `uid == request.auth.uid`, `isAdmin == false`, and `role == 'חבר/ת מועצה'`. During profile updates, non-admin owners cannot alter `isAdmin`, `role`, `uid`, `id`, or `createdAt`.
5. **Relational & Consistency Invariant**: Every `/attendance_responses/{responseId}` document created must reference an existing `/meetings/$(incoming().meetingId)` document via `exists()`.
6. **Tiered Attendance Update Invariant**:
   - Tier 2 (Regular Council Member): Can only create/update their own attendance response (`memberId == request.auth.uid`) and during update can only modify `['status', 'rsvpStatus', 'note', 'memberName', 'memberRole', 'updatedAt']`, keeping `actualStatus` and `actualNote` unchanged.
   - Tier 1 (Admin): Can record or update `actualStatus` and `actualNote` (post-meeting attendance outcomes).
7. **Temporal Integrity Invariant**: Every `create` operation requires `incoming().createdAt == request.time && incoming().updatedAt == request.time`. Every `update` operation requires `incoming().createdAt == existing().createdAt && incoming().updatedAt == request.time`.
8. **Query Enforcer Invariant**: Every `allow list` rule evaluates `resource.data` (e.g., `resource.data.visibility == 'council'`, `resource.data.published == true`, or `resource.data.memberId == request.auth.uid`) and contains zero `get()` or `exists()` lookups.

---

## 2. The "Dirty Dozen" Adversarial Payloads

1. **Payload 1 (Self-Assigned Admin Escalation on Profile Create)**:
   ```json
   {
     "collection": "/profiles/user_1",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "create",
     "data": {
       "id": "user_1",
       "uid": "user_1",
       "name": "Test Member",
       "role": "מנהל/ת מערכת",
       "council_position": "council_member",
       "custom_position": "",
       "faction": "סיעה",
       "avatar": "",
       "isAdmin": true,
       "visibility": "council",
       "createdAt": "REQUEST_TIME",
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
2. **Payload 2 (Shadow Field Injection on Profile Update)**:
   ```json
   {
     "collection": "/profiles/user_1",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "update",
     "data": {
       "name": "Updated Name",
       "isVerifiedShadow": true,
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
3. **Payload 3 (Unverified Admin Email Spoofing Attack)**:
   ```json
   {
     "collection": "/meetings/meeting_1",
     "auth": { "uid": "spoof_uid", "email": "mikamanor@gmail.com", "email_verified": false },
     "op": "delete"
   }
   ```
4. **Payload 4 (Cross-User PII Leak via `get` on `/user_pii/{userId}`)**:
   ```json
   {
     "collection": "/user_pii/user_2",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "get"
   }
   ```
5. **Payload 5 (Orphaned Attendance Response for Non-Existent Meeting)**:
   ```json
   {
     "collection": "/attendance_responses/nonexistent_meeting_user_1",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "create",
     "data": {
       "id": "nonexistent_meeting_user_1",
       "meetingId": "ghost_meeting_999",
       "memberId": "user_1",
       "memberName": "Test Member",
       "memberRole": "חבר/ת מועצה",
       "status": "attending",
       "rsvpStatus": "attending",
       "actualStatus": "none",
       "note": "",
       "actualNote": "",
       "visibility": "council",
       "createdAt": "REQUEST_TIME",
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
6. **Payload 6 (Tier 2 Member Tampering with Admin `actualStatus` Field)**:
   ```json
   {
     "collection": "/attendance_responses/meeting_1_user_1",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "update",
     "data": {
       "actualStatus": "attended",
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
7. **Payload 7 (Identity Spoofing — Member Creating Attendance for Another UID)**:
   ```json
   {
     "collection": "/attendance_responses/meeting_1_user_2",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "create",
     "data": {
       "id": "meeting_1_user_2",
       "meetingId": "meeting_1",
       "memberId": "user_2",
       "memberName": "Other Member",
       "memberRole": "חבר/ת מועצה",
       "status": "not_attending",
       "rsvpStatus": "not_attending",
       "actualStatus": "none",
       "note": "",
       "actualNote": "",
       "visibility": "council",
       "createdAt": "REQUEST_TIME",
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
8. **Payload 8 (Denial of Wallet — Oversized String in `note` > 1000 chars)**:
   ```json
   {
     "collection": "/attendance_responses/meeting_1_user_1",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "update",
     "data": {
       "note": "<1500_CHAR_JUNK_STRING>",
       "updatedAt": "REQUEST_TIME"
     }
   }
   ```
9. **Payload 9 (ID Poisoning — Document ID with Illegal Characters / Spaces)**:
   ```json
   {
     "collection": "/profiles/bad id$!",
     "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
     "op": "create",
     "data": { "id": "bad id$!" }
   }
   ```
10. **Payload 10 (Immutable `createdAt` Tampering During Update)**:
    ```json
    {
      "collection": "/profiles/user_1",
      "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
      "op": "update",
      "data": {
        "name": "Valid Name",
        "createdAt": "2020-01-01T00:00:00Z",
        "updatedAt": "REQUEST_TIME"
      }
    }
    ```
11. **Payload 11 (Unbounded Array Injection in `meeting.agenda` > 30 items)**:
    ```json
    {
      "collection": "/meetings/meeting_2",
      "auth": { "uid": "admin_1", "email": "mikamanor@gmail.com", "email_verified": true },
      "op": "create",
      "data": {
        "agenda": ["<35_ITEMS>"]
      }
    }
    ```
12. **Payload 12 (Non-Admin Attempting to Create Plenary Summary)**:
    ```json
    {
      "collection": "/plenary_summaries/sum_1",
      "auth": { "uid": "user_1", "email": "member@example.com", "email_verified": true },
      "op": "create",
      "data": {
        "id": "sum_1",
        "title": "Unauthorized Summary"
      }
    }
    ```
