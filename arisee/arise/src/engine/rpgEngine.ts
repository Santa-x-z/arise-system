import type {
  AchievementUnlock,
  AgeGroup,
  DifficultyTier,
  HunterRank,
  HydrationEntry,
  PlayerProfile,
  QuestTask,
  WorkoutLog,
  XpEvent,
} from '../types/arise';

export function getTodayDateKey(date = new Date()): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function getLastNDates(days: number): string[] {
  const out: string[] = [];
  const base = new Date();
  for (let i = days - 1; i >= 0; i -= 1) {
    const d = new Date(base);
    d.setDate(base.getDate() - i);
    out.push(getTodayDateKey(d));
  }
  return out;
}

export function xpForLevel(level: number): number {
  return Math.round(450 + (level - 1) * 160);
}

export function computeLevelFromTotalXp(totalXp: number): {
  level: number;
  xpInLevel: number;
  xpNeeded: number;
  progressPct: number;
} {
  let remaining = Math.max(0, Math.floor(totalXp));
  let level = 1;
  while (level < 200) {
    const needed = xpForLevel(level);
    if (remaining < needed) {
      return {
        level,
        xpInLevel: remaining,
        xpNeeded: needed,
        progressPct: Math.min(100, Math.round((remaining / needed) * 100)),
      };
    }
    remaining -= needed;
    level += 1;
  }
  return {
    level: 200,
    xpInLevel: 0,
    xpNeeded: xpForLevel(200),
    progressPct: 100,
  };
}

export function computeRank(params: {
  level: number;
  streakDays: number;
  workoutsCompleted: number;
  questsCompleted: number;
}): HunterRank {
  const { level, streakDays, workoutsCompleted, questsCompleted } = params;
  if (level >= 45 && streakDays >= 28 && workoutsCompleted >= 40 && questsCompleted >= 80) {
    return 'National';
  }
  if (level >= 32 && streakDays >= 14 && workoutsCompleted >= 24) {
    return 'S';
  }
  if (level >= 22 && workoutsCompleted >= 14) {
    return 'A';
  }
  if (level >= 14 && workoutsCompleted >= 8) {
    return 'B';
  }
  if (level >= 8 && workoutsCompleted >= 4) {
    return 'C';
  }
  if (level >= 4 && (workoutsCompleted >= 2 || questsCompleted >= 5)) {
    return 'D';
  }
  return 'E';
}

export function calculateRecommendedHydrationMl(ageGroup: AgeGroup, preferredMinutes: number): number {
  const base = ageGroup === 'teen' ? 2100 : ageGroup === 'masters' ? 2350 : 2500;
  const activityBonus = Math.round((preferredMinutes / 15) * 180);
  return Math.min(4200, Math.max(1800, Math.round((base + activityBonus) / 50) * 50));
}

export function deriveHunterAttributes(params: {
  workouts: WorkoutLog[];
  quests: QuestTask[];
  hydration: HydrationEntry[];
  profile: PlayerProfile;
}) {
  const { workouts, quests, hydration, profile } = params;
  const strengthSessions = workouts.filter((w) =>
    /Upper-body|Lower-body|Bodyweight|Core/i.test(w.category),
  ).length;
  const enduranceSessions = workouts.filter((w) =>
    /Cardio|Full-body|Recovery/i.test(w.category),
  ).length;
  const mobilitySessions = workouts.filter((w) =>
    /Mobility|Athletic|Recovery/i.test(w.category),
  ).length;
  const completedQuests = quests.filter((q) => q.status === 'completed').length;
  const today = getTodayDateKey();
  const todayWater = hydration
    .filter((h) => h.dateKey === today)
    .reduce((acc, h) => acc + h.amountMl, 0);
  const hydrationBonus = Math.min(15, Math.round((todayWater / Math.max(1500, profile.hydrationTargetMl)) * 15));

  return {
    strength: Math.min(100, 18 + strengthSessions * 8 + profile.level * 2),
    endurance: Math.min(100, 16 + enduranceSessions * 9 + profile.streakDays * 3),
    focus: Math.min(100, 20 + completedQuests * 5 + hydrationBonus),
    agility: Math.min(100, 18 + mobilitySessions * 10 + workouts.length * 2),
  };
}

