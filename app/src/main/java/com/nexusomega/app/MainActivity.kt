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
    // Replace with your deployed HTTPS backend URL before building.
    // This is a public server address, NOT an API key or password.
    private companion object {
        const val BACKEND_BASE_URL = "https://YOUR_BACKEND_HOST"
    }

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var passwordInput: EditText
    private lateinit var prompt: EditText
    private lateinit var output: TextView
    private lateinit var status: TextView
    @Volatile private var sessionToken: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 24)
            setBackgroundColor(Color.rgb(8, 15, 29))
        }
        fun label(text: String, size: Float, color: Int = Color.WHITE) =
            TextView(this).apply { this.text = text; textSize = size; setTextColor(color) }
        layout.addView(label("NEXUS OMEGA", 28f))
        layout.addView(label("CLOUD INTELLIGENCE  •  CONTROLLED AGENT", 12f, Color.rgb(101,230,210)))
        status = label("Backend: checking...", 13f, Color.LTGRAY)
        layout.addView(status)

        passwordInput = EditText(this).apply {
            hint = "NEXUS login password"
            inputType = 129
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.rgb(23, 35, 54))
        }
        layout.addView(passwordInput, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 18 })
        val login = Button(this).apply {
            text = "SIGN IN"
            setOnClickListener { signIn() }
        }
        layout.addView(login)

        prompt = EditText(this).apply {
            hint = "Ask OMEGA to research, explain, or plan..."
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            minLines = 3; setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.rgb(23, 35, 54))
        }
        layout.addView(prompt, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 20 })
        val ask = Button(this).apply { text = "SEND TO OMEGA"; setOnClickListener { send() } }
        layout.addView(ask)
        output = label("Sign in to use the cloud agent.", 15f, Color.rgb(220,230,240))
        layout.addView(output, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 20 })
        setContentView(layout)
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
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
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
                        output.text = "NEXUS OMEGA is ready."
                    }
                } else {
                    runOnUiThread { status.text = json.optString("error", "Sign-in failed") }
                }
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
        output.text = "OMEGA is thinking..."
        executor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(baseUrl() + "/api/agent").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val body = JSONObject().put("message", message).toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val json = JSONObject(stream.bufferedReader().use { it.readText() })
                val text = if (code in 200..299) json.optString("reply", "No reply") else json.optString("error", "Request failed")
                runOnUiThread {
                    output.text = text
                    if (code == 401) { sessionToken = null; status.text = "Session expired • sign in again" }
                }
            } catch (_: Exception) {
                runOnUiThread { output.text = "Connection error. Check backend URL and internet connection." }
            } finally { conn?.disconnect() }
        }
    }

    override fun onDestroy() { sessionToken = null; executor.shutdown(); super.onDestroy() }
}
