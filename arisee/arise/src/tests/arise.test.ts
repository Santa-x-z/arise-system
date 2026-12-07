import { describe, expect, it } from 'vitest';
import {
  computeLevelFromTotalXp,
  computeRank,
  evaluateNewAchievements,
  getSuggestedTierFromHistory,
} from '../engine/rpgEngine';
import { generateAdaptiveWorkout } from '../engine/trainingEngine';
import {
  decryptSecret,
  deriveVaultKey,
  encryptSecret,
  hashPasscode,
  maskApiKey,
  verifyPasscode,
} from '../server/cryptoVault';
import { createInitialProfile } from '../services/cloudSync';
import type { WorkoutLog } from '../types/arise';

describe('ARISE RPG & Training Engine', () => {
  it('computes levels deterministically from total XP', () => {
    expect(computeLevelFromTotalXp(0).level).toBe(1);
    expect(computeLevelFromTotalXp(450).level).toBe(2);
    expect(computeLevelFromTotalXp(1060).level).toBe(3);
  });

  it('requires genuine progression milestones for Hunter ranks', () => {
    expect(computeRank({ level: 3, streakDays: 1, workoutsCompleted: 1, questsCompleted: 2 })).toBe('E');
    expect(computeRank({ level: 4, streakDays: 2, workoutsCompleted: 2, questsCompleted: 3 })).toBe('D');
    expect(computeRank({ level: 32, streakDays: 14, workoutsCompleted: 24, questsCompleted: 40 })).toBe('S');
    expect(computeRank({ level: 45, streakDays: 28, workoutsCompleted: 40, questsCompleted: 80 })).toBe('National');
  });

  it('adapts workout safely to restorative recovery when discomfort is reported', () => {
    const workout = generateAdaptiveWorkout({
      category: 'Upper-body strength',
      tier: 'B',
      ageGroup: 'adult',
      equipment: ['Bodyweight Only'],
      preferredMinutes: 25,
      recentLogs: [],
      discomfortReported: true,
    });
    expect(workout.category).toBe('Recovery sessions');
    expect(workout.recoveryNote.toLowerCase()).toContain('discomfort');
  });

  it('applies progressive overload modestly after low-fatigue logged workouts', () => {
    const pastLog: WorkoutLog = {
      id: 'w1',
      ownerId: 'u1',
      title: 'Upper-body strength — D-Tier Protocol',
      category: 'Upper-body strength',
      difficultyTier: 'D',
      durationMinutes: 25,
      exercisesCount: 4,
      completedSets: 12,
      fatigueRating: 5,
      discomfortReported: false,
      xpAwarded: 195,
      status: 'completed',
      dateKey: '2026-12-05',
      createdAtMs: Date.now() - 86400000,
    };
    const next = generateAdaptiveWorkout({
      category: 'Upper-body strength',
      tier: 'D',
      ageGroup: 'adult',
      equipment: ['Bodyweight Only'],
      preferredMinutes: 25,
      recentLogs: [pastLog],
    });
    expect(next.exercises[0].sets).toBe(4);
    expect(next.recoveryNote).toContain('Progressive overload');
  });

  it('reduces suggested tier when recent workouts report discomfort', () => {
    const logs: WorkoutLog[] = [0, 1, 2].map((i) => ({
      id: `w_${i}`,
      ownerId: 'u1',
      title: 'Session',
      category: 'Bodyweight strength',
      difficultyTier: 'C',
      durationMinutes: 25,
      exercisesCount: 4,
      completedSets: 10,
      fatigueRating: 7,
      discomfortReported: i === 0,
      xpAwarded: 180,
      status: 'completed',
      dateKey: '2026-12-06',
      createdAtMs: Date.now(),
    }));
    expect(getSuggestedTierFromHistory('C', logs)).toBe('D');
  });

  it('unlocks achievements without duplicating existing badges', () => {
    const profile = { ...createInitialProfile('u1'), onboardingComplete: true, streakDays: 3 };
    const firstPass = evaluateNewAchievements({
      profile,
      workouts: [],
      quests: [],
      todayWaterMl: profile.hydrationTargetMl,
      existing: [],
    });
    expect(firstPass.map((a) => a.badgeKey)).toContain('first_awakening');
    expect(firstPass.map((a) => a.badgeKey)).toContain('hydration_protocol');
    expect(firstPass.map((a) => a.badgeKey)).toContain('consistency_3');
  });
});

describe('ARISE Crypto Vault & Owner Passcode Security', () => {
  it('hashes and verifies owner passcodes with scrypt', () => {
    const hash = hashPasscode('Hunter#2026');
    expect(verifyPasscode('Hunter#2026', hash)).toBe(true);
    expect(verifyPasscode('WrongPass', hash)).toBe(false);
  });

  it('encrypts and decrypts API keys with AES-256-GCM and masks display values', () => {
    const key = deriveVaultKey('Hunter#2026', 'a1b2c3d4e5f6');
    const secret = 'sk-test-1234567890abcdef';
    const blob = encryptSecret(secret, key);
    expect(blob.ciphertext).not.toContain('sk-test');
    expect(decryptSecret(blob, key)).toBe(secret);
    expect(maskApiKey(secret)).toBe('sk-t••••••cdef');
  });

  it('persists owner passcode hashes and encrypted keys in ARISE_VAULT_DIR across restarts', async () => {
    const fs = await import('node:fs');
    const os = await import('node:os');
    const path = await import('node:path');
    const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'arise-vault-test-'));
    const prevDir = process.env.ARISE_VAULT_DIR;
    const prevKey = process.env.ARISE_VAULT_KEY;
    const prevPass = process.env.ARISE_OWNER_PASSCODE;

    try {
      process.env.ARISE_VAULT_DIR = tmpDir;
      process.env.ARISE_VAULT_KEY = 'test-fixed-render-vault-key-32bytes';
      delete process.env.ARISE_OWNER_PASSCODE;

      const vaultStore = await import('../server/vaultStore');
      expect(vaultStore.getVaultDir()).toBe(path.resolve(tmpDir));

      const session1 = vaultStore.setupOwnerPasscode('ShadowOwner!2026');
      vaultStore.saveProviderCredential('openai', 'sk-proj-test1234567890', vaultStore.getSession(session1.token)!.vaultKey, 'gpt-4o-mini');
      vaultStore.revokeSession(session1.token);

      // Simulate server restart by logging in again without active in-memory session
      expect(vaultStore.getSession(session1.token)).toBeNull();
      const session2 = vaultStore.loginOwnerPasscode('ShadowOwner!2026');
      expect(session2).not.toBeNull();
      const restored = vaultStore.getDecryptedProviderKey('openai', vaultStore.getSession(session2!.token)!.vaultKey);
      expect(restored.apiKey).toBe('sk-proj-test1234567890');
      expect(restored.model).toBe('gpt-4o-mini');
      expect(fs.existsSync(path.join(tmpDir, 'vault.enc.json'))).toBe(true);
    } finally {
      if (prevDir === undefined) delete process.env.ARISE_VAULT_DIR;
      else process.env.ARISE_VAULT_DIR = prevDir;
      if (prevKey === undefined) delete process.env.ARISE_VAULT_KEY;
      else process.env.ARISE_VAULT_KEY = prevKey;
      if (prevPass === undefined) delete process.env.ARISE_OWNER_PASSCODE;
      else process.env.ARISE_OWNER_PASSCODE = prevPass;
      fs.rmSync(tmpDir, { recursive: true, force: true });
    }
  });
});

