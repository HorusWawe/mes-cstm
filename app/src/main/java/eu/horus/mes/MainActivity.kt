package eu.horus.mes

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.*
import android.widget.EditText
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : FragmentActivity() {
    private val sec by lazy { getSharedPreferences("sec", 0) }
    private var web: WebView? = null
    private var root: FrameLayout? = null
    private var started = false
    private var stoppedAt = 0L

    private val loginLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        web?.evaluateJavascript("window.toast&&toast('Сессия сохранена')", null)
    }

    private fun hash(p: String): String {
        var salt = sec.getString("salt", null)
        if (salt == null) { salt = UUID.randomUUID().toString(); sec.edit().putString("salt", salt).apply() }
        return MessageDigest.getInstance("SHA-256").digest((salt + p).toByteArray()).joinToString("") { "%02x".format(it) }
    }
    private fun bioOk() = BiometricManager.from(this).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    private fun locked() = sec.contains("pin")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val w = web ?: return finish()
                w.evaluateJavascript("(window.hwBack&&hwBack())||false") { if (it != "true") finish() }
            }
        })
        if (locked()) lock() else start()
    }

    override fun onStop() { super.onStop(); stoppedAt = SystemClock.elapsedRealtime() }
    override fun onStart() {
        super.onStart()
        if (started && locked() && SystemClock.elapsedRealtime() - stoppedAt > 30_000) recreate()
    }

    private fun lock() {
        if (sec.getBoolean("bio", false) && bioOk()) {
            val p = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = start()
                override fun onAuthenticationError(c: Int, m: CharSequence) = askPin()
            })
            p.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Дневник").setSubtitle("Разблокировка отпечатком")
                .setNegativeButtonText("Пароль приложения").setAllowedAuthenticators(BIOMETRIC_STRONG).build())
        } else askPin()
    }

    private fun askPin() {
        val e = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; hint = "Пароль" }
        val d = AlertDialog.Builder(this).setTitle("Пароль приложения").setView(e).setCancelable(false)
            .setPositiveButton("Войти", null).setNegativeButton("Выход") { _, _ -> finish() }.create()
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (hash(e.text.toString()) == sec.getString("pin", "")) { d.dismiss(); start() }
                else { e.error = "Неверный пароль"; e.text.clear() }
            }
        }
        d.show()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun start() {
        started = true
        val w = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = r.url.scheme != "file"
            }
            addJavascriptInterface(Bridge(), "Native")
        }
        web = w
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK); addView(w)
            setOnApplyWindowInsetsListener { v, i ->
                val s = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()); v.setPadding(s.left, s.top, s.right, s.bottom); i
            }
        }
        setContentView(root); w.loadUrl("file:///android_asset/index.html")
    }

    private fun dir() = File(filesDir, "data").apply { mkdirs() }
    private fun safe(n: String) = n.replace(Regex("[^A-Za-z0-9._-]"), "_")

    inner class Bridge {
        // Локальная «база»: обычные JSON-файлы в filesDir/data (settings, profile, data, raw_*)
        @JavascriptInterface fun read(n: String): String = File(dir(), safe(n)).takeIf { it.exists() }?.readText() ?: ""
        @JavascriptInterface fun write(n: String, t: String) { File(dir(), safe(n)).writeText(t) }

        @JavascriptInterface fun hasPin() = sec.contains("pin")
        @JavascriptInterface fun setPin(p: String) {
            if (p.isEmpty()) sec.edit().remove("pin").putBoolean("bio", false).apply() else sec.edit().putString("pin", hash(p)).apply()
        }
        @JavascriptInterface fun bioAvailable() = bioOk()
        @JavascriptInterface fun bioOn() = sec.getBoolean("bio", false)
        @JavascriptInterface fun setBio(on: Boolean) { sec.edit().putBoolean("bio", on).apply() }

        @JavascriptInterface fun login(url: String) {
            if (url.startsWith("https://")) runOnUiThread { loginLauncher.launch(Intent(this@MainActivity, LoginActivity::class.java).putExtra("url", url)) }
        }
        @JavascriptInterface fun open(url: String) {
            if (url.startsWith("https://")) runOnUiThread { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
        @JavascriptInterface fun bg(c: String) = runOnUiThread {
            root?.setBackgroundColor(Color.parseColor(c))
            val light = c.lowercase() != "#000000"; val m = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (light) m else 0, m)
        }
        // Запрос к API провайдера с сохранённой сессией. Только на тот же хост, где входили.
        @JavascriptInterface fun sync(id: String, url: String) {
            thread {
                var code = 0; var body = ""
                try {
                    val u = URL(url)
                    if (u.protocol != "https" || u.host != sec.getString("host", "")) throw Exception("Сначала войди через этот же сайт")
                    val c = u.openConnection() as HttpURLConnection
                    c.connectTimeout = 15000; c.readTimeout = 20000
                    val ck = sec.getString("cookie", "") ?: ""
                    if (ck.isNotEmpty()) c.setRequestProperty("Cookie", ck)
                    Regex("aupd_token=([^;]+)").find(ck)?.let { c.setRequestProperty("Authorization", "Bearer " + it.groupValues[1]) }
                    c.setRequestProperty("X-Mes-Subsystem", "familyweb"); c.setRequestProperty("Accept", "application/json")
                    code = c.responseCode
                    body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
                } catch (e: Exception) { body = e.message ?: e.toString() }
                runOnUiThread { web?.evaluateJavascript("window.onNative(${JSONObject.quote(id)},$code,${JSONObject.quote(body)})", null) }
            }
        }
    }
}
