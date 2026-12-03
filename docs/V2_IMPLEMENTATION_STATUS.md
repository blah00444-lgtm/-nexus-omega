# NEXUS OMEGA V2 — implementation status

Branch: `nexus-v2-hybrid`

## Implemented in this branch
- Added a Kotlin engine contract and explicit AUTO, LOCAL_ONLY, and CLOUD_ONLY routing policy.
- Added a LiteRT-LM adapter with GPU-first initialization and a guarded CPU fallback when Android reports enough free memory.
- Added optional model download to app-specific storage, a pinned upstream revision, exact file-size and SHA-256 verification, a manual load step, and an in-app cancel control; Android DownloadManager handles transfer progress/retries.
- Selected the 0.5B Qwen2 Instruct LiteRT-LM artifact (647,377,840 bytes); it is optional and is not bundled in the APK. The model's Apache-2.0 license and upstream checksum were checked.
- The device-specific runtime remains unverified; GPU support and memory behavior must be tested on the actual 3 GB handset.
- Added an Advanced Configuration panel for user-defined response protocols and additional app-level safeguards.
- Added persistent on-device preferences for engine mode, fallback preference, protocols, and safeguards.
- Added backend support for the optional protocol and customSafeguards request fields, with length limits. These preferences are subordinate to the server's fixed system policy.
- Enforced local-only behavior: if the local model is unavailable, the request is stopped and is not sent to the cloud.
- AUTO mode tries local inference first when a local engine is ready; cloud fallback occurs only when the user enables it.
- CLOUD_ONLY mode routes directly to the authenticated cloud endpoint.
- Added unit tests for the four routing-policy cases.
- Configured the V2 Android app to use the existing Render HTTPS gateway. No provider key or JWT secret is embedded in the APK.

## Not yet implemented / verified
- LiteRT-LM integration and model download code are committed, but actual compilation and inference on the target phone have not been verified.
- No Android APK has been built or installed from this branch yet.
- Unit tests have been added. GitHub Actions now downloads the source archive (the repository uses SHA-256 Git objects, which made normal git checkout fail) and runs the Gradle tests/APK build; check the latest workflow result.
- The backend changes are on this branch only and have not been deployed to Render. The existing production service and V1 app remain unchanged.
- The current provider's mandatory safety restrictions cannot be disabled by these settings. Custom protocols and app-level safeguards can be configured, but they cannot override provider/system requirements.

## Next engineering steps
1. Verify the Android build and execute routing tests; resolve any compile errors.
2. Test model download, hash validation, initialization, and local inference on the target phone.
3. Check whether GPU initialization works and whether the guarded CPU fallback is safe under real memory pressure.
4. Test offline behavior and AUTO fallback.
5. Review and approve backend deployment separately; do not merge or deploy automatically.
