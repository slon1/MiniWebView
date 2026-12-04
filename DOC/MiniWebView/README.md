# MiniWebView (Android)

1. Создайте Android Library-модуль `miniwebview` и скопируйте туда содержимое папки `miniwebview/`
   (в корневой settings.gradle: `include ':miniwebview'`).
2. Соберите: `./gradlew :miniwebview:assembleRelease`.
3. Положите `miniwebview-release.aar` в `Assets/Plugins/Android/`.
4. Зависимости androidx: положите `unity/Dependencies.xml` в `Assets/Editor/` (нужен EDM4U)
   или добавьте их в `mainTemplate.gradle`.
5. Скопируйте `unity/MiniWebView.cs` в проект и вызывайте `MiniWebView.Open("https://site.com")`.

Проверьте на реальном устройстве: регистрацию/логин, слоты (звук, fullscreen), поворот, «Назад».
Если сайту нужны другие домены (платежи, SSO), передайте их вторым аргументом: `Open(url, "pay.example.com,sso.example.com")`.

Внешние приложения. По умолчанию из WebView можно открыть схемы `upi`, `tg`, `whatsapp`, `mailto`, `tel`.
Дополнительную схему задайте до `Open`: `MiniWebView.AllowExternalScheme("myapp")`.
`ClearAllowedExternalSchemes()` убирает добавленные схемы, список по умолчанию остаётся.
`http`, `https`, `intent`, `file`, `content`, `javascript`, `data` через этот метод не добавляются.

`intent://` разбирается через `Intent.parseUri`. Компонент и selector страницы сбрасываются,
добавляется категория `BROWSABLE`. Если приложения нет, используется `browser_fallback_url`,
и только если это `https`: свой домен грузится в WebView, чужой открывается во внешнем браузере.
