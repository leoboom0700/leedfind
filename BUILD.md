# Лиды без сайта — Android (Kotlin + Jetpack Compose)

## Сборка APK
Нужны Android Studio (Koala или новее) с JDK 17 и Android SDK 34.

**Android Studio:** File → Open → папка проекта → дождаться Gradle Sync →
Build → Build APK(s). Файл: `app/build/outputs/apk/debug/app-debug.apk`.

**CLI:** в папке проекта один раз `gradle wrapper --gradle-version 8.7`, затем
`./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`).
Тесты: `./gradlew testDebugUnitTest`.

Release-APK надо подписать (Build → Generate Signed Bundle / APK); debug-APK ставится сразу.

## Ключи
Настройки → вставить ключи: Google Places API (New), API Поиска по организациям (Яндекс), 2ГИС Places API.
