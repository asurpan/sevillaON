# ESTADO_PROYECTO.md — ON AIR SPAIN / GLOBAL

**Última actualización:** 2026-12-22  
**Estado general:** Remediación y re-auditoría integral completadas (`versionCode = 94`, `versionName = "94.Full"`). Código v94 ya integrado y sincronizado en `origin/main` (`d2e257c`). Compilaciones `:androidApp:assembleDebug`, `:androidApp:bundleRelease` (sin firma release real aún) y `:webApp:compileProductionExecutableKotlinJs` exitosas.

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
- **Escudo de Volumen (`MainActivity.kt`)**: `dispatchKeyEvent` reservando `VOLUME_UP`/`VOLUME_DOWN` para `STREAM_MUSIC`.
- **Banner AdMob (`MainActivity.kt`)**: ID de prueba oficial en `BuildConfig.DEBUG` y real en Release.

---

## 2. Últimos cambios quirúrgicos aplicados (2026-12-21)
1. **WebRTC, TURN y Audio Garantizado (`main.kt`, `RadioAudioManager.kt`, `ManosLibres.kt`)**:
   - Eliminados los 5 servidores TURN muertos (`openrelay.metered.ca` → blackhole `192.0.2.1`) y STUNs redundantes; sustituidos por STUNs verificados (`stun.l.google.com:19302`, `stun1.l.google.com:19302`, `stun.cloudflare.com:3478`, `stun.relay.metered.ca:80`) con carga opcional dinámica de TURN desde Firebase RTDB (`/config/iceServers` o `{ meteredUrl: "..." }`, caché 10 min, timeout 1.1s).
   - `window.getStream()` inicializa `initAudio()` antes de devolver stream para evitar llamadas `recvonly`/nulas.
   - Reconexión bidireccional de respaldo a los 12s (`peerFirstSeenMs`) y limpieza automática de llamadas obsoletas al cambiar de ciudad o subtono (estrictamente acotado por ciudad y subtono).
   - Fallback `<audio>` garantizado (`attachRemoteStreamToDsp` + `updateRemotePriorities` + `wakeUpAudioEngine`): solo baja el volumen del elemento `<audio>` a `0.001` cuando WebAudio `ctx.state === 'running'` y el nodo DSP está conectado; en caso contrario reproduce directamente respetando `currentMasterGain` (incluido silencio explícito `0`).
   - Eliminada la condición de carrera `RECORD_AUDIO` + `WebChromeClient` (`isRequestingAudioPermission`, `hasMicrophonePermission()`, `onNativeMicPermissionResult`).
   - Diagnóstico visible en PTT si el permiso de micrófono está denegado y corrección del icono 404 (`favicon.ico` → `logo.png`) en `MediaMetadata`.
2. **Arranque, Loader y PWA (`index.html`, `sw.js`)**:
   - `#app-loader` sincronizado con Compose vía `window.hideAppLoader()` (mensaje informativo a los 4s y seguridad a los 18s).
   - Reemplazado cache-buster `Date.now()` por versión fija `?v=94`.
   - `sw.js` actualizado a `on-air-spain-v6`, precaché de `./skiko.wasm` y limpieza de cachés antiguas en `activate`.
3. **Onboarding, Salas Activas y Radar (`main.kt`, `App.kt`, `RadioDialogs.kt`, `Screens.kt`)**:
   - `initFirebaseListener()` ejecutado desde el arranque para mostrar usuarios reales en `WelcomeScreen`.
   - Corregido el bug del banner radar en `Screens.kt`: `main.kt` ahora conserva usuarios públicos de otras ciudades en `remoteUsersState` manteniendo llamadas WebRTC, chimes y TX/RX estrictamente aislados por ciudad + subtono.
   - Eliminada la cascada automática de popups (Batería / Widget) al entrar por primera vez; añadido botón `"🔋 BATERÍA / SEGUNDO PLANO"` (`RadioDialogType.BATTERY_CHECK`) dentro de `SETTINGS`.
   - Añadidos contadores `"X EN VIVO"` y ordenación de salas activas en `SELECT_CITY`; texto del banner radar generalizado a `"ESTACIONES EN LÍNEA"`.
