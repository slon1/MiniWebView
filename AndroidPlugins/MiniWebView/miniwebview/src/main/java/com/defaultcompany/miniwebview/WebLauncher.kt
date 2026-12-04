package com.defaultcompany.miniwebview

import android.app.Activity
import android.content.Intent

/** Точка входа для Unity: вызывается через AndroidJavaClass.CallStatic. */
object WebLauncher {

    internal const val EXTRA_URL = "url"
    internal const val EXTRA_EXTRA_HOSTS = "extra_hosts"
    internal const val EXTRA_HEADERS = "headers_json"

    /** Открывает url в полноэкранном WebView. Разрешён только домен самого url (и его поддомены). */
    @JvmStatic
    fun open(activity: Activity, url: String) = openWithHosts(activity, url, "")

    /** extraHosts: дополнительные разрешённые домены через запятую (платёжки, SSO и т.п.). */
    @JvmStatic
    fun openWithHosts(activity: Activity, url: String, extraHosts: String) =
        openWithHeaders(activity, url, extraHosts, "")

    /**
     * headersJson: {"keys":["X-Foo"],"values":["bar"]} - HTTP-заголовки для первого запроса страницы.
     */
    @JvmStatic
    fun openWithHeaders(activity: Activity, url: String, extraHosts: String, headersJson: String) {
        activity.startActivity(
            Intent(activity, WebActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_EXTRA_HOSTS, extraHosts)
                .putExtra(EXTRA_HEADERS, headersJson)
        )
    }
}
