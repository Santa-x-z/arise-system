import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Timestamp,
} from 'firebase/firestore';
import { getTodayDateKey } from '../engine/rpgEngine';
import type {
  AchievementUnlock,
  HydrationEntry,
  PlayerProfile,
  QuestTask,
  SavedMeal,
  WorkoutLog,
  XpEvent,
} from '../types/arise';
import { db, handleFirestoreError, OperationType } from './firebase';

const LOCAL_STORAGE_KEY = 'arise_local_state_v1';

export interface AriseLocalState {
  profile: PlayerProfile;
  workouts: WorkoutLog[];
  quests: QuestTask[];
  hydration: HydrationEntry[];
  meals: SavedMeal[];
  xpLedger: XpEvent[];
  achievements: AchievementUnlock[];
}

export function createInitialProfile(ownerId = 'local-player'): PlayerProfile {
  return {
    ownerId,
    callsign: 'Hunter',
    ageGroup: 'adult',
    experienceTier: 'E',
    fitnessGoal: 'Balanced Strength & Conditioning',
    equipment: ['Bodyweight Only'],
    preferredMinutes: 25,
    hydrationTargetMl: 2500,
    rank: 'E',
    level: 1,
    totalXp: 0,
    streakDays: 1,
    lastActiveDate: getTodayDateKey(),
    discomfortNotes: '',
    onboardingComplete: false,
    notificationsEnabled: false,
  };
}

export function loadLocalState(): AriseLocalState | null {
  try {
    const raw = localStorage.getItem(LOCAL_STORAGE_KEY);
    if (!raw) return null;
    return JSON.parse(raw) as AriseLocalState;
  } catch {
    return null;
  }
}