export interface AchievementDefinition {
  badgeKey: string;
  title: string;
  description: string;
  xpBonus: number;
  check: (ctx: {
    profile: PlayerProfile;
    workouts: WorkoutLog[];
    quests: QuestTask[];
    todayWaterMl: number;
  }) => boolean;
}

export const ACHIEVEMENT_CATALOG: AchievementDefinition[] = [
  {
    badgeKey: 'first_awakening',
    title: 'System Awakened',
    description: 'Complete player calibration and initialize ARISE.',
    xpBonus: 100,
    check: ({ profile }) => profile.onboardingComplete,
  },
  {
    badgeKey: 'first_training',
    title: 'First Trial Cleared',
    description: 'Complete your first Hunter Training session.',
    xpBonus: 120,
    check: ({ workouts }) => workouts.length >= 1,
  },
  {
    badgeKey: 'hydration_protocol',
    title: 'Hydration Protocol',
    description: 'Reach 100% of your daily water intake target.',
    xpBonus: 80,
    check: ({ profile, todayWaterMl }) => todayWaterMl >= profile.hydrationTargetMl,
  },
  {
    badgeKey: 'consistency_3',
    title: 'Unbroken Rhythm',
    description: 'Maintain a 3-day active streak.',
    xpBonus: 150,
    check: ({ profile }) => profile.streakDays >= 3,
  },
  {
    badgeKey: 'consistency_7',
    title: 'Weekly Discipline',
    description: 'Maintain a 7-day active streak.',
    xpBonus: 300,
    check: ({ profile }) => profile.streakDays >= 7,
  },
  {
    badgeKey: 'quest_strategist',
    title: 'Quest Strategist',
    description: 'Complete 10 quests or personal tasks.',
    xpBonus: 180,
    check: ({ quests }) => quests.filter((q) => q.status === 'completed').length >= 10,
  },
  {
    badgeKey: 'rank_d',
    title: 'D-Rank Ascension',
    description: 'Earn D-Rank through verified training and consistency.',
    xpBonus: 200,
    check: ({ profile }) => ['D', 'C', 'B', 'A', 'S', 'National'].includes(profile.rank),
  },
  {
    badgeKey: 'rank_c',
    title: 'C-Rank Vanguard',
    description: 'Reach C-Rank with sustained workout mastery.',
    xpBonus: 350,
    check: ({ profile }) => ['C', 'B', 'A', 'S', 'National'].includes(profile.rank),
  },
  {
    badgeKey: 's_rank_designation',
    title: 'S-Rank Designation',
    description: 'Achieve S-Rank through long-term dedication and balanced recovery.',
    xpBonus: 600,
    check: ({ profile }) => ['S', 'National'].includes(profile.rank),
  },
];

export function evaluateNewAchievements(params: {
  profile: PlayerProfile;
  workouts: WorkoutLog[];
  quests: QuestTask[];
  todayWaterMl: number;
  existing: AchievementUnlock[];
}): AchievementDefinition[] {
  const unlockedSet = new Set(params.existing.map((a) => a.badgeKey));
  return ACHIEVEMENT_CATALOG.filter(
    (def) => !unlockedSet.has(def.badgeKey) && def.check(params),
  );
}

