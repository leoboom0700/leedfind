# LeadFinder

Android-приложение на Kotlin и Jetpack Compose.

## Автоматическая сборка APK через GitHub Actions

1. Загрузите **содержимое** этой папки в корень GitHub-репозитория (рядом должны лежать `app/`, `build.gradle.kts` и `settings.gradle.kts`).
2. Убедитесь, что основная ветка называется `main`.
3. Откройте вкладку **Actions**.
4. Выберите workflow **Build LeadFinder APK** и нажмите **Run workflow**. Также сборка запускается автоматически при push в `main`.
5. Откройте завершённый запуск и скачайте artifact **LeadFinder-debug-APK** внизу страницы.
6. Распакуйте скачанный ZIP. Внутри будет `app-debug.apk`.

Workflow использует JDK 17, Android SDK 34 и Gradle 8.7. Он сначала запускает unit-тесты, затем собирает debug APK.

## Важно

- Этот workflow собирает **debug APK**, который подходит для установки и тестирования. Для публикации в Google Play нужен отдельно подписанный release bundle/APK.
- Не храните API-ключи, пароли, keystore и другие секреты в публичном репозитории. Для CI-секретов используйте **Settings → Secrets and variables → Actions**.
- Сборка в GitHub Actions не гарантирует, что исходный код компилируется: результат проверяется в каждом запуске. Если шаг `Run unit tests` или `Build debug APK` завершится ошибкой, откройте его журнал.
