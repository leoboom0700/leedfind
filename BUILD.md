# Сборка LeadFinder

## Через GitHub Actions (рекомендуется)

В репозитории должен присутствовать файл `.github/workflows/android.yml`.
Откройте **Actions → Build LeadFinder APK → Run workflow**. После успешного запуска
скачайте artifact `LeadFinder-debug-APK` и распакуйте его. APK находится внутри
под именем `app-debug.apk`.

Workflow использует JDK 17, Android SDK 34 и Gradle 8.7, запускает unit-тесты
и затем выполняет `assembleDebug`.

## Локальная сборка

Нужны Android Studio, JDK 17 и Android SDK 34. Откройте папку проекта в Android
Studio, дождитесь Gradle Sync и выберите **Build → Build APK(s)**.

## API-ключи

Ключи Google Places API, Яндекс и 2ГИС вводятся в настройках приложения.
Не добавляйте реальные ключи в исходный код или публичный GitHub-репозиторий.
