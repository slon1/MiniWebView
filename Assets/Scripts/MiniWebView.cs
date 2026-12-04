using System;
using System.Collections.Generic;
using UnityEngine;

public static class MiniWebView
{
    [Serializable]
    private class HeadersPayload
    {
        public List<string> keys = new List<string>();
        public List<string> values = new List<string>();
    }

    private static readonly Dictionary<string, string> Headers = new Dictionary<string, string>();
    private static readonly HashSet<string> ExternalSchemes = new HashSet<string>();

    /// <summary>
    /// Аналог UniWebView.SetHeaderField. Заголовок уйдёт с первым запросом при следующем Open().
    /// value == null или пустая строка удаляет заголовок.
    /// </summary>
    public static void SetHeaderField(string key, string value)
    {
        if (string.IsNullOrWhiteSpace(key)) return;
        if (string.IsNullOrEmpty(value)) Headers.Remove(key);
        else Headers[key] = value;
    }

    public static void ClearHeaderFields() => Headers.Clear();

    /// <summary>
    /// Добавляет внешнюю схему (upi, tg, ...). Опасные схемы отфильтрует Android-сторона.
    /// </summary>
    public static void AllowExternalScheme(string scheme)
    {
        if (string.IsNullOrWhiteSpace(scheme)) return;
        ExternalSchemes.Add(scheme.Trim().ToLowerInvariant());
    }

    public static void ClearAllowedExternalSchemes() => ExternalSchemes.Clear();

    /// <summary>Открывает сайт в полноэкранном WebView без адресной строки.</summary>
    public static void Open(string url, string extraHosts = "")
    {
#if UNITY_ANDROID && !UNITY_EDITOR
        var payload = new HeadersPayload();
        foreach (var kv in Headers)
        {
            payload.keys.Add(kv.Key);
            payload.values.Add(kv.Value);
        }
        var headersJson = Headers.Count > 0 ? JsonUtility.ToJson(payload) : "";
        var extraSchemes = string.Join(",", ExternalSchemes);

        using (var player = new AndroidJavaClass("com.unity3d.player.UnityPlayer"))
        using (var activity = player.GetStatic<AndroidJavaObject>("currentActivity"))
        using (var launcher = new AndroidJavaClass("com.defaultcompany.miniwebview.WebLauncher"))
        {
            launcher.CallStatic("openFull", activity, url, extraHosts, headersJson, extraSchemes);
        }
#else
        Debug.Log($"[MiniWebView] Open {url}, headers: {Headers.Count}, schemes: {ExternalSchemes.Count} (работает только на Android-устройстве)");
#endif
    }
}
