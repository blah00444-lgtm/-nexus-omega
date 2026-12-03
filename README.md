# NEXUS OMEGA — Cloud Agent (secured starter)

This revision adds a backend login flow and removes the static app token from the APK.

## Important credential handling
- The API key previously pasted into chat is treated as compromised. Revoke/rotate it at its provider before use.
- This backend is currently wired to Google Gemini (`@google/genai`). Only put a newly created Gemini API key in `GEMINI_API_KEY`. The pasted key's provider/type has not been verified and is not inserted.
- The password supplied in chat is weak and should not be reused. Choose a new unique password with at least 12 characters.
- Plaintext passwords and provider keys are intentionally not included in this ZIP.
- Never put provider API keys or passwords in Android source, BuildConfig, or the APK.

## Backend setup (Node.js 20+)
```bash
cd backend
npm install
cp .env.example .env
```
Create a bcrypt password hash:
```bash
npm run hash-password
```
Paste the resulting `APP_LOGIN_PASSWORD_HASH=...` line into `backend/.env`.
Generate a JWT signing secret:
```bash
node -e "console.log(require('crypto').randomBytes(48).toString('hex'))"
```
Put it in `JWT_SECRET`. Add your newly rotated Gemini key to `GEMINI_API_KEY`.
Start:
```bash
npm start
```
Health check: `GET /health`
Login: `POST /api/auth/login` with `{"password":"your-new-password"}`
Agent: `POST /api/agent` with `Authorization: Bearer <short-lived-session-token>` and `{"message":"..."}`.

Deploy behind HTTPS before using it outside a trusted local network. Do not expose the backend directly over plain HTTP to the public internet.

## Android setup
Set only `BACKEND_BASE_URL` in `app/build.gradle.kts` to the deployed HTTPS URL. For same-Wi-Fi testing, use your backend machine's LAN URL only on a trusted network; Android cleartext traffic is disabled, so use HTTPS for production. The app signs in to obtain an 8-hour session token held in memory; it is not persisted in the APK or preferences.

## Security and limitations
- The Gemini key remains server-side.
- Password is checked using bcrypt; sessions are signed JWTs with an 8-hour expiry.
- Login and agent endpoints are rate limited.
- Helmet security headers and bounded JSON request size are enabled.
- This is a single-user starter, not a production identity platform. Add HTTPS hosting, persistent audit controls with secret redaction, monitoring, backups, and a proper user-management system before public deployment.
- Limited autonomy: reasoning, explanation, drafting, and planning only. No device control or external actions.


## NEXUS OMEGA V2 hybrid branch

The active V2 development is isolated on the `nexus-v2-hybrid` branch and in [draft PR #1](https://github.com/blah00444-lgtm/-nexus-omega/pull/1). It does not change the production `main` branch or the live Render service.

V2 adds:
- AUTO, LOCAL ONLY, and CLOUD ONLY engine modes.
- A strict local-only path that never sends prompts to the cloud when no local model is ready.
- An Advanced Configuration panel for user response preferences and additional app-level safeguards.
- A LiteRT-LM adapter and optional Qwen2 0.5B Instruct model download (about 647 MB), stored outside the APK and verified against a pinned SHA-256 checksum before loading.
- GPU-first local initialization with a conservative CPU fallback based on available system memory.

The local model is optional. A 3 GB phone may still reject local inference if the available memory is too low; in that case use CLOUD ONLY or AUTO with cloud fallback enabled. Device-specific performance has not yet been verified.

The V2 branch's backend accepts user preferences but keeps the server's fixed policy in place. Provider-mandated safety restrictions are not disabled by custom app settings.

See [V2 implementation status](docs/V2_IMPLEMENTATION_STATUS.md) for the exact completion and test state.


### V2 build and installation notes
- GitHub Actions run [#31](https://github.com/blah00444-lgtm/-nexus-omega/actions/runs/47103562766) passed the Android routing unit tests and produced a debug APK.
- The CI APK is signed with GitHub's debug key. If your currently installed NEXUS OMEGA was signed with a different key, Android may refuse to install this APK as an update. Do not uninstall the working V1 app just to force the update; use the same signing key for an in-place upgrade.
- The V2 backend changes are not deployed to the live Render service. Until that backend is deployed, existing cloud chat should continue to work, but cloud-side custom protocols and safeguards will not be applied by the old backend. Local-model preferences are applied on-device.
- Build environment used by CI: JDK 17 and Gradle 8.9. Device installation, model download, GPU inference, and memory behavior still need testing on the actual handset.
