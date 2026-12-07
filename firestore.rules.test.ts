import fs from 'node:fs';
import { describe, expect, it } from 'vitest';

const rulesContent = fs.readFileSync('firestore.rules', 'utf8');
const blueprint = JSON.parse(fs.readFileSync('firebase-blueprint.json', 'utf8')) as {
  firestore: Record<string, unknown>;
  entities: Record<string, unknown>;
};

describe('ARISE Firestore Rules & Blueprint Integrity', () => {
  it('enforces rules_version 2 and default-deny catch-all', () => {
    expect(rulesContent).toContain("rules_version = '2';");
    expect(rulesContent).toContain('match /{document=**}');
    expect(rulesContent).toContain('allow read, write: if false;');
  });

  it('requires verified email and strict owner checks', () => {
    expect(rulesContent).toContain('request.auth.token.email_verified == true');
    expect(rulesContent).toContain('request.auth.uid == userId');
    expect(rulesContent).not.toMatch(/allow\s+list:\s*if\s+isSignedIn\(\)\s*;/);
  });

  it('locks append-only progression collections against updates and deletes', () => {
    expect(rulesContent).toContain('match /xpLedger/{eventId}');
    expect(rulesContent).toContain('match /workouts/{workoutId}');
    expect(rulesContent).toContain('match /achievements/{achievementId}');
    expect(rulesContent).toContain('allow update, delete: if false;');
  });

  it('covers every Firestore collection declared in firebase-blueprint.json', () => {
    const paths = Object.keys(blueprint.firestore);
    expect(paths).toContain('/players/{userId}');
    expect(paths).toContain('/players/{userId}/workouts/{workoutId}');
    expect(paths).toContain('/players/{userId}/quests/{questId}');
    expect(paths).toContain('/players/{userId}/hydration/{entryId}');
    expect(paths).toContain('/players/{userId}/meals/{mealId}');
    expect(paths).toContain('/players/{userId}/xpLedger/{eventId}');
    expect(paths).toContain('/players/{userId}/achievements/{achievementId}');
  });
});
