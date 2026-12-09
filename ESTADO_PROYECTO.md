# ESTADO_PROYECTO.md — ON AIR SPAIN / GLOBAL

**Última actualización:** 2026-12-10  
**Estado general:** Remediación integral completada y verificada (`versionCode = 93`, `versionName = "93.Full"`). Compilaciones `:androidApp:assembleDebug`, `:webApp:jsBrowserDevelopmentExecutableDistribution` y `:webApp:compileProductionExecutableKotlinJs` exitosas.

---

## 1. Módulos y funcionalidades protegidas / intocables
- **Identidad visual (`shared/src/commonMain/kotlin/com/sagon/on/Theme.kt`)**: Paleta `LuxeColors` (Turquesa/Cyan `#22D3EE`, Verde Esmeralda `#10B981`, fondo `DeepSea` `#020617`) y gradientes intactos.
- **S-Meter Canvas (`Screens.kt`)**: Los 20 LEDs renderizados en un único `Canvas` (`drawRoundRect`) con zona roja en emisión (`TX ROGER` / `TX PORTADORA`).
- **Roger Beep y Cola de Portadora (`RadioAudioManager.kt` / `MainActivity.kt`)**: Tono 1955 Hz (`292ms` + `8ms`) y cola de portadora de `660ms`.
- **Seguridad FCM (`functions/index.js` & `RadioNetworkManager.kt`)**: Despacho exclusivamente vía Cloud Functions usando `/private_inbox` y `/public_mentions` (sin server keys en cliente).
- **Deep Linking en vivo (`MainActivity.kt`)**: `onNewIntent` invoca `window.onDeepLinkParams(...)` sin recargar la WebView.
- **Widget táctico (`RadioWidgetProvider.kt`)**: Diseño Glassmorphism y botón PTT neón cian actualizado desde `onCityChange` y `onChannelChange`.
- **Copy para X / Selector de compartir (`RadioDialogs.kt` / `App.kt`)**: Recorte de debates (`take(87)`) y selector `INVITE` vs `DEBATE`.
- **IA Táctica (`GeminiRadioService.kt`)**: Open-Meteo + RSS Tráfico + Gemini con caché y failover.

---

## 2. Últimos cambios quirúrgicos aplicados
1. **Motor WebRTC y Voz Entrante/Saliente (`ManosLibres.kt`, `RadioAudioManager.kt`, `MainActivity.kt`, `RadioService.kt`)**:
   - Desbloqueo global de audio (`pointerdown`/`touchstart`/`click`/`keydown`) para superar restricciones de autoplay en auto-login.
   - Cadena DSP natural de estudio en RX (`lowpass` Butterworth `6200..4200 Hz` + `highpass` `95..140 Hz` + presencia vocal `2400 Hz` + compresor suave) y TX limpio con `noiseSuppression: true`, `sensorGain = 1.8` y compresor sin saturación.
   - `manosLibres_requestMic()` reinyecta pista al instante con `window.updatePeerSenders()`.
   - Limpieza automática de llamadas WebRTC "zombie" en `setupCallStream` (timeout de 12s sin stream remoto + monitoreo `iceconnectionstatechange` + backoff 5–8s).
   - `updateRemotePriorities()` respeta `blockedUsers`, balancea ganancia RX (`1.35`) y emite `dispatch_rx_voice`.
   - Watchdog TTS de 20s en JS y manejo de `TextToSpeech.ERROR` en `MainActivity.kt` para evitar bloqueos de `isControlSpeaking`.
   - `RadioService.kt` protege `FOREGROUND_SERVICE_TYPE_MICROPHONE` en Android 14+ (fallback a `mediaPlayback` si falta permiso) y `MainActivity.kt` lo promueve al concederse `RECORD_AUDIO`.
2. **Sesiones, Canales, Salas y UI (`main.kt`, `RadioNetworkManager.kt`, `RadioPersistence.kt`, `App.kt`, `Screens.kt`, `Models.kt`, `Components.kt`, `RadioDialogs.kt`)**:
   - `doConnect()` sincroniza `channel` y `subtone`, destruye la sesión PeerJS previa si cambia el indicativo restaurado por hardware y reconecta ante `disconnected`.
   - Eliminado el bloqueo de sala cuando hay conflicto de indicativo (aviso limitado a cada 30s sin vaciar `remoteUsersState`).
   - Mutaciones de `remoteUsersState` / `chatMessagesState` solo cuando cambian; `onBlockUser` conectado a `win.app.blockedUsers`; listeners Firebase `users` sin duplicados.
   - Corregido doble `onStateChange` en botones de cambio de canal de `Screens.kt` y typo `"🇵🇦 PANAMÁ"` en `Models.kt`.
   - Eliminada cascada simultánea de 3 diálogos en `App.kt` y sustituidas alturas fijas de botones por `.defaultMinSize(...).wrapContentHeight()`.
3. **Instalabilidad, Compatibilidad, PWA, AdMob y Backend (`AndroidManifest.xml`, `libs.versions.toml`, `MainActivity.kt`, `manifest.json`, `sw.js`, `index.html`, `Platform.js.kt`, `functions/index.js`)**:
   - Bajado `android-minSdk` a `26` (Android 8.0+).
   - Retirados permisos invasivos/no usados (`TRANSMIT_IR`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `MANAGE_OWN_CALLS`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`) y el servicio `RadioConnectionService` exportado.
   - Caché `LOAD_DEFAULT` en WebView con fallback automático a `file:///android_asset/index.html` si falla la carga remota.
   - Banner AdMob en `MainActivity.kt` con ID oficial de prueba en `BuildConfig.DEBUG` (`ca-app-pub-3940256099942544/6300978111`) y ID real en Release (`ca-app-pub-7866520163126353/3425068246`).
   - Activada instalación PWA (`prefer_related_applications: false`, registro de `sw.js` sin `./version.json` roto, interceptación segura `GET` same-origin) y eliminada la expulsión forzada a Play Store en móvil web (`Platform.js.kt`).
   - Auto-limpieza de `/private_inbox/{targetNick}/{msgId}` tras envío push en `functions/index.js`.

---

## 3. Verificación realizada
- `:androidApp:assembleDebug` -> **BUILD SUCCESSFUL** (ejecuta `:webApp:jsBrowserDevelopmentExecutableDistribution` + `copyWebAssets` + compilación APK Debug).
- `:webApp:compileProductionExecutableKotlinJs` -> **BUILD SUCCESSFUL**.

---

## 4. Siguiente paso
- Probar audio en vivo entre 2 dispositivos (Android + Web/PWA) validando entrada directa a sala, PTT/VOX, cambio de canal/subtono y recepción tras bloqueo de pantalla.
- Desplegar `functions/index.js` a Firebase Functions (`firebase deploy --only functions`) si aplica en el entorno de producción.
