import React from 'react';
import {
  ArrowRight,
  Award,
  CheckCircle2,
  Circle,
  Cpu,
  Droplets,
  Dumbbell,
  Flame,
  ListChecks,
  Sparkles,
  Utensils,
} from 'lucide-react';
import { RankCrest, XpProgressBar } from '../components/HolographicPrimitives';
import { useArise } from '../context/AriseContext';
import {
  computeLevelFromTotalXp,
  deriveHunterAttributes,
  getNextRankHint,
  getTodayDateKey,
} from '../engine/rpgEngine';

export const DashboardScreen: React.FC = () => {
  const {
    profile,
    workouts,
    quests,
    hydration,
    meals,
    achievements,
    setScreen,
    toggleQuestCompletion,
  } = useArise();

  const today = getTodayDateKey();
  const levelInfo = computeLevelFromTotalXp(profile.totalXp);
  const dailyQuests = quests.filter((q) => q.kind === 'daily_quest' && q.dueDate === today);
  const completedDailyCount = dailyQuests.filter((q) => q.status === 'completed').length;

  const todayHydrationMl = hydration
    .filter((h) => h.dateKey === today)
    .reduce((sum, h) => sum + h.amountMl, 0);
  const hydrationPct = Math.min(100, Math.round((todayHydrationMl / Math.max(1000, profile.hydrationTargetMl)) * 100));

  const todayWorkouts = workouts.filter((w) => w.dateKey === today).length;
  const todayMeals = meals.filter((m) => m.dateKey === today).length;
  const activeTasks = quests.filter((q) => q.kind === 'task');
  const completedTasks = activeTasks.filter((t) => t.status === 'completed').length;
  const productivityPct =
    activeTasks.length > 0
      ? Math.round((completedTasks / activeTasks.length) * 100)
      : dailyQuests.length > 0
        ? Math.round((completedDailyCount / dailyQuests.length) * 100)
        : 0;

  // Weekly training completion across last 7 days
  const weekDaysCompleted = new Set(
    workouts
      .filter((w) => Date.now() - w.createdAtMs <= 7 * 24 * 60 * 60 * 1000)
      .map((w) => w.dateKey),
  ).size;

  return (
    <div className="space-y-6">
      <section className="arise-glass-elevated rounded-2xl p-5 space-y-5">
        <div className="flex items-center justify-between gap-4">
          <div className="flex items-center gap-4 min-w-0">
            <RankCrest rank={profile.rank} size="md" />
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-xs text-[#8B9BB4]">
                <span>{profile.callsign}</span>
                <span aria-hidden="true">·</span>
                <span className="text-[#91E8FF]">{profile.rank}-Rank</span>
              </div>
              <div className="flex items-baseline gap-2 mt-0.5">
                <h2 className="font-display text-2xl font-bold text-white tabular-nums">
                  Level {levelInfo.level}
                </h2>
                <button
                  type="button"
                  onClick={() => setScreen('status')}
                  className="text-xs text-[#42BFFF] hover:underline whitespace-nowrap"
                >
                  Full Status
                </button>
              </div>
            </div>
          </div>

          <div className="text-right shrink-0">
            <div className="inline-flex items-center gap-1.5 text-sm font-mono-tabular font-semibold text-white">
              <Flame className="w-4 h-4 text-[#42BFFF]" />
              <span>{profile.streakDays}d</span>
            </div>
            <p className="text-[11px] text-[#8B9BB4]">Streak</p>
          </div>
        </div>

        <XpProgressBar
          xpInLevel={levelInfo.xpInLevel}
          xpNeeded={levelInfo.xpNeeded}
          progressPct={levelInfo.progressPct}
          label="Level Progression"
        />

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-1">
          <button
            type="button"
            onClick={() => setScreen('training')}
            className="text-left rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 hover:border-[#42BFFF]/40 transition-colors"
          >
            <span className="text-[11px] text-[#8B9BB4] block">Fitness</span>
            <span className="text-sm font-semibold text-[#91E8FF] mt-0.5 block">
              {todayWorkouts > 0 ? 'Completed' : 'Ready'}
            </span>
          </button>

          <button
            type="button"
            onClick={() => setScreen('nutrition')}
            className="text-left rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 hover:border-[#42BFFF]/40 transition-colors"
          >
            <span className="text-[11px] text-[#8B9BB4] block">Nutrition</span>
            <span className="text-sm font-semibold text-white mt-0.5 block">
              {todayMeals > 0 ? `${todayMeals} Logged` : 'Plan Meal'}
            </span>
          </button>

          <button
            type="button"
            onClick={() => setScreen('hydration')}
            className="text-left rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 hover:border-[#42BFFF]/40 transition-colors"
          >
            <span className="text-[11px] text-[#8B9BB4] block">Hydration</span>
            <span className="font-mono-tabular text-sm font-semibold text-[#42BFFF] mt-0.5 block">
              {hydrationPct}%
            </span>
          </button>

          <button
            type="button"
            onClick={() => setScreen('tasks')}
            className="text-left rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3 hover:border-[#42BFFF]/40 transition-colors"
          >
            <span className="text-[11px] text-[#8B9BB4] block">Productivity</span>
            <span className="font-mono-tabular text-sm font-semibold text-white mt-0.5 block">
              {productivityPct}%
            </span>
          </button>
        </div>
      </section>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <section className="arise-glass rounded-2xl p-5 space-y-4">
          <div className="flex items-center justify-between">
            <div>
              <h3 className="font-display text-lg font-semibold text-white">Daily Quests</h3>
              <p className="text-xs text-[#8B9BB4] font-mono-tabular">
                {completedDailyCount} / {dailyQuests.length} Completed
              </p>
            </div>
            <button
              type="button"
              onClick={() => setScreen('quests')}
              className="min-h-[44px] px-3 text-xs font-medium text-[#42BFFF] hover:text-[#91E8FF] inline-flex items-center gap-1"
            >
              <span>View All</span>
              <ArrowRight className="w-3.5 h-3.5" />
            </button>
          </div>

          <div className="divide-y divide-[#42BFFF]/10">
            {dailyQuests.slice(0, 5).map((q) => {
              const done = q.status === 'completed';
              return (
                <button
                  key={q.id}
                  type="button"
                  onClick={() => void toggleQuestCompletion(q.id)}
                  className="w-full min-h-[52px] py-2.5 flex items-center justify-between gap-3 text-left group"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    {done ? (
                      <CheckCircle2 className="w-5 h-5 text-[#42BFFF] shrink-0" />
                    ) : (
                      <Circle className="w-5 h-5 text-[#8B9BB4] group-hover:text-[#42BFFF] shrink-0" />
                    )}
                    <span className={`text-sm truncate ${done ? 'line-through text-[#8B9BB4]' : 'text-white'}`}>
                      {q.title}
                    </span>
                  </div>
                  <span className="font-mono-tabular text-xs text-[#91E8FF] shrink-0">
                    +{q.xpReward} XP
                  </span>
                </button>
              );
            })}
          </div>
        </section>

        <div className="space-y-6">
          <section className="arise-glass rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-display text-lg font-semibold text-white">Weekly Training</h3>
              <span className="font-mono-tabular text-xs text-[#91E8FF]">
                {Math.min(7, weekDaysCompleted)} / 7 Days
              </span>
            </div>
            <div className="grid grid-cols-7 gap-2">
              {Array.from({ length: 7 }).map((_, i) => (
                <div
                  key={i}
                  className={`h-2.5 rounded-sm transition-colors ${
                    i < weekDaysCompleted ? 'bg-[#42BFFF]' : 'bg-[#080B12] border border-[#42BFFF]/15'
                  }`}
                />
              ))}
            </div>
            <button
              type="button"
              onClick={() => setScreen('training')}
              className="w-full min-h-[46px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors"
            >
              <Dumbbell className="w-4 h-4" />
              <span>Start Hunter Training</span>
            </button>
          </section>

          <section className="grid grid-cols-5 gap-2">
            {[
              { id: 'training' as const, label: 'Train', icon: Dumbbell },
              { id: 'nutrition' as const, label: 'Meals', icon: Utensils },
              { id: 'hydration' as const, label: 'Water', icon: Droplets },
              { id: 'assistant' as const, label: 'AI Chat', icon: Sparkles },
              { id: 'ai_control' as const, label: 'Vault', icon: Cpu },
            ].map((item) => {
              const Icon = item.icon;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setScreen(item.id)}
                  className="arise-glass min-h-[68px] rounded-xl flex flex-col items-center justify-center gap-1.5 hover:border-[#42BFFF]/45 transition-colors p-2"
                >
                  <Icon className="w-5 h-5 text-[#42BFFF]" />
                  <span className="text-[11px] font-medium text-white whitespace-nowrap">{item.label}</span>
                </button>
              );
            })}
          </section>
        </div>
      </div>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="font-display text-base font-semibold text-white">Recent Achievements</h3>
          <button
            type="button"
            onClick={() => setScreen('achievements')}
            className="min-h-[44px] px-2 text-xs text-[#42BFFF] hover:underline"
          >
            View All ({achievements.length})
          </button>
        </div>
        {achievements.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">
            Complete a workout, reach your hydration goal, or clear daily quests to unlock milestones.
          </p>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {achievements.slice(0, 2).map((ach) => (
              <div
                key={ach.id}
                className="rounded-xl bg-[#080B12]/70 border border-[#8B5CFF]/30 p-3 flex items-center gap-3"
              >
                <Award className="w-5 h-5 text-[#8B5CFF] shrink-0" />
                <div className="min-w-0">
                  <p className="text-sm font-medium text-white truncate">{ach.title}</p>
                  <p className="text-xs text-[#8B9BB4] truncate">{ach.description}</p>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};

export const PlayerStatusScreen: React.FC = () => {
  const { profile, workouts, quests, hydration, xpLedger, setScreen } = useArise();
  const levelInfo = computeLevelFromTotalXp(profile.totalXp);
  const attrs = deriveHunterAttributes({ workouts, quests, hydration, profile });

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Player Status</h1>
          <p className="text-xs text-[#8B9BB4]">
            {profile.callsign} · {profile.experienceTier}-Tier Training
          </p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('dashboard')}
          className="min-h-[44px] px-4 rounded-xl arise-glass text-xs font-medium text-[#91E8FF]"
        >
          Dashboard
        </button>
      </div>

      <section className="arise-glass-elevated rounded-2xl p-5 space-y-5">
        <div className="flex items-center gap-4">
          <RankCrest rank={profile.rank} size="lg" />
          <div className="space-y-1">
            <p className="text-xs font-mono-tabular text-[#8B9BB4]">CURRENT DESIGNATION</p>
            <h2 className="font-display text-2xl font-bold text-white">{profile.rank}-Rank Hunter</h2>
            <p className="text-xs text-[#91E8FF]">{getNextRankHint(profile.rank)}</p>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-3 pt-1">
          <div className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3">
            <span className="text-[11px] text-[#8B9BB4] block">Total XP</span>
            <span className="font-mono-tabular text-base font-semibold text-white">
              {profile.totalXp.toLocaleString()}
            </span>
          </div>
          <div className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3">
            <span className="text-[11px] text-[#8B9BB4] block">Level</span>
            <span className="font-mono-tabular text-base font-semibold text-[#91E8FF]">
              {levelInfo.level}
            </span>
          </div>
          <div className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-3">
            <span className="text-[11px] text-[#8B9BB4] block">Workouts</span>
            <span className="font-mono-tabular text-base font-semibold text-white">
              {workouts.length}
            </span>
          </div>
        </div>

        <XpProgressBar
          xpInLevel={levelInfo.xpInLevel}
          xpNeeded={levelInfo.xpNeeded}
          progressPct={levelInfo.progressPct}
          label="Next Level Progress"
        />
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <h3 className="font-display text-lg font-semibold text-white">Attribute Overview</h3>
        <p className="text-xs text-[#8B9BB4]">
          Derived from your logged strength, conditioning, mobility, hydration, and quest records.
        </p>
        <div className="space-y-3.5">
          {[
            { label: 'Strength', value: attrs.strength },
            { label: 'Endurance', value: attrs.endurance },
            { label: 'Focus', value: attrs.focus },
            { label: 'Agility', value: attrs.agility },
          ].map((stat) => (
            <div key={stat.label} className="space-y-1">
              <div className="flex justify-between text-xs">
                <span className="text-white font-medium">{stat.label}</span>
                <span className="font-mono-tabular text-[#91E8FF]">{stat.value}%</span>
              </div>
              <div className="h-2 rounded-full bg-[#080B12] border border-[#42BFFF]/15 overflow-hidden">
                <div
                  className="h-full rounded-full bg-[#42BFFF]"
                  style={{ width: `${stat.value}%` }}
                />
              </div>
            </div>
          ))}
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h3 className="font-display text-lg font-semibold text-white">Recent XP Ledger</h3>
          <button
            type="button"
            onClick={() => setScreen('statistics')}
            className="text-xs text-[#42BFFF] hover:underline flex items-center gap-1"
          >
            <ListChecks className="w-3.5 h-3.5" />
            <span>Full Analytics</span>
          </button>
        </div>
        {xpLedger.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">No XP events logged yet.</p>
        ) : (
          <div className="divide-y divide-[#42BFFF]/10">
            {xpLedger.slice(0, 8).map((ev) => (
              <div key={ev.id} className="py-2.5 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-sm text-white truncate">{ev.title}</p>
                  <p className="text-[11px] text-[#8B9BB4]">{ev.dateKey} · {ev.source}</p>
                </div>
                <span className="font-mono-tabular text-xs font-semibold text-[#91E8FF] shrink-0">
                  +{ev.xp} XP
                </span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};
