# NEXUS OMEGA V2.1 — Model Manager Preparation

## Scope

This work is isolated on `nexus-v2.1-model-manager`, branched from `nexus-v2-hybrid`. It must not be merged into `main` or deployed to the production Render service without explicit approval.

Goals:
- Preserve the currently working Qwen2 0.5B model as a fallback.
- Add a model catalog and model selection UI for verified LiteRT-LM artifacts.
- Download models into app-private storage, verify pinned SHA-256 values, and only then allow loading.
- Keep model selection and active model state persistent across app restarts.
- Keep LOCAL ONLY strict: no network request or cloud fallback.
- Apply editable response preferences to local prompts. Cloud preferences must be handled by a separately reviewed backend change.
- Keep provider-mandated safety boundaries and app security controls intact.

## Candidate model research

### Existing fallback: Qwen2 0.5B Instruct
- Repository: https://huggingface.co/litert-community/Qwen2-0.5B-Instruct
- Artifact: `Qwen2_0.5B_Instruct.litertlm`
- Size: approximately 647 MB
- Runtime: current V2 LiteRT-LM dependency 0.16.1
- Existing pinned SHA-256 remains in the V2 app source.
- Do not delete or overwrite this file during upgrades.

### Candidate: Qwen3 0.6B dynamic INT4
- Repository: https://huggingface.co/litert-community/Qwen3-0.6B
- Artifact: `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm`
- Pinned artifact revision: `2670e142a0d16a1b685be6604e5b4f2b31a826d7`\n- Exact artifact size: 343,490,560 bytes (about 328 MiB)
- Requires LiteRT-LM 0.19.0+ for the current GPU export; the CPU path requires 0.18.0+.
- The artifact uses external weights. Earlier Android LiteRT-LM 0.18.0/0.18.1 builds have a documented crash with external-weight files, so do not attempt to load it with the current 0.16.1 dependency.
- Published benchmark reports roughly 1.9 GB peak RSS on a Pixel 8a and about 2.0 GB on a Galaxy S26 for the current INT4 export under a 2,048-token cache benchmark. This is not a guarantee for this handset; with 3 GB total RAM, this candidate is too risky to enable by default.
- SHA-256 at the pinned artifact revision: `bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0`. Pin the file URL to this revision; never use the moving `main` URL.
- Add a conservative free-memory preflight and a clear warning. Do not auto-select this model.

## Compatibility and safety requirements

- Never trust a model URL supplied by an arbitrary prompt. Catalog entries must be reviewed and pinned in source.
- Verify exact file size and SHA-256 before loading.
- Download to a temporary filename; atomically rename only after successful verification. (Implemented for the current catalog entry.)
- Keep the prior working model if a new model fails download, verification, or initialization.
- Avoid loading two models at once on a 3 GB handset.
- Cap context/output tokens conservatively on low-memory devices. (Adaptive 1,024/2,048 context and 256/512 output limits are implemented.)
- Model files are large; show the download size and warn about mobile data and storage.
- A model being open-weight or locally hosted does not mean it is guaranteed to have no safety behavior. Provide editable tone and response preferences, not a promise of unrestricted output.
- Keep authentication, rate limiting, and approval checks for sensitive actions.

## Implementation sequence

1. Add a typed model catalog with stable IDs, display names, repository/revision, artifact filename, size, SHA-256, and minimum runtime version.
2. Refactor the fixed model path into an active-model preference while retaining the existing model as the default.
3. Add a model picker and download/verify/load/remove actions.
4. Add safe replacement behavior and prevent removal of the currently active model until another model is loaded.
5. Add unit tests for catalog selection, checksum mismatch, partial downloads, and fallback preservation.
6. Upgrade LiteRT-LM only after CI confirms the dependency and existing model still load.
7. Build a debug APK and run device validation before presenting it as install-ready.

## V2.1 implementation progress

- Added `ModelCatalog.kt` with typed, pinned metadata for the existing Qwen2 fallback.
- Added catalog integrity/fallback unit tests.
- Added a local-model selector UI and wired download size, URL, filename, and SHA-256 checks to catalog metadata.
- Model downloads now go to a separate `.download` file; only a complete file with the expected size and SHA-256 is renamed into the installed model path. Failed or partial downloads leave the installed model untouched.
- Persisted the selected model ID in app preferences.
- Added selectable response styles (adaptive, deep dive, creative, technical, direct), quick-launch prompt starters, and response copy/share/clear actions.
- Added a device readiness panel reporting available RAM, free storage, Android version, and local model file state; it explicitly warns that a RAM pass does not guarantee GPU compatibility.
- Local inference now reduces context/output limits when available RAM is below 1.4 GB, and closes failed GPU/CPU engine candidates before returning, reducing avoidable memory pressure.
- Bumped the development APK to versionCode 4 / versionName 0.4.0-v2.1 so it can update V2 without package-version downgrade conflicts, and renamed the CI artifact.
- Extended the Android CI workflow branch filters to include `nexus-v2.1-model-manager`.
- The catalog intentionally contains only Qwen2. Qwen3 now has a pinned artifact revision and digest in the research notes, but is deliberately not enabled because it requires a newer runtime and its measured memory footprint is risky on a 3 GB handset. The UI is therefore a foundation, not yet a multi-model catalog.

## Not yet validated

- Qwen3 0.6B INT4 load/inference on the user's 3 GB handset.
- LiteRT-LM 0.19.0 Android compatibility with the project's existing GPU/CPU initialization code.
- Qwen3 0.6B INT4 load/inference and memory behavior on the user's 3 GB handset.
- Actual model quality/performance compared with the currently installed Qwen2 model.
