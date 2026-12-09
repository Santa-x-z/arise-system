export type HunterRank = 'E' | 'D' | 'C' | 'B' | 'A' | 'S' | 'National';
export type DifficultyTier = 'E' | 'D' | 'C' | 'B' | 'A';
export type AgeGroup = 'teen' | 'adult' | 'masters';

export type WorkoutCategory =
  | 'Upper-body strength'
  | 'Lower-body strength'
  | 'Core stability'
  | 'Full-body conditioning'
  | 'Cardiovascular endurance'
  | 'Mobility and flexibility'
  | 'Bodyweight strength'
  | 'Athletic coordination'
  | 'Recovery sessions';

export type ScreenId =
  | 'splash'
  | 'onboarding'
  | 'dashboard'
  | 'status'
  | 'training'
  | 'workout_mode'
  | 'nutrition'
  | 'meal_generator'
  | 'hydration'
  | 'quests'
  | 'tasks'
  | 'assistant'
  | 'ai_control'
  | 'statistics'
  | 'achievements'
  | 'settings';

export interface PlayerProfile {
  ownerId: string;
  callsign: string;
  ageGroup: AgeGroup;
  experienceTier: DifficultyTier;
  fitnessGoal: string;
  equipment: string[];
  preferredMinutes: number;
  hydrationTargetMl: number;
  rank: HunterRank;
  level: number;
  totalXp: number;
  streakDays: number;
  lastActiveDate: string;
  discomfortNotes: string;
  onboardingComplete: boolean;
  notificationsEnabled: boolean;
}

export interface ExerciseSpec {
  id: string;
  name: string;
  sets: number;
  repsOrDuration: string;
  isTimed: boolean;
  durationSeconds?: number;
  restSeconds: number;
  difficulty: DifficultyTier;
  cues: string;
  easierAlternative: string;
}

export interface GeneratedWorkout {
  id: string;
  title: string;
  category: WorkoutCategory;
  difficultyTier: DifficultyTier;
  durationMinutes: number;
  warmup: string[];
  exercises: ExerciseSpec[];
  cooldown: string[];
  recoveryNote: string;
  aiGenerated?: boolean;
}

export interface WorkoutLog {
  id: string;
  ownerId: string;
  title: string;
  category: string;
  difficultyTier: DifficultyTier;
  durationMinutes: number;
  exercisesCount: number;
  completedSets: number;
  fatigueRating: number;
  discomfortReported: boolean;
  xpAwarded: number;
  status: 'completed';
  dateKey: string;
  createdAtMs: number;
}

export interface QuestTask {
  id: string;
  ownerId: string;
  title: string;
  description: string;
  kind: 'daily_quest' | 'task';
  category: string;
  priority: 'low' | 'medium' | 'high' | 'critical';
  dueDate: string;
  recurring: 'none' | 'daily' | 'weekly';
  xpReward: number;
  status: 'active' | 'completed';
  completedDate: string;
  createdAtMs: number;
}

export interface HydrationEntry {
  id: string;
  ownerId: string;
  amountMl: number;
  dateKey: string;
  label: string;
  createdAtMs: number;
}

export interface SavedMeal {
  id: string;
  ownerId: string;
  title: string;
  mealType: string;
  dietType: string;
  prepMinutes: number;
  nutritionSummary: string;
  ingredientsUsed: string[];
  steps: string[];
  favorite: boolean;
  dateKey: string;
  createdAtMs: number;
}

export interface XpEvent {
  id: string;
  ownerId: string;
  source: 'workout' | 'quest' | 'task' | 'hydration' | 'nutrition' | 'milestone' | 'streak';
  title: string;
  xp: number;
  dateKey: string;
  createdAtMs: number;
}

export interface AchievementUnlock {
  id: string;
  ownerId: string;
  badgeKey: string;
  title: string;
  description: string;
  xpBonus: number;
  createdAtMs: number;
}

export interface LevelUpNotification {
  previousLevel: number;
  newLevel: number;
  previousRank: HunterRank;
  newRank: HunterRank;
  xpGained: number;
}

export type ProviderId = 'gemini' | 'anthropic' | 'openai' | 'openrouter' | 'kilo' | 'ovh' | 'aihorde' | 'groq' | 'sambanova' | 'zai' | 'vercel';
export type FeatureSlot = 'coach' | 'meals' | 'assistant' | 'analytics';

export interface DiscoveredModel {
  id: string;
  label: string;
  verified: boolean;
}

export interface ProviderOverviewItem {
  id: ProviderId;
  configured: boolean;
  maskedKey: string | null;
  selectedModel: string;
  models: DiscoveredModel[];
  verified: boolean;
  lastTestedAt: string | null;
  lastStatusMessage: string | null;
  updatedAt: string | null;
}

export interface VaultOverview {
  defaultProvider: ProviderId;
  featureRouting: Record<FeatureSlot, { provider: ProviderId; model: string }>;
  providers: ProviderOverviewItem[];
}

export interface OwnerSessionStatus {
  setupRequired: boolean;
  envControlled: boolean;
  authenticated: boolean;
  expiresAt: number | null;
  configuredProviders: ProviderId[];
}
