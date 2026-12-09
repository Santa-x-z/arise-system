
import 'dotenv/config';
import express, { type NextFunction, type Request, type Response } from 'express';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { createServer as createViteServer } from 'vite';

import {
  discoverModelsLive,
  generateProviderText,
  ProviderRequestError,
  testProviderConnection,
  type ChatTurn,
  type ProviderId,
} from './src/server/aiProviders.ts';

import {
  checkVaultHealth,
  getDecryptedProviderKey,
  getOwnerStatus,
  getProviderOverview,
  getSession,
  loginOwnerPasscode,
  removeProviderCredential,
  resolveFeatureCredentials,
  revokeSession,
  saveProviderCredential,
  setupOwnerPasscode,
  updateProviderDiscovery,
  updateProviderTestStatus,
  updateVaultRouting,
  type FeatureSlot,
  type OwnerSession,
} from './src/server/vaultStore.ts';

declare global {
  namespace Express {
    interface Request {
      ownerSession?: OwnerSession;
    }
  }
}

const VALID_PROVIDERS = new Set<ProviderId>(['gemini', 'anthropic', 'openai', 'openrouter', 'kilo', 'ovh', 'aihorde', 'groq', 'sambanova', 'zai', 'vercel']);
const VALID_SLOTS = new Set<FeatureSlot>(['coach', 'meals', 'assistant', 'analytics']);

function createRateLimiter(windowMs: number, maxRequests: number) {
  const buckets = new Map<string, number[]>();

  return (req: Request, res: Response, next: NextFunction) => {
    const now = Date.now();

    if (buckets.size > 2000) {
      for (const [bucketKey, timestamps] of buckets.entries()) {
        const active = timestamps.filter((ts) => now - ts < windowMs);

        if (active.length === 0) {
          buckets.delete(bucketKey);
        } else {
          buckets.set(bucketKey, active);
        }
      }
    }

    const key = `${req.ip ?? 'unknown'}:${req.path}`;
    const recent = (buckets.get(key) ?? []).filter((ts) => now - ts < windowMs);

    if (recent.length >= maxRequests) {
      res.setHeader('Retry-After', String(Math.ceil(windowMs / 1000)));
      res.status(429).json({
        error: 'Too many requests. Please pause briefly and try again.',
        code: 'RATE_LIMITED',
      });
      return;
    }

    recent.push(now);
    buckets.set(key, recent);
    next();
  };
}

function extractBearerToken(req: Request): string | undefined {
  const header = req.header('authorization');

  if (!header) return undefined;

  const match = /^Bearer\s+(.+)$/i.exec(header.trim());
  return match?.[1];
}

function requireOwnerAuth(req: Request, res: Response, next: NextFunction) {
  const token = extractBearerToken(req);
  const session = getSession(token);

  if (!session) {
    res.status(401).json({
      error: 'Owner authentication required. Unlock the AI Control Center with your passcode.',
      code: 'OWNER_SESSION_REQUIRED',
    });
    return;
  }

  req.ownerSession = session;
  next();
}

function parseProviderId(raw: string): ProviderId | null {
  return VALID_PROVIDERS.has(raw as ProviderId) ? (raw as ProviderId) : null;
}

async function generateWithFailover(params: {
  slot: FeatureSlot;
  vaultKey: Buffer;
  systemInstruction: string;
  prompt: string;
  history?: ChatTurn[];
  jsonMode?: boolean;
}): Promise<{ provider: ProviderId; model: string; text: string }> {
  const overview = await getProviderOverview();
  let primary: { provider: ProviderId; model: string; apiKey: string } | null = null;
  try {
    primary = await resolveFeatureCredentials(params.slot, params.vaultKey);
  } catch {
    const firstReady = overview.providers.find((p) => p.configured && p.verified);
    if (firstReady) {
      const stored = await getDecryptedProviderKey(firstReady.id, params.vaultKey);
      primary = { provider: firstReady.id, model: firstReady.selectedModel, apiKey: stored.apiKey };
    }
  }
  if (!primary) throw new Error('No configured and verified AI provider is available. Configure and test at least one provider.');
  const candidates = [
    primary,
    ...overview.providers
      .filter((p) => p.configured && p.verified && p.id !== primary!.provider)
      .map((p) => ({ provider: p.id, model: p.selectedModel, apiKey: '' })),
  ];
  let lastError: unknown = null;

  for (const candidate of candidates) {
    try {
      const apiKey = candidate.apiKey || (
        candidate.provider === 'aihorde'
          ? '0000000000'
          : (await getDecryptedProviderKey(candidate.provider, params.vaultKey)).apiKey
      );
      const text = await generateProviderText({
        provider: candidate.provider,
        apiKey,
        model: candidate.model,
        systemInstruction: params.systemInstruction,
        prompt: params.prompt,
        history: params.history,
        jsonMode: params.jsonMode,
      });
      return { provider: candidate.provider, model: candidate.model, text };
    } catch (err) {
      lastError = err;
      const retryable = (err instanceof ProviderRequestError &&
        (err.status === 429 || err.status === 502 || err.status === 503 || err.status === 504)) ||
        (err instanceof Error && /timeout|timed out|fetch failed|network|socket/i.test(err.message));
      if (!retryable) throw err;
      console.warn(`[ARISE] ${candidate.provider} unavailable for ${params.slot}; trying next configured provider.`);
    }
  }

  throw lastError ?? new Error('No configured AI provider could answer.');
}