4. **Limpieza Android y Seguridad (`AndroidManifest.xml`, `MainActivity.kt`, `RadioMeshModule.kt`, `androidApp/build.gradle.kts`)**:
   - Retirados permisos innecesarios de ubicación y Wi-Fi (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`) y todo el código muerto de escáner/auditoría Wi-Fi en `MainActivity.kt`.
   - Protegido `RadioMeshModule.kt` (`discoverPeers` / `stopPeerDiscovery`) con `try/catch (SecurityException)`.
   - Bump a `versionCode = 94` / `versionName = "94.Full"`.

---

## 3. Verificación realizada
- **QRM audible en primera apertura (`2026-12-22`):** `squelch` por defecto cambiado de `0.90f` a `0.25f` (`rfGain = 0.50f`) en `Models.kt` y `RadioPersistence.kt`; `window.setNoiseVolume` ahora se registra antes de `initAudio()` y aplica `currentNoiseTarget` al iniciar/reanudar el `AudioContext` en `RadioAudioManager.kt`.
- **Optimización de assets y drawables Android (`2026-12-22`):**
  - Excluidos 8 archivos no usados/SEO de `copyWebAssets` y eliminadas sus copias en `androidApp/src/main/assets/` (`banner_v2.jpg`, `banner_v3.jpg`, `walkie_chassis.png`, `skikod8.mjs`, `privacy.html`, `robots.txt`, `sitemap.xml`, `google9312739a0adb99dd.html`).
  - Eliminadas 7 imágenes sin referencias de `shared/src/commonMain/composeResources/drawable/` y sus copias en `androidApp/src/main/assets/composeResources/.../drawable/` (`mapa_nacional.png`, `hero_city.png`, `senderismo.webp`, `montana.webp`, `moto.webp`, `ciclismo.webp`, `socorrista.webp`). `6e23e5428398b92da386.wasm` se conserva porque `webApp.js` lo referencia explícitamente.
- `:androidApp:assembleDebug` -> **BUILD SUCCESSFUL** (incluye `:webApp:jsBrowserDevelopmentExecutableDistribution` + `copyWebAssets` con `skiko.wasm`).
- `:androidApp:bundleRelease` -> **BUILD SUCCESSFUL** (`2026-12-22`, `androidApp/build/outputs/bundle/release/androidApp-release.aab`, **`19,04 MB`** frente a `27,90 MB` iniciales; `base/assets` `10,43 MB` frente a `19,28 MB`; ~`14,09 MB` descargables sin `proguard.map` de `4,92 MB`; `minifyReleaseWithR8` y `lintVitalRelease` en verde). **Nota:** al no existir `keystore.properties` ni `androidApp/release.keystore`, este artefacto usa firma `debug` de respaldo y **no** debe subirse sin firmar con la clave de subida de Play Store.
- `:webApp:compileProductionExecutableKotlinJs` -> **BUILD SUCCESSFUL** (`jsBrowserProductionWebpack` se detuvo en local tras >14 min por minificación Terser sobre el bundle Compose JS).
- Auditoría `grep`: 0 referencias restantes en código a `openrelay.metered.ca`, `favicon.ico`, `sendWifiListToJs`, `verifyWifiCredential`, `startWifiSecurityScan`, `tryWifiAuditConnect`, `getWifiVariance` ni permisos `ACCESS_FINE_LOCATION` / `ACCESS_WIFI_STATE` en el manifest/código.
- `privacy.html` actualizado (`2026-12-22`) en inglés y español para reflejar que **NO** se solicitan permisos de GPS ni ubicación precisa (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`), además de limpiar marcadores `**` y comillas invertidas en HTML.
- `studio_analyze_file` en `Models.kt`, `RadioPersistence.kt`, `main.kt`, `RadioAudioManager.kt`, `ManosLibres.kt`, `App.kt`, `RadioDialogs.kt` y `MainActivity.kt`: **0 errores**.

---

## 4. Siguiente paso
- Configurar `keystore.properties` (o variables de entorno `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) y regenerar/firmar el `.aab` Release (`versionCode = 94`) para subirlo a Google Play Console.
- **Opcional recomendado para voz en 4G/CGNAT:** añadir un endpoint/credenciales gratuitas de Metered.ca TURN (20 GB/mes) en Firebase RTDB `/config/iceServers` (`{ "meteredUrl": "https://TU_APP.metered.live/api/v1/turn/credentials?apiKey=..." }`).
- Probar en vivo entre 2 terminales (Android + Web/PWA).
