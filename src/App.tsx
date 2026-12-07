import React, { useState } from 'react';
import {
  Award,
  BarChart3,
  CheckSquare,
  ChefHat,
  Compass,
  Cpu,
  Droplets,
  Dumbbell,
  Home,
  LayoutGrid,
  Settings,
  Sparkles,
  UserCheck,
  Utensils,
  X,
} from 'lucide-react';
import { AnimatePresence, motion } from 'motion/react';
import {
  LevelUpOverlay,
  OfflineIndicator,
  PWAInstallButton,
} from './components/HolographicPrimitives';
import { AriseProvider, useArise } from './context/AriseContext';
import { AiControlCenterScreen, AssistantScreen } from './screens/AiScreens';
import { DashboardScreen, PlayerStatusScreen } from './screens/DashboardAndStatus';
import { HydrationScreen, MealGeneratorScreen, NutritionScreen } from './screens/NutritionAndHydration';
import { QuestsScreen, TasksScreen } from './screens/QuestsAndTasks';
import { OnboardingScreen, SplashScreen } from './screens/SplashAndOnboarding';
import {
  AchievementsScreen,
  SettingsScreen,
  StatisticsScreen,
} from './screens/StatsAchievementsSettings';
import { TrainingScreen, WorkoutModeScreen } from './screens/TrainingScreens';
import type { ScreenId } from './types/arise';

const PRIMARY_TABS: Array<{ id: ScreenId; label: string; icon: React.ComponentType<{ className?: string }> }> = [
  { id: 'dashboard', label: 'Home', icon: Home },
  { id: 'training', label: 'Training', icon: Dumbbell },
  { id: 'quests', label: 'Quests', icon: Compass },
  { id: 'statistics', label: 'Stats', icon: BarChart3 },
];

const MORE_DESTINATIONS: Array<{
  id: ScreenId;
  label: string;
  subtitle: string;
  icon: React.ComponentType<{ className?: string }>;
}> = [
  { id: 'status', label: 'Player Status', subtitle: 'Rank crest, attributes & XP ledger', icon: UserCheck },
  { id: 'nutrition', label: 'Nutrition', subtitle: 'Balanced fuel & saved recipes', icon: Utensils },
  { id: 'meal_generator', label: 'AI Meal Generator', subtitle: 'Generate recipes from your pantry', icon: ChefHat },
  { id: 'hydration', label: 'Hydration', subtitle: 'Personalized water intake tracker', icon: Droplets },
  { id: 'tasks', label: 'Task Manager', subtitle: 'Priorities, due dates & recurrence', icon: CheckSquare },
  { id: 'assistant', label: 'AI Assistant', subtitle: 'Analytical training & quest advisor', icon: Sparkles },
  { id: 'ai_control', label: 'AI Control Center', subtitle: 'Encrypted Gemini, Claude & OpenAI keys', icon: Cpu },
  { id: 'achievements', label: 'Achievements', subtitle: 'Unlocked milestones & XP bonuses', icon: Award },
  { id: 'settings', label: 'Settings', subtitle: 'Cloud sync, notifications & calibration', icon: Settings },
];

