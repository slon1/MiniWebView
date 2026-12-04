using UnityEngine;

[CreateAssetMenu(fileName = "MiniWebViewSettings", menuName = "MiniWebView/Settings")]
public sealed class MiniWebViewSettings : ScriptableObject
{
    [SerializeField] string url = "https://example.com";
    [SerializeField] string extraHosts = "";

    public string Url => url;
    public string ExtraHosts => extraHosts ?? "";
}
