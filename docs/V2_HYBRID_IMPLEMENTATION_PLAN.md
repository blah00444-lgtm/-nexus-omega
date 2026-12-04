# NEXUS OMEGA V2 — Hybrid AI implementation plan

## Goals
Keep the existing authenticated Gemini cloud path working while adding an optional on-device model. The Android app chooses a local engine only when it is installed, loaded, and has enough available memory; otherwise it uses the existing cloud endpoint.

## Device target
Initial target device class: Android phone with 3 GB RAM and 32 GB storage.
- Treat local inference as optional and best-effort. Android, the UI, and background services need memory too.
- Do not bundle model weights in the APK. Download a small, quantized model only after the user opts in, and store it in app-private storage.
- Default to cloud for complex tasks and whenever local model initialization or inference fails.
- Provide a visible Local / Cloud status and a setting to disable local inference.

## Runtime choice
Evaluate Google's LiteRT-LM Android runtime and its supported pre-converted model catalog before selecting a model. Confirm Android ABI, minimum OS, runtime artifact availability, model license, quantization, and actual peak RAM on a 3 GB device. Do not assume a generic GGUF model can be loaded by LiteRT-LM without conversion.

## Routing contract
1. If local inference is enabled, model files are present, and the runtime reports ready, attempt local inference for short, low-complexity prompts.
2. If local inference is unavailable, times out, returns an error, or is unsuitable for the task, call the existing authenticated POST /api/agent endpoint.
3. Cloud remains the reliable path; no cloud credentials are placed in the APK.
4. Never silently send a prompt to cloud when the user has selected local-only mode. Show a clear unavailable/offline message instead.
5. Keep the current 8-hour JWT session flow, backend rate limits, HTTPS-only networking, and server-side provider key.

## Security and privacy
- Keep passwords, JWT signing secrets, and provider keys out of Android source and model files.
- Store downloaded model files in app-private storage; verify the model manifest/checksum before loading.
- Explain that prompts sent to cloud leave the device; local-only mode must not invoke the cloud endpoint.
- Do not claim unrestricted behavior. Model behavior remains subject to the model license, applicable law, and safety design.

## Phased implementation
- Phase 1: Add this architecture plan on a separate branch; preserve main and the live Render deployment.
- Phase 2: Add an engine interface and routing policy with a mock local engine; test cloud fallback and local-only behavior.
- Phase 3: Integrate the verified LiteRT-LM Android runtime and one small supported quantized model; model download is opt-in and separate from APK installation.
- Phase 4: Test cold start, peak memory, thermal behavior, battery use, offline mode, and fallback on the target 3 GB device.
- Phase 5: Produce a signed/debug APK and a user-facing setup guide. Merge/deploy only after the user reviews and approves.

## Acceptance criteria
- Existing cloud sign-in and chat continue to work unchanged.
- Local mode works with network disabled after the model is downloaded.
- Local-only mode never sends prompts to cloud.
- Auto mode falls back to cloud only when the user has enabled cloud fallback.
- Missing/corrupt model files do not crash the app.
- Model download can be cancelled and resumed safely.
- The app remains usable under memory pressure; if not, local inference is disabled automatically with a clear message.
