import type {
  AgeGroup,
  DifficultyTier,
  ExerciseSpec,
  GeneratedWorkout,
  WorkoutCategory,
  WorkoutLog,
} from '../types/arise';

export const WORKOUT_CATEGORIES: WorkoutCategory[] = [
  'Upper-body strength',
  'Lower-body strength',
  'Core stability',
  'Full-body conditioning',
  'Cardiovascular endurance',
  'Mobility and flexibility',
  'Bodyweight strength',
  'Athletic coordination',
  'Recovery sessions',
];

export const TIER_DESCRIPTIONS: Record<DifficultyTier, { title: string; summary: string }> = {
  E: {
    title: 'E-Rank — Foundation',
    summary: 'Learn clean movement mechanics, develop baseline joint stability, and build consistency.',
  },
  D: {
    title: 'D-Rank — Developing',
    summary: 'Structured bodyweight strength progressions with controlled tempo and endurance volume.',
  },
  C: {
    title: 'C-Rank — Intermediate',
    summary: 'Challenging unilateral and compound variations demanding solid core control.',
  },
  B: {
    title: 'B-Rank — Advanced',
    summary: 'High-skill bodyweight leverage progressions and dense conditioning intervals.',
  },
  A: {
    title: 'A-Rank — Elite Challenge',
    summary: 'Complex high-skill movements paired with strict volume governance and active recovery.',
  },
};

interface ExerciseTemplate {
  name: string;
  categories: WorkoutCategory[];
  minTier: DifficultyTier;
  requiresEquipment?: string;
  isTimed: boolean;
  baseReps: number;
  baseSeconds?: number;
  cues: string;
  easierAlternative: string;
}

const TIER_ORDER: Record<DifficultyTier, number> = { E: 0, D: 1, C: 2, B: 3, A: 4 };

