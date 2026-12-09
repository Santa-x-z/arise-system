import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  KeyRound,
  Lock,
  RefreshCw,
  Send,
  ShieldCheck,
  Trash2,
  Unlock,
} from 'lucide-react';
import { OwnerVaultPromptBanner } from '../components/HolographicPrimitives';
import { useArise } from '../context/AriseContext';
import { getTodayDateKey } from '../engine/rpgEngine';
import {
  callAiAssistant,
  discoverProviderModels,
  fetchVaultProviders,
  getOwnerToken,
  loginOwnerPasscode,
  logoutOwner,
  removeProviderKey,
  saveProviderKey,
  setupOwnerPasscode,
  testProvider,
  updateVaultRouting,
} from '../services/apiClient';
import type { FeatureSlot, ProviderId, VaultOverview } from '../types/arise';

interface ChatItem {
  role: 'user' | 'assistant';
  content: string;
  meta?: string;
}

export const AssistantScreen: React.FC = () => {
  const { profile, workouts, quests, hydration, setScreen } = useArise();
  const [shareContext, setShareContext] = useState(true);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [messages, setMessages] = useState<ChatItem[]>([
    {
      role: 'assistant',
      content: 'System analysis online. Your daily quests and training logs are ready whenever you wish to review them.',
    },
  ]);

  const sendMessage = async (textOverride?: string) => {
    const prompt = (textOverride ?? input).trim();
    if (!prompt || busy) return;
    if (!textOverride) setInput('');
    setError(null);

    const nextHistory = [...messages, { role: 'user' as const, content: prompt }];
    setMessages(nextHistory);
    setBusy(true);

    try {
      const today = getTodayDateKey();
      const todayWater = hydration.filter((h) => h.dateKey === today).reduce((s, h) => s + h.amountMl, 0);
      const snapshot = shareContext
        ? {
            callsign: profile.callsign,
            rank: profile.rank,
            level: profile.level,
            streakDays: profile.streakDays,
            experienceTier: profile.experienceTier,
            todayWaterMl: todayWater,
            hydrationTargetMl: profile.hydrationTargetMl,
            recentWorkouts: workouts.slice(0, 5).map((w) => ({
              title: w.title,
              dateKey: w.dateKey,
              fatigue: w.fatigueRating,
            })),
            activeQuests: quests.filter((q) => q.status === 'active').slice(0, 6).map((q) => q.title),
          }
        : null;

      const res = await callAiAssistant({
        message: prompt,
        history: nextHistory.slice(-8).map((m) => ({ role: m.role, content: m.content })),
        playerSnapshot: snapshot,
      });

      setMessages((prev) => [
        ...prev,
        { role: 'assistant', content: res.text, meta: `${res.provider} · ${res.model}` },
      ]);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reach AI Assistant.');
    } finally {
      setBusy(false);
    }
  };

  const isLocked = !getOwnerToken();

  return (
    <div className="space-y-5">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">AI System Assistant</h1>
          <p className="text-xs text-[#8B9BB4]">Analytical guidance across training, nutrition &amp; quests</p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('ai_control')}
          className="min-h-[44px] px-3.5 rounded-xl arise-glass text-xs text-[#91E8FF]"
        >
          AI Vault
        </button>
      </div>

      {isLocked && (
        <OwnerVaultPromptBanner
          title="Owner Vault Locked"
          message="Unlock the AI Control Center with your Owner passcode and configure at least one provider API key to converse with the ARISE Assistant."
          onOpenControlCenter={() => setScreen('ai_control')}
        />
      )}

      <label className="arise-glass rounded-xl px-4 py-3 flex items-center justify-between gap-3 cursor-pointer">
        <span className="text-xs text-[#8B9BB4]">
          Share approved profile, training &amp; quest summary for personalized analysis
        </span>
        <input
          type="checkbox"
          checked={shareContext}
          onChange={(e) => setShareContext(e.target.checked)}
          className="w-5 h-5 accent-[#42BFFF]"
        />
      </label>

      <div className="flex flex-wrap gap-2">
        {[
          'Analyze my weekly progress',
          'Suggest a recovery session',
          'Help me organize today’s quests',
        ].map((q) => (
          <button
            key={q}
            type="button"
            onClick={() => void sendMessage(q)}
            className="min-h-[38px] px-3 rounded-xl arise-glass text-xs text-[#91E8FF] hover:border-[#42BFFF]/50"
          >
            {q}
          </button>
        ))}
      </div>

      <section className="arise-glass-elevated rounded-2xl p-4 space-y-3 min-h-[280px] max-h-[440px] overflow-y-auto">
        {messages.map((m, idx) => (
          <div
            key={idx}
            className={`rounded-xl p-3.5 text-sm leading-relaxed ${
              m.role === 'user'
                ? 'bg-[#42BFFF]/15 border border-[#42BFFF]/30 text-white ml-6'
                : 'bg-[#080B12]/80 border border-[#42BFFF]/15 text-[#D8E6F8] mr-4'
            }`}
          >
            <p className="whitespace-pre-wrap">{m.content}</p>
            {m.meta && <p className="text-[10px] font-mono-tabular text-[#8B9BB4] mt-1.5">{m.meta}</p>}
          </div>
        ))}
        {busy && <p className="text-xs font-mono-tabular text-[#42BFFF]">System analysis in progress...</p>}
      </section>

      {error && (
        <div className="rounded-xl bg-amber-500/10 border border-amber-400/35 p-3 text-xs text-amber-200 flex items-start gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
          <span>{error}</span>
        </div>
      )}

      <form
        onSubmit={(e) => {
          e.preventDefault();
          void sendMessage();
        }}
        className="flex gap-2"
      >
        <input
          type="text"
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="Ask ARISE..."
          className="flex-1 min-h-[48px] rounded-xl bg-[#0D1320] border border-[#42BFFF]/25 px-4 text-sm text-white placeholder:text-[#8B9BB4]/60 focus:outline-none focus:border-[#42BFFF]"
        />
        <button
          type="submit"
          disabled={busy || !input.trim()}
          className="min-w-[48px] min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] flex items-center justify-center disabled:opacity-50"
          aria-label="Send message"
        >
          <Send className="w-4 h-4" />
        </button>
      </form>
    </div>
  );
};