export function saveLocalState(state: AriseLocalState): void {
  try {
    localStorage.setItem(LOCAL_STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Ignore storage quota errors
  }
}

export function clearLocalState(): void {
  try {
    localStorage.removeItem(LOCAL_STORAGE_KEY);
  } catch {
    // Ignore
  }
}

function toMs(ts: unknown): number {
  if (ts && typeof (ts as Timestamp).toMillis === 'function') {
    return (ts as Timestamp).toMillis();
  }
  return Date.now();
}

function clampStr(v: string, max: number): string {
  return v.trim().slice(0, max);
}

export async function loadCloudState(uid: string): Promise<AriseLocalState | null> {
  const playerPath = `players/${uid}`;
  try {
    const playerSnap = await getDoc(doc(db, 'players', uid));
    if (!playerSnap.exists()) {
      return null;
    }
    const p = playerSnap.data();
    const profile: PlayerProfile = {
      ownerId: String(p.ownerId ?? uid),
      callsign: String(p.callsign ?? 'Hunter'),
      ageGroup: (p.ageGroup as PlayerProfile['ageGroup']) ?? 'adult',
      experienceTier: (p.experienceTier as PlayerProfile['experienceTier']) ?? 'E',
      fitnessGoal: String(p.fitnessGoal ?? 'Balanced Strength & Conditioning'),
      equipment: Array.isArray(p.equipment) ? p.equipment.map(String) : ['Bodyweight Only'],
      preferredMinutes: Number(p.preferredMinutes ?? 25),
      hydrationTargetMl: Number(p.hydrationTargetMl ?? 2500),
      rank: (p.rank as PlayerProfile['rank']) ?? 'E',
      level: Number(p.level ?? 1),
      totalXp: Number(p.totalXp ?? 0),
      streakDays: Number(p.streakDays ?? 1),
      lastActiveDate: String(p.lastActiveDate ?? getTodayDateKey()),
      discomfortNotes: String(p.discomfortNotes ?? ''),
      onboardingComplete: Boolean(p.onboardingComplete),
      notificationsEnabled: Boolean(p.notificationsEnabled),
    };

    const [workoutsSnap, questsSnap, hydrationSnap, mealsSnap, xpSnap, achSnap] = await Promise.all([
      getDocs(query(collection(db, `players/${uid}/workouts`), where('ownerId', '==', uid), limit(60))),
      getDocs(query(collection(db, `players/${uid}/quests`), where('ownerId', '==', uid), limit(80))),
      getDocs(query(collection(db, `players/${uid}/hydration`), where('ownerId', '==', uid), limit(100))),
      getDocs(query(collection(db, `players/${uid}/meals`), where('ownerId', '==', uid), limit(50))),
      getDocs(query(collection(db, `players/${uid}/xpLedger`), where('ownerId', '==', uid), limit(80))),
      getDocs(query(collection(db, `players/${uid}/achievements`), where('ownerId', '==', uid), limit(40))),
    ]);

    return {
      profile,
      workouts: workoutsSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          title: String(data.title),
          category: String(data.category),
          difficultyTier: data.difficultyTier,
          durationMinutes: Number(data.durationMinutes),
          exercisesCount: Number(data.exercisesCount),
          completedSets: Number(data.completedSets),
          fatigueRating: Number(data.fatigueRating),
          discomfortReported: Boolean(data.discomfortReported),
          xpAwarded: Number(data.xpAwarded),
          status: 'completed' as const,
          dateKey: String(data.dateKey),
          createdAtMs: toMs(data.createdAt),
        } satisfies WorkoutLog;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
      quests: questsSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          title: String(data.title),
          description: String(data.description ?? ''),
          kind: data.kind,
          category: String(data.category),
          priority: data.priority,
          dueDate: String(data.dueDate ?? ''),
          recurring: data.recurring ?? 'none',
          xpReward: Number(data.xpReward),
          status: data.status,
          completedDate: String(data.completedDate ?? ''),
          createdAtMs: toMs(data.createdAt),
        } satisfies QuestTask;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
      hydration: hydrationSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          amountMl: Number(data.amountMl),
          dateKey: String(data.dateKey),
          label: String(data.label),
          createdAtMs: toMs(data.createdAt),
        } satisfies HydrationEntry;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
      meals: mealsSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          title: String(data.title),
          mealType: String(data.mealType),
          dietType: String(data.dietType),
          prepMinutes: Number(data.prepMinutes),
          nutritionSummary: String(data.nutritionSummary ?? ''),
          ingredientsUsed: Array.isArray(data.ingredientsUsed) ? data.ingredientsUsed.map(String) : [],
          steps: Array.isArray(data.steps) ? data.steps.map(String) : [],
          favorite: Boolean(data.favorite),
          dateKey: String(data.dateKey),
          createdAtMs: toMs(data.createdAt),
        } satisfies SavedMeal;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
      xpLedger: xpSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          source: data.source,
          title: String(data.title),
          xp: Number(data.xp),
          dateKey: String(data.dateKey),
          createdAtMs: toMs(data.createdAt),
        } satisfies XpEvent;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
      achievements: achSnap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          ownerId: String(data.ownerId),
          badgeKey: String(data.badgeKey),
          title: String(data.title),
          description: String(data.description ?? ''),
          xpBonus: Number(data.xpBonus),
          createdAtMs: toMs(data.createdAt),
        } satisfies AchievementUnlock;
      }).sort((a, b) => b.createdAtMs - a.createdAtMs),
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, playerPath);
  }
}

