import { GoogleGenAI } from '@google/genai';

export type ProviderId = 'gemini' | 'anthropic' | 'openai' | 'openrouter' | 'kilo' | 'ovh' | 'aihorde' | 'groq' | 'sambanova' | 'zai' | 'vercel';

export interface DiscoveredModel {
  id: string;
  label: string;
  verified: boolean;
}

export interface ProviderTestResult {
  ok: boolean;
  provider: ProviderId;
  model: string;
  latencyMs: number;
  message: string;
}

export interface ChatTurn {
  role: 'user' | 'assistant';
  content: string;
}

export const FALLBACK_UNVERIFIED_MODELS: Record<ProviderId, DiscoveredModel[]> = {
  gemini: [
    { id: 'gemini-4-hydrogen', label: 'Gemini 4 Hydrogen (Unverified Fallback)', verified: false },
    { id: 'gemini-4-neon', label: 'Gemini 4 Neon (Unverified Fallback)', verified: false },
    { id: 'gemini-3.1-flash-lite', label: 'Gemini 3.1 Flash Lite (Unverified Fallback)', verified: false },
  ],
  anthropic: [
    { id: 'claude-sonnet-4-20250514', label: 'Claude Sonnet 4 (Unverified Fallback)', verified: false },
    { id: 'claude-3-5-haiku-20241022', label: 'Claude 3.5 Haiku (Unverified Fallback)', verified: false },
  ],
  openai: [
    { id: 'gpt-4o-mini', label: 'GPT-4o Mini (Unverified Fallback)', verified: false },
    { id: 'gpt-4o', label: 'GPT-4o (Unverified Fallback)', verified: false },
  ],
  openrouter: [{ id: 'openai/gpt-4o-mini', label: 'OpenRouter model (discover to verify)', verified: false }],
  kilo: [{ id: 'anthropic/claude-sonnet-4.5', label: 'Kilo model (discover to verify)', verified: false }],
  ovh: [{ id: 'Meta-Llama-3_3-70B-Instruct', label: 'OVH model (discover to verify)', verified: false }],
  aihorde: [{ id: 'Llama-3.3-70B-Instruct', label: 'AI Horde model (discover to verify)', verified: false }],
  groq: [{ id: 'openai/gpt-oss-20b', label: 'Groq model (discover to verify)', verified: false }],
  sambanova: [{ id: 'Meta-Llama-3.3-70B-Instruct', label: 'SambaNova model (discover to verify)', verified: false }],
  zai: [{ id: 'glm-4.7', label: 'GLM model (discover to verify)', verified: false }],
  vercel: [{ id: 'openai/gpt-4.1-mini', label: 'Vercel AI Gateway model (discover to verify)', verified: false }],
};

export class ProviderRequestError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

function mapHttpError(provider: ProviderId, status: number, detail: string): ProviderRequestError {
  if (status === 401 || status === 403) {
    return new ProviderRequestError(502, 'INVALID_API_KEY', `${provider} rejected the API key. Please verify credentials in AI Control Center.`);
  }
  if (status === 503) {
    return new ProviderRequestError(503, 'PROVIDER_BUSY', `${provider} is temporarily busy. Trying the next configured provider may help.`);
  }
  if (status === 404) {
    return new ProviderRequestError(404, 'MODEL_UNAVAILABLE', `${provider} model was not found or is unavailable for this account.`);
  }
  if (status === 429) {
    return new ProviderRequestError(429, 'RATE_LIMITED', `${provider} rate limit or quota reached. Retry shortly or switch providers.`);
  }
  if (status >= 500) {
    return new ProviderRequestError(502, 'PROVIDER_OUTAGE', `${provider} upstream service is temporarily unavailable (${status}).`);
  }
  return new ProviderRequestError(400, 'PROVIDER_ERROR', `${provider} error (${status}): ${detail.slice(0, 180)}`);
}