const getProviderName = (provider: ProviderId): string =>
  PROVIDER_META[provider]?.name ?? `Unknown AI provider (${String(provider)})`;

const PROVIDER_META: Record<ProviderId, { name: string; placeholder: string }> = {
  gemini: { name: 'Google AI Studio (Gemini)', placeholder: 'AIza...' },
  anthropic: { name: 'Anthropic Claude', placeholder: 'sk-ant-...' },
  openai: { name: 'OpenAI', placeholder: 'sk-...' },
  openrouter: { name: 'OpenRouter', placeholder: 'OpenRouter API key' },
  kilo: { name: 'Kilo Gateway', placeholder: 'Kilo API key' },
  ovh: { name: 'OVH AI Endpoints', placeholder: 'OVH access token' },
  aihorde: { name: 'AI Horde (anonymous access)', placeholder: 'No key required' },
  groq: { name: 'Groq', placeholder: 'gsk_...' },
  sambanova: { name: 'SambaNova', placeholder: 'SambaNova API key' },
  zai: { name: 'Z.ai (GLM)', placeholder: 'Z.ai API key' },
  vercel: { name: 'Vercel AI Gateway', placeholder: 'Vercel AI Gateway API key' },
};

export const AiControlCenterScreen: React.FC = () => {
  const { ownerStatus, refreshOwnerStatus } = useArise();
  const [passcode, setPasscode] = useState('');
  const [authError, setAuthError] = useState<string | null>(null);
  const [authBusy, setAuthBusy] = useState(false);

  const [overview, setOverview] = useState<VaultOverview | null>(null);
  const [keyInputs, setKeyInputs] = useState<Record<ProviderId, string>>({
    gemini: '',
    anthropic: '',
    openai: '',
    openrouter: '',
    kilo: '',
    ovh: '',
    aihorde: '',
    groq: '',
    sambanova: '',
    zai: '',
    vercel: '',
  });
  const [busyProvider, setBusyProvider] = useState<string | null>(null);
  const [vaultFeedback, setVaultFeedback] = useState<string | null>(null);
  const [vaultError, setVaultError] = useState<string | null>(null);

  const loadOverview = useCallback(async () => {
    if (!getOwnerToken()) {
      setOverview(null);
      return;
    }
    try {
      const data = await fetchVaultProviders();
      setOverview(data);
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Unable to load vault.');
    }
  }, []);

  useEffect(() => {
    void refreshOwnerStatus();
    void loadOverview();
  }, [loadOverview, refreshOwnerStatus]);

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthError(null);
    setAuthBusy(true);
    try {
      if (ownerStatus?.setupRequired) {
        await setupOwnerPasscode(passcode);
      } else {
        await loginOwnerPasscode(passcode);
      }
      setPasscode('');
      await refreshOwnerStatus();
      await loadOverview();
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Authentication failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleLogout = async () => {
    await logoutOwner();
    setOverview(null);
    await refreshOwnerStatus();
  };

  const handleSaveKey = async (provider: ProviderId) => {
    const val = (keyInputs[provider] ?? '').trim();
    if (!val && provider !== 'aihorde') return;
    setBusyProvider(provider);
    setVaultError(null);
    setVaultFeedback(null);
    try {
      const updated = await saveProviderKey(provider, val);
      setOverview(updated);
      setKeyInputs((prev) => ({ ...prev, [provider]: '' }));
      setVaultFeedback(`${getProviderName(provider)} key encrypted with AES-256-GCM and saved.`);
      await refreshOwnerStatus();
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Failed to save key.');
    } finally {
      setBusyProvider(null);
    }
  };

  const handleDiscover = async (provider: ProviderId) => {
    setBusyProvider(`${provider}_discover`);
    setVaultError(null);
    setVaultFeedback(null);
    try {
      const res = await discoverProviderModels(provider);
      setOverview(res.overview);
      setVaultFeedback(`Verified ${res.models.length} live models from ${getProviderName(provider)}.`);
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Model discovery failed.');
    } finally {
      setBusyProvider(null);
    }
  };

  const handleTest = async (provider: ProviderId, model: string) => {
    setBusyProvider(`${provider}_test`);
    setVaultError(null);
    setVaultFeedback(null);
    try {
      const res = await testProvider(provider, model);
      setOverview(res.overview);
      setVaultFeedback(`${getProviderName(provider)} (${res.result.model}) verified in ${res.result.latencyMs}ms.`);
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Connection test failed.');
    } finally {
      setBusyProvider(null);
    }
  };

  const handleRemove = async (provider: ProviderId) => {
    setBusyProvider(`${provider}_remove`);
    setVaultError(null);
    try {
      const updated = await removeProviderKey(provider);
      setOverview(updated);
      await refreshOwnerStatus();
      setVaultFeedback(`${getProviderName(provider)} credential removed.`);
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Failed to remove key.');
    } finally {
      setBusyProvider(null);
    }
  };

  const handleRoutingChange = async (slot: FeatureSlot, provider: ProviderId, model: string) => {
    setVaultError(null);
    try {
      const updated = await updateVaultRouting({
        featureRouting: { [slot]: { provider, model } },
      });
      setOverview(updated);
    } catch (err) {
      setVaultError(err instanceof Error ? err.message : 'Failed to update routing.');
    }
  };

  const isAuthenticated = Boolean(getOwnerToken());

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">AI Control Center</h1>
          <p className="text-xs text-[#8B9BB4]">
            AES-256-GCM encrypted server credential vault &amp; live model discovery
          </p>
        </div>
        {isAuthenticated && (
          <button
            type="button"
            onClick={() => void handleLogout()}
            className="min-h-[44px] px-3.5 rounded-xl arise-glass text-xs text-[#91E8FF] flex items-center gap-1.5"
          >
            <Lock className="w-3.5 h-3.5" />
            <span>Lock Vault</span>
          </button>
        )}
      </div>

      {!isAuthenticated ? (
        <form onSubmit={(e) => void handleAuthSubmit(e)} className="arise-glass-elevated rounded-2xl p-5 space-y-4">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-[#42BFFF]/15 flex items-center justify-center shrink-0">
              <KeyRound className="w-5 h-5 text-[#42BFFF]" />
            </div>
            <div>
              <h2 className="font-display text-lg font-semibold text-white">
                {ownerStatus?.setupRequired ? 'Claim Owner Passcode' : 'Unlock Owner Vault'}
              </h2>
              <p className="text-xs text-[#8B9BB4]">
                {ownerStatus?.setupRequired
                  ? 'First-run setup: create a 6+ character passcode to protect your AI credentials.'
                  : 'Enter your Owner passcode to manage provider keys and AI routing.'}
              </p>
            </div>
          </div>

          <input
            type="password"
            minLength={6}
            value={passcode}
            onChange={(e) => setPasscode(e.target.value)}
            placeholder="Owner passcode (min 6 characters)"
            className="w-full min-h-[46px] rounded-xl bg-[#080B12] border border-[#42BFFF]/25 px-4 text-sm text-white"
          />

          {authError && <p className="text-xs text-rose-300">{authError}</p>}

          <button
            type="submit"
            disabled={authBusy || passcode.length < 6}
            className="w-full min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 disabled:opacity-50"
          >
            <Unlock className="w-4 h-4" />
            <span>
              {authBusy
                ? 'Verifying...'
                : ownerStatus?.setupRequired
                  ? 'Initialize Owner Vault'
                  : 'Unlock AI Control Center'}
            </span>
          </button>
        </form>
      ) : (
        overview && (
          <>
            {vaultFeedback && (
              <div className="rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 p-3 text-xs text-[#91E8FF] flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4 shrink-0" />
                <span>{vaultFeedback}</span>
              </div>
            )}

            {vaultError && (
              <div className="rounded-xl bg-amber-500/10 border border-amber-400/35 p-3 text-xs text-amber-200 flex items-start gap-2">
                <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
                <span>{vaultError}</span>
              </div>
            )}

            <section className="arise-glass rounded-2xl p-5 space-y-4">
              <div className="flex items-center justify-between gap-3">
                <h2 className="font-display text-base font-semibold text-white">Default AI Provider</h2>
                <select
                  value={overview.defaultProvider}
                  onChange={(e) => {
                    const next = e.target.value as ProviderId;
                    void updateVaultRouting({ defaultProvider: next }).then(setOverview);
                  }}
                  className="min-h-[42px] rounded-xl bg-[#080B12] border border-[#42BFFF]/25 px-3 text-xs text-white"
                >
                  <option value="gemini">Google AI Studio (Gemini)</option>
                  <option value="anthropic">Anthropic Claude</option>
                  <option value="openai">OpenAI</option>
                  <option value="openrouter">OpenRouter</option>
                  <option value="kilo">Kilo Gateway (API key required)</option>
                  <option value="ovh">OVH AI Endpoints</option>
                  <option value="aihorde">AI Horde (anonymous)</option>
                  <option value="groq">Groq</option>
                  <option value="sambanova">SambaNova</option>
                  <option value="zai">Z.ai (GLM)</option>
                  <option value="vercel">Vercel AI Gateway</option>
                </select>
              </div>
            </section>

            <div className="space-y-4">
              {overview.providers.map((p) => {
                const meta = PROVIDER_META[p.id] ?? {
                  name: typeof p.id === 'string' ? `Unknown provider (${p.id})` : 'Unknown AI provider',
                  placeholder: 'API key',
                };
                const providerKey = p.id as ProviderId;
                const keyValue = keyInputs[providerKey] ?? '';
                return (
                  <section key={p.id} className="arise-glass-elevated rounded-2xl p-5 space-y-4">
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <h3 className="font-display text-lg font-semibold text-white">{meta.name}</h3>
                        <p className="text-xs text-[#8B9BB4]">
                          {p.configured ? `Stored key: ${p.maskedKey}` : 'Not configured'}
                          {' · '}
                          <span className={p.verified ? 'text-[#91E8FF]' : 'text-amber-300'}>
                            {p.verified ? 'Verified Live' : 'Unverified'}
                          </span>
                        </p>
                        {p.lastStatusMessage && (
                          <p className="text-[11px] text-[#8B9BB4] mt-0.5">{p.lastStatusMessage}</p>
                        )}
                      </div>
                      {p.configured && (
                        <button
                          type="button"
                          onClick={() => void handleRemove(p.id)}
                          className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-xl text-[#8B9BB4] hover:text-rose-400"
                          aria-label={`Remove ${meta.name} key`}
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      )}
                    </div>

                    <div className="flex gap-2">
                      <input
                        type="password"
                        value={keyValue}
                        onChange={(e) => setKeyInputs((prev) => ({ ...prev, [providerKey]: e.target.value }))}
                        placeholder={p.id === 'aihorde' ? 'No API key required' : p.configured ? 'Enter new key to rotate...' : meta.placeholder}
                        className="flex-1 min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-xs text-white"
                      />
                      <button
                        type="button"
                        disabled={busyProvider === p.id || (!keyValue.trim() && p.id !== 'aihorde')}
                        onClick={() => void handleSaveKey(p.id)}
                        className="min-h-[44px] px-4 rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs disabled:opacity-50"
                      >
                        Save Key
                      </button>
                    </div>

                    {p.configured && (
                      <div className="space-y-3 pt-1">
                        <div className="space-y-1.5">
                          <label className="text-xs text-[#8B9BB4] block">Selected Model</label>
                          <select
                            value={p.selectedModel}
                            onChange={(e) => void handleTest(p.id, e.target.value)}
                            className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
                          >
                            {p.models.map((m) => (
                              <option key={m.id} value={m.id}>
                                {m.label} {m.verified ? '(Verified)' : '(Unverified Fallback)'}
                              </option>
                            ))}
                          </select>
                        </div>

                        <div className="grid grid-cols-2 gap-2">
                          <button
                            type="button"
                            disabled={busyProvider === `${p.id}_discover`}
                            onClick={() => void handleDiscover(p.id)}
                            className="min-h-[44px] rounded-xl arise-glass border-[#42BFFF]/30 text-xs font-medium text-[#91E8FF] flex items-center justify-center gap-1.5"
                          >
                            <RefreshCw className="w-3.5 h-3.5" />
                            <span>Discover Models</span>
                          </button>
                          <button
                            type="button"
                            disabled={busyProvider === `${p.id}_test`}
                            onClick={() => void handleTest(p.id, p.selectedModel)}
                            className="min-h-[44px] rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-xs font-medium text-white flex items-center justify-center gap-1.5"
                          >
                            <ShieldCheck className="w-3.5 h-3.5 text-[#42BFFF]" />
                            <span>Test Connection</span>
                          </button>
                        </div>
                      </div>
                    )}
                  </section>
                );
              })}
            </div>

            <section className="arise-glass rounded-2xl p-5 space-y-4">
              <h2 className="font-display text-base font-semibold text-white">Per-Feature Routing</h2>
              <div className="space-y-3">
                {(
                  [
                    { slot: 'coach', label: 'Fitness Coach' },
                    { slot: 'meals', label: 'AI Meal Generator' },
                    { slot: 'assistant', label: 'System Assistant' },
                    { slot: 'analytics', label: 'Progress Insights' },
                  ] as const
                ).map((item) => {
                  const current = overview.featureRouting[item.slot];
                  const providerInfo = overview.providers.find((x) => x.id === current.provider);
                  return (
                    <div key={item.slot} className="grid grid-cols-1 sm:grid-cols-3 gap-2 items-center">
                      <span className="text-xs text-white font-medium">{item.label}</span>
                      <select
                        value={current.provider}
                        onChange={(e) => {
                          const nextProv = e.target.value as ProviderId;
                          const nextModel =
                            overview.providers.find((x) => x.id === nextProv)?.selectedModel ?? current.model;
                          void handleRoutingChange(item.slot, nextProv, nextModel);
                        }}
                        className="min-h-[42px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
                      >
                        <option value="gemini">Google AI Studio (Gemini)</option>
                        <option value="anthropic">Anthropic Claude</option>
                        <option value="openai">OpenAI</option>
                        <option value="openrouter">OpenRouter</option>
                        <option value="kilo">Kilo Gateway (API key required)</option>
                        <option value="ovh">OVH AI Endpoints</option>
                        <option value="aihorde">AI Horde (anonymous)</option>
                        <option value="groq">Groq</option>
                        <option value="sambanova">SambaNova</option>
                        <option value="zai">Z.ai (GLM)</option>
                        <option value="vercel">Vercel AI Gateway</option>
                      </select>
                      <select
                        value={current.model}
                        onChange={(e) => void handleRoutingChange(item.slot, current.provider, e.target.value)}
                        className="min-h-[42px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
                      >
                        {(providerInfo?.models ?? []).map((m) => (
                          <option key={m.id} value={m.id}>
                            {m.id}
                          </option>
                        ))}
                      </select>
                    </div>
                  );
                })}
              </div>
            </section>
          </>
        )
      )}
    </div>
  );
};
