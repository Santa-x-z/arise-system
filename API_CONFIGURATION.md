# API Configuration & Owner Security Guide

## 1. Environment Variables (Server-Side Only)
Configure these variables in `.env` (local) or Render's **Environment** settings (see `.env.example` and `RENDER_DEPLOYMENT.md`):
- `NODE_ENV`: Set to `production` in production deployments to serve the compiled `dist/` bundle, enforce HTTPS, and enable HSTS.
- `ARISE_VAULT_DIR`: Directory path where `vault.enc.json` is stored (default: `./.arise-vault`). On Render, set this to a path inside your Persistent Disk mount, such as `/var/data/arise-vault`.
- `ARISE_VAULT_KEY`: Master encryption secret for the AES-256-GCM credential vault. **CRITICAL:** Set this before first Owner setup and **never change it afterward**, or previously encrypted provider keys cannot be decrypted.
- `ARISE_OWNER_PASSCODE`: Optional Owner passcode override. When empty, the first Owner setup in the **AI Control Center** claims and hashes a passcode on the server with `scrypt` and persists it in `vault.enc.json`.
- `ALLOWED_ORIGINS`: Optional comma-separated list of allowed external HTTPS origins for CORS.
- `PORT`: Server port (defaults to `3000`; injected automatically by Render).

## 2. Multi-Provider AI Control Center (Web & Native Android)
ARISE supports:
1. **Google Gemini** (`@google/genai`)
2. **Anthropic Claude** (`/v1/messages`, `/v1/models`)
3. **OpenAI** (`/v1/chat/completions`, `/v1/models`)

### Security Architecture
- **Android APK (`android-studio/`)**: Never bundles AI provider API keys. All AI features (`AI Coach`, `AI Meal Generator`, `AI System Assistant`, `AI Control Center`) communicate over HTTPS (`network_security_config.xml` disables cleartext traffic) with the authenticated Node/Express backend using an in-memory `Bearer` session token.
- **Server Credential Vault**: Passcodes are salted and hashed with `scrypt`; verification uses `crypto.timingSafeEqual`; stored provider API keys are encrypted at rest with AES-256-GCM (`iv` + `authTag` + ciphertext).
- **Workflow**:
  1. Open **AI Control Center** (and set your `https://` server endpoint in Android if self-hosted).
  2. Claim or unlock your Owner passcode (6+ characters).
  3. Add API keys for Gemini, Claude, or OpenAI.
  4. Click **Discover Models** to query live provider model lists (fallback presets are labeled unverified).
  5. Click **Test Connection** to verify round-trip latency and key validity.
  6. Assign the default provider and per-feature routing (`Fitness Coach`, `AI Meal Generator`, `System Assistant`, `Progress Insights`).
