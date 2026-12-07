import type { FeatureSlot, OwnerSessionStatus, ProviderId, VaultOverview } from '../types/arise';

// Bearer token is stored strictly in JS memory, never in localStorage or sessionStorage.
let ownerBearerToken: string | null = null;

export function getOwnerToken(): string | null {
  return ownerBearerToken;
}

export function clearOwnerToken(): void {
  ownerBearerToken = null;
}

export class ApiClientError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

async function requestJson<T>(url: string, init: RequestInit = {}, authRequired = false): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((init.headers as Record<string, string>) ?? {}),
  };

  if (ownerBearerToken) {
    headers.Authorization = `Bearer ${ownerBearerToken}`;
  } else if (authRequired) {
    throw new ApiClientError(
      401,
      'OWNER_SESSION_REQUIRED',
      'Owner session locked. Unlock the AI Control Center with your passcode.',
    );
  }

  const res = await fetch(url, { ...init, headers });
  const text = await res.text();
  let parsed: Record<string, unknown> = {};
  try {
    parsed = text ? (JSON.parse(text) as Record<string, unknown>) : {};
  } catch {
    parsed = {};
  }

  if (!res.ok) {
    if (res.status === 401 && parsed.code === 'OWNER_SESSION_REQUIRED') {
      ownerBearerToken = null;
    }
    throw new ApiClientError(
      res.status,
      typeof parsed.code === 'string' ? parsed.code : 'REQUEST_FAILED',
      typeof parsed.error === 'string' ? parsed.error : `Request failed (${res.status})`,
    );
  }
  return parsed as T;
}

export async function fetchOwnerStatus(): Promise<OwnerSessionStatus> {
  return requestJson<OwnerSessionStatus>('/api/owner/status');
}

export async function setupOwnerPasscode(passcode: string): Promise<{ token: string; expiresAt: number }> {
  const data = await requestJson<{ token: string; expiresAt: number }>('/api/owner/setup', {
    method: 'POST',
    body: JSON.stringify({ passcode }),
  });
  ownerBearerToken = data.token;
  return data;
}

export async function loginOwnerPasscode(passcode: string): Promise<{ token: string; expiresAt: number }> {
  const data = await requestJson<{ token: string; expiresAt: number }>('/api/owner/login', {
    method: 'POST',
    body: JSON.stringify({ passcode }),
  });
  ownerBearerToken = data.token;
  return data;
}

export async function logoutOwner(): Promise<void> {
  if (ownerBearerToken) {
    try {
      await requestJson('/api/owner/logout', { method: 'POST' }, true);
    } finally {
      ownerBearerToken = null;
    }
  }
}

export async function fetchVaultProviders(): Promise<VaultOverview> {
  return requestJson<VaultOverview>('/api/vault/providers', {}, true);
}

export async function saveProviderKey(
  provider: ProviderId,
  apiKey: string,
  selectedModel?: string,
): Promise<VaultOverview> {
  return requestJson<VaultOverview>(
    `/api/vault/providers/${provider}`,
    {
      method: 'PUT',
      body: JSON.stringify({ apiKey, selectedModel }),
    },
    true,
  );
}

export async function removeProviderKey(provider: ProviderId): Promise<VaultOverview> {
  return requestJson<VaultOverview>(
    `/api/vault/providers/${provider}`,
    { method: 'DELETE' },
    true,
  );
}

export async function discoverProviderModels(provider: ProviderId): Promise<{
  models: Array<{ id: string; label: string; verified: boolean }>;
  overview: VaultOverview;
}> {
  return requestJson(`/api/vault/providers/${provider}/discover`, { method: 'POST', body: JSON.stringify({}) }, true);
}

export async function testProvider(
  provider: ProviderId,
  model?: string,
): Promise<{
  result: { ok: boolean; provider: ProviderId; model: string; latencyMs: number; message: string };
  overview: VaultOverview;
}> {
  return requestJson(
    `/api/vault/providers/${provider}/test`,
    { method: 'POST', body: JSON.stringify({ model }) },
    true,
  );
}

export async function updateVaultRouting(payload: {
  defaultProvider?: ProviderId;
  featureRouting?: Partial<Record<FeatureSlot, { provider: ProviderId; model: string }>>;
}): Promise<VaultOverview> {
  return requestJson<VaultOverview>(
    '/api/vault/routing',
    {
      method: 'PUT',
      body: JSON.stringify(payload),
    },
    true,
  );
}

export async function callAiCoach(payload: {
  mode: 'guidance' | 'generate_workout';
  context: Record<string, unknown>;
  question?: string;
}): Promise<{ provider: ProviderId; model: string; text: string }> {
  return requestJson('/api/ai/coach', { method: 'POST', body: JSON.stringify(payload) }, true);
}

export async function callAiMeals(payload: {
  ingredients: string[];
  diet: string;
  allergies: string;
  mealType: string;
  maxMinutes: number;
}): Promise<{ provider: ProviderId; model: string; text: string }> {
  return requestJson('/api/ai/meals', { method: 'POST', body: JSON.stringify(payload) }, true);
}

export async function callAiAssistant(payload: {
  message: string;
  history: Array<{ role: 'user' | 'assistant'; content: string }>;
  playerSnapshot: Record<string, unknown> | null;
}): Promise<{ provider: ProviderId; model: string; text: string }> {
  return requestJson('/api/ai/assistant', { method: 'POST', body: JSON.stringify(payload) }, true);
}
