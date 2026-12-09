
import crypto from 'node:crypto';

import { getFirebaseDb } from './firebaseAdmin.ts';

import {
  decryptSecret,
  deriveEnvVaultKey,
  deriveVaultKey,
  encryptSecret,
  hashPasscode,
  maskApiKey,
  verifyPasscode,
  type EncryptedBlob,
  type ScryptHash,
} from './cryptoVault.ts';

import {
  FALLBACK_UNVERIFIED_MODELS,
  type DiscoveredModel,
  type ProviderId,
} from './aiProviders.ts';

export type FeatureSlot = 'coach' | 'meals' | 'assistant' | 'analytics';

export interface StoredProviderRecord {
  encryptedKey: EncryptedBlob;
  maskedKey: string;
  selectedModel: string;
  discoveredModels: DiscoveredModel[];
  verified: boolean;
  lastTestedAt: string | null;
  lastStatusMessage: string | null;
  updatedAt: string;
}

export interface FeatureRoutingEntry {
  provider: ProviderId;
  model: string;
}

interface PersistedVaultData {
  owner: {
    passcodeHash: ScryptHash;
    vaultSalt: string;
    claimedAt: string;
  } | null;
  providers: Partial<Record<ProviderId, StoredProviderRecord>>;
  defaultProvider: ProviderId;
  featureRouting: Record<FeatureSlot, FeatureRoutingEntry>;
}

const COLLECTION = 'arise_private';
const DOCUMENT = 'vault';

const DEFAULT_VAULT: PersistedVaultData = {
  owner: null,
  providers: {},
  defaultProvider: 'gemini',
  featureRouting: {
    coach: { provider: 'gemini', model: 'gemini-4-hydrogen' },
    meals: { provider: 'gemini', model: 'gemini-4-hydrogen' },
    assistant: { provider: 'gemini', model: 'gemini-4-hydrogen' },
    analytics: { provider: 'gemini', model: 'gemini-4-hydrogen' },
  },
};

function vaultDocument() {
  return getFirebaseDb()
    .collection(COLLECTION)
    .doc(DOCUMENT);
}

function normalizeVault(
  parsed: Partial<PersistedVaultData> | undefined,
): PersistedVaultData {
  return {
    owner: parsed?.owner ?? null,
    providers: parsed?.providers ?? {},
    defaultProvider: parsed?.defaultProvider ?? 'gemini',
    featureRouting: {
      coach: parsed?.featureRouting?.coach ?? DEFAULT_VAULT.featureRouting.coach,
      meals: parsed?.featureRouting?.meals ?? DEFAULT_VAULT.featureRouting.meals,
      assistant: parsed?.featureRouting?.assistant ?? DEFAULT_VAULT.featureRouting.assistant,
      analytics: parsed?.featureRouting?.analytics ?? DEFAULT_VAULT.featureRouting.analytics,
    },
  };
}

async function readVault(): Promise<PersistedVaultData> {
  const snapshot = await vaultDocument().get();

  if (!snapshot.exists) {
    return structuredClone(DEFAULT_VAULT);
  }

  return normalizeVault(snapshot.data() as Partial<PersistedVaultData>);
}

async function updateVault(
  updater: (vault: PersistedVaultData) => void,
): Promise<PersistedVaultData> {
  const document = vaultDocument();

  return getFirebaseDb().runTransaction(async (transaction) => {
    const snapshot = await transaction.get(document);

    const vault = snapshot.exists
      ? normalizeVault(snapshot.data() as Partial<PersistedVaultData>)
      : structuredClone(DEFAULT_VAULT);

    updater(vault);

    transaction.set(document, vault);

    return vault;
  });
}

export async function checkVaultHealth(): Promise<{
  vaultReady: boolean;
  persistentVaultConfigured: boolean;
  vaultKeyConfigured: boolean;
  ownerPasscodeConfigured: boolean;
}> {
  const persistentVaultConfigured = Boolean(
    (process.env.FIREBASE_SERVICE_ACCOUNT_BASE64 ?? '').trim(),
  );

  let vaultReady = false;

  if (persistentVaultConfigured) {
    try {
      await vaultDocument().get();
      vaultReady = true;
    } catch (error) {
      console.error('Firestore vault health check failed:', error);
    }
  }

  return {
    vaultReady,
    persistentVaultConfigured,
    vaultKeyConfigured: Boolean(
      (process.env.ARISE_VAULT_KEY ?? '').trim(),
    ),
    ownerPasscodeConfigured: Boolean(
      (process.env.ARISE_OWNER_PASSCODE ?? '').trim(),
    ),
  };
}

export interface OwnerSession {
  token: string;
  createdAt: number;
  expiresAt: number;
  vaultKey: Buffer;
}

const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
const activeSessions = new Map<string, OwnerSession>();

function pruneExpiredSessions(): void {
  const now = Date.now();

  for (const [token, session] of activeSessions.entries()) {
    if (session.expiresAt <= now) {
      activeSessions.delete(token);
    }
  }
}

