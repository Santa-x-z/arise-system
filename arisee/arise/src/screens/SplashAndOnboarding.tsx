import React, { useState } from 'react';
import { ArrowRight, Check, Cloud, ShieldCheck, Sparkles } from 'lucide-react';
import { motion } from 'motion/react';
import { useArise } from '../context/AriseContext';
import { calculateRecommendedHydrationMl } from '../engine/rpgEngine';
import { TIER_DESCRIPTIONS } from '../engine/trainingEngine';
import type { AgeGroup, DifficultyTier } from '../types/arise';

const EQUIPMENT_OPTIONS = [
  'Bodyweight Only',
  'Pull-up Bar',
  'Dumbbells',
  'Resistance Bands',
  'Jump Rope',
  'Yoga Mat',
];

export const SplashScreen: React.FC = () => {
  const { authUser, connectGoogleCloud, profile, setScreen } = useArise();
  const [authBusy, setAuthBusy] = useState(false);
  const [authMsg, setAuthMsg] = useState<string | null>(null);

  const handleEnter = () => {
    setScreen(profile.onboardingComplete ? 'dashboard' : 'onboarding');
  };

  const handleGoogleSync = async () => {
    setAuthBusy(true);
    setAuthMsg(null);
    try {
      await connectGoogleCloud();
    } catch (err) {
      setAuthMsg(err instanceof Error ? err.message : 'Google Sign-In could not complete.');
    } finally {
      setAuthBusy(false);
    }
  };

  return (
    <div className="relative min-h-screen bg-[#080B12] text-white flex flex-col justify-between overflow-hidden px-6 py-10">
      <div
        className="absolute inset-0 pointer-events-none"
        style={{
          backgroundImage:
            'radial-gradient(circle at 50% 24%, rgba(66,191,255,0.16), transparent 55%), linear-gradient(rgba(66,191,255,0.04) 1px, transparent 1px), linear-gradient(90deg, rgba(66,191,255,0.04) 1px, transparent 1px)',
          backgroundSize: '100% 100%, 36px 36px, 36px 36px',
        }}
      />

      <div className="relative z-10 max-w-md mx-auto w-full flex-1 flex flex-col justify-center items-center text-center space-y-8">
        <motion.div
          initial={{ opacity: 0, scale: 0.92 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ duration: 0.45, ease: [0.16, 1, 0.3, 1] }}
          className="w-28 h-28 flex items-center justify-center border border-[#42BFFF]/45 shadow-[0_0_40px_rgba(66,191,255,0.22)] bg-[#0D1320]/90"
          style={{
            clipPath: 'polygon(14px 0, 100% 0, 100% calc(100% - 14px), calc(100% - 14px) 100%, 0 100%, 0 14px)',
          }}
        >
          <svg viewBox="0 0 64 64" className="w-16 h-16" fill="none" aria-hidden="true">
            <polygon points="32,6 56,50 44,50 32,26 20,50 8,50" stroke="#42BFFF" strokeWidth="2.5" fill="rgba(66,191,255,0.12)" />
            <polygon points="32,34 40,50 24,50" fill="#91E8FF" />
            <line x1="14" y1="56" x2="50" y2="56" stroke="#8B5CFF" strokeWidth="2" />
          </svg>
        </motion.div>

        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, delay: 0.12 }}
          className="space-y-3"
        >
          <p className="font-mono-tabular text-xs tracking-[0.26em] text-[#42BFFF] uppercase">
            System Initialized
          </p>
          <h1 className="font-display text-4xl sm:text-5xl font-bold tracking-tight text-white">
            ARISE
          </h1>
          <p className="text-xs tracking-[0.24em] text-[#8B9BB4] uppercase">
            Awaken · Evolve · Transcend
          </p>
        </motion.div>

        <motion.div
          initial={{ opacity: 0, y: 12 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4, delay: 0.22 }}
          className="arise-glass w-full rounded-2xl p-5 space-y-2 text-center"
        >
          <p className="text-base font-medium text-white">Welcome, Player.</p>
          <p className="text-sm text-[#8B9BB4]">Your journey begins now.</p>
        </motion.div>
      </div>

      <div className="relative z-10 max-w-md mx-auto w-full space-y-3">
        <button
          type="button"
          onClick={handleEnter}
          className="w-full min-h-[50px] rounded-2xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors"
        >
          <span>{profile.onboardingComplete ? 'Enter Player System' : 'Begin Player Calibration'}</span>
          <ArrowRight className="w-4 h-4" />
        </button>

        {authUser ? (
          <div className="flex items-center justify-center gap-2 text-xs text-[#91E8FF] py-2">
            <ShieldCheck className="w-4 h-4" />
            <span>Cloud Sync Active · {authUser.email}</span>
          </div>
        ) : (
          <button
            type="button"
            disabled={authBusy}
            onClick={() => void handleGoogleSync()}
            className="w-full min-h-[46px] rounded-2xl arise-glass text-white text-sm font-medium flex items-center justify-center gap-2 hover:border-[#42BFFF]/45 transition-colors disabled:opacity-60"
          >
            <Cloud className="w-4 h-4 text-[#42BFFF]" />
            <span>{authBusy ? 'Connecting Google Sync...' : 'Sign In with Google for Cloud Sync'}</span>
          </button>
        )}

        {authMsg && <p className="text-xs text-amber-300 text-center">{authMsg}</p>}
      </div>
    </div>
  );
};