const AriseShell: React.FC = () => {
  const {
    screen,
    setScreen,
    levelUpNotice,
    dismissLevelUp,
    systemBanner,
    clearSystemBanner,
    syncError,
  } = useArise();
  const [moreOpen, setMoreOpen] = useState(false);

  if (screen === 'splash') {
    return (
      <>
        <OfflineIndicator />
        <SplashScreen />
      </>
    );
  }

  if (screen === 'onboarding') {
    return (
      <>
        <OfflineIndicator />
        <OnboardingScreen />
      </>
    );
  }

  const navigate = (next: ScreenId) => {
    setMoreOpen(false);
    setScreen(next);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const renderScreen = () => {
    switch (screen) {
      case 'dashboard':
        return <DashboardScreen />;
      case 'status':
        return <PlayerStatusScreen />;
      case 'training':
        return <TrainingScreen />;
      case 'workout_mode':
        return <WorkoutModeScreen />;
      case 'nutrition':
        return <NutritionScreen />;
      case 'meal_generator':
        return <MealGeneratorScreen />;
      case 'hydration':
        return <HydrationScreen />;
      case 'quests':
        return <QuestsScreen />;
      case 'tasks':
        return <TasksScreen />;
      case 'assistant':
        return <AssistantScreen />;
      case 'ai_control':
        return <AiControlCenterScreen />;
      case 'statistics':
        return <StatisticsScreen />;
      case 'achievements':
        return <AchievementsScreen />;
      case 'settings':
        return <SettingsScreen />;
      default:
        return <DashboardScreen />;
    }
  };

  return (
    <div className="min-h-screen bg-[#080B12] text-white flex flex-col lg:flex-row">
      <OfflineIndicator />
      <LevelUpOverlay notice={levelUpNotice} onDismiss={dismissLevelUp} />

      {/* Desktop Left Navigation Rail */}
      <aside className="hidden lg:flex lg:flex-col lg:w-64 lg:shrink-0 border-r border-[#42BFFF]/15 bg-[#080B12] p-5 justify-between sticky top-0 h-screen overflow-y-auto">
        <div className="space-y-6">
          <button
            type="button"
            onClick={() => navigate('dashboard')}
            className="text-left font-display text-2xl font-bold tracking-tight text-white whitespace-nowrap"
          >
            ARISE
          </button>

          <nav className="space-y-1">
            {[...PRIMARY_TABS, ...MORE_DESTINATIONS].map((item) => {
              const Icon = item.icon;
              const active = screen === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(item.id)}
                  className={`w-full min-h-[44px] px-3 rounded-xl flex items-center gap-3 text-sm font-medium transition-colors whitespace-nowrap ${
                    active
                      ? 'bg-[#42BFFF]/15 text-[#91E8FF] border border-[#42BFFF]/35'
                      : 'text-[#8B9BB4] hover:text-white hover:bg-white/5'
                  }`}
                >
                  <Icon className="w-4 h-4 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              );
            })}
          </nav>
        </div>

        <div className="pt-4">
          <PWAInstallButton />
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Compact Sticky Top Bar (52px) */}
        <header className="sticky top-0 z-30 h-[52px] bg-[#080B12]/90 backdrop-blur-md border-b border-[#42BFFF]/15 px-4 lg:px-8 flex items-center justify-between gap-4">
          <button
            type="button"
            onClick={() => navigate('dashboard')}
            className="lg:hidden font-display text-lg font-bold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            ARISE
          </button>

          <div className="hidden lg:flex items-center gap-6 text-sm text-[#8B9BB4]">
            <button
              type="button"
              onClick={() => navigate('dashboard')}
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              Dashboard
            </button>
            <button
              type="button"
              onClick={() => navigate('training')}
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              Training
            </button>
            <button
              type="button"
              onClick={() => navigate('quests')}
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              Quests
            </button>
            <button
              type="button"
              onClick={() => navigate('ai_control')}
              className="hover:text-white transition-colors whitespace-nowrap shrink-0"
            >
              AI Vault
            </button>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <div className="lg:hidden">
              <PWAInstallButton compact />
            </div>
            <button
              type="button"
              onClick={() => navigate('assistant')}
              className="min-h-[40px] px-3.5 rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-xs font-semibold text-[#91E8FF] flex items-center gap-1.5 whitespace-nowrap shrink-0"
            >
              <Sparkles className="w-3.5 h-3.5" />
              <span>AI System</span>
            </button>
          </div>
        </header>

        <main className="flex-1 w-full max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 pt-5 pb-24 lg:pb-10 space-y-4">
          {systemBanner && (
            <div className="arise-glass rounded-xl px-4 py-3 flex items-center justify-between gap-3 border border-[#42BFFF]/35">
              <span className="text-xs text-[#91E8FF]">{systemBanner}</span>
              <button
                type="button"
                onClick={clearSystemBanner}
                className="min-w-[32px] min-h-[32px] flex items-center justify-center text-[#8B9BB4] hover:text-white"
                aria-label="Dismiss notification"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
          )}

          {syncError && (
            <div className="rounded-xl bg-amber-500/10 border border-amber-400/35 px-4 py-3 text-xs text-amber-200">
              Cloud Sync Notice: {syncError}
            </div>
          )}

          {renderScreen()}
        </main>
      </div>

      {/* Fixed Mobile Bottom Navigation Bar (64px) */}
      <nav
        aria-label="Primary Mobile Navigation"
        className="lg:hidden fixed bottom-0 left-0 right-0 z-40 h-16 pb-safe bg-[#080B12]/95 backdrop-blur-md border-t border-[#42BFFF]/15 grid grid-cols-5 items-center"
      >
        {PRIMARY_TABS.map((tab) => {
          const Icon = tab.icon;
          const active = screen === tab.id || (tab.id === 'training' && screen === 'workout_mode');
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => navigate(tab.id)}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-1 transition-colors ${
                active ? 'text-[#42BFFF]' : 'text-[#8B9BB4]'
              }`}
            >
              <Icon className="w-5 h-5" />
              <span className="text-[10px] font-medium tracking-tight whitespace-nowrap">{tab.label}</span>
            </button>
          );
        })}

        <button
          type="button"
          onClick={() => setMoreOpen(true)}
          className={`min-h-[48px] flex flex-col items-center justify-center gap-1 transition-colors ${
            moreOpen || !PRIMARY_TABS.some((t) => t.id === screen) ? 'text-[#42BFFF]' : 'text-[#8B9BB4]'
          }`}
        >
          <LayoutGrid className="w-5 h-5" />
          <span className="text-[10px] font-medium tracking-tight whitespace-nowrap">More</span>
        </button>
      </nav>

      {/* Mobile More Bottom Sheet */}
      <AnimatePresence>
        {moreOpen && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={() => setMoreOpen(false)}
            className="lg:hidden fixed inset-0 z-50 bg-black/65 backdrop-blur-sm flex items-end"
          >
            <motion.div
              initial={{ y: '100%' }}
              animate={{ y: 0 }}
              exit={{ y: '100%' }}
              transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
              onClick={(e) => e.stopPropagation()}
              className="w-full rounded-t-3xl bg-[#0D1320] border-t border-[#42BFFF]/30 p-5 pb-8 max-h-[82vh] overflow-y-auto space-y-4"
            >
              <div className="w-10 h-1 rounded-full bg-[#42BFFF]/35 mx-auto" />
              <div className="flex items-center justify-between">
                <h2 className="font-display text-lg font-bold text-white">System Modules</h2>
                <button
                  type="button"
                  onClick={() => setMoreOpen(false)}
                  className="min-w-[44px] min-h-[44px] flex items-center justify-center text-[#8B9BB4]"
                  aria-label="Close modules drawer"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                {MORE_DESTINATIONS.map((dest) => {
                  const Icon = dest.icon;
                  const active = screen === dest.id;
                  return (
                    <button
                      key={dest.id}
                      type="button"
                      onClick={() => navigate(dest.id)}
                      className={`min-h-[56px] p-3.5 rounded-2xl border flex items-center gap-3 text-left transition-colors ${
                        active
                          ? 'bg-[#42BFFF]/15 border-[#42BFFF]'
                          : 'bg-[#080B12]/75 border-[#42BFFF]/15 hover:border-[#42BFFF]/40'
                      }`}
                    >
                      <Icon className="w-5 h-5 text-[#42BFFF] shrink-0" />
                      <div className="min-w-0">
                        <span className="text-sm font-semibold text-white block truncate">{dest.label}</span>
                        <span className="text-xs text-[#8B9BB4] block truncate">{dest.subtitle}</span>
                      </div>
                    </button>
                  );
                })}
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};

export default function App() {
  return (
    <AriseProvider>
      <AriseShell />
    </AriseProvider>
  );
}
