using UnityEngine;

public sealed class OpenSiteButton : MonoBehaviour
{
    [SerializeField] MiniWebViewSettings settings;

    public void OpenSite()
    {
        if (settings == null)
        {
            Debug.LogError("[MiniWebView] MiniWebViewSettings is not assigned.");
            return;
        }

        MiniWebView.Open(settings.Url, settings.ExtraHosts);
    }

    private void OnApplicationPause(bool pauseStatus)
    {
        Debug.Log($"[MiniWebView] OnApplicationPause {pauseStatus}");
    }
}
