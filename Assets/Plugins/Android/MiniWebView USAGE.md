# MiniWebView: использование в другом Unity-проекте

Полноэкранный Android WebView без адресной строки и кнопок. Открывает один сайт по https,
навигация https остаётся внутри WebView, без адресной строки внешнего браузера.
Только Android. В Editor и на других платформах вызов пишет лог и ничего не открывает.

## Что копировать

```
Assets/Plugins/Android/
├── miniwebview.aar
├── miniwebview.aar.meta
├── MiniWebViewDependencies.androidlib/   (папка целиком: build.gradle, AndroidManifest.xml)
└── MiniWebViewDependencies.androidlib.meta

Assets/Scripts/
└── MiniWebView.cs                        (обязательно)
    MiniWebViewSettings.cs                (по желанию: ScriptableObject с URL)
    OpenSiteButton.cs                     (по желанию: готовая кнопка)
```

Копируйте вместе с `.meta`-файлами, иначе Unity сбросит настройки импорта плагина
(`.aar` должен быть включён только для Android).

## Требования

- Unity 2022.3+ или Unity 6 (проверено на Unity 6). Нужны новые Gradle-свойства `unity.*`,
  которые читает `androidlib`.
- Android SDK Platform 36 (в `.aar` стоит `minCompileSdk=36`). Если нет, установите через
  Unity Hub или SDK Manager. Либо пересоберите плагин с `compileSdk 35`.
- Min API Level проекта не ниже 24.
- Scripting Backend любой (Mono и IL2CPP).
- Кастомные Gradle-шаблоны не нужны. Зависимости androidx подтягивает `androidlib`.
  Если в проекте есть другие версии androidx, Gradle возьмёт более новую.

## Использование

```csharp
MiniWebView.SetHeaderField("Authorization", "Bearer abc"); // по желанию
MiniWebView.Open("https://site.com");
// с дополнительными разрешёнными доменами (платёжки, SSO):
MiniWebView.Open("https://site.com", "pay.example.com,sso.example.com");

// дополнительные внешние схемы (список по умолчанию уже содержит upi, tg, whatsapp, mailto, tel)
MiniWebView.AllowExternalScheme("myapp");
MiniWebView.ClearAllowedExternalSchemes();
```

Или готовая кнопка: создайте ассет `Create → MiniWebView → Settings`, задайте URL,
повесьте `OpenSiteButton` на Button и укажите ассет в поле `settings`.

## Поведение

- Принимается только `https`. Переходы https остаются в WebView, в том числе на другой хост. iframe других доменов (игры) не фильтруются. `http` не открывается.
- Схемы `upi`, `tg`, `whatsapp`, `mailto`, `tel` открывают внешнее приложение, если оно установлено. Иначе ничего не происходит.
- `intent://` на `https` грузится в WebView. Остальные intent запускают приложение без явного component/selector. Если приложения нет, `browser_fallback_url` с `https` тоже грузится в WebView.
- `http`, `file`, `javascript`, `data` и прочие схемы блокируются. В debug-сборке это пишется в logcat с тегом `MiniWebView` (`blocked|external|intent: scheme://host`, без query). В релизе этих логов нет, отладка WebView выключена.
- «Назад»: закрывает fullscreen, затем идёт по истории сайта, затем закрывает окно.
- Заголовки (`SetHeaderField`) уходят только с первым запросом страницы. Это ограничение
  Android WebView. `value = null` удаляет заголовок, `ClearHeaderFields()` очищает все.
- Пока открыт WebView, Unity на паузе. Unity UI поверх него показать нельзя.
- Cookies и DOM storage сохраняются между запусками.

## Если нужен другой пакет или правки

Исходники Kotlin и Gradle-проект лежат в `AndroidPlugins/MiniWebView/`. Сборка: `./gradlew :miniwebview:assembleRelease`, результат `miniwebview/build/outputs/aar/miniwebview-release.aar` копируется в `Assets/Plugins/Android/` под именем `miniwebview.aar`. При смене пакета обновите строку `com.defaultcompany.miniwebview.WebLauncher` в `MiniWebView.cs`.

## Частые проблемы

| Симптом                                      | Причина и решение                                                       |
| -------------------------------------------- | ----------------------------------------------------------------------- |
| Ошибка «requires compile against version 36» | Установите Android SDK Platform 36                                      |
| `ClassNotFoundException WebLauncher`         | `.aar` выключен для Android в Inspector или не скопирован `.meta`       |
| `unity.compileSdkVersion` not found          | Слишком старая Unity, обновите до 2022.3+                               |
| Конфликт `minSdkVersion`                     | У проекта Min API ниже 24, поднимите                                    |
| Белая заглушка при обрыве сети               | Это стандартная страница WebView, своя не реализована                   |
| Не работает вход через Google/Facebook       | Они блокируют встроенные WebView, открывайте этот шаг через Custom Tabs |