export async function createCloudPlayer(uid: string, profile: PlayerProfile): Promise<void> {
  const path = `players/${uid}`;
  try {
    await setDoc(doc(db, 'players', uid), {
      ownerId: uid,
      callsign: clampStr(profile.callsign || 'Hunter', 40),
      ageGroup: profile.ageGroup,
      experienceTier: profile.experienceTier,
      fitnessGoal: clampStr(profile.fitnessGoal || 'Balanced Strength', 80),
      equipment: profile.equipment.slice(0, 12).map((e) => clampStr(e, 40)),
      preferredMinutes: Math.max(10, Math.min(120, Math.round(profile.preferredMinutes))),
      hydrationTargetMl: Math.max(1200, Math.min(6000, Math.round(profile.hydrationTargetMl))),
      rank: profile.rank,
      level: Math.max(1, Math.min(200, Math.round(profile.level))),
      totalXp: Math.max(0, Math.round(profile.totalXp)),
      streakDays: Math.max(0, Math.round(profile.streakDays)),
      lastActiveDate: clampStr(profile.lastActiveDate, 20),
      discomfortNotes: clampStr(profile.discomfortNotes, 300),
      onboardingComplete: profile.onboardingComplete,
      notificationsEnabled: profile.notificationsEnabled,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function updateCloudPreferences(uid: string, profile: PlayerProfile): Promise<void> {
  const path = `players/${uid}`;
  try {
    await updateDoc(doc(db, 'players', uid), {
      callsign: clampStr(profile.callsign || 'Hunter', 40),
      ageGroup: profile.ageGroup,
      experienceTier: profile.experienceTier,
      fitnessGoal: clampStr(profile.fitnessGoal || 'Balanced Strength', 80),
      equipment: profile.equipment.slice(0, 12).map((e) => clampStr(e, 40)),
      preferredMinutes: Math.max(10, Math.min(120, Math.round(profile.preferredMinutes))),
      hydrationTargetMl: Math.max(1200, Math.min(6000, Math.round(profile.hydrationTargetMl))),
      discomfortNotes: clampStr(profile.discomfortNotes, 300),
      onboardingComplete: profile.onboardingComplete,
      notificationsEnabled: profile.notificationsEnabled,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function updateCloudProgression(
  uid: string,
  params: Pick<PlayerProfile, 'rank' | 'level' | 'totalXp' | 'streakDays' | 'lastActiveDate'>,
): Promise<void> {
  const path = `players/${uid}`;
  try {
    await updateDoc(doc(db, 'players', uid), {
      rank: params.rank,
      level: Math.max(1, Math.min(200, Math.round(params.level))),
      totalXp: Math.max(0, Math.round(params.totalXp)),
      streakDays: Math.max(0, Math.round(params.streakDays)),
      lastActiveDate: clampStr(params.lastActiveDate, 20),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function writeCloudWorkout(uid: string, workout: WorkoutLog): Promise<void> {
  const path = `players/${uid}/workouts/${workout.id}`;
  try {
    await setDoc(doc(db, `players/${uid}/workouts`, workout.id), {
      ownerId: uid,
      title: clampStr(workout.title, 100),
      category: clampStr(workout.category, 60),
      difficultyTier: workout.difficultyTier,
      durationMinutes: Math.max(5, Math.min(180, Math.round(workout.durationMinutes))),
      exercisesCount: Math.max(1, Math.min(30, Math.round(workout.exercisesCount))),
      completedSets: Math.max(1, Math.min(150, Math.round(workout.completedSets))),
      fatigueRating: Math.max(1, Math.min(10, Math.round(workout.fatigueRating))),
      discomfortReported: workout.discomfortReported,
      xpAwarded: Math.max(0, Math.min(500, Math.round(workout.xpAwarded))),
      status: 'completed',
      dateKey: clampStr(workout.dateKey, 20),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function upsertCloudQuest(uid: string, quest: QuestTask, isCreate: boolean): Promise<void> {
  const path = `players/${uid}/quests/${quest.id}`;
  try {
    if (isCreate) {
      await setDoc(doc(db, `players/${uid}/quests`, quest.id), {
        ownerId: uid,
        title: clampStr(quest.title, 120),
        description: clampStr(quest.description, 300),
        kind: quest.kind,
        category: clampStr(quest.category, 40),
        priority: quest.priority,
        dueDate: clampStr(quest.dueDate, 20),
        recurring: quest.recurring,
        xpReward: Math.max(10, Math.min(500, Math.round(quest.xpReward))),
        status: quest.status,
        completedDate: clampStr(quest.completedDate, 20),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      await updateDoc(doc(db, `players/${uid}/quests`, quest.id), {
        title: clampStr(quest.title, 120),
        description: clampStr(quest.description, 300),
        category: clampStr(quest.category, 40),
        priority: quest.priority,
        dueDate: clampStr(quest.dueDate, 20),
        recurring: quest.recurring,
        status: quest.status,
        completedDate: clampStr(quest.completedDate, 20),
        updatedAt: serverTimestamp(),
      });
    }
  } catch (error) {
    handleFirestoreError(error, isCreate ? OperationType.CREATE : OperationType.UPDATE, path);
  }
}

export async function deleteCloudQuest(uid: string, questId: string): Promise<void> {
  const path = `players/${uid}/quests/${questId}`;
  try {
    await deleteDoc(doc(db, `players/${uid}/quests`, questId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

export async function writeCloudHydration(uid: string, entry: HydrationEntry): Promise<void> {
  const path = `players/${uid}/hydration/${entry.id}`;
  try {
    await setDoc(doc(db, `players/${uid}/hydration`, entry.id), {
      ownerId: uid,
      amountMl: Math.max(50, Math.min(2000, Math.round(entry.amountMl))),
      dateKey: clampStr(entry.dateKey, 20),
      label: clampStr(entry.label, 60),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function deleteCloudHydration(uid: string, entryId: string): Promise<void> {
  const path = `players/${uid}/hydration/${entryId}`;
  try {
    await deleteDoc(doc(db, `players/${uid}/hydration`, entryId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

export async function writeCloudMeal(uid: string, meal: SavedMeal): Promise<void> {
  const path = `players/${uid}/meals/${meal.id}`;
  try {
    await setDoc(doc(db, `players/${uid}/meals`, meal.id), {
      ownerId: uid,
      title: clampStr(meal.title, 120),
      mealType: clampStr(meal.mealType, 30),
      dietType: clampStr(meal.dietType, 30),
      prepMinutes: Math.max(1, Math.min(240, Math.round(meal.prepMinutes))),
      nutritionSummary: clampStr(meal.nutritionSummary, 200),
      ingredientsUsed: meal.ingredientsUsed.slice(0, 30).map((i) => clampStr(i, 80)),
      steps: meal.steps.slice(0, 20).map((s) => clampStr(s, 300)),
      favorite: meal.favorite,
      dateKey: clampStr(meal.dateKey, 20),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function toggleCloudMealFavorite(uid: string, mealId: string, favorite: boolean): Promise<void> {
  const path = `players/${uid}/meals/${mealId}`;
  try {
    await updateDoc(doc(db, `players/${uid}/meals`, mealId), {
      favorite,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function deleteCloudMeal(uid: string, mealId: string): Promise<void> {
  const path = `players/${uid}/meals/${mealId}`;
  try {
    await deleteDoc(doc(db, `players/${uid}/meals`, mealId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

export async function writeCloudXpEvent(uid: string, ev: XpEvent): Promise<void> {
  const path = `players/${uid}/xpLedger/${ev.id}`;
  try {
    await setDoc(doc(db, `players/${uid}/xpLedger`, ev.id), {
      ownerId: uid,
      source: ev.source,
      title: clampStr(ev.title, 120),
      xp: Math.max(1, Math.min(1000, Math.round(ev.xp))),
      dateKey: clampStr(ev.dateKey, 20),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function writeCloudAchievement(uid: string, ach: AchievementUnlock): Promise<void> {
  const path = `players/${uid}/achievements/${ach.id}`;
  try {
    await setDoc(doc(db, `players/${uid}/achievements`, ach.id), {
      ownerId: uid,
      badgeKey: clampStr(ach.badgeKey, 64),
      title: clampStr(ach.title, 100),
      description: clampStr(ach.description, 200),
      xpBonus: Math.max(0, Math.min(1000, Math.round(ach.xpBonus))),
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}
