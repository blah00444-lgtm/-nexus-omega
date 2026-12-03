# Security notes
- Keep `.env` private; it is excluded by gitignore.
- Rotate any key pasted into chat or source control.
- Never ship provider credentials or plaintext passwords in an APK.
- Use HTTPS for all non-local connections.
- Use a unique password (12+ characters), bcrypt hash, and random JWT_SECRET.
- Android session tokens are held in memory and expire after 8 hours; APKs are reverse-engineerable, so the backend must still enforce auth and rate limits.
- This starter is single-user and not a substitute for a production identity provider.
- Do not add device-control or high-impact actions without explicit approval and permission checks.
