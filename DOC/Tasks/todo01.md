# ТЗ: интеграция MiniWebView в Unity-проект (Android)

## Цель

Добавить в Unity-проект минимальный полноэкранный Android WebView (без адресной строки,
тулбаров, поиска), который открывает один сайт по https. Навигация идёт внутри сайта.
Вызов из C# одной строкой: `MiniWebView.Open("https://site.com")`.

## Входные файлы (приложены)

- miniwebview/src/main/java/com/example/miniwebview/WebActivity.kt
- miniwebview/src/main/java/com/example/miniwebview/WebLauncher.kt
- miniwebview/src/main/AndroidManifest.xml
- miniwebview/build.gradle
- miniwebview/consumer-rules.pro
- unity/MiniWebView.cs
- unity/Dependencies.xml
- README.md

## Что нужно сделать

### 1. Разведка проекта (до любых изменений)

- Определить версию Unity, Scripting Backend, Target/Min API Level.
- Проверить, используются ли Custom Main Gradle Template / Custom Gradle Properties Template
  (Assets/Plugins/Android/*.gradle) и установлен ли External Dependency Manager (EDM4U).
- Проверить, нет ли уже в проекте конфликтующих версий androidx (appcompat, core, activity)
  и какие SDK (Firebase, AppsFlyer, и т.д.) их подтягивают.
- Кратко записать результаты и учесть их ниже.

### 2. Сборка .aar

- Создать ВНЕ папки Assets отдельный gradle-проект, например `AndroidPlugins/MiniWebView/`:
  settings.gradle (include ':miniwebview'), корневой build.gradle с плагинами
  com.android.library и org.jetbrains.kotlin.android, gradle wrapper.
- Версии AGP, Kotlin и Gradle подобрать совместимыми между собой и с JDK 17.
- Скопировать в модуль `miniwebview/` приложенные файлы с сохранением структуры.
- Заменить пакет `com.example.miniwebview` на пакет проекта
  (`com.<company>.miniwebview`) во ВСЕХ местах: namespace в build.gradle, package в .kt,
  путь папок, android:name в манифесте, consumer-rules.pro, строка
  "com.example.miniwebview.WebLauncher" в MiniWebView.cs.
- Собрать `./gradlew :miniwebview:assembleRelease`, результат положить в
  `Assets/Plugins/Android/miniwebview.aar`. Исходники модуля оставить в репозитории
  (вне Assets), добавить в .gitignore папки build/ и .gradle/.
- В настройках импорта .aar в Unity: платформа только Android.

### 3. Зависимости

- Добавить androidx.appcompat:appcompat, androidx.core:core-ktx, androidx.activity:activity-ktx.
- Если в проекте есть EDM4U: положить Dependencies.xml в Assets/Editor/ и выполнить
  Resolve. Если нет: добавить зависимости в mainTemplate.gradle (блок dependencies).
- Если нужны androidx, убедиться, что в gradleTemplate.properties включено
  `android.useAndroidX=true` и `android.enableJetifier=true` (если требуется остальными SDK).
- Не понижать версии, уже используемые проектом; при конфликте выбрать более новую.

### 4. C#-интеграция

- Добавить Assets/Scripts/MiniWebView.cs (в нужную asmdef, если используются).
- Добавить точку вызова: кнопку/метод `OpenSite()`, который вызывает
  `MiniWebView.Open(<URL>)`. URL вынести в ScriptableObject или константу в одном месте.
  URL: <ВСТАВИТЬ HTTPS-АДРЕС САЙТА>.
  Доп. домены (если нужны платёжки, SSO): <ВСТАВИТЬ ИЛИ ОСТАВИТЬ ПУСТЫМ>.
- Учесть: Unity уходит в паузу, пока открыт WebView; поверх WebView нельзя рисовать Unity UI.
  После закрытия (кнопка «Назад») игра возвращается как обычно. Проверить, что аудио,
  таймеры и состояние игры корректно восстанавливаются.

### 5. Манифест и сборка Android

- Манифест из .aar подмешивается автоматически. Проверить merged manifest
  (Temp/gradleOut/.../merged_manifests или через Android Studio): должны быть
  только INTERNET и WebActivity с exported=false. Лишних разрешений быть не должно.
- Если включена минификация (R8/ProGuard), проверить, что WebLauncher не вырезается
  (правило в consumer-rules.pro уже есть; при необходимости продублировать в
  proguard-user.txt).
- minSdk плагина = 24. Если у проекта minSdk ниже, поднять его или сообщить мне.

### 6. Критерии приёмки (проверить сборкой и логом)

- Проект собирается в Android APK/AAB без ошибок и новых предупреждений о дублях классов.
- В Editor вызов не падает, пишет лог (заглушка).
- На устройстве по вызову открывается полноэкранный WebView без UI-элементов браузера.
- Переход на чужой домен: открывается во внешнем браузере, а не внутри WebView.
  http, intent:// и кастомные схемы блокируются.
- Кнопка «Назад»: сначала по истории сайта, затем закрытие Activity и возврат в игру.
- Поворот экрана не перезагружает страницу.
- Клавиатура не перекрывает поля ввода.
- Если сайт открывает fullscreen-видео/игру, она корректно разворачивается и закрывается.
- Подготовить чек-лист ручного тестирования для меня (регистрация, логин, слоты со звуком,
  сворачивание/разворачивание, потеря сети).

## Ограничения (чего НЕ делать)

- Не добавлять удалённую конфигурацию, подмену URL с сервера, условное поведение
  по рекламному ID/стране/устройству, подмену иконки приложения, подмену заголовков
  (X-Requested-With и т.п.), запасные домены. URL задаётся только в клиенте, открывается
  одинаково для всех пользователей.
- Не добавлять JS-интерфейсы (addJavascriptInterface), инъекции JS, отключение кэша.
- Не добавлять геолокацию, камеру, микрофон, push, трекинг-SDK.
- Не игнорировать SSL-ошибки, не разрешать http.
- Не менять логику фильтра доменов без согласования.
- Не трогать несвязанные части проекта.

## Результат работы

1. Список изменённых и добавленных файлов.
2. Итоговые версии: Gradle, AGP, Kotlin, JDK, androidx-библиотек.
3. Результат проверки merged manifest (список разрешений).
4. Команда сборки .aar и инструкция по пересборке.
5. Известные проблемы и риски (конфликты версий, особенности Unity-версии).