export function getSession(token: string | undefined): OwnerSession | null {
  if (!token) return null;

  pruneExpiredSessions();

  const session = activeSessions.get(token);

  if (!session || session.expiresAt <= Date.now()) {
    activeSessions.delete(token);
    return null;
  }

  return session;
}

export function revokeSession(token: string): void {
  activeSessions.delete(token);
}

export async function getOwnerStatus(token?: string) {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();
  const vault = await readVault();
  const session = getSession(token);

  const configuredProviders = (
    Object.keys(vault.providers) as ProviderId[]
  ).filter((provider) => Boolean(vault.providers[provider]?.encryptedKey));

  return {
    setupRequired: !envPasscode && !vault.owner,
    envControlled: Boolean(envPasscode),
    authenticated: Boolean(session),
    expiresAt: session?.expiresAt ?? null,
    configuredProviders,
  };
}

export async function setupOwnerPasscode(
  passcode: string,
): Promise<{ token: string; expiresAt: number }> {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();

  if (envPasscode) {
    throw new Error(
      'Owner passcode is managed by server environment configuration.',
    );
  }

  const vaultSalt = crypto.randomBytes(16).toString('hex');

  await updateVault((vault) => {
    if (vault.owner) {
      throw new Error('Owner passcode has already been claimed.');
    }

    vault.owner = {
      passcodeHash: hashPasscode(passcode),
      vaultSalt,
      claimedAt: new Date().toISOString(),
    };
  });

  const envVaultSecret = (process.env.ARISE_VAULT_KEY ?? '').trim();

  const vaultKey = envVaultSecret
    ? deriveEnvVaultKey(envVaultSecret)
    : deriveVaultKey(passcode, vaultSalt);

  return issueSession(vaultKey);
}

export async function loginOwnerPasscode(
  passcode: string,
): Promise<{ token: string; expiresAt: number } | null> {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();
  const vault = await readVault();

  if (envPasscode) {
    const a = crypto.createHash('sha256').update(passcode).digest();
    const b = crypto.createHash('sha256').update(envPasscode).digest();

    if (!crypto.timingSafeEqual(a, b)) {
      return null;
    }

    const envVaultSecret =
      (process.env.ARISE_VAULT_KEY ?? '').trim() || envPasscode;

    return issueSession(deriveEnvVaultKey(envVaultSecret));
  }

  if (!vault.owner) {
    return null;
  }

  if (!verifyPasscode(passcode, vault.owner.passcodeHash)) {
    return null;
  }

  const envVaultSecret = (process.env.ARISE_VAULT_KEY ?? '').trim();

  const vaultKey = envVaultSecret
    ? deriveEnvVaultKey(envVaultSecret)
    : deriveVaultKey(passcode, vault.owner.vaultSalt);

  return issueSession(vaultKey);
}

function issueSession(vaultKey: Buffer): {
  token: string;
  expiresAt: number;
} {
  pruneExpiredSessions();

  const token = crypto.randomBytes(32).toString('base64url');
  const now = Date.now();
  const expiresAt = now + SESSION_TTL_MS;

  activeSessions.set(token, {
    token,
    createdAt: now,
    expiresAt,
    vaultKey,
  });

  return { token, expiresAt };
}

export async function getProviderOverview() {
  const vault = await readVault();

  const providerList: ProviderId[] = [
    'gemini', 'anthropic', 'openai', 'openrouter', 'kilo', 'ovh', 'aihorde', 'groq', 'sambanova', 'zai', 'vercel',
  ];

  const providers = providerList.map((id) => {
    const record = vault.providers[id];
    const fallback = FALLBACK_UNVERIFIED_MODELS[id];

    return {
      id,
      configured: Boolean(record?.encryptedKey),
      maskedKey: record?.maskedKey ?? null,
      selectedModel: record?.selectedModel ?? fallback[0].id,
      models: record?.discoveredModels?.length
        ? record.discoveredModels
        : fallback,
      verified: record?.verified ?? false,
      lastTestedAt: record?.lastTestedAt ?? null,
      lastStatusMessage: record?.lastStatusMessage ?? null,
      updatedAt: record?.updatedAt ?? null,
    };
  });

  return {
    defaultProvider: vault.defaultProvider,
    featureRouting: vault.featureRouting,
    providers,
  };
}

export async function saveProviderCredential(
  provider: ProviderId,
  apiKey: string,
  vaultKey: Buffer,
  selectedModel?: string,
): Promise<void> {
  await updateVault((vault) => {
    const existing = vault.providers[provider];
    const fallbackModel = FALLBACK_UNVERIFIED_MODELS[provider][0].id;

    vault.providers[provider] = {
      encryptedKey: encryptSecret(apiKey.trim(), vaultKey),
      maskedKey: maskApiKey(apiKey),
      selectedModel:
        selectedModel?.trim() ||
        existing?.selectedModel ||
        fallbackModel,
      discoveredModels: existing?.discoveredModels ?? [],
      verified: false,
      lastTestedAt: null,
      lastStatusMessage: 'Key saved (awaiting verification test)',
      updatedAt: new Date().toISOString(),
    };
  });
}

