import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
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

export function getVaultDir(): string {
  const configured = (process.env.ARISE_VAULT_DIR ?? '').trim();
  return configured ? path.resolve(configured) : path.resolve(process.cwd(), '.arise-vault');
}

export function getVaultFilePath(): string {
  return path.join(getVaultDir(), 'vault.enc.json');
}

export function isPersistentVaultDirConfigured(): boolean {
  return Boolean((process.env.ARISE_VAULT_DIR ?? '').trim());
}

export function checkVaultHealth(): {
  vaultReady: boolean;
  persistentVaultConfigured: boolean;
  vaultKeyConfigured: boolean;
  ownerPasscodeConfigured: boolean;
} {
  const vaultDir = getVaultDir();
  const vaultFile = getVaultFilePath();
  let vaultReady = false;
  try {
    fs.mkdirSync(vaultDir, { recursive: true, mode: 0o700 });
    fs.accessSync(vaultDir, fs.constants.R_OK | fs.constants.W_OK);
    if (fs.existsSync(vaultFile)) {
      fs.accessSync(vaultFile, fs.constants.R_OK | fs.constants.W_OK);
    }
    vaultReady = true;
  } catch {
    vaultReady = false;
  }

  return {
    vaultReady,
    persistentVaultConfigured: isPersistentVaultDirConfigured(),
    vaultKeyConfigured: Boolean((process.env.ARISE_VAULT_KEY ?? '').trim()),
    ownerPasscodeConfigured: Boolean((process.env.ARISE_OWNER_PASSCODE ?? '').trim()),
  };
}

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

function readVaultFile(): PersistedVaultData {
  const vaultFile = getVaultFilePath();
  if (!fs.existsSync(vaultFile)) {
    return structuredClone(DEFAULT_VAULT);
  }
  const raw = fs.readFileSync(vaultFile, 'utf8');
  if (!raw.trim()) {
    return structuredClone(DEFAULT_VAULT);
  }
  const parsed = JSON.parse(raw) as Partial<PersistedVaultData>;
  return {
    owner: parsed.owner ?? null,
    providers: parsed.providers ?? {},
    defaultProvider: parsed.defaultProvider ?? 'gemini',
    featureRouting: {
      coach: parsed.featureRouting?.coach ?? DEFAULT_VAULT.featureRouting.coach,
      meals: parsed.featureRouting?.meals ?? DEFAULT_VAULT.featureRouting.meals,
      assistant: parsed.featureRouting?.assistant ?? DEFAULT_VAULT.featureRouting.assistant,
      analytics: parsed.featureRouting?.analytics ?? DEFAULT_VAULT.featureRouting.analytics,
    },
  };
}

function writeVaultFile(data: PersistedVaultData): void {
  const vaultDir = getVaultDir();
  const vaultFile = getVaultFilePath();
  const tempFile = path.join(vaultDir, `.vault.tmp.${process.pid}.${crypto.randomBytes(6).toString('hex')}.json`);
  fs.mkdirSync(vaultDir, { recursive: true, mode: 0o700 });
  fs.writeFileSync(tempFile, JSON.stringify(data, null, 2), { mode: 0o600 });
  fs.renameSync(tempFile, vaultFile);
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
  if (!session) return null;
  if (session.expiresAt <= Date.now()) {
    activeSessions.delete(token);
    return null;
  }
  return session;
}

export function revokeSession(token: string): void {
  activeSessions.delete(token);
}

export function getOwnerStatus(token?: string) {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();
  const vault = readVaultFile();
  const session = getSession(token);
  const setupRequired = !envPasscode && !vault.owner;
  const configuredProviders = (Object.keys(vault.providers) as ProviderId[]).filter(
    (p) => Boolean(vault.providers[p]?.encryptedKey),
  );
  return {
    setupRequired,
    envControlled: Boolean(envPasscode),
    authenticated: Boolean(session),
    expiresAt: session?.expiresAt ?? null,
    configuredProviders,
  };
}

export function setupOwnerPasscode(passcode: string): { token: string; expiresAt: number } {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();
  if (envPasscode) {
    throw new Error('Owner passcode is managed by server environment configuration.');
  }
  const vault = readVaultFile();
  if (vault.owner) {
    throw new Error('Owner passcode has already been claimed.');
  }
  const vaultSalt = crypto.randomBytes(16).toString('hex');
  vault.owner = {
    passcodeHash: hashPasscode(passcode),
    vaultSalt,
    claimedAt: new Date().toISOString(),
  };
  writeVaultFile(vault);

  const envVaultSecret = (process.env.ARISE_VAULT_KEY ?? '').trim();
  const vaultKey = envVaultSecret
    ? deriveEnvVaultKey(envVaultSecret)
    : deriveVaultKey(passcode, vaultSalt);

  return issueSession(vaultKey);
}

