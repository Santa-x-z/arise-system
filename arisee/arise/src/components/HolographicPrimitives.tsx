import React, { useState } from 'react';
import { Download, ShieldAlert, Sparkles, WifiOff, X } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { usePWAInstall } from '../hooks/usePWAInstall';
import { useOnlineStatus } from '../hooks/useOnlineStatus';
import type { HunterRank, LevelUpNotification } from '../types/arise';

export const RankCrest: React.FC<{ rank: HunterRank; size?: 'sm' | 'md' | 'lg' }> = ({
  rank,
  size = 'md',
}) => {
  const isHighRank = rank === 'A' || rank === 'S' || rank === 'National';
  const dim = size === 'lg' ? 'w-20 h-20 text-3xl' : size === 'sm' ? 'w-10 h-10 text-sm' : 'w-14 h-14 text-xl';
  const accent = isHighRank ? 'border-[#8B5CFF]/60 text-[#C4A8FF]' : 'border-[#42BFFF]/50 text-[#91E8FF]';

  return (
    <div
      className={`relative flex items-center justify-center rounded-2xl bg-[#080B12]/90 border ${accent} ${dim} font-display font-bold select-none shrink-0`}
      style={{
        boxShadow: isHighRank
          ? '0 0 24px rgba(139, 92, 255, 0.22)'
          : '0 0 20px rgba(66, 191, 255, 0.14)',
      }}
      aria-label={`Rank ${rank}`}
    >
      <span>{rank === 'National' ? 'N' : rank}</span>
    </div>
  );
};

export const XpProgressBar: React.FC<{
  xpInLevel: number;
  xpNeeded: number;
  progressPct: number;
  label?: string;
}> = ({ xpInLevel, xpNeeded, progressPct, label }) => {
  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between text-xs">
        <span className="text-[#8B9BB4]">{label ?? 'Experience'}</span>
        <span className="font-mono-tabular text-[#91E8FF]">
          {xpInLevel.toLocaleString()} / {xpNeeded.toLocaleString()} XP
        </span>
      </div>
      <div className="h-2 w-full rounded-full bg-[#080B12] border border-[#42BFFF]/15 overflow-hidden">
        <motion.div
          initial={{ width: 0 }}
          animate={{ width: `${Math.max(2, Math.min(100, progressPct))}%` }}
          transition={{ duration: 0.4, ease: [0.16, 1, 0.3, 1] }}
          className="h-full rounded-full bg-gradient-to-r from-[#42BFFF] to-[#91E8FF]"
        />
      </div>
    </div>
  );
};

export const CircularGauge: React.FC<{
  value: number;
  max: number;
  size?: number;
  strokeWidth?: number;
  centerLabel: string;
  subLabel?: string;
}> = ({ value, max, size = 128, strokeWidth = 9, centerLabel, subLabel }) => {
  const pct = Math.max(0, Math.min(1, max > 0 ? value / max : 0));
  const r = (size - strokeWidth) / 2;
  const circ = 2 * Math.PI * r;
  const offset = circ * (1 - pct);

  return (
    <div className="relative inline-flex items-center justify-center" style={{ width: size, height: size }}>
      <svg width={size} height={size} className="-rotate-90">
        <circle
          cx={size / 2}
          cy={size / 2}
          r={r}
          fill="none"
          stroke="rgba(66, 191, 255, 0.14)"
          strokeWidth={strokeWidth}
        />
        <circle
          cx={size / 2}
          cy={size / 2}
          r={r}
          fill="none"
          stroke="#42BFFF"
          strokeWidth={strokeWidth}
          strokeLinecap="round"
          strokeDasharray={circ}
          strokeDashoffset={offset}
          style={{ transition: 'stroke-dashoffset 0.35s cubic-bezier(0.16, 1, 0.3, 1)' }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        <span className="font-mono-tabular text-lg font-semibold text-white">{centerLabel}</span>
        {subLabel && <span className="text-[11px] text-[#8B9BB4]">{subLabel}</span>}
      </div>
    </div>
  );
};

export const PWAInstallButton: React.FC<{ compact?: boolean }> = ({ compact = false }) => {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (isInstalled) return null;

  if (isInstallable) {
    return (
      <button
        type="button"
        onClick={() => void install()}
        className={`inline-flex items-center justify-center gap-2 rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-[#91E8FF] font-medium hover:bg-[#42BFFF]/25 transition-colors whitespace-nowrap shrink-0 ${
          compact ? 'min-h-[44px] px-3 text-xs' : 'min-h-[44px] px-4 py-2 text-sm'
        }`}
      >
        <Download className="w-4 h-4" />
        <span>Install App</span>
      </button>
    );
  }

  if (isIOS) {
    return (
      <>
        <button
          type="button"
          onClick={() => setShowIOSGuide(true)}
          className="inline-flex items-center justify-center gap-2 min-h-[44px] px-3.5 rounded-xl bg-[#42BFFF]/12 border border-[#42BFFF]/30 text-xs font-medium text-[#91E8FF] whitespace-nowrap shrink-0"
        >
          <Download className="w-4 h-4" />
          <span>Add to Home</span>
        </button>

        {showIOSGuide && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4">
            <div className="arise-glass-elevated w-full max-w-sm rounded-2xl p-6 space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="font-display text-lg font-semibold text-white">Install ARISE on iOS</h3>
                <button
                  type="button"
                  onClick={() => setShowIOSGuide(false)}
                  className="min-w-[44px] min-h-[44px] flex items-center justify-center text-[#8B9BB4] hover:text-white"
                  aria-label="Close install guide"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <p className="text-sm text-[#8B9BB4] leading-relaxed">
                1. Tap the <strong className="text-white">Share</strong> button in Safari.<br />
                2. Choose <strong className="text-white">Add to Home Screen</strong>.
              </p>
              <button
                type="button"
                onClick={() => setShowIOSGuide(false)}
                className="w-full min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm"
              >
                Got It
              </button>
            </div>
          </div>
        )}
      </>
    );
  }

  return null;
};