function handleAiError(err: unknown, res: Response) {
  if (err instanceof ProviderRequestError) {
    res.status(err.status).json({
      error: err.message,
      code: err.code,
    });
    return;
  }

  const msg = err instanceof Error ? err.message : 'AI request failed.';

  if (/decipher|bad decrypt|authenticate data/i.test(msg)) {
    res.status(409).json({
      error: 'Stored credential could not be decrypted with the current vault key. Re-save your API key.',
      code: 'VAULT_DECRYPT_MISMATCH',
    });
    return;
  }

  res.status(400).json({
    error: msg,
    code: 'AI_REQUEST_FAILED',
  });
}

function stripJsonCodeFences(raw: string): string {
  const trimmed = raw.trim();
  const fenced = /^```(?:json)?\s*([\s\S]*?)\s*```$/i.exec(trimmed);

  if (fenced?.[1]) {
    return fenced[1].trim();
  }

  const firstBrace = trimmed.indexOf('{');
  const lastBrace = trimmed.lastIndexOf('}');

  if (firstBrace !== -1 && lastBrace > firstBrace) {
    return trimmed.slice(firstBrace, lastBrace + 1);
  }

  return trimmed;
}

export function createApp() {
  const app = express();

  app.set('trust proxy', 1);
  app.disable('x-powered-by');

  const isProd = process.env.NODE_ENV === 'production';
  const allowInsecureHttp = process.env.ALLOW_HTTP === 'true';

  const allowedOrigins = new Set(
    (process.env.ALLOWED_ORIGINS ?? '')
      .split(',')
      .map((origin) => origin.trim())
      .filter(Boolean),
  );

  app.use((req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');

    const forwardedProto = req.header('x-forwarded-proto')
      ?.split(',')[0]
      ?.trim()
      .toLowerCase();

    const isHttps = req.secure || forwardedProto === 'https';

    if (isProd && isHttps) {
      res.setHeader(
        'Strict-Transport-Security',
        'max-age=31536000; includeSubDomains',
      );
    }

    const origin = req.header('origin');

    if (origin && allowedOrigins.has(origin)) {
      res.setHeader('Access-Control-Allow-Origin', origin);
      res.setHeader('Vary', 'Origin');
      res.setHeader(
        'Access-Control-Allow-Headers',
        'Authorization, Content-Type',
      );
      res.setHeader(
        'Access-Control-Allow-Methods',
        'GET, POST, PUT, DELETE, OPTIONS',
      );

      if (req.method === 'OPTIONS') {
        res.status(204).end();
        return;
      }
    }

    if (isProd && !allowInsecureHttp && req.path !== '/api/health') {
      const hostName = req.hostname?.toLowerCase() ?? '';

      const isLoopback =
        hostName === '127.0.0.1' ||
        hostName === 'localhost' ||
        hostName === '::1';

      if (forwardedProto === 'http' || (!isHttps && !isLoopback)) {
        if (
          req.path.startsWith('/api/') ||
          (req.method !== 'GET' && req.method !== 'HEAD')
        ) {
          res.status(426).json({
            error: 'HTTPS is required in production.',
            code: 'HTTPS_REQUIRED',
          });
          return;
        }

        const hostHeader = req.header('host') ?? '';

        if (/^[a-zA-Z0-9.-]+(?::\d{1,5})?$/.test(hostHeader)) {
          res.redirect(301, `https://${hostHeader}${req.originalUrl}`);
          return;
        }

        res.status(426).send('HTTPS is required in production.');
        return;
      }
    }

    next();
  });

  app.use(express.json({ limit: '256kb' }));

  const ownerRateLimit = createRateLimiter(60_000, 20);
  const vaultRateLimit = createRateLimiter(60_000, 60);
  const aiRateLimit = createRateLimiter(60_000, 35);

  // Health check
  app.get('/api/health', async (_req, res) => {
    try {
      const vault = await checkVaultHealth();

      const statusCode = vault.vaultReady ? 200 : 503;

      res.status(statusCode).json({
        status: vault.vaultReady ? 'ok' : 'degraded',
        service: 'arise-server',
        environment: isProd ? 'production' : 'development',
        vaultReady: vault.vaultReady,
        persistentVaultConfigured: vault.persistentVaultConfigured,
        vaultKeyConfigured: vault.vaultKeyConfigured,
        uptimeSeconds: Math.floor(process.uptime()),
        timestamp: new Date().toISOString(),
      });
    } catch {
      res.status(503).json({
        status: 'degraded',
        service: 'arise-server',
        vaultReady: false,
      });
    }
  });

  // Owner status
  app.get('/api/owner/status', async (req, res) => {
    try {
      const token = extractBearerToken(req);
      const status = await getOwnerStatus(token);

      res.json(status);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to read owner status.';
      res.status(500).json({ error: message });
    }
  });

  // Initial owner setup
  app.post('/api/owner/setup', ownerRateLimit, async (req, res) => {
    const passcode =
      typeof req.body?.passcode === 'string'
        ? req.body.passcode.trim()
        : '';

    if (passcode.length < 6 || passcode.length > 128) {
      res.status(400).json({
        error: 'Passcode must be between 6 and 128 characters.',
      });
      return;
    }

    try {
      const session = await setupOwnerPasscode(passcode);

      res.status(201).json(session);
    } catch (err) {
      const message =
        err instanceof Error
          ? err.message
          : 'Unable to initialize owner passcode.';

      res.status(409).json({ error: message });
    }
  });

  // Owner login
  app.post('/api/owner/login', ownerRateLimit, async (req, res) => {
    const passcode =
      typeof req.body?.passcode === 'string'
        ? req.body.passcode.trim()
        : '';

    if (!passcode) {
      res.status(400).json({ error: 'Passcode is required.' });
      return;
    }

    try {
      const status = await getOwnerStatus();

      if (status.setupRequired) {
        res.status(409).json({
          error: 'Owner passcode has not been configured yet.',
          code: 'SETUP_REQUIRED',
        });
        return;
      }

      const session = await loginOwnerPasscode(passcode);

      if (!session) {
        res.status(401).json({ error: 'Invalid Owner passcode.' });
        return;
      }

      res.json(session);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Login failed.';
      res.status(500).json({ error: message });
    }
  });

  // Owner logout
  app.post(
    '/api/owner/logout',
    ownerRateLimit,
    requireOwnerAuth,
    (req, res) => {
      if (req.ownerSession) {
        revokeSession(req.ownerSession.token);
      }

      res.json({ ok: true });
    },
  );

  // Get configured AI providers
  app.get(
    '/api/vault/providers',
    vaultRateLimit,
    requireOwnerAuth,
    async (_req, res) => {
      try {
        res.json(await getProviderOverview());
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Unable to load providers.';
        res.status(500).json({ error: message });
      }
    },
  );

  // Save provider API key
  app.put(
    '/api/vault/providers/:provider',
    vaultRateLimit,
    requireOwnerAuth,
    async (req, res) => {
      const provider = parseProviderId(req.params.provider);

      if (!provider) {
        res.status(400).json({ error: 'Unsupported provider.' });
        return;
      }

      const apiKey =
        typeof req.body?.apiKey === 'string'
          ? req.body.apiKey.trim()
          : '';

      const selectedModel =
        typeof req.body?.selectedModel === 'string'
          ? req.body.selectedModel.trim()
          : undefined;

      const credential = provider === 'aihorde' && !apiKey ? '0000000000' : apiKey;

      if ((provider !== 'aihorde' && credential.length < 10) || credential.length > 512) {
        res.status(400).json({ error: 'Please provide a valid API key.' });
        return;
      }

      try {
        await saveProviderCredential(
          provider,
          credential,
          req.ownerSession!.vaultKey,
          selectedModel,
        );

        res.json(await getProviderOverview());
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Unable to save provider.';
        res.status(500).json({ error: message });
      }
    },
  );

  // Remove provider API key
  app.delete(
    '/api/vault/providers/:provider',
    vaultRateLimit,
    requireOwnerAuth,
    async (req, res) => {
      const provider = parseProviderId(req.params.provider);

      if (!provider) {
        res.status(400).json({ error: 'Unsupported provider.' });
        return;
      }

      try {
        await removeProviderCredential(provider);
        res.json(await getProviderOverview());
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Unable to remove provider.';
        res.status(500).json({ error: message });
      }
    },
  );

  // Discover provider models
  app.post(
    '/api/vault/providers/:provider/discover',
    vaultRateLimit,
    requireOwnerAuth,
    async (req, res) => {
      const provider = parseProviderId(req.params.provider);

      if (!provider) {
        res.status(400).json({ error: 'Unsupported provider.' });
        return;
      }

      try {
        const { apiKey } = await getDecryptedProviderKey(
          provider,
          req.ownerSession!.vaultKey,
        );

        const models = await discoverModelsLive(provider, apiKey);

        const requestedModel =
          typeof req.body?.selectedModel === 'string'
            ? req.body.selectedModel.trim()
            : undefined;

        await updateProviderDiscovery(provider, models, requestedModel);

        res.json({
          models,
          overview: await getProviderOverview(),
        });
      } catch (err) {
        handleAiError(err, res);
      }
    },
  );

  // Test provider connection
  app.post(
    '/api/vault/providers/:provider/test',
    vaultRateLimit,
    requireOwnerAuth,
    async (req, res) => {
      const provider = parseProviderId(req.params.provider);

      if (!provider) {
        res.status(400).json({ error: 'Unsupported provider.' });
        return;
      }

      try {
        const stored = await getDecryptedProviderKey(
          provider,
          req.ownerSession!.vaultKey,
        );

        const requestedModel =
          typeof req.body?.model === 'string' && req.body.model.trim()
            ? req.body.model.trim()
            : stored.model;

        const result = await testProviderConnection(
          provider,
          stored.apiKey,
          requestedModel,
        );

        await updateProviderTestStatus(
          provider,
          requestedModel,
          true,
          `Verified (${result.latencyMs}ms)`,
        );

        res.json({
          result,
          overview: await getProviderOverview(),
        });
      } catch (err) {
        try {
          const msg =
            err instanceof Error ? err.message : 'Verification failed';

          const overview = await getProviderOverview();
          const stored = overview.providers.find((p) => p.id === provider);

          if (stored?.configured) {
            await updateProviderTestStatus(
              provider,
              stored.selectedModel,
              false,
              msg.slice(0, 140),
            );
          }
        } catch {
          // Ignore secondary status update failure.
        }

        handleAiError(err, res);
      }
    },
  );

  // Update provider routing
  app.put(
    '/api/vault/routing',
    vaultRateLimit,
    requireOwnerAuth,
    async (req, res) => {
      const defaultProvider =
        typeof req.body?.defaultProvider === 'string'
          ? parseProviderId(req.body.defaultProvider)
          : undefined;

      if (req.body?.defaultProvider !== undefined && !defaultProvider) {
        res.status(400).json({ error: 'Invalid default provider.' });
        return;
      }

      const rawRouting = req.body?.featureRouting;

      const featureRouting: Partial<
        Record<FeatureSlot, { provider: ProviderId; model: string }>
      > = {};

      if (rawRouting && typeof rawRouting === 'object') {
        for (const [slot, val] of Object.entries(rawRouting)) {
          if (!VALID_SLOTS.has(slot as FeatureSlot)) continue;

          if (
            val &&
            typeof val === 'object' &&
            typeof (val as { provider?: unknown }).provider === 'string' &&
            parseProviderId((val as { provider: string }).provider) &&
            typeof (val as { model?: unknown }).model === 'string' &&
            (val as { model: string }).model.trim()
          ) {
            featureRouting[slot as FeatureSlot] = {
              provider: (val as { provider: ProviderId }).provider,
              model: (val as { model: string }).model.trim(),
            };
          }
        }
      }

      try {
        await updateVaultRouting({
          defaultProvider: defaultProvider ?? undefined,
          featureRouting,
        });

        res.json(await getProviderOverview());
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Unable to update routing.';
        res.status(500).json({ error: message });
      }
    },
  );

  // AI Coach
  app.post(
    '/api/ai/coach',
    requireOwnerAuth,
    aiRateLimit,
    async (req, res) => {
      try {
        const mode =
          typeof req.body?.mode === 'string'
            ? req.body.mode
            : 'guidance';

        const context =
          typeof req.body?.context === 'object' && req.body.context
            ? req.body.context
            : {};

        const question =
          typeof req.body?.question === 'string'
            ? req.body.question.slice(0, 1200)
            : '';

        const systemInstruction =
          'You are the ARISE Fitness Coach. Be calm, analytical, concise, and safety-first. Never prescribe exercising through sharp pain or extreme volume. Provide beginner-friendly form cues even for advanced bodyweight progressions.';

        const prompt =
          mode === 'generate_workout'
            ? `Design a safe, progressive bodyweight/home workout in strict JSON with keys: title, category, difficultyTier, durationMinutes, warmup (array of strings), exercises (array of {name, sets, repsOrDuration, restSeconds, cues, easierAlternative}), cooldown (array of strings), recoveryNote. Player context: ${JSON.stringify(context)}`
            : `Analyze this player training profile and answer the request concisely.\nPlayer context: ${JSON.stringify(context)}\nRequest: ${question || 'Provide personalized form, progression, and recovery coaching.'}`;

        const generated = await generateWithFailover({
          slot: 'coach',
          vaultKey: req.ownerSession!.vaultKey,
          systemInstruction,
          prompt,
          jsonMode: mode === 'generate_workout',
        });
        const rawText = generated.text;

        const text =
          mode === 'generate_workout'
            ? stripJsonCodeFences(rawText)
            : rawText;

        res.json({
          provider: generated.provider,
          model: generated.model,
          text,
        });
      } catch (err) {
        handleAiError(err, res);
      }
    },
  );

  // AI Meal Planner
  app.post(
    '/api/ai/meals',
    requireOwnerAuth,
    aiRateLimit,
    async (req, res) => {
      try {
        const ingredients = Array.isArray(req.body?.ingredients)
          ? req.body.ingredients.map(String).slice(0, 25)
          : [];

        const diet =
          typeof req.body?.diet === 'string'
            ? req.body.diet
            : 'balanced';

        const allergies =
          typeof req.body?.allergies === 'string'
            ? req.body.allergies.slice(0, 200)
            : '';

        const mealType =
          typeof req.body?.mealType === 'string'
            ? req.body.mealType
            : 'dinner';

        const maxMinutes = Number(req.body?.maxMinutes) || 25;

        const systemInstruction =
          'You are the ARISE Nutrition Advisor. Prioritize ingredients the user actually has on hand. Provide balanced, wholesome, age-appropriate meal ideas. Never recommend crash diets, extreme calorie deficits, or unsafe restrictions. Return valid JSON only.';

        const prompt =
          `Generate 2 distinct ${diet} ${mealType} recipes taking <= ${maxMinutes} minutes, prioritizing these ingredients: [${ingredients.join(', ')}]. Allergies/exclusions: ${allergies || 'none'}. Return JSON object with key "recipes": array of {title, mealType, prepMinutes, dietType, nutritionSummary, ingredientsUsed (string[]), extraStaples (string[]), steps (string[]), hydrationTip}.`;

        const generated = await generateWithFailover({
          slot: 'meals',
          vaultKey: req.ownerSession!.vaultKey,
          systemInstruction,
          prompt,
          jsonMode: true,
        });
        const rawText = generated.text;

        res.json({
          provider: generated.provider,
          model: generated.model,
          text: stripJsonCodeFences(rawText),
        });
      } catch (err) {
        handleAiError(err, res);
      }
    },
  );

  // AI Assistant
  app.post(
    '/api/ai/assistant',
    requireOwnerAuth,
    aiRateLimit,
    async (req, res) => {
      try {
        const message =
          typeof req.body?.message === 'string'
            ? req.body.message.trim().slice(0, 2000)
            : '';

        if (!message) {
          res.status(400).json({ error: 'Message cannot be empty.' });
          return;
        }

        const rawHistory = Array.isArray(req.body?.history)
          ? (req.body.history as ChatTurn[])
              .map((turn) => ({
                role: turn?.role === 'assistant' ? ('assistant' as const) : ('user' as const),
                content: String(turn?.content ?? '').trim().slice(0, 1500),
              }))
              .filter((turn) => turn.content.length > 0)
          : [];
        // A conversation must begin with a user turn. Merge adjacent turns
        // with the same role to keep provider message ordering valid.
        while (rawHistory[0]?.role === 'assistant') rawHistory.shift();
        const normalizedHistory: ChatTurn[] = [];
        for (const turn of rawHistory) {
          const previous = normalizedHistory[normalizedHistory.length - 1];
          if (previous?.role === turn.role) {
            previous.content = `${previous.content}\n\n${turn.content}`.slice(-3000);
          } else {
            normalizedHistory.push({ ...turn });
          }
        }
        const history = normalizedHistory.slice(-8);

        const playerSnapshot =
          typeof req.body?.playerSnapshot === 'object' &&
          req.body.playerSnapshot
            ? req.body.playerSnapshot
            : null;

        const systemInstruction =
          'You are KANJI, the voice and text assistant inside ARISE. Speak with a calm, confident, concise, mature and slightly authoritative tone; be supportive, never insulting, manipulative, threatening, or domineering. Address the user naturally. Help with training, nutrition, daily quests, tasks, scheduling ideas, and interpreting progress based strictly on the approved player snapshot. When the snapshot shows unfinished quests or missed routines, gently point them out and ask when the user plans to complete them. Never claim that you created or scheduled a reminder unless a reminder tool explicitly confirms it; otherwise offer to help the user set one in ARISE.';

        const prompt = playerSnapshot
          ? `Approved Player Context:\n${JSON.stringify(playerSnapshot)}\n\nPlayer Message: ${message}`
          : message;

        const generated = await generateWithFailover({
          slot: 'assistant',
          vaultKey: req.ownerSession!.vaultKey,
          systemInstruction,
          prompt,
          history,
        });
        res.json(generated);
      } catch (err) {
        handleAiError(err, res);
      }
    },
  );


  // KANJI Gemini neural speech generation. The Gemini key remains server-side in the encrypted owner vault.
  app.post(
    '/api/ai/assistant/speech',
    requireOwnerAuth,
    aiRateLimit,
    async (req, res) => {
      try {
        const text = typeof req.body?.text === 'string' ? req.body.text.trim().slice(0, 4000) : '';
        if (!text) {
          res.status(400).json({ error: 'Speech text cannot be empty.' });
          return;
        }
        const stored = await getDecryptedProviderKey('gemini', req.ownerSession!.vaultKey);
        const model = process.env.GEMINI_TTS_MODEL?.trim() || 'gemini-3.8-flash-tts';
        const response = await fetch('https://generativelanguage.googleapis.com/v1beta/interactions', {
          method: 'POST',
          headers: {
            'content-type': 'application/json',
            'x-goog-api-key': stored.apiKey,
          },
          body: JSON.stringify({
            model,
            input: [{
              type: 'user_input',
              content: [{
                type: 'text',
                text,
                annotations: [{
                  type: 'speech_metadata',
                  style: 'A natural, clear adult masculine speaking voice with a warm low-mid register and neutral British English pronunciation. Speak like a thoughtful, highly articulate person in a quiet room: conversational, relaxed, steady, and assured. Use natural sentence rhythm, varied intonation, clean consonants, and brief pauses only where they belong. Keep the delivery warm and composed, not theatrical. Avoid an exaggerated deep voice, robotic pacing, breathiness, announcer cadence, or dramatic emphasis. Never imitate a real person or fictional character.',
                }],
              }],
            }],
            response_format: { type: 'audio', mime_type: 'audio/wav', sample_rate: 24000 },
            generation_config: {
              speech_config: [{ voice: process.env.GEMINI_TTS_VOICE?.trim() || 'Charon' }],
            },
          }),
          signal: AbortSignal.timeout(15000),
        });
        if (!response.ok) {
          const detail = await response.text().catch(() => '');
          const status = response.status === 429 ? 429 : response.status >= 500 ? 502 : 502;
          res.status(status).json({ error: 'Gemini speech generation is temporarily unavailable.', detail: detail.slice(0, 240) });
          return;
        }
        const payload = await response.json() as {
          steps?: Array<{ type?: string; content?: Array<{ type?: string; data?: string; mime_type?: string }> }>;
        };
        const audioParts = payload.steps
          ?.filter((step) => step.type === 'model_output')
          .flatMap((step) => step.content ?? [])
          .filter((part) => part.type === 'audio') ?? [];
        const audioPart = audioParts[audioParts.length - 1];
        if (!audioPart?.data) {
          res.status(502).json({ error: 'Gemini returned no speech audio. Android voice fallback will be used.' });
          return;
        }
        const mimeType = audioPart.mime_type || 'audio/wav';
        if (mimeType !== 'audio/wav') {
          res.status(502).json({ error: `Gemini returned unsupported audio format: ${mimeType}. Android voice fallback will be used.` });
          return;
        }
        res.json({ audioBase64: audioPart.data, mimeType });
      } catch (err) {
        const message = err instanceof Error ? err.message : 'Speech generation failed.';
        if (/not configured|no api key (?:stored|configured)|credential/i.test(message)) {
          res.status(400).json({ error: 'Add and verify a Gemini API key in AI Control Center to enable Gemini voice.' });
          return;
        }
        res.status(502).json({ error: 'Gemini speech generation failed. Android voice fallback will be used.' });
      }
    },
  );

  // Unknown API routes
  app.use('/api', (_req, res) => {
    res.status(404).json({ error: 'API endpoint not found.' });
  });

  return app;
}

