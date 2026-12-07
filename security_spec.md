# ARISE Firestore Security Specification

## 1. Data Invariants
1. Every document under `/players/{userId}` and its subcollections must belong exclusively to `request.auth.uid == userId` with a verified email (`request.auth.token.email_verified == true`).
2. Subcollection documents (`workouts`, `quests`, `hydration`, `meals`, `xpLedger`, `achievements`) cannot exist without an existing parent `/players/{userId}` profile owned by `request.auth.uid`.
3. `ownerId` and `createdAt` are immutable once written; `createdAt` and `updatedAt` must equal `request.time`.
4. `xpLedger`, `workouts`, and `achievements` are append-only (`update` and `delete` denied) to prevent duplicate XP farming or history tampering.
5. Every string and list is strictly bounded by `.size()`, and every write validates exact field allowlists (`hasAll` + `hasOnly`).

## 2. The "Dirty Dozen" Adversarial Payloads
1. Cross-user profile read (`GET /players/otherUid` as `userA`) -> `PERMISSION_DENIED`.
2. Unverified email profile create (`email_verified: false`) -> `PERMISSION_DENIED`.
3. Identity spoofing on create (`ownerId: 'victimUid'` under `/players/userA`) -> `PERMISSION_DENIED`.
4. Shadow field injection (`{ ..., isAdmin: true }`) -> `PERMISSION_DENIED`.
5. Oversized string resource poisoning (`callsign` > 40 chars or `workoutId` > 128 chars) -> `PERMISSION_DENIED`.
6. Unbounded equipment array (`equipment.length === 25`) -> `PERMISSION_DENIED`.
7. Client timestamp spoofing (`createdAt: new Date(0)` instead of `serverTimestamp()`) -> `PERMISSION_DENIED`.
8. Immutable `ownerId` / `createdAt` mutation on profile update -> `PERMISSION_DENIED`.
9. Orphaned subcollection write without parent `/players/{userId}` document -> `PERMISSION_DENIED`.
10. Duplicate/tampered XP ledger update (`UPDATE /players/userA/xpLedger/evt1`) -> `PERMISSION_DENIED`.
11. Blank collection list query without ownership boundary -> `PERMISSION_DENIED`.
12. Value poisoning on `quests` (`xpReward: 999999` exceeding max cap `1000`) -> `PERMISSION_DENIED`.