export const OfflineIndicator: React.FC = () => {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div
      role="status"
      className="fixed top-14 left-1/2 -translate-x-1/2 z-50 flex items-center gap-2 rounded-xl bg-[#0D1320]/95 border border-amber-400/40 px-3.5 py-2 text-xs text-amber-200 shadow-lg"
    >
      <WifiOff className="w-3.5 h-3.5 text-amber-300 shrink-0" />
      <span>Offline Mode — Core features remain active locally</span>
    </div>
  );
};

export const LevelUpOverlay: React.FC<{
  notice: LevelUpNotification | null;
  onDismiss: () => void;
}> = ({ notice, onDismiss }) => {
  return (
    <AnimatePresence>
      {notice && (
        <motion.div
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-md p-4"
        >
          <motion.div
            initial={{ scale: 0.94, opacity: 0 }}
            animate={{ scale: 1, opacity: 1 }}
            exit={{ scale: 0.94, opacity: 0 }}
            transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
            className="arise-glass-elevated max-w-sm w-full rounded-2xl p-6 text-center space-y-5"
          >
            <div className="flex justify-center">
              <RankCrest rank={notice.newRank} size="lg" />
            </div>
            <div className="space-y-1.5">
              <p className="text-xs font-mono-tabular text-[#42BFFF]">
                PLAYER PROGRESSION UPDATED
              </p>
              <h2 className="font-display text-2xl font-bold text-white">
                {notice.newRank !== notice.previousRank
                  ? `Rank ${notice.newRank} Achieved`
                  : `Level ${notice.newLevel} Reached`}
              </h2>
              <p className="text-sm text-[#8B9BB4]">
                Level {notice.previousLevel} → Level {notice.newLevel} · +{notice.xpGained} XP
              </p>
            </div>
            <button
              type="button"
              onClick={onDismiss}
              className="w-full min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm hover:bg-[#91E8FF] transition-colors"
            >
              Continue
            </button>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
};

export const OwnerVaultPromptBanner: React.FC<{
  title: string;
  message: string;
  onOpenControlCenter: () => void;
}> = ({ title, message, onOpenControlCenter }) => (
  <div className="arise-glass rounded-2xl p-4 space-y-3 border border-[#42BFFF]/25">
    <div className="flex items-start gap-3">
      <div className="w-9 h-9 rounded-xl bg-[#42BFFF]/15 flex items-center justify-center shrink-0">
        <ShieldAlert className="w-4 h-4 text-[#42BFFF]" />
      </div>
      <div className="space-y-1">
        <h3 className="text-sm font-semibold text-white">{title}</h3>
        <p className="text-xs text-[#8B9BB4] leading-relaxed">{message}</p>
      </div>
    </div>
    <button
      type="button"
      onClick={onOpenControlCenter}
      className="w-full min-h-[44px] rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-[#91E8FF] text-xs font-semibold flex items-center justify-center gap-2 hover:bg-[#42BFFF]/25 transition-colors"
    >
      <Sparkles className="w-4 h-4" />
      <span>Open AI Control Center</span>
    </button>
  </div>
);