export function getNextRankHint(rank: HunterRank): string {
  switch (rank) {
    case 'E':
      return 'Reach Level 4 and complete 2 training sessions or 5 quests for D-Rank.';
    case 'D':
      return 'Reach Level 8 and complete 4 workouts for C-Rank.';
    case 'C':
      return 'Reach Level 14 and complete 8 workouts for B-Rank.';
    case 'B':
      return 'Reach Level 22 and complete 14 workouts for A-Rank.';
    case 'A':
      return 'Reach Level 32, 14-day streak, and 24 workouts for S-Rank designation.';
    case 'S':
      return 'Reach Level 45, 28-day streak, and 40 workouts for National Level.';
    default:
      return 'National Level achieved. Maintain recovery and mastery.';
  }
}

export function makeClaimEventId(prefix: string, dateKey: string): string {
  return `${prefix}_${dateKey.replace(/[^a-zA-Z0-9_-]/g, '_')}`;
}

export function buildDefaultDailyQuests(ownerId: string, dateKey: string): QuestTask[] {
  const now = Date.now();
  return [
    {
      id: `dq_workout_${dateKey}`,
      ownerId,
      title: 'Complete Today’s Training Session',
      description: 'Execute a calibrated Hunter Training session or scheduled recovery session.',
      kind: 'daily_quest',
      category: 'Training',
      priority: 'high',
      dueDate: dateKey,
      recurring: 'daily',
      xpReward: 200,
      status: 'active',
      completedDate: '',
      createdAtMs: now,
    },
    {
      id: `dq_meal_${dateKey}`,
      ownerId,
      title: 'Prepare a Balanced Meal',
      description: 'Log or prepare a wholesome meal matching your nutrition goals.',
      kind: 'daily_quest',
      category: 'Nutrition',
      priority: 'medium',
      dueDate: dateKey,
      recurring: 'daily',
      xpReward: 100,
      status: 'active',
      completedDate: '',
      createdAtMs: now + 1,
    },
    {
      id: `dq_water_${dateKey}`,
      ownerId,
      title: 'Reach Daily Hydration Target',
      description: 'Stay hydrated across the day based on your personalized target.',
      kind: 'daily_quest',
      category: 'Hydration',
      priority: 'medium',
      dueDate: dateKey,
      recurring: 'daily',
      xpReward: 75,
      status: 'active',
      completedDate: '',
      createdAtMs: now + 2,
    },
    {
      id: `dq_focus_${dateKey}`,
      ownerId,
      title: 'Finish a Deep Focus Block',
      description: 'Complete 45–60 minutes of uninterrupted study or deliberate work.',
      kind: 'daily_quest',
      category: 'Study',
      priority: 'medium',
      dueDate: dateKey,
      recurring: 'daily',
      xpReward: 120,
      status: 'active',
      completedDate: '',
      createdAtMs: now + 3,
    },
    {
      id: `dq_workspace_${dateKey}`,
      ownerId,
      title: 'Reset & Organize Workspace',
      description: 'Clear distractions and prepare tomorrow’s top priority.',
      kind: 'daily_quest',
      category: 'Workspace',
      priority: 'low',
      dueDate: dateKey,
      recurring: 'daily',
      xpReward: 80,
      status: 'active',
      completedDate: '',
      createdAtMs: now + 4,
    },
  ];
}

export function getSuggestedTierFromHistory(
  baseTier: DifficultyTier,
  workouts: WorkoutLog[],
): DifficultyTier {
  const tiers: DifficultyTier[] = ['E', 'D', 'C', 'B', 'A'];
  const idx = tiers.indexOf(baseTier);
  const recent = workouts.slice(0, 5);
  if (recent.length < 3) return baseTier;
  const anyDiscomfort = recent.some((w) => w.discomfortReported);
  if (anyDiscomfort && idx > 0) return tiers[idx - 1];
  const avgFatigue = recent.reduce((acc, w) => acc + w.fatigueRating, 0) / recent.length;
  if (recent.length >= 4 && avgFatigue <= 5.5 && idx < tiers.length - 1) {
    return tiers[idx + 1];
  }
  return baseTier;
}

export function sumXpFromEvents(events: XpEvent[]): number {
  return events.reduce((acc, ev) => acc + ev.xp, 0);
}
