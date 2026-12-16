# Дневник (eu.horus.mes)
WebView-оболочка на Kotlin + интерфейс на HTML/JS (`app/src/main/assets/index.html`).
- Android 12+ (minSdk 31), верхнего предела нет.
- Данные: `filesDir/data/{settings,profile,data}.json` + `raw_*.json` после синхронизации.
- Защита: пароль приложения + отпечаток (BiometricPrompt), автоблокировка через 30 с в фоне.
- Вход: WebView страницы провайдера, сессия сохраняется локально.

## Релиз
1. Положи иконку в `assets/icon.png` (квадрат, лучше 1024x1024).
2. `git tag v1.0.0 && git push --tags`, APK появится в Releases (Actions → build).
3. Постоянная подпись: secrets `KS_B64` (base64 keystore), `KS_PASS`, `KS_ALIAS`. Без них подпись debug-ключом.