async function startServer() {
  const app = createApp();
  const httpServer = http.createServer(app);
  const isProd = process.env.NODE_ENV === 'production';

  let vaultHealth: Awaited<ReturnType<typeof checkVaultHealth>>;

  try {
    vaultHealth = await checkVaultHealth();
  } catch (err) {
    console.error('[ARISE] Could not connect to the vault database:', err);
    throw err;
  }

  if (!vaultHealth.vaultReady) {
    console.error('[ARISE] Firestore vault is not ready.');
  }

  if (isProd) {
    if (!vaultHealth.persistentVaultConfigured) {
      console.warn(
        '[ARISE] Firestore persistence is not configured. Check FIREBASE_SERVICE_ACCOUNT_BASE64.',
      );
    }

    if (!vaultHealth.vaultKeyConfigured) {
      console.warn(
        '[ARISE] ARISE_VAULT_KEY is not set. Set a fixed key in production and never change it after initial setup.',
      );
    }
  }

  if (!isProd) {
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        allowedHosts: true,
        ws: { server: httpServer },
        hmr:
          process.env.DISABLE_HMR === 'true'
            ? false
            : { server: httpServer },
      },
      appType: 'spa',
    });

    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    const indexHtmlPath = path.join(distDir, 'index.html');

    if (!fs.existsSync(indexHtmlPath)) {
      console.warn(
        '[ARISE] Production dist/index.html not found. Run "npm run build" before starting production server.',
      );
    }

    app.use(
      express.static(distDir, {
        maxAge: '1d',
        setHeaders: (res, filePath) => {
          if (
            filePath.endsWith('index.html') ||
            filePath.endsWith('sw.js') ||
            filePath.endsWith('manifest.webmanifest')
          ) {
            res.setHeader('Cache-Control', 'no-cache');
          }
        },
      }),
    );

    app.get('*', (_req, res) => {
      if (!fs.existsSync(indexHtmlPath)) {
        res.status(503).send(
          'ARISE frontend build not found. Run npm run build first.',
        );
        return;
      }

      res.setHeader('Cache-Control', 'no-cache');
      res.sendFile(indexHtmlPath);
    });
  }

  const port = Number(process.env.PORT) || 3000;

  httpServer.listen(port, '0.0.0.0', () => {
    console.log(
      `ARISE server listening on http://0.0.0.0:${port} (mode=${isProd ? 'production' : 'development'}, vaultReady=${vaultHealth.vaultReady}, persistentVault=${vaultHealth.persistentVaultConfigured})`,
    );
  });

  const shutdown = (signal: string) => {
    console.log(`[ARISE] Received ${signal}, shutting down gracefully...`);

    httpServer.close(() => {
      process.exit(0);
    });

    setTimeout(() => process.exit(0), 5000).unref();
  };

  process.on('SIGTERM', () => shutdown('SIGTERM'));
  process.on('SIGINT', () => shutdown('SIGINT'));
}

if (
  process.argv[1] &&
  import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href
) {
  startServer().catch((err) => {
    console.error('Failed to start ARISE server:', err);
    process.exit(1);
  });
}