const EXERCISE_BANK: ExerciseTemplate[] = [
  {
    name: 'Incline Push-Ups',
    categories: ['Upper-body strength', 'Bodyweight strength'],
    minTier: 'E',
    isTimed: false,
    baseReps: 10,
    cues: 'Hands shoulder-width on an elevated surface, ribs tucked, lower chest with 2-second control.',
    easierAlternative: 'Wall Push-Ups with full scapular protraction.',
  },
  {
    name: 'Tempo Standard Push-Ups',
    categories: ['Upper-body strength', 'Bodyweight strength', 'Full-body conditioning'],
    minTier: 'D',
    isTimed: false,
    baseReps: 12,
    cues: 'Elbows track 45 degrees back, glutes squeezed, pause 1 second at the bottom.',
    easierAlternative: 'Hands-Elevated Push-Ups on a sturdy bench.',
  },
  {
    name: 'Pike Push-Ups',
    categories: ['Upper-body strength', 'Bodyweight strength'],
    minTier: 'C',
    isTimed: false,
    baseReps: 8,
    cues: 'Hips high in an inverted V, lower crown of head forward toward fingertips, press smoothly.',
    easierAlternative: 'High-Incline Pike Hold or Scapular Push-Ups.',
  },
  {
    name: 'Archer Push-Ups',
    categories: ['Upper-body strength', 'Bodyweight strength'],
    minTier: 'B',
    isTimed: false,
    baseReps: 8,
    cues: 'Shift torso weight smoothly toward one arm while extending the opposite arm straight.',
    easierAlternative: 'Close-Grip Push-Ups with controlled eccentric.',
  },
  {
    name: 'Pseudo-Planche Push-Ups',
    categories: ['Upper-body strength', 'Bodyweight strength'],
    minTier: 'A',
    isTimed: false,
    baseReps: 7,
    cues: 'Hands turned 45 degrees outward near lower ribs, protract shoulders at lockout.',
    easierAlternative: 'Planche Lean Holds for 20 seconds.',
  },
  {
    name: 'Pull-Ups / Inverted Rows',
    categories: ['Upper-body strength', 'Bodyweight strength'],
    minTier: 'D',
    requiresEquipment: 'Pull-up Bar',
    isTimed: false,
    baseReps: 6,
    cues: 'Initiate pull by depressing shoulder blades down and back before bending elbows.',
    easierAlternative: 'Scapular Pull-Ups or Negative Eccentric Pull-Ups (4-second descent).',
  },
  {
    name: 'Dumbbell Floor Press',
    categories: ['Upper-body strength'],
    minTier: 'E',
    requiresEquipment: 'Dumbbells',
    isTimed: false,
    baseReps: 10,
    cues: 'Keep upper back pinned to the floor, pause briefly as triceps touch the mat.',
    easierAlternative: 'Single-arm lighter tempo press or Wall Push-Ups.',
  },
  {
    name: 'Bodyweight Box Squats',
    categories: ['Lower-body strength', 'Bodyweight strength'],
    minTier: 'E',
    isTimed: false,
    baseReps: 12,
    cues: 'Sit hips back cleanly, knees track over second toe, stand through mid-foot.',
    easierAlternative: 'Assisted Doorframe Squat with slower tempo.',
  },
  {
    name: 'Reverse Lunges',
    categories: ['Lower-body strength', 'Athletic coordination'],
    minTier: 'D',
    isTimed: false,
    baseReps: 10,
    cues: 'Step backward gently, vertical front shin, drive smoothly through front heel.',
    easierAlternative: 'Split Squat Hold with fingertips on support.',
  },
  {
    name: 'Bulgarian Split Squats',
    categories: ['Lower-body strength', 'Bodyweight strength'],
    minTier: 'C',
    isTimed: false,
    baseReps: 10,
    cues: 'Rear foot resting lightly behind, hinge slightly forward, lower under 3-second control.',
    easierAlternative: 'Supported Split Squats on flat ground.',
  },
  {
    name: 'Shrimp Squat Progressions',
    categories: ['Lower-body strength', 'Athletic coordination'],
    minTier: 'B',
    isTimed: false,
    baseReps: 6,
    cues: 'Hold rear ankle gently behind hip, lower back knee lightly to a folded towel.',
    easierAlternative: 'Elevated Single-Leg Step-Downs.',
  },
  {
    name: 'Pistol Squat Balance Control',
    categories: ['Lower-body strength', 'Bodyweight strength'],
    minTier: 'A',
    isTimed: false,
    baseReps: 5,
    cues: 'Keep heel planted and counterbalance arms forward; pause cleanly at depth.',
    easierAlternative: 'Box-Assisted Pistol Squats.',
  },
  {
    name: 'Dead Bug Core Control',
    categories: ['Core stability', 'Recovery sessions'],
    minTier: 'E',
    isTimed: false,
    baseReps: 10,
    cues: 'Press lower back gently into the floor as opposite arm and leg extend smoothly.',
    easierAlternative: 'Heel Slides with braced ribs.',
  },
  {
    name: 'Forearm Plank Hold',
    categories: ['Core stability', 'Bodyweight strength'],
    minTier: 'E',
    isTimed: true,
    baseReps: 30,
    baseSeconds: 30,
    cues: 'Elbows beneath shoulders, ribs down, breathe steadily without sagging hips.',
    easierAlternative: 'Incline Forearm Plank on bench or knees.',
  },
  {
    name: 'Hollow Body Hold',
    categories: ['Core stability', 'Bodyweight strength'],
    minTier: 'C',
    isTimed: true,
    baseReps: 30,
    baseSeconds: 30,
    cues: 'Posterior pelvic tilt, shoulder blades lifted slightly, keep lumbar glued to mat.',
    easierAlternative: 'Tucked Hollow Hold with knees bent.',
  },
  {
    name: 'Hanging Knee Raises / V-Ups',
    categories: ['Core stability'],
    minTier: 'B',
    isTimed: false,
    baseReps: 10,
    cues: 'Curl pelvis upward without swinging; lower with full control.',
    easierAlternative: 'Lying Leg Lowers with bent knees.',
  },
  {
    name: 'Dragon Flag Negatives',
    categories: ['Core stability'],
    minTier: 'A',
    isTimed: false,
    baseReps: 5,
    cues: 'Maintain a rigid torso line from shoulders to heels during a 4-second descent.',
    easierAlternative: 'Tucked Candlestick Negatives.',
  },
  {
    name: 'Marching High Knees',
    categories: ['Cardiovascular endurance', 'Full-body conditioning', 'Athletic coordination'],
    minTier: 'E',
    isTimed: true,
    baseReps: 35,
    baseSeconds: 35,
    cues: 'Tall posture, crisp arm drive, quiet soft landings on forefoot.',
    easierAlternative: 'Controlled March in Place.',
  },
  {
    name: 'Shadowboxing Footwork',
    categories: ['Cardiovascular endurance', 'Athletic coordination', 'Full-body conditioning'],
    minTier: 'D',
    isTimed: true,
    baseReps: 45,
    baseSeconds: 45,
    cues: 'Stay light on balls of feet, rotate hips cleanly, exhale sharply on extensions.',
    easierAlternative: 'Stationary Step-and-Jab Drill.',
  },
  {
    name: 'Step-Back Burpees (No-Impact)',
    categories: ['Full-body conditioning', 'Cardiovascular endurance'],
    minTier: 'C',
    isTimed: false,
    baseReps: 10,
    cues: 'Plant hands firmly, step or hop cleanly into high plank without lumbar sag.',
    easierAlternative: 'Elevated Hands Squat-to-Plank Step-Back.',
  },
  {
    name: 'Explosive Skater Bounds',
    categories: ['Athletic coordination', 'Cardiovascular endurance'],
    minTier: 'B',
    isTimed: true,
    baseReps: 40,
    baseSeconds: 40,
    cues: 'Stick each lateral landing for a half-second with soft knee absorption.',
    easierAlternative: 'Lateral Step-Tap Lunges.',
  },
  {
    name: 'Plyometric Tempo Switch Lunges',
    categories: ['Athletic coordination', 'Full-body conditioning'],
    minTier: 'A',
    isTimed: false,
    baseReps: 12,
    cues: 'Land quietly into balanced lunge depth; stop immediately if knee joint aches.',
    easierAlternative: 'Fast Alternating Reverse Lunges.',
  },
  {
    name: 'Thoracic Open-Book Rotation',
    categories: ['Mobility and flexibility', 'Recovery sessions'],
    minTier: 'E',
    isTimed: false,
    baseReps: 8,
    cues: 'Keep top knee pinned down while rotating ribcage and breathing into upper back.',
    easierAlternative: 'Seated Thoracic Turns.',
  },
  {
    name: 'World’s Greatest Stretch Flow',
    categories: ['Mobility and flexibility', 'Recovery sessions', 'Athletic coordination'],
    minTier: 'D',
    isTimed: false,
    baseReps: 6,
    cues: 'Long lunge stance, sink hips gently, rotate skyward with smooth nasal breathing.',
    easierAlternative: 'Half-Kneeling Hip Flexor Stretch.',
  },
  {
    name: '90/90 Hip Switches',
    categories: ['Mobility and flexibility', 'Recovery sessions'],
    minTier: 'C',
    isTimed: false,
    baseReps: 10,
    cues: 'Sit tall and rotate both hips smoothly from side to side without forcing range.',
    easierAlternative: 'Supported Seated Windshield Wipers.',
  },
  {
    name: 'Diaphragmatic Box Breathing Reset',
    categories: ['Recovery sessions', 'Mobility and flexibility'],
    minTier: 'E',
    isTimed: true,
    baseReps: 60,
    baseSeconds: 60,
    cues: '4s inhale through nose, 4s gentle hold, 4s slow exhale, 4s pause.',
    easierAlternative: 'Natural slow belly breathing lying supine.',
  },
];

