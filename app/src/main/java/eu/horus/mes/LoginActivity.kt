package eu.horus.mes

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.WindowInsets
import android.webkit.CookieManager
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import java.net.URL

/** Страница входа провайдера (Госуслуги / mos.ru). Пароль приложение не видит, сохраняется только сессия. */
class LoginActivity : Activity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val url = intent.getStringExtra("url") ?: return finish()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF000000.toInt()) }
        root.setOnApplyWindowInsetsListener { v, i ->
            val s = i.getInsets(WindowInsets.Type.systemBars()); v.setPadding(s.left, s.top, s.right, s.bottom); i
        }
        val web = WebView(this).apply { settings.javaScriptEnabled = true; settings.domStorageEnabled = true }
        CookieManager.getInstance().setAcceptCookie(true)
        val btn = Button(this).apply {
            text = "Готово, я вошёл"
            setOnClickListener {
                val u = URL(url)
                val ck = CookieManager.getInstance().getCookie(url) ?: ""
                getSharedPreferences("sec", 0).edit().putString("cookie", ck).putString("host", u.host).apply()
                setResult(RESULT_OK); finish()
            }
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f)); root.addView(btn)
        setContentView(root); web.loadUrl(url)
    }
}
