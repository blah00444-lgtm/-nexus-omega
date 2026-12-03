package com.nexusomega.app

import android.app.Activity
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
    private val localEngine: LocalAiEngine = NotInstalledLocalEngine()
    private lateinit var passwordInput: EditText
    private lateinit var prompt: EditText
    private lateinit var protocolInput: EditText
    private lateinit var safeguardsInput: EditText
    private lateinit var modePicker: Spinner
    private lateinit var fallbackToggle: CheckBox
    private lateinit var output: TextView
    private lateinit var status: TextView
    @Volatile private var sessionToken: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        layout.addView(label("V2  •  HYBRID INTELLIGENCE", 12f, Color.rgb(101,230,210)))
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
        layout.addView(label("LOCAL ENGINE STATUS: " + if (localEngine.isReady()) "READY" else "MODEL NOT INSTALLED", 12f, Color.LTGRAY))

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

        prompt = edit("Ask OMEGA to research, explain, or plan...", lines = 3)
        layout.addView(prompt, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 })
        layout.addView(Button(this).apply { text = "SEND TO OMEGA"; setOnClickListener { send() } })
        output = label("Sign in to use NEXUS OMEGA.", 15f, Color.rgb(220,230,240))
        layout.addView(output, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 16 })
        setContentView(ScrollView(this).apply { addView(layout) })
        testBackend()
    }

    private fun baseUrl() = BACKEND_BASE_URL.trimEnd('/')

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
        val protocol = protocolInput.text.toString().trim().take(2000)
        val safeguards = safeguardsInput.text.toString().trim().take(2000)
        prefs.edit().putInt("mode", modePicker.selectedItemPosition)
            .putBoolean("cloud_fallback", fallback)
            .putString("protocol", protocol).putString("safeguards", safeguards).apply()

        output.text = when (mode) {
            EngineMode.LOCAL_ONLY -> "Running local-only request..."
            EngineMode.AUTO -> "Checking local engine..."
            EngineMode.CLOUD_ONLY -> "Using secure cloud engine..."
        }
        executor.execute {
            if (mode != EngineMode.CLOUD_ONLY) {
                val localResult = try {
                    if (localEngine.isReady()) localEngine.generate(message)
                    else LocalInferenceResult.Unavailable("No compatible on-device model is installed yet.")
                } catch (_: Exception) {
                    LocalInferenceResult.Failure("Local inference failed.")
                }
                if (localResult is LocalInferenceResult.Success) {
                    runOnUiThread { output.text = localResult.text }
                    return@execute
                }
                if (mode == EngineMode.LOCAL_ONLY) {
                    val reason = when (localResult) {
                        is LocalInferenceResult.Unavailable -> localResult.reason
                        is LocalInferenceResult.Failure -> localResult.reason
                        is LocalInferenceResult.Success -> "Local inference completed."
                    }
                    runOnUiThread { output.text = "LOCAL ONLY: $reason No prompt was sent to the cloud." }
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
        executor.shutdown()
        super.onDestroy()
    }
}
