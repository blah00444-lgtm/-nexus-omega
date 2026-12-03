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