export async function discoverModelsLive(provider: ProviderId, apiKey: string): Promise<DiscoveredModel[]> {
  if (!apiKey.trim()) {
    throw new ProviderRequestError(400, 'MISSING_API_KEY', `No API key configured for ${provider}.`);
  }

  if (provider === 'gemini') {
    const res = await fetch(`https://generativelanguage.googleapis.com/v1beta/models?key=${encodeURIComponent(apiKey)}`, {
      method: 'GET',
      signal: AbortSignal.timeout(12000),
    });
    if (!res.ok) {
      const text = await res.text().catch(() => '');
      throw mapHttpError('gemini', res.status, text);
    }
    const payload = (await res.json()) as {
      models?: Array<{ name?: string; displayName?: string; supportedGenerationMethods?: string[] }>;
    };
    const models = (payload.models ?? [])
      .filter((m) => (m.supportedGenerationMethods ?? []).includes('generateContent'))
      .map((m) => {
        const cleanId = (m.name ?? '').replace(/^models\//, '');
        return {
          id: cleanId,
          label: m.displayName ? `${m.displayName} (${cleanId})` : cleanId,
          verified: true,
        };
      })
      .filter((m) => Boolean(m.id))
      .slice(0, 30);

    if (models.length === 0) {
      throw new ProviderRequestError(502, 'NO_MODELS_DISCOVERED', 'Gemini returned no active generateContent models.');
    }
    return models;
  }

  if (provider === 'openrouter' || provider === 'kilo' || provider === 'ovh' || provider === 'aihorde' || provider === 'groq' || provider === 'sambanova' || provider === 'zai' || provider === 'vercel') {
    const baseUrls: Record<Exclude<ProviderId, 'gemini' | 'anthropic' | 'openai'>, string> = {
      openrouter: 'https://openrouter.ai/api/v1',
      kilo: 'https://ai-gateway.kilo.ai/api/v1',
      ovh: 'https://oai.endpoints.kepler.ai.cloud.ovh.net/v1',
      aihorde: 'https://oai.aihorde.net/v1',
      groq: 'https://api.groq.com/openai/v1',
      sambanova: 'https://api.sambanova.ai/v1',
      zai: 'https://api.z.ai/api/paas/v4',
      vercel: 'https://ai-gateway.vercel.sh/v1',
    };
    const headers: Record<string, string> = {};
    if (apiKey.trim()) headers.Authorization = `Bearer ${apiKey}`;
    const res = await fetch(`${baseUrls[provider]}/models`, { headers, signal: AbortSignal.timeout(15000) });
    if (!res.ok) throw mapHttpError(provider, res.status, await res.text().catch(() => ''));
    const payload = await res.json() as { data?: Array<{ id?: string; name?: string }> };
    const models = (payload.data ?? []).map((m) => ({
      id: m.id ?? '',
      label: m.name ? `${m.name} (${m.id})` : (m.id ?? ''),
      verified: true,
    })).filter((m) => Boolean(m.id)).slice(0, 50);
    if (!models.length) throw new ProviderRequestError(502, 'NO_MODELS_DISCOVERED', `${provider} returned no available models.`);
    return models;
  }

  if (provider === 'anthropic') {
    const res = await fetch('https://api.anthropic.com/v1/models', {
      method: 'GET',
      headers: {
        'x-api-key': apiKey,
        'anthropic-version': '2023-06-01',
      },
      signal: AbortSignal.timeout(12000),
    });
    if (!res.ok) {
      const text = await res.text().catch(() => '');
      throw mapHttpError('anthropic', res.status, text);
    }
    const payload = (await res.json()) as { data?: Array<{ id?: string; display_name?: string }> };
    const models = (payload.data ?? [])
      .map((m) => ({
        id: m.id ?? '',
        label: m.display_name ? `${m.display_name} (${m.id})` : (m.id ?? ''),
        verified: true,
      }))
      .filter((m) => Boolean(m.id))
      .slice(0, 25);

    if (models.length === 0) {
      throw new ProviderRequestError(502, 'NO_MODELS_DISCOVERED', 'Anthropic returned no accessible models.');
    }
    return models;
  }

  const res = await fetch('https://api.openai.com/v1/models', {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${apiKey}`,
    },
    signal: AbortSignal.timeout(12000),
  });
  if (!res.ok) {
    const text = await res.text().catch(() => '');
    throw mapHttpError('openai', res.status, text);
  }
  const payload = (await res.json()) as { data?: Array<{ id?: string }> };
  const models = (payload.data ?? [])
    .map((m) => m.id ?? '')
    .filter((id) => /^(gpt-|o[1-9]|chatgpt-)/.test(id) && !/realtime|audio|transcribe|tts|image/i.test(id))
    .sort()
    .slice(0, 30)
    .map((id) => ({
      id,
      label: id,
      verified: true,
    }));

  if (models.length === 0) {
    throw new ProviderRequestError(502, 'NO_MODELS_DISCOVERED', 'OpenAI returned no compatible chat models.');
  }
  return models;
}

export async function generateProviderText(params: {
  provider: ProviderId;
  apiKey: string;
  model: string;
  systemInstruction: string;
  prompt: string;
  history?: ChatTurn[];
  jsonMode?: boolean;
}): Promise<string> {
  const { provider, apiKey, model, systemInstruction, prompt, history = [], jsonMode = false } = params;

  if (!apiKey.trim()) {
    throw new ProviderRequestError(400, 'MISSING_API_KEY', `No API key stored for ${provider}.`);
  }

  if (provider === 'gemini') {
    try {
      const ai = new GoogleGenAI({
        apiKey,
        httpOptions: {
          headers: {
            'User-Agent': 'aistudio-build',
          },
        },
      });
      const contents = [
        ...history.map((turn) => ({
          role: turn.role === 'assistant' ? 'model' : 'user',
          parts: [{ text: turn.content }],
        })),
        { role: 'user', parts: [{ text: prompt }] },
      ];
      const response = await ai.models.generateContent({
        model,
        contents,
        config: {
          systemInstruction,
          ...(jsonMode ? { responseMimeType: 'application/json' } : {}),
        },
      });
      const text = response.text?.trim();
      if (!text) {
        throw new ProviderRequestError(502, 'EMPTY_RESPONSE', 'Gemini returned an empty response.');
      }
      return text;
    } catch (err) {
      if (err instanceof ProviderRequestError) throw err;
      const msg = err instanceof Error ? err.message : String(err);
      if (/401|403|API_KEY_INVALID|PERMISSION_DENIED/i.test(msg)) {
        throw mapHttpError('gemini', 401, msg);
      }
      if (/404|NOT_FOUND/i.test(msg)) {
        throw mapHttpError('gemini', 404, msg);
      }
      if (/429|RESOURCE_EXHAUSTED/i.test(msg)) {
        throw mapHttpError('gemini', 429, msg);
      }
      throw new ProviderRequestError(502, 'GEMINI_ERROR', msg.slice(0, 220));
    }
  }

  if (provider === 'openrouter' || provider === 'kilo' || provider === 'ovh' || provider === 'aihorde' || provider === 'groq' || provider === 'sambanova' || provider === 'zai' || provider === 'vercel') {
    const baseUrls: Record<'openrouter' | 'kilo' | 'ovh' | 'aihorde' | 'groq' | 'sambanova' | 'zai' | 'vercel', string> = {
      openrouter: 'https://openrouter.ai/api/v1',
      kilo: 'https://ai-gateway.kilo.ai/api/v1',
      ovh: 'https://oai.endpoints.kepler.ai.cloud.ovh.net/v1',
      aihorde: 'https://oai.aihorde.net/v1',
      groq: 'https://api.groq.com/openai/v1',
      sambanova: 'https://api.sambanova.ai/v1',
      zai: 'https://api.z.ai/api/paas/v4',
      vercel: 'https://ai-gateway.vercel.sh/v1',
    };
    const messages = [
      { role: 'system', content: systemInstruction },
      ...history.map((turn) => ({ role: turn.role, content: turn.content })),
      { role: 'user', content: prompt },
    ];
    const headers: Record<string, string> = { 'content-type': 'application/json' };
    if (apiKey.trim()) headers.Authorization = `Bearer ${apiKey}`;
    if (provider === 'openrouter') {
      headers['HTTP-Referer'] = 'https://arise-system-kub4.onrender.com';
      headers['X-Title'] = 'ARISE';
    }
    const res = await fetch(`${baseUrls[provider]}/chat/completions`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        model,
        messages,
        max_tokens: provider === 'aihorde' ? 512 : 1800,
        ...(jsonMode ? { response_format: { type: 'json_object' } } : {}),
      }),
      signal: AbortSignal.timeout(provider === 'aihorde' ? 90000 : 30000),
    });
    if (!res.ok) {
      const detail = await res.text().catch(() => '');
      throw mapHttpError(provider, res.status, detail);
    }
    const data = await res.json() as { choices?: Array<{ message?: { content?: string } }> };
    const text = data.choices?.[0]?.message?.content?.trim();
    if (!text) throw new ProviderRequestError(502, 'EMPTY_RESPONSE', `${provider} returned an empty response.`);
    return text;
  }

  if (provider === 'anthropic') {
    const messages = [
      ...history.map((t) => ({ role: t.role, content: t.content })),
      { role: 'user' as const, content: prompt },
    ];
    const res = await fetch('https://api.anthropic.com/v1/messages', {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        'x-api-key': apiKey,
        'anthropic-version': '2023-06-01',
      },
      body: JSON.stringify({
        model,
        max_tokens: 1800,
        system: systemInstruction,
        messages,
      }),
      signal: AbortSignal.timeout(25000),
    });
    if (!res.ok) {
      const detail = await res.text().catch(() => '');
      throw mapHttpError('anthropic', res.status, detail);
    }
    const data = (await res.json()) as { content?: Array<{ type?: string; text?: string }> };
    const text = (data.content ?? [])
      .filter((c) => c.type === 'text' && c.text)
      .map((c) => c.text)
      .join('\n')
      .trim();
    if (!text) {
      throw new ProviderRequestError(502, 'EMPTY_RESPONSE', 'Anthropic returned an empty response.');
    }
    return text;
  }

  const messages = [
    { role: 'system' as const, content: systemInstruction },
    ...history.map((t) => ({ role: t.role, content: t.content })),
    { role: 'user' as const, content: prompt },
  ];
  const res = await fetch('https://api.openai.com/v1/chat/completions', {
    method: 'POST',
    headers: {
      'content-type': 'application/json',
      Authorization: `Bearer ${apiKey}`,
    },
    body: JSON.stringify({
      model,
      messages,
      ...(jsonMode ? { response_format: { type: 'json_object' } } : {}),
    }),
    signal: AbortSignal.timeout(25000),
  });
  if (!res.ok) {
    const detail = await res.text().catch(() => '');
    throw mapHttpError('openai', res.status, detail);
  }
  const data = (await res.json()) as { choices?: Array<{ message?: { content?: string } }> };
  const text = data.choices?.[0]?.message?.content?.trim();
  if (!text) {
    throw new ProviderRequestError(502, 'EMPTY_RESPONSE', 'OpenAI returned an empty response.');
  }
  return text;
}

export async function testProviderConnection(
  provider: ProviderId,
  apiKey: string,
  model: string,
): Promise<ProviderTestResult> {
  const started = Date.now();
  const reply = await generateProviderText({
    provider,
    apiKey,
    model,
    systemInstruction: 'Respond concisely in one short sentence confirming connectivity.',
    prompt: 'Confirm ARISE system connection.',
  });
  return {
    ok: true,
    provider,
    model,
    latencyMs: Date.now() - started,
    message: reply.slice(0, 140),
  };
}
