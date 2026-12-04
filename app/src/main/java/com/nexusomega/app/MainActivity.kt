package com.nexusomega.app

import android.app.Activity
import android.app.AlertDialog
import android.app.ActivityManager
import android.os.Build
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import java.io.File
import java.security.MessageDigest
import android.os.Bundle
import android.graphics.Color
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private companion object {
        const val BACKEND_BASE_URL = BuildConfig.BACKEND_BASE_URL
        const val PREFS = "nexus_v2_settings"
    }

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var localEngine: LiteRtLocalEngine
    private lateinit var passwordInput: EditText
    private lateinit var prompt: EditText
    private lateinit var protocolInput: EditText
    private lateinit var safeguardsInput: EditText
    private lateinit var modePicker: Spinner
    private lateinit var modelPicker: Spinner
    private lateinit var stylePicker: Spinner
    private lateinit var fallbackToggle: CheckBox
    private lateinit var output: TextView
    private lateinit var status: TextView
    @Volatile private var sessionToken: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localEngine = LiteRtLocalEngine(this)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 24)
            setBackgroundColor(Color.rgb(8, 15, 29))
        }
        fun label(text: String, size: Float, color: Int = Color.WHITE) =
            TextView(this).apply { this.text = text; textSize = size; setTextColor(color) }
        fun edit(hintText: String, value: String = "", lines: Int = 1) =
            EditText(this).apply {
                hint = hintText
                setText(value)
                setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
                minLines = lines; setPadding(16, 12, 16, 12)
                setBackgroundColor(Color.rgb(23, 35, 54))
            }
        fun addGap(dp: Int) {
            layout.addView(Space(this), LinearLayout.LayoutParams(1, dp))
        }

        layout.addView(label("NEXUS OMEGA", 28f))
        layout.addView(label("V2.1  •  HYBRID INTELLIGENCE + LOCAL MODEL CONTROL", 12f, Color.rgb(101,230,210)))
        status = label("Backend: checking...", 13f, Color.LTGRAY)
        layout.addView(status)

        layout.addView(label("ENGINE MODE", 13f, Color.rgb(101,230,210)))
        modePicker = Spinner(this)
        val modes = listOf("AUTO — local first, cloud fallback", "LOCAL ONLY — never send to cloud", "CLOUD ONLY")
        modePicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)
        modePicker.setSelection(prefs.getInt("mode", 0).coerceIn(0, 2))
        layout.addView(modePicker)
        fallbackToggle = CheckBox(this).apply {
            text = "Allow cloud fallback in AUTO mode"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("cloud_fallback", true)
        }
        layout.addView(fallbackToggle)
        layout.addView(label("LOCAL MODEL", 13f, Color.rgb(101,230,210)))
        modelPicker = Spinner(this)
        modelPicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, ModelCatalog.models.map { it.displayName })
        modelPicker.setSelection(ModelCatalog.indexOf(prefs.getString("active_model_id", ModelCatalog.DEFAULT_MODEL_ID)))
        layout.addView(modelPicker)
        layout.addView(label("LOCAL ENGINE STATUS: " + if (localEngine.isReady()) "READY" else "MODEL NOT INSTALLED", 12f, Color.LTGRAY))
        layout.addView(Button(this).apply {
            text = "DOWNLOAD SELECTED LOCAL MODEL"
            setOnClickListener { confirmModelDownload() }
        })
        layout.addView(Button(this).apply {
            text = "VERIFY AND LOAD DOWNLOADED MODEL"
            setOnClickListener { loadLocalModel() }
        })
        layout.addView(Button(this).apply {
            text = "CANCEL MODEL DOWNLOAD"
            setOnClickListener { cancelModelDownload() }
        })
        layout.addView(Button(this).apply {
            text = "RUN DEVICE READINESS CHECK"
            setOnClickListener { runDeviceCheck() }
        })

        addGap(12)
        layout.addView(label("OMEGA RESPONSE STYLE", 16f, Color.rgb(101,230,210)))
        stylePicker = Spinner(this)
        val styles = listOf("ADAPTIVE — choose the best format", "DEEP DIVE — detailed reasoning", "CREATIVE — bold ideas and concepts", "TECHNICAL — precise implementation", "DIRECT — concise answers")
        stylePicker.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, styles)
        stylePicker.setSelection(prefs.getInt("response_style", 0).coerceIn(0, styles.lastIndex))
        layout.addView(stylePicker)

        addGap(8)
        layout.addView(label("ADVANCED CONFIGURATION", 17f, Color.rgb(101,230,210)))
        layout.addView(label("Custom protocols / response preferences", 12f, Color.LTGRAY))
        protocolInput = edit("Example: Be concise, explain assumptions, use step-by-step plans...", prefs.getString("protocol", "") ?: "", 3)
        layout.addView(protocolInput, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        layout.addView(label("Additional app-level safeguards", 12f, Color.LTGRAY))
        safeguardsInput = edit("Example: Ask before suggesting irreversible changes...", prefs.getString("safeguards", "") ?: "", 2)
        layout.addView(safeguardsInput, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        val save = Button(this).apply {
            text = "SAVE V2 CONFIGURATION"
            setOnClickListener {
                prefs.edit()
                    .putInt("mode", modePicker.selectedItemPosition)
                    .putString("active_model_id", selectedModel().id)
                    .putInt("response_style", stylePicker.selectedItemPosition)
                    .putBoolean("cloud_fallback", fallbackToggle.isChecked)
                    .putString("protocol", protocolInput.text.toString().take(2000))
                    .putString("safeguards", safeguardsInput.text.toString().take(2000))
                    .apply()
                Toast.makeText(this@MainActivity, "V2 settings saved on this device", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(save)

        addGap(8)
        passwordInput = edit("NEXUS login password").apply { inputType = 129 }
        layout.addView(passwordInput)
        layout.addView(Button(this).apply { text = "SIGN IN"; setOnClickListener { signIn() } })

        addGap(12)
        layout.addView(label("OMEGA QUICK LAUNCH", 16f, Color.rgb(101,230,210)))
        val quickLaunch = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun quickButton(caption: String, request: String) {
            quickLaunch.addView(Button(this).apply {
                text = caption
                textSize = 10f
                setOnClickListener { prompt.setText(request); prompt.setSelection(prompt.text.length) }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        quickButton("CREATE", "Design and build something original. Give me a practical plan and a first working version.")
        quickButton("ANALYZE", "Analyze this deeply. Identify assumptions, risks, opportunities, and the strongest next move.")
        quickButton("IDEAS", "Give me five unusual, high-value ideas, then develop the strongest one.")
        quickButton("EXPLAIN", "Explain this clearly, step by step, with a concrete example.")
        layout.addView(quickLaunch)
        prompt = edit("Ask OMEGA to research, explain, create, or plan...", lines = 4)
        layout.addView(prompt, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 })
        layout.addView(Button(this).apply { text = "SEND TO OMEGA"; setOnClickListener { send() } })
        output = label("Sign in to use NEXUS OMEGA.", 15f, Color.rgb(220,230,240))
        output.setPadding(16, 16, 16, 16)
        output.setBackgroundColor(Color.rgb(18, 29, 47))
        output.minLines = 5
        layout.addView(output, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 })
        val responseActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        responseActions.addView(Button(this).apply {
            text = "COPY"
            setOnClickListener {
                val answer = output.text.toString()
                if (answer.isNotBlank()) {
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("NEXUS OMEGA response", answer))
                    Toast.makeText(this@MainActivity, "Response copied", Toast.LENGTH_SHORT).show()
                }
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        responseActions.addView(Button(this).apply {
            text = "SHARE"
            setOnClickListener {
                val answer = output.text.toString()
                if (answer.isNotBlank()) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, answer), "Share OMEGA response"))
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        responseActions.addView(Button(this).apply {
            text = "CLEAR"
            setOnClickListener { output.text = "Ready for your next mission."; prompt.text.clear() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        layout.addView(responseActions)
        setContentView(ScrollView(this).apply { addView(layout) })
        testBackend()
    }

    private fun runDeviceCheck() {
        val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val memory = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memory)
        val model = selectedModel()
        val file = modelFile()
        val storage = StatFs(filesDir.absolutePath).availableBytes
        val ramMb = memory.availMem / (1024L * 1024L)
        val storageMb = storage / (1024L * 1024L)
        val ramStatus = if (!memory.lowMemory && memory.availMem >= 900L * 1024L * 1024L) "RAM preflight: PASS" else "RAM preflight: LOW — local model may not load safely"
        val modelStatus = if (file.exists() && file.length() == model.expectedBytes) "Model file: present (${file.length() / (1024L * 1024L)} MB; checksum is checked when loading)" else "Model file: not verified / not installed"
        val details = listOf("Device: ${Build.MANUFACTURER} ${Build.MODEL}", "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", "Available RAM: ${ramMb} MB", "Free app storage volume: ${storageMb} MB", ramStatus, modelStatus, "Your existing model is preserved. A successful RAM check cannot guarantee GPU compatibility.").joinToString("\n")
        AlertDialog.Builder(this).setTitle("NEXUS device readiness").setMessage(details).setPositiveButton("CLOSE", null).show()
    }

    private fun baseUrl() = BACKEND_BASE_URL.trimEnd('/')

    private fun selectedStyleInstruction(): String = when (stylePicker.selectedItemPosition) {
        1 -> "Give a thorough, structured deep dive. Explain key reasoning, assumptions, trade-offs, and practical implications."
        2 -> "Be imaginative and original. Explore unconventional but useful ideas while keeping the result actionable."
        3 -> "Be technically precise. Include architecture, implementation details, edge cases, and examples where useful."
        4 -> "Be direct and concise. Lead with the answer and avoid unnecessary repetition."
        else -> "Adapt the structure and depth to the task. Be clear, useful, and practical."
    }

    private fun modelFile(): File {
        val directory = getExternalFilesDir("models") ?: File(filesDir, "models")
        if (!directory.exists()) directory.mkdirs()
        return File(directory, selectedModel().fileName)
    }

    private fun partialModelFile(): File = File(modelFile().parentFile, modelFile().name + ".download")

    private fun selectedModel(): ModelSpec {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val savedId = prefs.getString("active_model_id", ModelCatalog.DEFAULT_MODEL_ID)
        val index = if (::modelPicker.isInitialized) modelPicker.selectedItemPosition else ModelCatalog.indexOf(savedId)
        return ModelCatalog.models[index.coerceIn(0, ModelCatalog.models.lastIndex)]
    }

    private fun confirmModelDownload() {
        val spec = selectedModel()
        AlertDialog.Builder(this)
            .setTitle("Download on-device AI?")
            .setMessage("This downloads ${spec.displayName} (${spec.expectedBytes / (1024 * 1024)} MB) to private app storage. It is optional and can use mobile data. The file is SHA-256 verified before loading.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Download") { _, _ -> startModelDownload() }
            .show()
    }

    private fun startModelDownload() {
        val spec = selectedModel()
        val target = modelFile()
        val temporary = partialModelFile()
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (target.exists()) {
            output.text = "A model file already exists. Use VERIFY AND LOAD to check it before use."
            loadLocalModel()
            return
        }
        val existingId = prefs.getLong("model_download_id", 0L)
        if (existingId != 0L) {
            val cursor = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(DownloadManager.Query().setFilterById(existingId))
            val state = cursor?.use { if (it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else -1 } ?: -1
            if (state == DownloadManager.STATUS_PENDING || state == DownloadManager.STATUS_RUNNING || state == DownloadManager.STATUS_PAUSED) {
                output.text = "The selected model is already downloading. Check Android's download notification."
                return
            }
            prefs.edit().remove("model_download_id").apply()
            temporary.delete()
        }
        val freeBytes = StatFs(target.parentFile!!.absolutePath).availableBytes
        if (freeBytes < spec.expectedBytes + 100L * 1024L * 1024L) {
            output.text = "Not enough free storage. Free at least ${(spec.expectedBytes + 100L * 1024L * 1024L) / (1024 * 1024)} MB and try again."
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(spec.downloadUrl))
                .setTitle("NEXUS OMEGA local AI model")
                .setDescription("Downloading ${spec.displayName}. Android will show download progress.")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalFilesDir(this, "models", temporary.name)
            val id = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            prefs.edit().putString("active_model_id", spec.id).putLong("model_download_id", id).apply()
            output.text = "Model download started to a temporary file. The installed model is kept untouched until verification passes."
        } catch (_: Exception) {
            output.text = "Could not start model download. Check storage and internet access."
        }
    }
    private fun cancelModelDownload() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val id = prefs.getLong("model_download_id", 0L)
        if (id == 0L) {
            output.text = "No model download is currently tracked."
            return
        }
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(id))
        val state = cursor?.use {
            if (it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else -1
        } ?: -1
        if (state == DownloadManager.STATUS_SUCCESSFUL) {
            output.text = "The model is already downloaded. Use VERIFY AND LOAD DOWNLOADED MODEL."
            return
        }
        if (state == DownloadManager.STATUS_PENDING || state == DownloadManager.STATUS_RUNNING ||
            state == DownloadManager.STATUS_PAUSED) {
            manager.remove(id)
        }
        partialModelFile().delete()
        prefs.edit().remove("model_download_id").apply()
        output.text = "Model download cancelled and any partial file was cleared."
    }

    private fun loadLocalModel() {
        val target = modelFile()
        val temporary = partialModelFile()
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val downloadId = prefs.getLong("model_download_id", 0L)
        val useTemporary = downloadId != 0L && temporary.exists()
        val candidate = if (useTemporary) temporary else target
        if (!candidate.exists()) {
            output.text = "No complete model file found. Download the selected model first."
            return
        }
        if (useTemporary) {
            val cursor = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).query(DownloadManager.Query().setFilterById(downloadId))
            val complete = cursor?.use { it.moveToFirst() && it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL } ?: false
            if (!complete) {
                output.text = "The model download is not complete yet. Wait for Android's notification, then verify again."
                return
            }
        }
        val spec = selectedModel()
        prefs.edit().putString("active_model_id", spec.id).apply()
        output.text = "Verifying model size and SHA-256 before installation..."
        executor.execute {
            if (candidate.length() != spec.expectedBytes) {
                candidate.delete()
                prefs.edit().remove("model_download_id").apply()
                runOnUiThread { output.text = "Model size check failed. The incomplete file was removed; your installed model was not touched." }
                return@execute
            }
            val digest = try { sha256(candidate) } catch (_: Exception) { "" }
            if (!digest.equals(spec.sha256, ignoreCase = true)) {
                candidate.delete()
                prefs.edit().remove("model_download_id").apply()
                runOnUiThread { output.text = "SHA-256 verification failed. The untrusted file was removed; your installed model was not touched." }
                return@execute
            }
            if (useTemporary && !candidate.renameTo(target)) {
                runOnUiThread { output.text = "Verification passed, but the safe install rename failed. Free storage and retry; the verified temporary file remains." }
                return@execute
            }
            prefs.edit().remove("model_download_id").apply()
            val loaded = localEngine.load(target.absolutePath)
            runOnUiThread {
                if (loaded) {
                    status.text = "Local engine: ready • ${spec.displayName}"
                    output.text = "Verified model installed and loaded. LOCAL ONLY and AUTO modes can now use on-device inference."
                } else {
                    status.text = "Local engine: unsupported on this device"
                    output.text = "The model passed integrity checks, but this device could not initialize the GPU engine or a safe CPU fallback. The verified model file is retained."
                }
            }
        }
    }
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun testBackend() {
        executor.execute {
            try {
                val conn = URL(baseUrl() + "/health").openConnection() as HttpURLConnection
                conn.connectTimeout = 7000; conn.readTimeout = 7000
                val code = conn.responseCode
                runOnUiThread { status.text = if (code == 200) "Backend: online" else "Backend: HTTP $code" }
                conn.disconnect()
            } catch (_: Exception) {
                runOnUiThread { status.text = "Backend: configure URL / connection" }
            }
        }
    }

    private fun signIn() {
        val password = passwordInput.text.toString()
        if (password.isBlank()) { Toast.makeText(this, "Enter your password", Toast.LENGTH_SHORT).show(); return }
        status.text = "Signing in..."
        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(baseUrl() + "/api/auth/login").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 10000; readTimeout = 15000
                    doOutput = true; setRequestProperty("Content-Type", "application/json")
                }
                val body = JSONObject().put("password", password).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val json = JSONObject(stream.bufferedReader().use { it.readText() })
                val token = json.optString("token")
                if (code in 200..299 && token.isNotBlank()) {
                    sessionToken = token
                    runOnUiThread {
                        status.text = "Authenticated • session expires in 8 hours"
                        passwordInput.text.clear()
                        output.text = "NEXUS OMEGA V2 is ready. Local model is not installed yet."
                    }
                } else runOnUiThread { status.text = json.optString("error", "Sign-in failed") }
            } catch (_: Exception) {
                runOnUiThread { status.text = "Sign-in connection failed. Check backend URL." }
            } finally { conn?.disconnect() }
        }
    }

    private fun send() {
        val token = sessionToken
        if (token.isNullOrBlank()) { Toast.makeText(this, "Sign in first", Toast.LENGTH_SHORT).show(); return }
        val message = prompt.text.toString().trim()
        if (message.isEmpty()) { Toast.makeText(this, "Enter a request first", Toast.LENGTH_SHORT).show(); return }
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val mode = when (modePicker.selectedItemPosition) {
            1 -> EngineMode.LOCAL_ONLY
            2 -> EngineMode.CLOUD_ONLY
            else -> EngineMode.AUTO
        }
        val fallback = fallbackToggle.isChecked
        val route = EngineRouter.route(mode, fallback)
        val userProtocol = protocolInput.text.toString().trim().take(1400)
        val protocol = (userProtocol + "\nResponse style: " + selectedStyleInstruction()).take(1900)
        val safeguards = safeguardsInput.text.toString().trim().take(2000)
        val localPrompt = buildString {
            if (protocol.isNotBlank()) append("User response preferences: ").append(protocol).append("\n\n")
            if (safeguards.isNotBlank()) append("Additional user safeguards: ").append(safeguards).append("\n\n")
            append(message)
        }
        prefs.edit().putInt("mode", modePicker.selectedItemPosition)
            .putInt("response_style", stylePicker.selectedItemPosition)
            .putString("active_model_id", selectedModel().id)
            .putBoolean("cloud_fallback", fallback)
            .putString("protocol", protocol).putString("safeguards", safeguards).apply()

        output.text = when (mode) {
            EngineMode.LOCAL_ONLY -> "Running local-only request..."
            EngineMode.AUTO -> "Checking local engine..."
            EngineMode.CLOUD_ONLY -> "Using secure cloud engine..."
        }
        executor.execute {
            if (route != EngineRoute.CloudOnly) {
                val localResult = try {
                    if (localEngine.isReady()) localEngine.generate(localPrompt)
                    else LocalInferenceResult.Unavailable("No compatible on-device model is installed yet.")
                } catch (_: Exception) {
                    LocalInferenceResult.Failure("Local inference failed.")
                }
                if (localResult is LocalInferenceResult.Success) {
                    runOnUiThread { output.text = localResult.text }
                    return@execute
                }
                if (route == EngineRoute.LocalOnly) {
                    val reason = when (localResult) {
                        is LocalInferenceResult.Unavailable -> localResult.reason
                        is LocalInferenceResult.Failure -> localResult.reason
                        is LocalInferenceResult.Success -> "Local inference completed."
                    }
                    val routeLabel = if (mode == EngineMode.LOCAL_ONLY) "LOCAL ONLY" else "AUTO (cloud fallback disabled)"
                    runOnUiThread { output.text = "$routeLabel: $reason No prompt was sent to the cloud." }
                    return@execute
                }
                if (!fallback) {
                    runOnUiThread { output.text = "Local engine unavailable. Cloud fallback is disabled; no prompt was sent." }
                    return@execute
                }
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(baseUrl() + "/api/agent").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val body = JSONObject()
                    .put("message", message)
                    .put("protocol", protocol)
                    .put("customSafeguards", safeguards)
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val json = JSONObject(stream.bufferedReader().use { it.readText() })
                val response = if (code in 200..299) json.optString("reply", "No reply") else json.optString("error", "Request failed")
                runOnUiThread {
                    output.text = response
                    if (code == 401) { sessionToken = null; status.text = "Session expired • sign in again" }
                }
            } catch (_: Exception) {
                runOnUiThread { output.text = "Connection error. Check backend URL and internet connection." }
            } finally { conn?.disconnect() }
        }
    }

    override fun onDestroy() {
        sessionToken = null
        executor.execute { localEngine.close() }
        executor.shutdown()
        super.onDestroy()
    }
}
