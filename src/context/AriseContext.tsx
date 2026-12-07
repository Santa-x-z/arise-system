import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, type User } from 'firebase/auth';
import {
  buildDefaultDailyQuests,
  computeLevelFromTotalXp,
  computeRank,
  evaluateNewAchievements,
  getTodayDateKey,
  makeClaimEventId,
} from '../engine/rpgEngine';
import {
  createCloudPlayer,
  createInitialProfile,
  deleteCloudHydration,
  deleteCloudMeal,
  deleteCloudQuest,
  loadCloudState,
  loadLocalState,
  saveLocalState,
  toggleCloudMealFavorite,
  updateCloudPreferences,
  updateCloudProgression,
  upsertCloudQuest,
  writeCloudAchievement,
  writeCloudHydration,
  writeCloudMeal,
  writeCloudWorkout,
  writeCloudXpEvent,
  type AriseLocalState,
} from '../services/cloudSync';
import { fetchOwnerStatus } from '../services/apiClient';
import { auth, signInWithGoogle, signOutGoogle, testConnection } from '../services/firebase';
import type {
  AchievementUnlock,
  GeneratedWorkout,
  HydrationEntry,
  LevelUpNotification,
  OwnerSessionStatus,
  PlayerProfile,
  QuestTask,
  SavedMeal,
  ScreenId,
  WorkoutLog,
  XpEvent,
} from '../types/arise';

interface AriseContextValue {
  screen: ScreenId;
  setScreen: (screen: ScreenId) => void;
  authUser: User | null;
  authReady: boolean;
  syncing: boolean;
  syncError: string | null;
  profile: PlayerProfile;
  workouts: WorkoutLog[];
  quests: QuestTask[];
  hydration: HydrationEntry[];
  meals: SavedMeal[];
  xpLedger: XpEvent[];
  achievements: AchievementUnlock[];
  activeWorkout: GeneratedWorkout | null;
  setActiveWorkout: (workout: GeneratedWorkout | null) => void;
  levelUpNotice: LevelUpNotification | null;
  dismissLevelUp: () => void;
  systemBanner: string | null;
  clearSystemBanner: () => void;
  ownerStatus: OwnerSessionStatus | null;
  refreshOwnerStatus: () => Promise<void>;
  connectGoogleCloud: () => Promise<void>;
  disconnectGoogleCloud: () => Promise<void>;
  completeOnboarding: (updates: Partial<PlayerProfile>) => Promise<void>;
  updateProfileSettings: (updates: Partial<PlayerProfile>) => Promise<void>;
  completeWorkoutSession: (params: {
    workout: GeneratedWorkout;
    completedSets: number;
    fatigueRating: number;
    discomfortReported: boolean;
  }) => Promise<number>;
  addWaterIntake: (amountMl: number, label?: string) => Promise<void>;
  removeWaterEntry: (entryId: string) => Promise<void>;
  createQuestOrTask: (input: Omit<QuestTask, 'id' | 'ownerId' | 'status' | 'completedDate' | 'createdAtMs'>) => Promise<void>;
  updateQuestOrTask: (quest: QuestTask) => Promise<void>;
  toggleQuestCompletion: (questId: string) => Promise<void>;
  deleteQuestOrTask: (questId: string) => Promise<void>;
  saveMealRecipe: (meal: Omit<SavedMeal, 'id' | 'ownerId' | 'createdAtMs'>) => Promise<void>;
  toggleMealFavorite: (mealId: string) => Promise<void>;
  removeSavedMeal: (mealId: string) => Promise<void>;
}

const AriseContext = createContext<AriseContextValue | null>(null);

function makeInitialBundle(): AriseLocalState {
  const existing = loadLocalState();
  const today = getTodayDateKey();
  if (existing) {
    const hasTodayQuests = existing.quests.some((q) => q.kind === 'daily_quest' && q.dueDate === today);
    if (!hasTodayQuests) {
      return {
        ...existing,
        quests: [...buildDefaultDailyQuests(existing.profile.ownerId, today), ...existing.quests],
      };
    }
    return existing;
  }
  const profile = createInitialProfile('local-player');
  return {
    profile,
    workouts: [],
    quests: buildDefaultDailyQuests(profile.ownerId, today),
    hydration: [],
    meals: [],
    xpLedger: [],
    achievements: [],
  };
}

