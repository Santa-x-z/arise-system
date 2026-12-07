import crypto from 'node:crypto';

export interface EncryptedBlob {
  iv: string;
  authTag: string;
  ciphertext: string;
}

export interface ScryptHash {
  salt: string;
  hash: string;
}

export function hashPasscode(passcode: string): ScryptHash {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(passcode, salt, 64).toString('hex');
  return { salt, hash: derived };
}

export function verifyPasscode(passcode: string, stored: ScryptHash): boolean {
  const derived = crypto.scryptSync(passcode, stored.salt, 64);
  const expected = Buffer.from(stored.hash, 'hex');
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

export function deriveVaultKey(secret: string, saltHex: string): Buffer {
  return crypto.scryptSync(secret, saltHex, 32);
}

export function deriveEnvVaultKey(envSecret: string): Buffer {
  return crypto.createHash('sha256').update(envSecret).digest();
}

export function encryptSecret(plaintext: string, key: Buffer): EncryptedBlob {
  if (key.length !== 32) {
    throw new Error('AES-256-GCM requires a 32-byte key.');
  }
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const encrypted = Buffer.concat([cipher.update(plaintext, 'utf8'), cipher.final()]);
  const authTag = cipher.getAuthTag();
  return {
    iv: iv.toString('hex'),
    authTag: authTag.toString('hex'),
    ciphertext: encrypted.toString('hex'),
  };
}

export function decryptSecret(blob: EncryptedBlob, key: Buffer): string {
  if (key.length !== 32) {
    throw new Error('AES-256-GCM requires a 32-byte key.');
  }
  const decipher = crypto.createDecipheriv('aes-256-gcm', key, Buffer.from(blob.iv, 'hex'));
  decipher.setAuthTag(Buffer.from(blob.authTag, 'hex'));
  const decrypted = Buffer.concat([
    decipher.update(Buffer.from(blob.ciphertext, 'hex')),
    decipher.final(),
  ]);
  return decrypted.toString('utf8');
}

export function maskApiKey(key: string): string {
  const trimmed = key.trim();
  if (trimmed.length <= 8) return '••••••••';
  return `${trimmed.slice(0, 4)}••••••${trimmed.slice(-4)}`;
}