export const OnboardingScreen: React.FC = () => {
  const { profile, completeOnboarding, setScreen } = useArise();
  const [step, setStep] = useState(0);
  const [callsign, setCallsign] = useState(profile.callsign === 'Hunter' ? '' : profile.callsign);
  const [ageGroup, setAgeGroup] = useState<AgeGroup>(profile.ageGroup);
  const [experienceTier, setExperienceTier] = useState<DifficultyTier>(profile.experienceTier);
  const [fitnessGoal, setFitnessGoal] = useState(profile.fitnessGoal);
  const [equipment, setEquipment] = useState<string[]>(profile.equipment);
  const [preferredMinutes, setPreferredMinutes] = useState(profile.preferredMinutes);
  const [discomfortNotes, setDiscomfortNotes] = useState(profile.discomfortNotes);
  const [saving, setSaving] = useState(false);

  const recommendedHydration = calculateRecommendedHydrationMl(ageGroup, preferredMinutes);

  const toggleEquip = (item: string) => {
    setEquipment((prev) =>
      prev.includes(item) ? (prev.length > 1 ? prev.filter((x) => x !== item) : prev) : [...prev, item],
    );
  };

  const handleFinish = async () => {
    setSaving(true);
    try {
      await completeOnboarding({
        callsign: callsign.trim() || 'Hunter',
        ageGroup,
        experienceTier,
        fitnessGoal: fitnessGoal.trim() || 'Balanced Strength & Conditioning',
        equipment,
        preferredMinutes,
        hydrationTargetMl: recommendedHydration,
        discomfortNotes: discomfortNotes.trim(),
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#080B12] text-white px-4 py-8 flex flex-col justify-between max-w-xl mx-auto">
      <div className="space-y-6">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-xs font-mono-tabular text-[#42BFFF]">CALIBRATION {step + 1} / 3</p>
            <h1 className="font-display text-2xl font-bold text-white mt-1">Player Awakening</h1>
          </div>
          {profile.onboardingComplete && (
            <button
              type="button"
              onClick={() => setScreen('dashboard')}
              className="min-h-[44px] px-3 text-xs text-[#8B9BB4] hover:text-white"
            >
              Skip
            </button>
          )}
        </div>

        <div className="grid grid-cols-3 gap-2">
          {[0, 1, 2].map((idx) => (
            <div
              key={idx}
              className={`h-1.5 rounded-full transition-colors ${
                idx <= step ? 'bg-[#42BFFF]' : 'bg-[#0D1320]'
              }`}
            />
          ))}
        </div>

        {step === 0 && (
          <div className="arise-glass rounded-2xl p-5 space-y-5">
            <div className="space-y-2">
              <label htmlFor="callsign-input" className="block text-sm font-medium text-white">
                Player Callsign
              </label>
              <input
                id="callsign-input"
                type="text"
                maxLength={40}
                value={callsign}
                onChange={(e) => setCallsign(e.target.value)}
                placeholder="Enter your name or callsign"
                className="w-full min-h-[46px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-4 text-sm text-white placeholder:text-[#8B9BB4]/60 focus:outline-none focus:border-[#42BFFF]"
              />
            </div>

            <div className="space-y-2">
              <span className="block text-sm font-medium text-white">Age Bracket (Recovery Calibration)</span>
              <div className="grid grid-cols-3 gap-2">
                {(
                  [
                    { id: 'teen', label: 'Under 20' },
                    { id: 'adult', label: '20 – 44' },
                    { id: 'masters', label: '45+' },
                  ] as const
                ).map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setAgeGroup(opt.id)}
                    className={`min-h-[44px] rounded-xl text-xs font-medium border transition-colors ${
                      ageGroup === opt.id
                        ? 'bg-[#42BFFF]/15 border-[#42BFFF] text-[#91E8FF]'
                        : 'bg-[#080B12]/70 border-[#42BFFF]/15 text-[#8B9BB4]'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2">
              <label htmlFor="goal-input" className="block text-sm font-medium text-white">
                Primary Focus
              </label>
              <select
                id="goal-input"
                value={fitnessGoal}
                onChange={(e) => setFitnessGoal(e.target.value)}
                className="w-full min-h-[46px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-4 text-sm text-white focus:outline-none focus:border-[#42BFFF]"
              >
                <option value="Balanced Strength & Conditioning">Balanced Strength & Conditioning</option>
                <option value="Bodyweight Muscle & Skill">Bodyweight Muscle & Skill</option>
                <option value="Cardio Endurance & Stamina">Cardio Endurance & Stamina</option>
                <option value="Mobility, Posture & Recovery">Mobility, Posture & Recovery</option>
              </select>
            </div>
          </div>
        )}

        {step === 1 && (
          <div className="arise-glass rounded-2xl p-5 space-y-5">
            <div className="space-y-2">
              <span className="block text-sm font-medium text-white">Current Training Ability Tier</span>
              <p className="text-xs text-[#8B9BB4]">
                Difficulty adapts to your logged ability rather than player rank alone.
              </p>
              <div className="space-y-2 pt-1">
                {(['E', 'D', 'C', 'B', 'A'] as DifficultyTier[]).map((tier) => (
                  <button
                    key={tier}
                    type="button"
                    onClick={() => setExperienceTier(tier)}
                    className={`w-full text-left p-3.5 rounded-xl border transition-colors ${
                      experienceTier === tier
                        ? 'bg-[#42BFFF]/15 border-[#42BFFF]'
                        : 'bg-[#080B12]/70 border-[#42BFFF]/15 hover:border-[#42BFFF]/35'
                    }`}
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold text-white">{TIER_DESCRIPTIONS[tier].title}</span>
                      {experienceTier === tier && <Check className="w-4 h-4 text-[#42BFFF]" />}
                    </div>
                    <p className="text-xs text-[#8B9BB4] mt-1">{TIER_DESCRIPTIONS[tier].summary}</p>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}

        {step === 2 && (
          <div className="arise-glass rounded-2xl p-5 space-y-5">
            <div className="space-y-2">
              <span className="block text-sm font-medium text-white">Available Equipment</span>
              <div className="grid grid-cols-2 gap-2">
                {EQUIPMENT_OPTIONS.map((item) => {
                  const selected = equipment.includes(item);
                  return (
                    <button
                      key={item}
                      type="button"
                      onClick={() => toggleEquip(item)}
                      className={`min-h-[44px] px-3 rounded-xl text-xs font-medium border flex items-center justify-between transition-colors ${
                        selected
                          ? 'bg-[#42BFFF]/15 border-[#42BFFF] text-[#91E8FF]'
                          : 'bg-[#080B12]/70 border-[#42BFFF]/15 text-[#8B9BB4]'
                      }`}
                    >
                      <span className="truncate">{item}</span>
                      {selected && <Check className="w-3.5 h-3.5 shrink-0" />}
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="space-y-2">
              <span className="block text-sm font-medium text-white">Preferred Session Duration</span>
              <div className="grid grid-cols-4 gap-2">
                {[15, 25, 40, 60].map((min) => (
                  <button
                    key={min}
                    type="button"
                    onClick={() => setPreferredMinutes(min)}
                    className={`min-h-[44px] rounded-xl font-mono-tabular text-xs font-medium border ${
                      preferredMinutes === min
                        ? 'bg-[#42BFFF]/15 border-[#42BFFF] text-[#91E8FF]'
                        : 'bg-[#080B12]/70 border-[#42BFFF]/15 text-[#8B9BB4]'
                    }`}
                  >
                    {min}m
                  </button>
                ))}
              </div>
            </div>

            <div className="space-y-2">
              <label htmlFor="discomfort-input" className="block text-sm font-medium text-white">
                Joint Sensitivity or Discomfort Notes (Optional)
              </label>
              <input
                id="discomfort-input"
                type="text"
                maxLength={250}
                value={discomfortNotes}
                onChange={(e) => setDiscomfortNotes(e.target.value)}
                placeholder="e.g., sensitive left knee, avoid deep plyometrics"
                className="w-full min-h-[46px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-4 text-sm text-white placeholder:text-[#8B9BB4]/60 focus:outline-none focus:border-[#42BFFF]"
              />
            </div>

            <div className="rounded-xl bg-[#080B12]/80 border border-[#42BFFF]/15 p-3.5 flex items-center justify-between">
              <span className="text-xs text-[#8B9BB4]">Calibrated Hydration Target</span>
              <span className="font-mono-tabular text-sm font-semibold text-[#91E8FF]">
                {recommendedHydration.toLocaleString()} ml / day
              </span>
            </div>
          </div>
        )}
      </div>

      <div className="flex items-center gap-3 pt-6">
        {step > 0 && (
          <button
            type="button"
            onClick={() => setStep((s) => s - 1)}
            className="min-h-[48px] px-5 rounded-xl arise-glass text-sm font-medium text-[#8B9BB4] hover:text-white"
          >
            Back
          </button>
        )}
        {step < 2 ? (
          <button
            type="button"
            onClick={() => setStep((s) => s + 1)}
            className="flex-1 min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm hover:bg-[#91E8FF] transition-colors"
          >
            Continue
          </button>
        ) : (
          <button
            type="button"
            disabled={saving}
            onClick={() => void handleFinish()}
            className="flex-1 min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors disabled:opacity-60"
          >
            <Sparkles className="w-4 h-4" />
            <span>{saving ? 'Initializing...' : 'Initialize System (+100 XP)'}</span>
          </button>
        )}
      </div>
    </div>
  );
};
