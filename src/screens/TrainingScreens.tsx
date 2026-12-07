import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Check,
  CheckCircle2,
  Clock,
  Dumbbell,
  Play,
  RefreshCw,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import { CircularGauge, OwnerVaultPromptBanner } from '../components/HolographicPrimitives';
import { useArise } from '../context/AriseContext';
import { getSuggestedTierFromHistory } from '../engine/rpgEngine';
import {
  TIER_DESCRIPTIONS,
  WEEKLY_TRAINING_TEMPLATE,
  WORKOUT_CATEGORIES,
  generateAdaptiveWorkout,
} from '../engine/trainingEngine';
import { ApiClientError, callAiCoach, getOwnerToken } from '../services/apiClient';
import type { DifficultyTier, GeneratedWorkout, WorkoutCategory } from '../types/arise';

export const TrainingScreen: React.FC = () => {
  const { profile, workouts, setActiveWorkout, setScreen } = useArise();

  const suggestedTier = useMemo(
    () => getSuggestedTierFromHistory(profile.experienceTier, workouts),
    [profile.experienceTier, workouts],
  );

  const [selectedTier, setSelectedTier] = useState<DifficultyTier>(suggestedTier);
  const [selectedCategory, setSelectedCategory] = useState<WorkoutCategory>('Upper-body strength');
  const [discomfortToday, setDiscomfortToday] = useState(false);
  const [coachQuestion, setCoachQuestion] = useState('');
  const [coachReply, setCoachReply] = useState<string | null>(null);
  const [coachError, setCoachError] = useState<string | null>(null);
  const [aiBusy, setAiBusy] = useState(false);

  const previewWorkout = useMemo(
    () =>
      generateAdaptiveWorkout({
        category: selectedCategory,
        tier: selectedTier,
        ageGroup: profile.ageGroup,
        equipment: profile.equipment,
        preferredMinutes: profile.preferredMinutes,
        recentLogs: workouts,
        discomfortReported: discomfortToday,
      }),
    [selectedCategory, selectedTier, profile.ageGroup, profile.equipment, profile.preferredMinutes, workouts, discomfortToday],
  );

  const handleStartSession = (workout: GeneratedWorkout) => {
    setActiveWorkout(workout);
    setScreen('workout_mode');
  };

  const handleAiGenerateWorkout = async () => {
    setAiBusy(true);
    setCoachError(null);
    try {
      const res = await callAiCoach({
        mode: 'generate_workout',
        context: {
          tier: selectedTier,
          category: selectedCategory,
          ageGroup: profile.ageGroup,
          equipment: profile.equipment,
          preferredMinutes: profile.preferredMinutes,
          discomfortNotes: profile.discomfortNotes,
          discomfortToday,
          recentWorkouts: workouts.slice(0, 4).map((w) => ({
            category: w.category,
            tier: w.difficultyTier,
            fatigue: w.fatigueRating,
            discomfort: w.discomfortReported,
          })),
        },
      });
      const cleaned = res.text.trim().replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/, '').trim();
      const parsed = JSON.parse(cleaned) as {
        title?: string;
        category?: string;
        difficultyTier?: DifficultyTier;
        durationMinutes?: number;
        warmup?: string[];
        exercises?: Array<{
          name: string;
          sets: number;
          repsOrDuration: string;
          restSeconds: number;
          cues: string;
          easierAlternative: string;
        }>;
        cooldown?: string[];
        recoveryNote?: string;
      };
      if (!parsed.exercises?.length) {
        throw new Error('AI Coach did not return structured exercises.');
      }
      const aiWorkout: GeneratedWorkout = {
        id: `ai_wk_${Date.now()}`,
        title: parsed.title || `${selectedCategory} (AI Coach)`,
        category: selectedCategory,
        difficultyTier: parsed.difficultyTier || selectedTier,
        durationMinutes: parsed.durationMinutes || profile.preferredMinutes,
        warmup: parsed.warmup?.length ? parsed.warmup : previewWorkout.warmup,
        exercises: parsed.exercises.map((ex, i) => ({
          id: `ai_ex_${i}`,
          name: ex.name,
          sets: Math.max(2, Math.min(5, Number(ex.sets) || 3)),
          repsOrDuration: String(ex.repsOrDuration || '10 reps'),
          isTimed: /\d+\s*s/i.test(String(ex.repsOrDuration)),
          durationSeconds: /\d+\s*s/i.test(String(ex.repsOrDuration)) ? 35 : undefined,
          restSeconds: Math.max(20, Math.min(120, Number(ex.restSeconds) || 60)),
          difficulty: parsed.difficultyTier || selectedTier,
          cues: ex.cues || 'Move with full control and steady breathing.',
          easierAlternative: ex.easierAlternative || 'Reduce range of motion or pause on elevation.',
        })),
        cooldown: parsed.cooldown?.length ? parsed.cooldown : previewWorkout.cooldown,
        recoveryNote: parsed.recoveryNote || 'Prioritize clean technique and stop if joint pain occurs.',
        aiGenerated: true,
      };
      handleStartSession(aiWorkout);
    } catch (err) {
      setCoachError(
        err instanceof ApiClientError || err instanceof Error
          ? err.message
          : 'Unable to reach AI Coach.',
      );
    } finally {
      setAiBusy(false);
    }
  };

  const handleAskCoach = async () => {
    if (!coachQuestion.trim()) return;
    setAiBusy(true);
    setCoachError(null);
    try {
      const res = await callAiCoach({
        mode: 'guidance',
        question: coachQuestion.trim(),
        context: {
          tier: selectedTier,
          category: selectedCategory,
          recentWorkouts: workouts.slice(0, 5),
        },
      });
      setCoachReply(res.text);
    } catch (err) {
      setCoachError(err instanceof Error ? err.message : 'Unable to get AI Coach response.');
    } finally {
      setAiBusy(false);
    }
  };

  const isVaultLocked = !getOwnerToken();

  return (
    <div className="space-y-6">
      <div
        className="relative arise-glass-elevated border border-[#42BFFF]/35 p-5 flex items-end justify-between"
        style={{
          clipPath: 'polygon(14px 0, 100% 0, 100% calc(100% - 14px), calc(100% - 14px) 100%, 0 100%, 0 14px)',
        }}
      >
        <div>
          <p className="text-xs font-mono-tabular text-[#42BFFF]">ADAPTIVE PROTOCOL</p>
          <h1 className="font-display text-2xl font-bold text-white mt-0.5">Hunter Training</h1>
          <p className="text-xs text-[#8B9BB4] mt-1">
            Calibrated ability: {suggestedTier}-Tier · {profile.preferredMinutes} min budget
          </p>
        </div>
        <div className="hidden sm:flex items-center gap-1.5 font-mono-tabular text-[11px] text-[#91E8FF] border border-[#42BFFF]/30 px-2.5 py-1 bg-[#080B12]/70">
          <span>26 MOVEMENTS</span>
        </div>
      </div>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-base font-semibold text-white">Training Difficulty Tier</h2>
            <p className="text-xs text-[#8B9BB4]">{TIER_DESCRIPTIONS[selectedTier].summary}</p>
          </div>
        </div>
        <div className="grid grid-cols-5 gap-2">
          {(['E', 'D', 'C', 'B', 'A'] as DifficultyTier[]).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setSelectedTier(t)}
              className={`min-h-[44px] rounded-xl font-display font-bold text-sm border transition-colors ${
                selectedTier === t
                  ? 'bg-[#42BFFF] border-[#42BFFF] text-[#080B12]'
                  : 'bg-[#080B12]/80 border-[#42BFFF]/15 text-[#8B9BB4] hover:text-white'
              }`}
            >
              {t}-Tier
            </button>
          ))}
        </div>

        <div className="space-y-2 pt-1">
          <span className="text-xs font-medium text-[#8B9BB4] block">Workout Category</span>
          <div className="flex flex-wrap gap-2">
            {WORKOUT_CATEGORIES.map((cat) => (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className={`min-h-[40px] px-3 rounded-xl text-xs font-medium border transition-colors ${
                  selectedCategory === cat
                    ? 'bg-[#42BFFF]/18 border-[#42BFFF] text-[#91E8FF]'
                    : 'bg-[#080B12]/75 border-[#42BFFF]/15 text-[#8B9BB4] hover:text-white'
                }`}
              >
                {cat}
              </button>
            ))}
          </div>
        </div>

        <label className="flex items-center gap-3 pt-1 cursor-pointer min-h-[44px]">
          <input
            type="checkbox"
            checked={discomfortToday}
            onChange={(e) => setDiscomfortToday(e.target.checked)}
            className="w-5 h-5 accent-[#42BFFF] rounded"
          />
          <span className="text-xs text-[#8B9BB4]">
            I feel soreness or joint discomfort today (automatically adapts to restorative recovery)
          </span>
        </label>
      </section>

      <section className="arise-glass-elevated rounded-2xl p-5 space-y-4">
        <div className="flex items-start justify-between gap-3">
          <div>
            <p className="text-xs font-mono-tabular text-[#42BFFF]">GENERATED MISSION</p>
            <h2 className="font-display text-xl font-bold text-white mt-0.5">{previewWorkout.title}</h2>
            <p className="text-xs text-[#8B9BB4] mt-1">
              {previewWorkout.exercises.length} exercises · {previewWorkout.durationMinutes} min · Warm-up & Cool-down included
            </p>
          </div>
        </div>

        <div className="rounded-xl bg-[#080B12]/80 border border-[#42BFFF]/15 p-3.5 text-xs text-[#91E8FF] leading-relaxed">
          {previewWorkout.recoveryNote}
        </div>

        <div className="divide-y divide-[#42BFFF]/10">
          {previewWorkout.exercises.map((ex, i) => (
            <div key={ex.id} className="py-3 flex items-center justify-between gap-3">
              <div className="min-w-0">
                <p className="text-sm font-medium text-white">
                  {i + 1}. {ex.name}
                </p>
                <p className="text-xs text-[#8B9BB4] truncate">
                  Easier alt: {ex.easierAlternative}
                </p>
              </div>
              <span className="font-mono-tabular text-xs text-[#91E8FF] shrink-0">
                {ex.sets} × {ex.repsOrDuration}
              </span>
            </div>
          ))}
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1">
          <button
            type="button"
            onClick={() => handleStartSession(previewWorkout)}
            className="min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors"
          >
            <Play className="w-4 h-4" />
            <span>Start Training Session</span>
          </button>
          <button
            type="button"
            disabled={aiBusy}
            onClick={() => void handleAiGenerateWorkout()}
            className="min-h-[48px] rounded-xl arise-glass border-[#42BFFF]/35 text-[#91E8FF] font-medium text-sm flex items-center justify-center gap-2 hover:bg-[#42BFFF]/15 transition-colors disabled:opacity-60"
          >
            <Sparkles className="w-4 h-4" />
            <span>{aiBusy ? 'Consulting AI Coach...' : 'Customize with AI Coach'}</span>
          </button>
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <h3 className="font-display text-lg font-semibold text-white">AI Fitness Coach</h3>
        {isVaultLocked ? (
          <OwnerVaultPromptBanner
            title="AI Coach Requires Owner Vault Unlock"
            message="Adaptive deterministic workouts above work offline anytime. Unlock the AI Control Center with your API key for live AI coaching."
            onOpenControlCenter={() => setScreen('ai_control')}
          />
        ) : (
          <div className="space-y-3">
            <div className="flex gap-2">
              <input
                type="text"
                value={coachQuestion}
                onChange={(e) => setCoachQuestion(e.target.value)}
                placeholder="Ask about form, progressions, or recovery..."
                className="flex-1 min-h-[46px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-4 text-sm text-white placeholder:text-[#8B9BB4]/60 focus:outline-none focus:border-[#42BFFF]"
              />
              <button
                type="button"
                disabled={aiBusy || !coachQuestion.trim()}
                onClick={() => void handleAskCoach()}
                className="min-h-[46px] px-4 rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm disabled:opacity-50"
              >
                Ask
              </button>
            </div>
            {coachReply && (
              <div className="rounded-xl bg-[#080B12]/80 border border-[#42BFFF]/20 p-4 text-sm text-[#D8E6F8] whitespace-pre-wrap leading-relaxed">
                {coachReply}
              </div>
            )}
          </div>
        )}
        {coachError && (
          <div className="rounded-xl bg-amber-500/10 border border-amber-400/35 p-3 text-xs text-amber-200 flex items-start gap-2">
            <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{coachError}</span>
          </div>
        )}
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <h3 className="font-display text-lg font-semibold text-white">Weekly Rotation &amp; Recovery</h3>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
          {WEEKLY_TRAINING_TEMPLATE.map((slot) => (
            <button
              key={slot.day}
              type="button"
              onClick={() => setSelectedCategory(slot.focus)}
              className="min-h-[46px] px-3.5 py-2 rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 flex items-center justify-between text-left hover:border-[#42BFFF]/40 transition-colors"
            >
              <span className="font-mono-tabular text-xs text-[#91E8FF] w-10">{slot.day}</span>
              <span className="text-xs text-white flex-1 truncate">{slot.focus}</span>
              <span className="text-[11px] text-[#8B9BB4]">
                {slot.isRecovery ? 'Recovery' : 'Active'}
              </span>
            </button>
          ))}
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <h3 className="font-display text-lg font-semibold text-white">Workout History</h3>
        {workouts.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">No sessions logged yet. Start your first trial above.</p>
        ) : (
          <div className="divide-y divide-[#42BFFF]/10">
            {workouts.slice(0, 6).map((w) => (
              <div key={w.id} className="py-2.5 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm text-white truncate">{w.title}</p>
                  <p className="text-[11px] text-[#8B9BB4]">
                    {w.dateKey} · {w.completedSets} sets · Fatigue {w.fatigueRating}/10
                  </p>
                </div>
                <span className="font-mono-tabular text-xs text-[#91E8FF] shrink-0">
                  +{w.xpAwarded} XP
                </span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};

export const WorkoutModeScreen: React.FC = () => {
  const { activeWorkout, completeWorkoutSession, setActiveWorkout, setScreen } = useArise();

  const [phase, setPhase] = useState<'warmup' | 'exercise' | 'cooldown' | 'complete'>('warmup');
  const [exIndex, setExIndex] = useState(0);
  const [setIndex, setSetIndex] = useState(1);
  const [completedSetsTotal, setCompletedSetsTotal] = useState(0);
  const [useAlternative, setUseAlternative] = useState(false);
  const [restSecondsLeft, setRestSecondsLeft] = useState(0);
  const [exerciseSecondsLeft, setExerciseSecondsLeft] = useState(0);
  const [fatigueRating, setFatigueRating] = useState(5);
  const [discomfortReported, setDiscomfortReported] = useState(false);
  const [awardedXp, setAwardedXp] = useState<number | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [systemMsg, setSystemMsg] = useState('TRAINING SESSION INITIALIZED');

  useEffect(() => {
    if (restSecondsLeft <= 0) return;
    const t = window.setInterval(() => {
      setRestSecondsLeft((s) => Math.max(0, s - 1));
    }, 1000);
    return () => window.clearInterval(t);
  }, [restSecondsLeft]);

  useEffect(() => {
    if (exerciseSecondsLeft <= 0) return;
    const t = window.setInterval(() => {
      setExerciseSecondsLeft((s) => Math.max(0, s - 1));
    }, 1000);
    return () => window.clearInterval(t);
  }, [exerciseSecondsLeft]);

  if (!activeWorkout) {
    return (
      <div className="arise-glass rounded-2xl p-6 text-center space-y-4">
        <Dumbbell className="w-8 h-8 text-[#42BFFF] mx-auto" />
        <h2 className="font-display text-xl font-bold text-white">No Active Training Session</h2>
        <p className="text-sm text-[#8B9BB4]">Select a difficulty tier and workout category in Hunter Training.</p>
        <button
          type="button"
          onClick={() => setScreen('training')}
          className="min-h-[44px] px-5 rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm"
        >
          Go to Training
        </button>
      </div>
    );
  }

  const currentExercise = activeWorkout.exercises[exIndex];
  const progressPct =
    phase === 'warmup'
      ? 5
      : phase === 'cooldown' || phase === 'complete'
        ? 100
        : Math.round(((exIndex + setIndex / currentExercise.sets) / activeWorkout.exercises.length) * 90) + 5;

  const handleCompleteSet = () => {
    setCompletedSetsTotal((c) => c + 1);
    if (setIndex < currentExercise.sets) {
      setSetIndex((s) => s + 1);
      setRestSecondsLeft(currentExercise.restSeconds);
      setSystemMsg('SET LOGGED — RECOVERY TIMER ACTIVE');
    } else if (exIndex < activeWorkout.exercises.length - 1) {
      const nextIdx = exIndex + 1;
      setExIndex(nextIdx);
      setSetIndex(1);
      setUseAlternative(false);
      setExerciseSecondsLeft(0);
      setRestSecondsLeft(currentExercise.restSeconds);
      setSystemMsg('EXERCISE COMPLETED');
    } else {
      setRestSecondsLeft(0);
      setPhase('cooldown');
      setSystemMsg('TRAINING OBJECTIVE ACHIEVED');
    }
  };

  const handleFinalizeSession = async () => {
    setSubmitting(true);
    try {
      const xp = await completeWorkoutSession({
        workout: activeWorkout,
        completedSets: Math.max(1, completedSetsTotal),
        fatigueRating,
        discomfortReported,
      });
      setAwardedXp(xp);
      setSystemMsg('PLAYER PROGRESSION UPDATED');
      setPhase('complete');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="arise-glass rounded-2xl p-4 space-y-3">
        <div className="flex items-center justify-between gap-3">
          <span className="font-mono-tabular text-xs text-[#42BFFF]">{systemMsg}</span>
          <button
            type="button"
            onClick={() => {
              setActiveWorkout(null);
              setScreen('training');
            }}
            className="min-h-[36px] px-2.5 text-xs text-[#8B9BB4] hover:text-white"
          >
            Exit
          </button>
        </div>
        <h1 className="font-display text-xl font-bold text-white">{activeWorkout.title}</h1>
        <div className="h-2 rounded-full bg-[#080B12] border border-[#42BFFF]/15 overflow-hidden">
          <div
            className="h-full bg-[#42BFFF] transition-all duration-300"
            style={{ width: `${progressPct}%` }}
          />
        </div>
      </div>

      {phase === 'warmup' && (
        <div className="arise-glass-elevated rounded-2xl p-5 space-y-4">
          <h2 className="font-display text-lg font-semibold text-white">Phase 1: Joint Warm-Up</h2>
          <ul className="space-y-2.5">
            {activeWorkout.warmup.map((item, idx) => (
              <li
                key={idx}
                className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 text-sm text-[#D8E6F8] flex items-start gap-2.5"
              >
                <Check className="w-4 h-4 text-[#42BFFF] shrink-0 mt-0.5" />
                <span>{item}</span>
              </li>
            ))}
          </ul>
          <button
            type="button"
            onClick={() => setPhase('exercise')}
            className="w-full min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm hover:bg-[#91E8FF] transition-colors"
          >
            Begin Main Exercises
          </button>
        </div>
      )}

      {phase === 'exercise' && currentExercise && (
        <div className="arise-glass-elevated rounded-2xl p-5 space-y-5">
          <div className="flex items-center justify-between text-xs">
            <span className="font-mono-tabular text-[#91E8FF]">
              Exercise {exIndex + 1} / {activeWorkout.exercises.length}
            </span>
            <span className="font-mono-tabular text-[#8B9BB4]">
              Set {setIndex} of {currentExercise.sets}
            </span>
          </div>

          <div className="space-y-2">
            <h2 className="font-display text-2xl font-bold text-white">
              {useAlternative ? currentExercise.easierAlternative : currentExercise.name}
            </h2>
            <p className="font-mono-tabular text-lg font-semibold text-[#42BFFF]">
              Target: {currentExercise.repsOrDuration}
            </p>
            <p className="text-sm text-[#8B9BB4] leading-relaxed">{currentExercise.cues}</p>
          </div>

          {currentExercise.isTimed && currentExercise.durationSeconds && (
            <div className="flex items-center justify-between rounded-xl bg-[#080B12]/80 border border-[#42BFFF]/20 p-4">
              <div className="flex items-center gap-3">
                <Clock className="w-5 h-5 text-[#42BFFF]" />
                <div>
                  <span className="text-xs text-[#8B9BB4] block">Interval Timer</span>
                  <span className="font-mono-tabular text-xl font-bold text-white">
                    {exerciseSecondsLeft > 0 ? `${exerciseSecondsLeft}s` : `${currentExercise.durationSeconds}s`}
                  </span>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setExerciseSecondsLeft(currentExercise.durationSeconds ?? 30)}
                className="min-h-[44px] px-4 rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/40 text-xs font-semibold text-[#91E8FF]"
              >
                {exerciseSecondsLeft > 0 ? 'Restart' : 'Start Timer'}
              </button>
            </div>
          )}

          {restSecondsLeft > 0 && (
            <div className="rounded-xl bg-[#080B12]/90 border border-[#42BFFF]/30 p-4 flex flex-col items-center gap-3">
              <CircularGauge
                value={restSecondsLeft}
                max={currentExercise.restSeconds}
                size={112}
                centerLabel={`${restSecondsLeft}s`}
                subLabel="Rest"
              />
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setRestSecondsLeft((s) => s + 15)}
                  className="min-h-[40px] px-3 rounded-xl arise-glass text-xs text-[#91E8FF]"
                >
                  +15s
                </button>
                <button
                  type="button"
                  onClick={() => setRestSecondsLeft(0)}
                  className="min-h-[40px] px-3 rounded-xl arise-glass text-xs text-white"
                >
                  Skip Rest
                </button>
              </div>
            </div>
          )}

          <div className="flex flex-col gap-2.5">
            <button
              type="button"
              onClick={handleCompleteSet}
              className="w-full min-h-[50px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors"
            >
              <CheckCircle2 className="w-4 h-4" />
              <span>
                {setIndex < currentExercise.sets
                  ? `Complete Set ${setIndex}`
                  : exIndex < activeWorkout.exercises.length - 1
                    ? 'Complete Exercise & Advance'
                    : 'Finish Main Exercises'}
              </span>
            </button>

            <button
              type="button"
              onClick={() => setUseAlternative((v) => !v)}
              className="w-full min-h-[44px] rounded-xl arise-glass text-xs font-medium text-[#8B9BB4] hover:text-white flex items-center justify-center gap-2"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              <span>{useAlternative ? 'Switch Back to Primary Movement' : 'Use Easier Joint-Friendly Alternative'}</span>
            </button>
          </div>
        </div>
      )}

      {phase === 'cooldown' && (
        <div className="arise-glass-elevated rounded-2xl p-5 space-y-5">
          <h2 className="font-display text-lg font-semibold text-white">Cool-Down &amp; Recovery Check</h2>
          <ul className="space-y-2">
            {activeWorkout.cooldown.map((c, i) => (
              <li key={i} className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 text-xs text-[#D8E6F8]">
                {c}
              </li>
            ))}
          </ul>

          <div className="space-y-2">
            <div className="flex justify-between text-xs">
              <span className="text-white font-medium">Session Fatigue Level</span>
              <span className="font-mono-tabular text-[#91E8FF]">{fatigueRating} / 10</span>
            </div>
            <input
              type="range"
              min={1}
              max={10}
              value={fatigueRating}
              onChange={(e) => setFatigueRating(Number(e.target.value))}
              className="w-full accent-[#42BFFF]"
            />
          </div>

          <label className="flex items-center gap-3 cursor-pointer min-h-[44px]">
            <input
              type="checkbox"
              checked={discomfortReported}
              onChange={(e) => setDiscomfortReported(e.target.checked)}
              className="w-5 h-5 accent-[#42BFFF]"
            />
            <span className="text-xs text-[#8B9BB4]">
              Report joint discomfort (system will recommend lighter recovery next session)
            </span>
          </label>

          <button
            type="button"
            disabled={submitting}
            onClick={() => void handleFinalizeSession()}
            className="w-full min-h-[50px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm hover:bg-[#91E8FF] transition-colors disabled:opacity-60"
          >
            {submitting ? 'Logging Progression...' : 'Complete Session & Claim XP'}
          </button>
        </div>
      )}

      {phase === 'complete' && (
        <div className="arise-glass-elevated rounded-2xl p-6 text-center space-y-5">
          <ShieldCheck className="w-12 h-12 text-[#42BFFF] mx-auto" />
          <div className="space-y-1">
            <p className="font-mono-tabular text-xs text-[#42BFFF]">PLAYER PROGRESSION UPDATED</p>
            <h2 className="font-display text-2xl font-bold text-white">Training Objective Achieved</h2>
            <p className="text-sm text-[#91E8FF] font-mono-tabular">
              +{awardedXp ?? 180} XP Earned · {completedSetsTotal} Sets Logged
            </p>
          </div>
          <button
            type="button"
            onClick={() => {
              setActiveWorkout(null);
              setScreen('dashboard');
            }}
            className="w-full min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm"
          >
            Return to Dashboard
          </button>
        </div>
      )}
    </div>
  );
};