export async function removeProviderCredential(
  provider: ProviderId,
): Promise<void> {
  await updateVault((vault) => {
    delete vault.providers[provider];
  });
}

export async function updateProviderDiscovery(
  provider: ProviderId,
  models: DiscoveredModel[],
  selectedModel?: string,
): Promise<void> {
  await updateVault((vault) => {
    const existing = vault.providers[provider];

    if (!existing) {
      throw new Error(`No credential stored for ${provider}.`);
    }

    if (models.length === 0) {
      throw new Error('No models were returned by the provider.');
    }

    const currentSelected = selectedModel || existing.selectedModel;
    const stillPresent = models.some(
      (model) => model.id === currentSelected,
    );

    existing.discoveredModels = models;
    existing.selectedModel = stillPresent
      ? currentSelected
      : models[0].id;

    // Keep feature-specific routes on models this provider actually supports.
    // Preserve valid per-feature selections; repair stale fallback model IDs.
    const supportedModelIds = new Set(models.map((model) => model.id));
    const slots: FeatureSlot[] = [
      'coach',
      'meals',
      'assistant',
      'analytics',
    ];

    for (const slot of slots) {
      const route = vault.featureRouting[slot];
      if (
        route.provider === provider &&
        !supportedModelIds.has(route.model)
      ) {
        route.model = existing.selectedModel;
      }
    }

    existing.verified = true;
    existing.lastStatusMessage =
      `Discovered ${models.length} verified models`;
    existing.updatedAt = new Date().toISOString();
  });
}

export async function updateProviderTestStatus(
  provider: ProviderId,
  model: string,
  verified: boolean,
  message: string,
): Promise<void> {
  await updateVault((vault) => {
    const existing = vault.providers[provider];

    if (!existing) {
      throw new Error(`No credential stored for ${provider}.`);
    }

    existing.selectedModel = model;
    existing.verified = verified;
    existing.lastTestedAt = new Date().toISOString();
    existing.lastStatusMessage = message;
    existing.updatedAt = new Date().toISOString();
  });
}

export async function updateVaultRouting(params: {
  defaultProvider?: ProviderId;
  featureRouting?: Partial<Record<FeatureSlot, FeatureRoutingEntry>>;
}): Promise<void> {
  await updateVault((vault) => {
    if (params.defaultProvider) {
      vault.defaultProvider = params.defaultProvider;
    }

    if (params.featureRouting) {
      const slots: FeatureSlot[] = [
        'coach',
        'meals',
        'assistant',
        'analytics',
      ];

      for (const slot of slots) {
        const next = params.featureRouting[slot];

        if (next) {
          vault.featureRouting[slot] = next;
        }
      }
    }
  });
}

export async function resolveFeatureCredentials(
  slot: FeatureSlot,
  vaultKey: Buffer,
  overrideProvider?: ProviderId,
): Promise<{
  provider: ProviderId;
  model: string;
  apiKey: string;
}> {
  const vault = await readVault();
  const route = vault.featureRouting[slot];

  const primaryProvider =
    overrideProvider ?? route?.provider ?? vault.defaultProvider;

  const primaryRecord = vault.providers[primaryProvider];

  if (primaryRecord?.encryptedKey) {
    return {
      provider: primaryProvider,
      model:
        (route?.provider === primaryProvider &&
        primaryRecord.discoveredModels.some((model) => model.id === route.model)
          ? route.model
          : undefined) ||
        primaryRecord.selectedModel ||
        primaryRecord.discoveredModels[0]?.id ||
        FALLBACK_UNVERIFIED_MODELS[primaryProvider][0].id,
      apiKey: decryptSecret(primaryRecord.encryptedKey, vaultKey),
    };
  }

  const fallbackProvider = vault.defaultProvider;
  const fallbackRecord = vault.providers[fallbackProvider];

  if (fallbackRecord?.encryptedKey) {
    return {
      provider: fallbackProvider,
      model:
        fallbackRecord.selectedModel ||
        FALLBACK_UNVERIFIED_MODELS[fallbackProvider][0].id,
      apiKey: decryptSecret(fallbackRecord.encryptedKey, vaultKey),
    };
  }

  throw new Error(
    `No API key is configured for ${primaryProvider}. Add a provider key in the AI Control Center.`,
  );
}

export async function getDecryptedProviderKey(
  provider: ProviderId,
  vaultKey: Buffer,
): Promise<{ apiKey: string; model: string }> {
  const vault = await readVault();
  const record = vault.providers[provider];

  if (!record?.encryptedKey) {
    throw new Error(`No API key stored for ${provider}.`);
  }

  return {
    apiKey: decryptSecret(record.encryptedKey, vaultKey),
    model:
      record.selectedModel ||
      FALLBACK_UNVERIFIED_MODELS[provider][0].id,
  };
}