export const AriseProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const initial = useMemo(() => makeInitialBundle(), []);

  const [screen, setScreen] = useState<ScreenId>('splash');
  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [syncError, setSyncError] = useState<string | null>(null);

  const [profile, setProfile] = useState<PlayerProfile>(initial.profile);
  const [workouts, setWorkouts] = useState<WorkoutLog[]>(initial.workouts);
  const [quests, setQuests] = useState<QuestTask[]>(initial.quests);
  const [hydration, setHydration] = useState<HydrationEntry[]>(initial.hydration);
  const [meals, setMeals] = useState<SavedMeal[]>(initial.meals);
  const [xpLedger, setXpLedger] = useState<XpEvent[]>(initial.xpLedger);
  const [achievements, setAchievements] = useState<AchievementUnlock[]>(initial.achievements);

  const [activeWorkout, setActiveWorkout] = useState<GeneratedWorkout | null>(null);
  const [levelUpNotice, setLevelUpNotice] = useState<LevelUpNotification | null>(null);
  const [systemBanner, setSystemBanner] = useState<string | null>(null);
  const [ownerStatus, setOwnerStatus] = useState<OwnerSessionStatus | null>(null);

  const refreshOwnerStatus = useCallback(async () => {
    try {
      const status = await fetchOwnerStatus();
      setOwnerStatus(status);
    } catch {
      // Ignore transient offline health errors
    }
  }, []);

  useEffect(() => {
    void testConnection();
    void refreshOwnerStatus();
  }, [refreshOwnerStatus]);

  // Persist local mirror automatically
  useEffect(() => {
    saveLocalState({
      profile,
      workouts,
      quests,
      hydration,
      meals,
      xpLedger,
      achievements,
    });
  }, [profile, workouts, quests, hydration, meals, xpLedger, achievements]);

  // Cloud auth subscription
  useEffect(() => {
    const unsub = onAuthStateChanged(auth, async (user) => {
      setAuthUser(user);
      setAuthReady(true);
      if (!user) return;

      setSyncing(true);
      setSyncError(null);
      try {
        const cloud = await loadCloudState(user.uid);
        const today = getTodayDateKey();
        if (cloud) {
          const hasTodayDaily = cloud.quests.some(
            (q) => q.kind === 'daily_quest' && q.dueDate === today,
          );
          let nextQuests = cloud.quests;
          if (!hasTodayDaily) {
            const generated = buildDefaultDailyQuests(user.uid, today);
            nextQuests = [...generated, ...cloud.quests];
            await Promise.all(generated.map((q) => upsertCloudQuest(user.uid, q, true)));
          }
          setProfile(cloud.profile);
          setWorkouts(cloud.workouts);
          setQuests(nextQuests);
          setHydration(cloud.hydration);
          setMeals(cloud.meals);
          setXpLedger(cloud.xpLedger);
          setAchievements(cloud.achievements);
        } else {
          // Initialize cloud profile from current local profile
          const seededProfile: PlayerProfile = {
            ...profile,
            ownerId: user.uid,
            callsign: profile.callsign === 'Hunter' && user.displayName ? user.displayName.split(' ')[0] : profile.callsign,
          };
          await createCloudPlayer(user.uid, seededProfile);
          const seededQuests = buildDefaultDailyQuests(user.uid, today);
          await Promise.all(seededQuests.map((q) => upsertCloudQuest(user.uid, q, true)));
          setProfile(seededProfile);
          setQuests(seededQuests);
        }
      } catch (err) {
        setSyncError(err instanceof Error ? err.message : 'Unable to sync with cloud database.');
      } finally {
        setSyncing(false);
      }
    });
    return unsub;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const applyRewardAndProgression = useCallback(
    async (params: {
      claimId: string;
      source: XpEvent['source'];
      title: string;
      xp: number;
      nextProfileBase?: PlayerProfile;
      nextWorkouts?: WorkoutLog[];
      nextQuests?: QuestTask[];
      nextHydration?: HydrationEntry[];
    }): Promise<number> => {
      const today = getTodayDateKey();
      const baseProfile = params.nextProfileBase ?? profile;
      const curWorkouts = params.nextWorkouts ?? workouts;
      const curQuests = params.nextQuests ?? quests;
      const curHydration = params.nextHydration ?? hydration;

      // Prevent duplicate XP claims for identical claim key
      const alreadyClaimed = xpLedger.some((e) => e.id === params.claimId);
      const awardedXp = alreadyClaimed ? 0 : Math.max(0, Math.round(params.xp));

      const newEvents: XpEvent[] = [];
      if (awardedXp > 0) {
        newEvents.push({
          id: params.claimId,
          ownerId: baseProfile.ownerId,
          source: params.source,
          title: params.title,
          xp: awardedXp,
          dateKey: today,
          createdAtMs: Date.now(),
        });
      }

      // Update streak if first active day change
      let streakDays = baseProfile.streakDays;
      if (baseProfile.lastActiveDate !== today) {
        const yesterday = new Date();
        yesterday.setDate(yesterday.getDate() - 1);
        const yKey = getTodayDateKey(yesterday);
        streakDays = baseProfile.lastActiveDate === yKey ? baseProfile.streakDays + 1 : 1;
      }

      let runningXp = baseProfile.totalXp + awardedXp;
      let levelInfo = computeLevelFromTotalXp(runningXp);
      let rank = computeRank({
        level: levelInfo.level,
        streakDays,
        workoutsCompleted: curWorkouts.length,
        questsCompleted: curQuests.filter((q) => q.status === 'completed').length,
      });

      const tempProfile: PlayerProfile = {
        ...baseProfile,
        totalXp: runningXp,
        level: levelInfo.level,
        rank,
        streakDays,
        lastActiveDate: today,
      };

      const todayWaterMl = curHydration
        .filter((h) => h.dateKey === today)
        .reduce((sum, h) => sum + h.amountMl, 0);

      const newlyUnlocked = evaluateNewAchievements({
        profile: tempProfile,
        workouts: curWorkouts,
        quests: curQuests,
        todayWaterMl,
        existing: achievements,
      });

      const unlockedRecords: AchievementUnlock[] = [];
      for (const def of newlyUnlocked) {
        const achId = `ach_${def.badgeKey}`;
        unlockedRecords.push({
          id: achId,
          ownerId: baseProfile.ownerId,
          badgeKey: def.badgeKey,
          title: def.title,
          description: def.description,
          xpBonus: def.xpBonus,
          createdAtMs: Date.now(),
        });
        if (def.xpBonus > 0 && !xpLedger.some((e) => e.id === `xp_${achId}`)) {
          runningXp += def.xpBonus;
          newEvents.push({
            id: `xp_${achId}`,
            ownerId: baseProfile.ownerId,
            source: 'milestone',
            title: `Achievement: ${def.title}`,
            xp: def.xpBonus,
            dateKey: today,
            createdAtMs: Date.now(),
          });
        }
      }

      levelInfo = computeLevelFromTotalXp(runningXp);
      rank = computeRank({
        level: levelInfo.level,
        streakDays,
        workoutsCompleted: curWorkouts.length,
        questsCompleted: curQuests.filter((q) => q.status === 'completed').length,
      });

      const finalProfile: PlayerProfile = {
        ...tempProfile,
        totalXp: runningXp,
        level: levelInfo.level,
        rank,
      };

      setProfile(finalProfile);
      if (newEvents.length > 0) {
        setXpLedger((prev) => [...newEvents, ...prev]);
      }
      if (unlockedRecords.length > 0) {
        setAchievements((prev) => [...unlockedRecords, ...prev]);
        setSystemBanner(`New achievement unlocked: ${unlockedRecords[0].title}`);
      }

      if (finalProfile.level > baseProfile.level || finalProfile.rank !== baseProfile.rank) {
        setLevelUpNotice({
          previousLevel: baseProfile.level,
          newLevel: finalProfile.level,
          previousRank: baseProfile.rank,
          newRank: finalProfile.rank,
          xpGained: awardedXp,
        });
      }

      if (authUser) {
        await updateCloudProgression(authUser.uid, {
          rank: finalProfile.rank,
          level: finalProfile.level,
          totalXp: finalProfile.totalXp,
          streakDays: finalProfile.streakDays,
          lastActiveDate: finalProfile.lastActiveDate,
        });
        await Promise.all([
          ...newEvents.map((ev) => writeCloudXpEvent(authUser.uid, ev)),
          ...unlockedRecords.map((ach) => writeCloudAchievement(authUser.uid, ach)),
        ]);
      }

      return awardedXp;
    },
    [achievements, authUser, hydration, profile, quests, workouts, xpLedger],
  );

  const connectGoogleCloud = useCallback(async () => {
    setSyncError(null);
    await signInWithGoogle();
  }, []);

  const disconnectGoogleCloud = useCallback(async () => {
    await signOutGoogle();
    setAuthUser(null);
  }, []);

  const completeOnboarding = useCallback(
    async (updates: Partial<PlayerProfile>) => {
      const nextProfile: PlayerProfile = {
        ...profile,
        ...updates,
        onboardingComplete: true,
      };
      setProfile(nextProfile);
      if (authUser) {
        await updateCloudPreferences(authUser.uid, nextProfile);
      }
      await applyRewardAndProgression({
        claimId: 'onboarding_awakening',
        source: 'milestone',
        title: 'System Awakened',
        xp: 100,
        nextProfileBase: nextProfile,
      });
      setSystemBanner('Player profile synchronized. Daily quests are waiting.');
      setScreen('dashboard');
    },
    [applyRewardAndProgression, authUser, profile],
  );

  const updateProfileSettings = useCallback(
    async (updates: Partial<PlayerProfile>) => {
      const nextProfile: PlayerProfile = { ...profile, ...updates };
      setProfile(nextProfile);
      if (authUser) {
        await updateCloudPreferences(authUser.uid, nextProfile);
      }
      setSystemBanner('Player configuration updated.');
    },
    [authUser, profile],
  );

  const completeWorkoutSession = useCallback(
    async (params: {
      workout: GeneratedWorkout;
      completedSets: number;
      fatigueRating: number;
      discomfortReported: boolean;
    }) => {
      const today = getTodayDateKey();
      const baseXp = params.workout.category === 'Recovery sessions' ? 110 : 180;
      const tierBonus =
        params.workout.difficultyTier === 'A'
          ? 60
          : params.workout.difficultyTier === 'B'
            ? 45
            : params.workout.difficultyTier === 'C'
              ? 30
              : params.workout.difficultyTier === 'D'
                ? 15
                : 0;
      const xpAwarded = baseXp + tierBonus;

      const log: WorkoutLog = {
        id: `wklog_${Date.now()}`,
        ownerId: profile.ownerId,
        title: params.workout.title,
        category: params.workout.category,
        difficultyTier: params.workout.difficultyTier,
        durationMinutes: params.workout.durationMinutes,
        exercisesCount: params.workout.exercises.length,
        completedSets: Math.max(1, params.completedSets),
        fatigueRating: params.fatigueRating,
        discomfortReported: params.discomfortReported,
        xpAwarded,
        status: 'completed',
        dateKey: today,
        createdAtMs: Date.now(),
      };

      const nextWorkouts = [log, ...workouts];
      setWorkouts(nextWorkouts);

      // Auto-complete today's daily workout quest if still active
      const workoutQuest = quests.find(
        (q) =>
          q.kind === 'daily_quest' &&
          q.dueDate === today &&
          q.category === 'Training' &&
          q.status === 'active',
      );
      let nextQuests = quests;
      if (workoutQuest) {
        const updatedQ: QuestTask = {
          ...workoutQuest,
          status: 'completed',
          completedDate: today,
        };
        nextQuests = quests.map((q) => (q.id === workoutQuest.id ? updatedQ : q));
        setQuests(nextQuests);
        if (authUser) {
          await upsertCloudQuest(authUser.uid, updatedQ, false);
        }
      }

      if (authUser) {
        await writeCloudWorkout(authUser.uid, log);
      }

      await applyRewardAndProgression({
        claimId: `workout_${log.id}`,
        source: 'workout',
        title: `Completed: ${log.title}`,
        xp: xpAwarded,
        nextWorkouts,
        nextQuests,
      });

      setSystemBanner('Training objective achieved. Player progression updated.');
      return xpAwarded;
    },
    [applyRewardAndProgression, authUser, profile.ownerId, quests, workouts],
  );

  const addWaterIntake = useCallback(
    async (amountMl: number, label = 'Water Serving') => {
      const today = getTodayDateKey();
      const entry: HydrationEntry = {
        id: `hyd_${Date.now()}`,
        ownerId: profile.ownerId,
        amountMl: Math.max(50, Math.min(2000, Math.round(amountMl))),
        dateKey: today,
        label,
        createdAtMs: Date.now(),
      };
      const nextHydration = [entry, ...hydration];
      setHydration(nextHydration);
      if (authUser) {
        await writeCloudHydration(authUser.uid, entry);
      }

      const todayTotal = nextHydration
        .filter((h) => h.dateKey === today)
        .reduce((sum, h) => sum + h.amountMl, 0);

      if (todayTotal >= profile.hydrationTargetMl) {
        const claimKey = makeClaimEventId('hydration_goal', today);
        const waterQuest = quests.find(
          (q) => q.kind === 'daily_quest' && q.dueDate === today && q.category === 'Hydration' && q.status === 'active',
        );
        let nextQuests = quests;
        if (waterQuest) {
          const updatedQ: QuestTask = { ...waterQuest, status: 'completed', completedDate: today };
          nextQuests = quests.map((q) => (q.id === waterQuest.id ? updatedQ : q));
          setQuests(nextQuests);
          if (authUser) await upsertCloudQuest(authUser.uid, updatedQ, false);
        }
        await applyRewardAndProgression({
          claimId: claimKey,
          source: 'hydration',
          title: 'Daily Hydration Target Reached',
          xp: 75,
          nextHydration,
          nextQuests,
        });
      }
    },
    [applyRewardAndProgression, authUser, hydration, profile.hydrationTargetMl, profile.ownerId, quests],
  );

  const removeWaterEntry = useCallback(
    async (entryId: string) => {
      setHydration((prev) => prev.filter((h) => h.id !== entryId));
      if (authUser) {
        await deleteCloudHydration(authUser.uid, entryId);
      }
    },
    [authUser],
  );

  const createQuestOrTask = useCallback(
    async (input: Omit<QuestTask, 'id' | 'ownerId' | 'status' | 'completedDate' | 'createdAtMs'>) => {
      const quest: QuestTask = {
        ...input,
        id: `q_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        ownerId: profile.ownerId,
        status: 'active',
        completedDate: '',
        createdAtMs: Date.now(),
      };
      setQuests((prev) => [quest, ...prev]);
      if (authUser) {
        await upsertCloudQuest(authUser.uid, quest, true);
      }
    },
    [authUser, profile.ownerId],
  );

  const updateQuestOrTask = useCallback(
    async (quest: QuestTask) => {
      setQuests((prev) => prev.map((q) => (q.id === quest.id ? quest : q)));
      if (authUser) {
        await upsertCloudQuest(authUser.uid, quest, false);
      }
    },
    [authUser],
  );

  const toggleQuestCompletion = useCallback(
    async (questId: string) => {
      const target = quests.find((q) => q.id === questId);
      if (!target) return;
      if (target.status === 'completed') return; // Prevent un-completing to re-farm XP

      const today = getTodayDateKey();
      const updated: QuestTask = {
        ...target,
        status: 'completed',
        completedDate: today,
      };
      const nextQuests = quests.map((q) => (q.id === questId ? updated : q));
      setQuests(nextQuests);

      if (authUser) {
        await upsertCloudQuest(authUser.uid, updated, false);
      }

      const claimId = makeClaimEventId(`quest_${questId}`, today);
      await applyRewardAndProgression({
        claimId,
        source: target.kind === 'daily_quest' ? 'quest' : 'task',
        title: `${target.kind === 'daily_quest' ? 'Quest' : 'Task'}: ${target.title}`,
        xp: target.xpReward,
        nextQuests,
      });
    },
    [applyRewardAndProgression, authUser, quests],
  );

  const deleteQuestOrTask = useCallback(
    async (questId: string) => {
      setQuests((prev) => prev.filter((q) => q.id !== questId));
      if (authUser) {
        await deleteCloudQuest(authUser.uid, questId);
      }
    },
    [authUser],
  );

  const saveMealRecipe = useCallback(
    async (mealInput: Omit<SavedMeal, 'id' | 'ownerId' | 'createdAtMs'>) => {
      const today = getTodayDateKey();
      const meal: SavedMeal = {
        ...mealInput,
        id: `meal_${Date.now()}`,
        ownerId: profile.ownerId,
        createdAtMs: Date.now(),
      };
      setMeals((prev) => [meal, ...prev]);
      if (authUser) {
        await writeCloudMeal(authUser.uid, meal);
      }
      const nutritionQuest = quests.find(
        (q) => q.kind === 'daily_quest' && q.dueDate === today && q.category === 'Nutrition' && q.status === 'active',
      );
      if (nutritionQuest) {
        await toggleQuestCompletion(nutritionQuest.id);
      } else {
        await applyRewardAndProgression({
          claimId: makeClaimEventId('meal_log', today),
          source: 'nutrition',
          title: `Nutrition Logged: ${meal.title}`,
          xp: 50,
        });
      }
    },
    [applyRewardAndProgression, authUser, profile.ownerId, quests, toggleQuestCompletion],
  );

  const toggleMealFavorite = useCallback(
    async (mealId: string) => {
      const target = meals.find((m) => m.id === mealId);
      if (!target) return;
      const nextFav = !target.favorite;
      setMeals((prev) => prev.map((m) => (m.id === mealId ? { ...m, favorite: nextFav } : m)));
      if (authUser) {
        await toggleCloudMealFavorite(authUser.uid, mealId, nextFav);
      }
    },
    [authUser, meals],
  );

  const removeSavedMeal = useCallback(
    async (mealId: string) => {
      setMeals((prev) => prev.filter((m) => m.id !== mealId));
      if (authUser) {
        await deleteCloudMeal(authUser.uid, mealId);
      }
    },
    [authUser],
  );

  const value: AriseContextValue = {
    screen,
    setScreen,
    authUser,
    authReady,
    syncing,
    syncError,
    profile,
    workouts,
    quests,
    hydration,
    meals,
    xpLedger,
    achievements,
    activeWorkout,
    setActiveWorkout,
    levelUpNotice,
    dismissLevelUp: () => setLevelUpNotice(null),
    systemBanner,
    clearSystemBanner: () => setSystemBanner(null),
    ownerStatus,
    refreshOwnerStatus,
    connectGoogleCloud,
    disconnectGoogleCloud,
    completeOnboarding,
    updateProfileSettings,
    completeWorkoutSession,
    addWaterIntake,
    removeWaterEntry,
    createQuestOrTask,
    updateQuestOrTask,
    toggleQuestCompletion,
    deleteQuestOrTask,
    saveMealRecipe,
    toggleMealFavorite,
    removeSavedMeal,
  };

  return <AriseContext.Provider value={value}>{children}</AriseContext.Provider>;
};

export function useArise(): AriseContextValue {
  const ctx = useContext(AriseContext);
  if (!ctx) {
    throw new Error('useArise must be used within AriseProvider.');
  }
  return ctx;
}