export function loginOwnerPasscode(passcode: string): { token: string; expiresAt: number } | null {
  const envPasscode = (process.env.ARISE_OWNER_PASSCODE ?? '').trim();
  const vault = readVaultFile();

  if (envPasscode) {
    const a = crypto.createHash('sha256').update(passcode).digest();
    const b = crypto.createHash('sha256').update(envPasscode).digest();
    if (!crypto.timingSafeEqual(a, b)) {
      return null;
    }
    const envVaultSecret = (process.env.ARISE_VAULT_KEY ?? '').trim() || envPasscode;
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

function issueSession(vaultKey: Buffer): { token: string; expiresAt: number } {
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

export function getProviderOverview() {
  const vault = readVaultFile();
  const providerList: ProviderId[] = ['gemini', 'anthropic', 'openai'];

  const providers = providerList.map((id) => {
    const rec = vault.providers[id];
    const fallback = FALLBACK_UNVERIFIED_MODELS[id];
    return {
      id,
      configured: Boolean(rec?.encryptedKey),
      maskedKey: rec?.maskedKey ?? null,
      selectedModel: rec?.selectedModel ?? fallback[0].id,
      models: rec?.discoveredModels?.length ? rec.discoveredModels : fallback,
      verified: rec?.verified ?? false,
      lastTestedAt: rec?.lastTestedAt ?? null,
      lastStatusMessage: rec?.lastStatusMessage ?? null,
      updatedAt: rec?.updatedAt ?? null,
    };
  });

  return {
    defaultProvider: vault.defaultProvider,
    featureRouting: vault.featureRouting,
    providers,
  };
}

export function saveProviderCredential(
  provider: ProviderId,
  apiKey: string,
  vaultKey: Buffer,
  selectedModel?: string,
): void {
  const vault = readVaultFile();
  const existing = vault.providers[provider];
  const fallbackModel = FALLBACK_UNVERIFIED_MODELS[provider][0].id;
  vault.providers[provider] = {
    encryptedKey: encryptSecret(apiKey.trim(), vaultKey),
    maskedKey: maskApiKey(apiKey),
    selectedModel: selectedModel?.trim() || existing?.selectedModel || fallbackModel,
    discoveredModels: existing?.discoveredModels ?? [],
    verified: false,
    lastTestedAt: null,
    lastStatusMessage: 'Key saved (awaiting verification test)',
    updatedAt: new Date().toISOString(),
  };
  writeVaultFile(vault);
}

export function removeProviderCredential(provider: ProviderId): void {
  const vault = readVaultFile();
  delete vault.providers[provider];
  writeVaultFile(vault);
}

export function updateProviderDiscovery(
  provider: ProviderId,
  models: DiscoveredModel[],
  selectedModel?: string,
): void {
  const vault = readVaultFile();
  const existing = vault.providers[provider];
  if (!existing) {
    throw new Error(`No credential stored for ${provider}.`);
  }
  const currentSelected = selectedModel || existing.selectedModel;
  const stillPresent = models.some((m) => m.id === currentSelected);
  existing.discoveredModels = models;
  existing.selectedModel = stillPresent ? currentSelected : models[0].id;
  existing.verified = true;
  existing.lastStatusMessage = `Discovered ${models.length} verified models`;
  existing.updatedAt = new Date().toISOString();
  writeVaultFile(vault);
}

export function updateProviderTestStatus(
  provider: ProviderId,
  model: string,
  verified: boolean,
  message: string,
): void {
  const vault = readVaultFile();
  const existing = vault.providers[provider];
  if (!existing) {
    throw new Error(`No credential stored for ${provider}.`);
  }
  existing.selectedModel = model;
  existing.verified = verified;
  existing.lastTestedAt = new Date().toISOString();
  existing.lastStatusMessage = message;
  existing.updatedAt = new Date().toISOString();
  writeVaultFile(vault);
}

export function updateVaultRouting(params: {
  defaultProvider?: ProviderId;
  featureRouting?: Partial<Record<FeatureSlot, FeatureRoutingEntry>>;
}): void {
  const vault = readVaultFile();
  if (params.defaultProvider) {
    vault.defaultProvider = params.defaultProvider;
  }
  if (params.featureRouting) {
    for (const slot of ['coach', 'meals', 'assistant', 'analytics'] as FeatureSlot[]) {
      const next = params.featureRouting[slot];
      if (next) {
        vault.featureRouting[slot] = next;
      }
    }
  }
  writeVaultFile(vault);
}

export function resolveFeatureCredentials(
  slot: FeatureSlot,
  vaultKey: Buffer,
  overrideProvider?: ProviderId,
): { provider: ProviderId; model: string; apiKey: string } {
  const vault = readVaultFile();
  const route = vault.featureRouting[slot];
  const primaryProvider = overrideProvider ?? route?.provider ?? vault.defaultProvider;

  const primaryRecord = vault.providers[primaryProvider];
  if (primaryRecord?.encryptedKey) {
    return {
      provider: primaryProvider,
      model: primaryRecord.selectedModel || route?.model || FALLBACK_UNVERIFIED_MODELS[primaryProvider][0].id,
      apiKey: decryptSecret(primaryRecord.encryptedKey, vaultKey),
    };
  }

  const fallbackProvider = vault.defaultProvider;
  const fallbackRecord = vault.providers[fallbackProvider];
  if (fallbackRecord?.encryptedKey) {
    return {
      provider: fallbackProvider,
      model: fallbackRecord.selectedModel || FALLBACK_UNVERIFIED_MODELS[fallbackProvider][0].id,
      apiKey: decryptSecret(fallbackRecord.encryptedKey, vaultKey),
    };
  }

  throw new Error(`No API key is configured for ${primaryProvider}. Add a provider key in the AI Control Center.`);
}

export function getDecryptedProviderKey(provider: ProviderId, vaultKey: Buffer): { apiKey: string; model: string } {
  const vault = readVaultFile();
  const record = vault.providers[provider];
  if (!record?.encryptedKey) {
    throw new Error(`No API key stored for ${provider}.`);
  }
  return {
    apiKey: decryptSecret(record.encryptedKey, vaultKey),
    model: record.selectedModel || FALLBACK_UNVERIFIED_MODELS[provider][0].id,
  };
}
