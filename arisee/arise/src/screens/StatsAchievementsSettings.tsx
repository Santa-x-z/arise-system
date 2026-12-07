import React, { useMemo, useState } from 'react';
import { Award, Bell, Cloud, Cpu, Download, LogOut, RotateCcw, ShieldCheck } from 'lucide-react';
import { PWAInstallButton } from '../components/HolographicPrimitives';
import { useArise } from '../context/AriseContext';
import {
  ACHIEVEMENT_CATALOG,
  calculateRecommendedHydrationMl,
  getLastNDates,
} from '../engine/rpgEngine';
import { useNotifications } from '../hooks/useNotifications';
import { clearLocalState } from '../services/cloudSync';
import type { AgeGroup } from '../types/arise';

export const StatisticsScreen: React.FC = () => {
  const { profile, workouts, quests, hydration, xpLedger, achievements, setScreen } = useArise();

  const last7 = useMemo(() => {
    const keys = getLastNDates(7);
    return keys.map((k) => ({
      day: k.slice(5),
      xp: xpLedger.filter((e) => e.dateKey === k).reduce((s, e) => s + e.xp, 0),
      waterMl: hydration.filter((h) => h.dateKey === k).reduce((s, h) => s + h.amountMl, 0),
      workouts: workouts.filter((w) => w.dateKey === k).length,
    }));
  }, [hydration, workouts, xpLedger]);

  const maxXp = Math.max(200, ...last7.map((d) => d.xp));
  const completedQuests = quests.filter((q) => q.status === 'completed').length;
  const questPct = quests.length ? Math.round((completedQuests / quests.length) * 100) : 0;

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Statistics</h1>
          <p className="text-xs text-[#8B9BB4]">Computed strictly from saved progression records</p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('achievements')}
          className="min-h-[44px] px-4 rounded-xl arise-glass text-xs text-[#91E8FF]"
        >
          Achievements
        </button>
      </div>

      <section className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <div className="arise-glass rounded-2xl p-4">
          <span className="text-[11px] text-[#8B9BB4] block">Total XP</span>
          <span className="font-mono-tabular text-xl font-bold text-[#91E8FF]">
            {profile.totalXp.toLocaleString()}
          </span>
        </div>
        <div className="arise-glass rounded-2xl p-4">
          <span className="text-[11px] text-[#8B9BB4] block">Workouts</span>
          <span className="font-mono-tabular text-xl font-bold text-white">{workouts.length}</span>
        </div>
        <div className="arise-glass rounded-2xl p-4">
          <span className="text-[11px] text-[#8B9BB4] block">Quest Rate</span>
          <span className="font-mono-tabular text-xl font-bold text-[#42BFFF]">{questPct}%</span>
        </div>
        <div className="arise-glass rounded-2xl p-4">
          <span className="text-[11px] text-[#8B9BB4] block">Achievements</span>
          <span className="font-mono-tabular text-xl font-bold text-white">
            {achievements.length} / {ACHIEVEMENT_CATALOG.length}
          </span>
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <h2 className="font-display text-base font-semibold text-white">7-Day XP Activity</h2>
        <div className="grid grid-cols-7 gap-2 items-end h-36">
          {last7.map((d) => {
            const pct = Math.max(4, Math.round((d.xp / maxXp) * 100));
            return (
              <div key={d.day} className="flex flex-col items-center justify-end gap-1.5 h-full">
                <span className="font-mono-tabular text-[10px] text-[#91E8FF]">
                  {d.xp > 0 ? d.xp : ''}
                </span>
                <div className="w-full bg-[#080B12] rounded-md h-24 flex items-end overflow-hidden border border-[#42BFFF]/15">
                  <div className="w-full bg-[#42BFFF]" style={{ height: `${pct}%` }} />
                </div>
                <span className="font-mono-tabular text-[10px] text-[#8B9BB4]">{d.day}</span>
              </div>
            );
          })}
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <h2 className="font-display text-base font-semibold text-white">XP History Ledger</h2>
        {xpLedger.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">Complete quests, workouts, or hydration targets to build history.</p>
        ) : (
          <div className="divide-y divide-[#42BFFF]/10">
            {xpLedger.slice(0, 15).map((ev) => (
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

export const AchievementsScreen: React.FC = () => {
  const { achievements } = useArise();
  const unlockedMap = new Map(achievements.map((a) => [a.badgeKey, a]));

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">Achievements</h1>
        <p className="text-xs text-[#8B9BB4]">
          {achievements.length} of {ACHIEVEMENT_CATALOG.length} milestones unlocked
        </p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
        {ACHIEVEMENT_CATALOG.map((def) => {
          const unlocked = unlockedMap.get(def.badgeKey);
          return (
            <div
              key={def.badgeKey}
              className={`rounded-2xl p-4 border space-y-2 ${
                unlocked
                  ? 'arise-glass-elevated border-[#8B5CFF]/45'
                  : 'arise-glass opacity-65 border-[#42BFFF]/10'
              }`}
            >
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-center gap-2.5">
                  <Award className={`w-5 h-5 shrink-0 ${unlocked ? 'text-[#8B5CFF]' : 'text-[#8B9BB4]'}`} />
                  <h2 className="text-sm font-semibold text-white">{def.title}</h2>
                </div>
                <span className="font-mono-tabular text-xs text-[#91E8FF]">+{def.xpBonus} XP</span>
              </div>
              <p className="text-xs text-[#8B9BB4] leading-relaxed">{def.description}</p>
              <p className="text-[11px] font-mono-tabular text-[#42BFFF]">
                {unlocked
                  ? `Unlocked ${new Date(unlocked.createdAtMs).toLocaleDateString()}`
                  : 'Locked'}
              </p>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export const SettingsScreen: React.FC = () => {
  const {
    profile,
    workouts,
    quests,
    hydration,
    meals,
    authUser,
    connectGoogleCloud,
    disconnectGoogleCloud,
    updateProfileSettings,
    setScreen,
  } = useArise();
  const { prefs, setPrefs, requestPermission } = useNotifications();
  const [callsign, setCallsign] = useState(profile.callsign);
  const [ageGroup, setAgeGroup] = useState<AgeGroup>(profile.ageGroup);
  const [preferredMinutes, setPreferredMinutes] = useState(profile.preferredMinutes);
  const [savedMsg, setSavedMsg] = useState<string | null>(null);

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    await updateProfileSettings({
      callsign: callsign.trim() || 'Hunter',
      ageGroup,
      preferredMinutes,
      hydrationTargetMl: calculateRecommendedHydrationMl(ageGroup, preferredMinutes),
    });
    setSavedMsg('Profile preferences updated.');
  };

  const handleExportJson = () => {
    const blob = new Blob(
      [JSON.stringify({ profile, workouts, quests, hydration, meals }, null, 2)],
      { type: 'application/json' },
    );
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `arise-backup-${profile.callsign.toLowerCase()}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">Settings</h1>
        <p className="text-xs text-[#8B9BB4]">Account sync, notifications, calibration &amp; PWA installation</p>
      </div>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <Cloud className="w-5 h-5 text-[#42BFFF] shrink-0" />
            <div>
              <h2 className="text-sm font-semibold text-white">Cloud Account Sync</h2>
              <p className="text-xs text-[#8B9BB4]">
                {authUser ? `Signed in as ${authUser.email}` : 'Local offline mode — sign in to sync across devices'}
              </p>
            </div>
          </div>
          {authUser ? (
            <button
              type="button"
              onClick={() => void disconnectGoogleCloud()}
              className="min-h-[42px] px-3 rounded-xl arise-glass text-xs text-[#8B9BB4] hover:text-white flex items-center gap-1.5"
            >
              <LogOut className="w-3.5 h-3.5" />
              <span>Sign Out</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={() => void connectGoogleCloud()}
              className="min-h-[42px] px-4 rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs"
            >
              Connect Google
            </button>
          )}
        </div>

        <div className="flex items-center justify-between gap-3 pt-2 border-t border-[#42BFFF]/15">
          <div className="flex items-center gap-3">
            <Cpu className="w-5 h-5 text-[#42BFFF] shrink-0" />
            <div>
              <h2 className="text-sm font-semibold text-white">AI Control Center</h2>
              <p className="text-xs text-[#8B9BB4]">Manage Gemini, Claude, and OpenAI credentials</p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => setScreen('ai_control')}
            className="min-h-[42px] px-3.5 rounded-xl arise-glass border-[#42BFFF]/35 text-xs font-medium text-[#91E8FF]"
          >
            Open Vault
          </button>
        </div>

        <div className="flex items-center justify-between gap-3 pt-2 border-t border-[#42BFFF]/15">
          <div>
            <h2 className="text-sm font-semibold text-white">Install Mobile App (PWA)</h2>
            <p className="text-xs text-[#8B9BB4]">Run ARISE standalone on your phone home screen</p>
          </div>
          <PWAInstallButton compact />
        </div>
      </section>

      <form onSubmit={(e) => void handleSaveProfile(e)} className="arise-glass rounded-2xl p-5 space-y-4">
        <h2 className="font-display text-base font-semibold text-white">Player Calibration</h2>
        <div className="space-y-1.5">
          <label className="text-xs text-[#8B9BB4] block">Callsign</label>
          <input
            type="text"
            value={callsign}
            onChange={(e) => setCallsign(e.target.value)}
            className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
          />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div className="space-y-1.5">
            <label className="text-xs text-[#8B9BB4] block">Age Bracket</label>
            <select
              value={ageGroup}
              onChange={(e) => setAgeGroup(e.target.value as AgeGroup)}
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option value="teen">Under 20</option>
              <option value="adult">20 – 44</option>
              <option value="masters">45+</option>
            </select>
          </div>
          <div className="space-y-1.5">
            <label className="text-xs text-[#8B9BB4] block">Session Length</label>
            <select
              value={preferredMinutes}
              onChange={(e) => setPreferredMinutes(Number(e.target.value))}
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option value={15}>15 min</option>
              <option value={25}>25 min</option>
              <option value={40}>40 min</option>
              <option value={60}>60 min</option>
            </select>
          </div>
        </div>
        <button
          type="submit"
          className="w-full min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs"
        >
          Save Calibration
        </button>
        {savedMsg && (
          <p className="text-xs text-[#91E8FF] flex items-center gap-1.5">
            <ShieldCheck className="w-4 h-4" />
            <span>{savedMsg}</span>
          </p>
        )}
      </form>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <Bell className="w-4 h-4 text-[#42BFFF]" />
            <h2 className="font-display text-base font-semibold text-white">Notifications</h2>
          </div>
          <button
            type="button"
            onClick={() => {
              if (!prefs.enabled) {
                void requestPermission();
              } else {
                setPrefs((p) => ({ ...p, enabled: false }));
              }
            }}
            className={`min-h-[40px] px-3.5 rounded-xl text-xs font-semibold ${
              prefs.enabled ? 'bg-[#42BFFF]/20 border border-[#42BFFF] text-[#91E8FF]' : 'arise-glass text-[#8B9BB4]'
            }`}
          >
            {prefs.enabled ? 'Active' : 'Enable'}
          </button>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div className="space-y-1">
            <label className="text-xs text-[#8B9BB4] block">Hydration Interval</label>
            <select
              value={prefs.hydrationIntervalMin}
              onChange={(e) => setPrefs((p) => ({ ...p, hydrationIntervalMin: Number(e.target.value) }))}
              className="w-full min-h-[42px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option value={60}>Every 60 min</option>
              <option value={90}>Every 90 min</option>
              <option value={120}>Every 2 hours</option>
              <option value={0}>Off</option>
            </select>
          </div>
          <div className="space-y-1">
            <label className="text-xs text-[#8B9BB4] block">Workout Reminder</label>
            <select
              value={prefs.workoutReminderHour}
              onChange={(e) => setPrefs((p) => ({ ...p, workoutReminderHour: Number(e.target.value) }))}
              className="w-full min-h-[42px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option value={7}>07:00 AM</option>
              <option value={12}>12:00 PM</option>
              <option value={18}>06:00 PM</option>
              <option value={20}>08:00 PM</option>
            </select>
          </div>
        </div>
      </section>

      <section className="flex flex-wrap gap-3">
        <button
          type="button"
          onClick={handleExportJson}
          className="flex-1 min-h-[44px] rounded-xl arise-glass text-xs font-medium text-[#91E8FF] flex items-center justify-center gap-2"
        >
          <Download className="w-4 h-4" />
          <span>Export Backup JSON</span>
        </button>
        <button
          type="button"
          onClick={() => {
            clearLocalState();
            window.location.reload();
          }}
          className="min-h-[44px] px-4 rounded-xl arise-glass text-xs text-rose-300 flex items-center justify-center gap-2"
        >
          <RotateCcw className="w-4 h-4" />
          <span>Reset Local Cache</span>
        </button>
      </section>
    </div>
  );
};