export function generateAdaptiveWorkout(params: {
  category: WorkoutCategory;
  tier: DifficultyTier;
  ageGroup: AgeGroup;
  equipment: string[];
  preferredMinutes: number;
  recentLogs: WorkoutLog[];
  discomfortReported?: boolean;
}): GeneratedWorkout {
  const { category, tier, ageGroup, equipment, preferredMinutes, recentLogs, discomfortReported } = params;

  const recentSameCat = recentLogs.filter((l) => l.category === category);
  const lastLog = recentSameCat[0];
  const highFatigue = Boolean(discomfortReported || (lastLog && lastLog.fatigueRating >= 8));

  // Safety rule: if discomfort or high fatigue, gently shift to recovery-friendly volume
  const effectiveCategory: WorkoutCategory = highFatigue ? 'Recovery sessions' : category;
  const effectiveTierNum = highFatigue ? Math.max(0, TIER_ORDER[tier] - 1) : TIER_ORDER[tier];

  // Progressive overload: only increase ONE variable modestly if last session had <=6 fatigue & no discomfort
  const shouldProgress = Boolean(
    !highFatigue && lastLog && !lastLog.discomfortReported && lastLog.fatigueRating <= 6,
  );

  const equipmentSet = new Set(equipment);
  const candidates = EXERCISE_BANK.filter((ex) => {
    if (ex.requiresEquipment && !equipmentSet.has(ex.requiresEquipment)) return false;
    if (TIER_ORDER[ex.minTier] > effectiveTierNum) return false;
    return ex.categories.includes(effectiveCategory);
  });

  const fallbackPool = EXERCISE_BANK.filter(
    (ex) => !ex.requiresEquipment && TIER_ORDER[ex.minTier] <= effectiveTierNum,
  );

  const selectedTemplates = (candidates.length >= 3 ? candidates : [...candidates, ...fallbackPool])
    .filter((item, idx, arr) => arr.findIndex((a) => a.name === item.name) === idx)
    .slice(0, preferredMinutes >= 40 ? 6 : preferredMinutes >= 25 ? 5 : 4);

  const ageVolumeFactor = ageGroup === 'teen' ? 0.9 : ageGroup === 'masters' ? 0.9 : 1;
  const tierVolumeBoost = effectiveTierNum * 0.12;
  const setsBase = effectiveCategory === 'Recovery sessions' ? 2 : preferredMinutes >= 40 ? 4 : 3;

  const exercises: ExerciseSpec[] = selectedTemplates.map((tpl, idx) => {
    const sets = Math.max(2, Math.min(5, setsBase + (shouldProgress && idx === 0 ? 1 : 0)));
    const restSeconds =
      effectiveCategory === 'Recovery sessions'
        ? 30
        : tpl.minTier === 'A' || tpl.minTier === 'B'
          ? 75
          : 55;

    if (tpl.isTimed) {
      const baseSec = tpl.baseSeconds ?? 30;
      const scaledSec = Math.round(
        (baseSec * (1 + tierVolumeBoost) * ageVolumeFactor + (shouldProgress && idx > 0 ? 5 : 0)) / 5,
      ) * 5;
      return {
        id: `ex_${idx}_${tpl.name.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`,
        name: tpl.name,
        sets,
        repsOrDuration: `${scaledSec}s hold`,
        isTimed: true,
        durationSeconds: scaledSec,
        restSeconds,
        difficulty: tpl.minTier,
        cues: tpl.cues,
        easierAlternative: tpl.easierAlternative,
      };
    }

    const scaledReps = Math.max(
      4,
      Math.round(tpl.baseReps * (1 + tierVolumeBoost * 0.6) * ageVolumeFactor) +
        (shouldProgress && idx > 0 ? 1 : 0),
    );
    return {
      id: `ex_${idx}_${tpl.name.toLowerCase().replace(/[^a-z0-9]+/g, '_')}`,
      name: tpl.name,
      sets,
      repsOrDuration: `${scaledReps} reps`,
      isTimed: false,
      restSeconds,
      difficulty: tpl.minTier,
      cues: tpl.cues,
      easierAlternative: tpl.easierAlternative,
    };
  });

  const recoveryNote = highFatigue
    ? 'Elevated fatigue or discomfort detected. Switched to restorative mobility and low-impact control. Stop immediately if sharp pain appears.'
    : shouldProgress
      ? 'Progressive overload applied modestly (+1 set on lead movement or +1 rep/+5s) based on your strong prior recovery.'
      : 'Focus on crisp movement tempo and full breathing between sets. Use easier alternatives whenever form degrades.';

  return {
    id: `wk_${Date.now()}`,
    title: `${effectiveCategory} — ${tier}-Tier Protocol`,
    category: effectiveCategory,
    difficultyTier: tier,
    durationMinutes: preferredMinutes,
    warmup: [
      '2 min gentle joint circles (neck, shoulders, wrists, hips, ankles)',
      '60 sec nasal pace march or dynamic arm swings',
      '6 slow scapular push-ups or bodyweight squats to test range of motion',
    ],
    exercises,
    cooldown: [
      '60 sec chest & shoulder doorway or floor opener',
      '60 sec seated hamstring & hip flexor release',
      '60 sec slow nasal exhale decompression (4s in / 6s out)',
    ],
    recoveryNote,
  };
}

export const WEEKLY_TRAINING_TEMPLATE: Array<{
  day: string;
  focus: WorkoutCategory;
  isRecovery: boolean;
}> = [
  { day: 'Mon', focus: 'Upper-body strength', isRecovery: false },
  { day: 'Tue', focus: 'Lower-body strength', isRecovery: false },
  { day: 'Wed', focus: 'Mobility and flexibility', isRecovery: true },
  { day: 'Thu', focus: 'Core stability', isRecovery: false },
  { day: 'Fri', focus: 'Full-body conditioning', isRecovery: false },
  { day: 'Sat', focus: 'Athletic coordination', isRecovery: false },
  { day: 'Sun', focus: 'Recovery sessions', isRecovery: true },
];
