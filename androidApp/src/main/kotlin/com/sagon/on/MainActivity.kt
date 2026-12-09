package com.sagon.on

/**
 * 🔒 HARD-LOCK: PROTECTED CORE - PUENTE NATIVO ANDROID
 * ESTADO: SELLADO TOTAL - PROHIBIDA MODIFICACIÓN SIN PERMISO NIVEL 0
 * 
 * Gestiona el Ciclo de Vida, Permisos Críticos y Bridge con el motor RadioCore.
 * Blindado contra fallos de seguridad y regresiones en la gestión de audio nativo.
 * 
 * NOTA DE DISEÑO (OBLIGATORIA): 
 * - Las teclas VOLUME_UP/DOWN NO deben usarse para PTT (deben controlar volumen).
 * - El PTT externo se limita a HEADSETHOOK y MEDIA_PLAY_PAUSE.
 */

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.util.Log
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.webkit.*
import android.view.KeyEvent
import android.net.wifi.WifiManager
import android.net.wifi.ScanResult
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.AudioFormat
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiNetworkSpecifier
import android.hardware.Sensor
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

import android.speech.tts.TextToSpeech
import java.util.Locale


class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isTtsFailed = false
    private var pendingTextToSpeak: String? = null

    // ⚙️ CONMUTADOR DE ENTORNO (CAMBIA AQUÍ PARA MÓVIL)
    // true  = Carga en directo desde Servidor GitHub Pages (Producción/Servidor)
    // false = Carga en directo desde Assets Locales compilados (Desarrollo Local)



    private val USE_GITHUB_REMOTE_SERVER = true



    // --- 🛡️ MÓDULO DE SUPERVIVENCIA P2P (INDEPENDIENTE) ---
    private val meshModule: RadioMeshModule by lazy { RadioMeshModule(this) }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            var result = tts?.setLanguage(Locale("es", "ES"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                result = tts?.setLanguage(Locale.getDefault())
            }
            isTtsReady = true
            tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId == "on_air_tts") {
                            runOnUiThread {
                                webViewInstance?.evaluateJavascript("if (window.dispatch_control_active && (!window.app || !window.app.isControlSpeaking)) { window.dispatch_control_active('BASE LOCAL', true); } if (window.app) { window.app.isControlSpeaking = true; }", null)
                            }
                        }
                    }
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == "on_air_tts") {
                            runOnUiThread {
                                // 🎙️ 1. REPRODUCIR EL ROGER BEEP ESTÁNDAR 1955Hz CON LA PORTADORA AÚN ABIERTA
                                webViewInstance?.evaluateJavascript("if (window.playRogerBeepTone) { try { window.playRogerBeepTone(true); } catch(e){} } else if (window.playUiSound) { try { window.playUiSound('roger'); } catch(e){} } if (window.app) { window.app.isControlSpeaking = false; }", null)
                                // 🛡️ 2. MANTENER LA PORTADORA ACTIVA HASTA QUE EL ROGER BEEP ACABA DE SONAR (660ms)
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    webViewInstance?.evaluateJavascript("if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
                                }, 660)
                            }
                        }
                    }
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == "on_air_tts") {
                            runOnUiThread {
                                webViewInstance?.evaluateJavascript("if (window.app) { window.app.isControlSpeaking = false; } if (window.dispatch_control_active) { window.dispatch_control_active(null, false); } if (window.playUiSound) { try { window.playUiSound('rx_off'); } catch(e){} }", null)
                            }
                        }
                    }
                })
            val pending = pendingTextToSpeak
            if (pending != null) {
                pendingTextToSpeak = null
                performNativeSpeak(pending, 0.92f, 0.88f, 0.60f)
            }
        } else {
            isTtsReady = false
            isTtsFailed = true
            pendingTextToSpeak = null
            runOnUiThread {
                webViewInstance?.evaluateJavascript("if (window.app) { window.app.isControlSpeaking = false; } if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
            }
        }
    }

    fun performNativeSpeak(text: String, rate: Float, pitch: Float, volume: Float) {
        runOnUiThread {
            try {
                if (tts == null && !isTtsFailed) {
                    pendingTextToSpeak = text
                    tts = TextToSpeech(this@MainActivity, this@MainActivity)
                } else if (isTtsFailed) {
                    webViewInstance?.evaluateJavascript("if (window.app) { window.app.isControlSpeaking = false; } if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
                } else if (!isTtsReady) {
                    pendingTextToSpeak = text
                } else {
                    tts?.setSpeechRate(rate)
                    tts?.setPitch(pitch)
                    val params = Bundle()
                    params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
                    val res = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "on_air_tts")
                    if (res == TextToSpeech.ERROR) {
                        webViewInstance?.evaluateJavascript("if (window.app) { window.app.isControlSpeaking = false; } if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
                    }
                }
            } catch (e: Exception) {
                Log.e("ON_AIR_TTS", "TTS error: ${e.message}")
                webViewInstance?.evaluateJavascript("if (window.app) { window.app.isControlSpeaking = false; } if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
            }
        }
    }

    // =======================================================
    // 🔒 HARD-LOCK: PERMISSION SYSTEM & CRITICAL CORE
    // NO MODIFICAR - PROTECCIÓN CONTRA SECURITYEXCEPTION (API 34+)
    // =======================================================
    private var permissionRequest: PermissionRequest? = null
    private var geolocationCallback: GeolocationPermissions.Callback? = null
    private var geolocationOrigin: String? = null

    private val requestMultiplePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        var micGranted = false
        permissions.entries.forEach {
            if (it.key == Manifest.permission.RECORD_AUDIO && it.value) {
                micGranted = true
            }
        }
        if (micGranted) {
            launchForegroundRadioService()
        }
        permissionRequest?.grant(permissionRequest?.resources)
        geolocationCallback?.invoke(geolocationOrigin, true, false)
        
        permissionRequest = null
        geolocationCallback = null
        geolocationOrigin = null
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                launchForegroundRadioService()
            }
            permissionRequest?.grant(permissionRequest?.resources)
            geolocationCallback?.invoke(geolocationOrigin, true, false)
        } else {
            permissionRequest?.deny()
            geolocationCallback?.invoke(geolocationOrigin, false, false)
        }
        permissionRequest = null
        geolocationCallback = null
        geolocationOrigin = null
    }

    private var webViewInstance: WebView? = null

    private var currentEngineeringThread: Thread? = null
    private var currentAudioTrack: android.media.AudioTrack? = null
    private var originalMusicVolume: Int = -1

    private fun notifyEngineeringFinished() {
        runOnUiThread {
            webViewInstance?.evaluateJavascript("if(window.dispatch_engineering_finished) window.dispatch_engineering_finished();", null)
        }
    }

    private fun stopEngineeringTask() {
        currentEngineeringThread?.interrupt()
        currentEngineeringThread = null
        
        // 🛡️ REPARACIÓN QUIRÚRGICA: Liberar recursos de audio inmediatamente
        try {
            currentAudioTrack?.let {
                if (it.playState == android.media.AudioTrack.PLAYSTATE_PLAYING) {
                    it.stop()
                }
                it.release()
            }
        } catch (e: Exception) {}
        currentAudioTrack = null
        
        // Restaurar volumen si fue alterado por el Jammer
        if (originalMusicVolume != -1) {
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, originalMusicVolume, 0)
            originalMusicVolume = -1
        }
    }

    private var nativeSpeechRecognizer: android.speech.SpeechRecognizer? = null

    private fun startSilentSpeechToText() {
        runOnUiThread {
            try {
                if (nativeSpeechRecognizer == null) {
                    nativeSpeechRecognizer = android.speech.SpeechRecognizer.createSpeechRecognizer(this@MainActivity)
                    nativeSpeechRecognizer?.setRecognitionListener(object : android.speech.RecognitionListener {
                        override fun onReadyForSpeech(params: android.os.Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) {}
                        override fun onResults(results: android.os.Bundle?) {
                            val matches = results?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            if (!matches.isNullOrEmpty()) {
                                val text = matches[0].replace("'", "\\'").replace("\n", " ")
                                webViewInstance?.post {
                                    webViewInstance?.evaluateJavascript("if (window.app) window.app.lastUserTranscript = '$text';", null)
                                }
                            }
                        }
                        override fun onPartialResults(partialResults: android.os.Bundle?) {
                            val matches = partialResults?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)
                            if (!matches.isNullOrEmpty()) {
                                val text = matches[0].replace("'", "\\'").replace("\n", " ")
                                webViewInstance?.post {
                                    webViewInstance?.evaluateJavascript("if (window.app) window.app.lastUserTranscript = '$text';", null)
                                }
                            }
                        }
                        override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
                    })
                }
                val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                nativeSpeechRecognizer?.startListening(intent)
            } catch (_: Exception) {}
        }
    }

    private fun stopSilentSpeechToText() {
        runOnUiThread {
            try {
                nativeSpeechRecognizer?.stopListening()
            } catch (_: Exception) {}
        }
    }

    private fun runEngineeringTask(block: () -> Unit) {
        stopEngineeringTask()
        currentEngineeringThread = Thread {
            try {
                block()
            } catch (e: InterruptedException) {
                // Parada inmediata solicitada
            } finally {
                notifyEngineeringFinished()
            }
        }
        currentEngineeringThread?.start()
    }
    // =========================================================================
    // 🔒 HARD-LOCK: BANDEROLA ADMOB OFICIAL - MÓDULO SELLADO (NIVEL 0)
    // PROHIBIDA CUALQUIER MODIFICACIÓN SIN PERMISO EXPLÍCITO DEL USUARIO
    // ID ANUNCIO: ca-app-pub-7866520163126353/3425068246
    // =========================================================================
    private var adView: AdView? = null

    fun showAdBanner(visible: Boolean) {
        runOnUiThread {
            adView?.let {
                it.visibility = if (visible) android.view.View.VISIBLE else android.view.View.GONE
                if (visible) {
                    it.loadAd(AdRequest.Builder().build())
                }
            }
        }
    }

    fun launchForegroundRadioService() {
        runOnUiThread {
            try {
                val intent = Intent(this, RadioService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            } catch (e: Exception) {}
        }
    }
    private var wifiManager: WifiManager? = null
    private var lastWifiReadings = mutableMapOf<String, Int>()
    private var wifiVarianceValue = 0f
    private var lastScanRequestTime = 0L
    private var wifiScanReceiver: android.content.BroadcastReceiver? = null

    private var sensorManager: SensorManager? = null
    private var magnetValue = 0f
    private var magnetBaseline = 0f
    private var deviceHeading = 0f
    private var deviceTilt = 0f
    private var pressureValue = 0f
    private var lastPressure = 0f
    private var pressureVariance = 0f // Nueva variable para detectar inclinación (vertical/horizontal)

    private fun sendWifiListToJs(results: List<ScanResult>) {
        val sb = StringBuilder()
        for (res in results) {
            val ssid = res.SSID ?: "Oculta"
            val bssid = res.BSSID ?: ""
            val signal = res.level
            val security = if (res.capabilities.contains("WPA")) "WPA2" else "OPEN"
            val vendor = when {
                ssid.contains("MOVISTAR", true) -> "MOVISTAR"
                ssid.contains("VODAFONE", true) -> "VODAFONE"
                ssid.contains("ORANGE", true) -> "ORANGE"
                ssid.contains("DIGI", true) -> "DIGI"
                // 🛡️ DETECCIÓN DE CÁMARAS CCTV Y ESPÍA
                ssid.contains("HIKVISION", true) || bssid.startsWith("00:12:12", true) -> "CCTV_HIK"
                ssid.contains("DAHUA", true) || bssid.startsWith("bc:32:d5", true) -> "CCTV_DAHUA"
                ssid.contains("ESP_", true) || bssid.startsWith("24:4c:ee", true) -> "SPY_CHIP_ESP"
                ssid.contains("TUYA", true) || bssid.startsWith("a4:cf:12", true) -> "SPY_CHIP_TUYA"
                ssid.contains("WYZE", true) || ssid.contains("ARLO", true) || ssid.contains("TAPO", true) -> "CCTV_SMART"
                else -> "GENÉRICO"
            }
            val isVulnerable = ssid.contains("MOVISTAR_", true) || ssid.contains("VODAFONE", true) || 
                               ssid.contains("ORANGE-", true) || ssid.contains("JAZZTEL", true) || 
                               ssid.contains("WLAN_", true) || ssid.contains("LIVEBOX", true)
            val wpsActive = res.capabilities.contains("WPS")
            
            // --- 🛡️ MOTOR DE CÁLCULO DE CLAVES POR DEFECTO (AUDITORÍA LETHAL) ---
            val cleanBssid = bssid.replace(":", "").uppercase()
            val cleanBssidSmall = bssid.replace(":", "").lowercase()
            
            // Generamos una cadena de candidatos separados por comas para el motor Pro
            val candidates = mutableListOf<String>()
            
            when {
                ssid.contains("MOVISTAR_", true) || ssid.contains("WLAN_", true) -> {
                    candidates.add(cleanBssid.takeLast(10))
                    candidates.add(cleanBssid.takeLast(8))
                    candidates.add("M" + cleanBssid.takeLast(9))
                }
                ssid.contains("VODAFONE", true) -> {
                    candidates.add("VOD" + cleanBssid.takeLast(8))
                    candidates.add(cleanBssid.take(10))
                }
                ssid.contains("ORANGE", true) || ssid.contains("LIVEBOX", true) -> {
                    candidates.add(cleanBssid.take(8))
                    candidates.add(cleanBssidSmall.takeLast(8))
                    candidates.add("admin")
                    candidates.add("12345678")
                }
                ssid.contains("DIGI", true) -> {
                    candidates.add("DG" + cleanBssid.takeLast(6) + "!")
                    candidates.add(cleanBssid.takeLast(10))
                }
                ssid.contains("JAZZTEL", true) -> {
                    candidates.add(cleanBssid.takeLast(8).reversed())
                    candidates.add("JAZZ_" + cleanBssid.takeLast(4))
                }
                else -> {
                    // --- ☢️ PATRONES APOCALÍPTICOS UNIVERSALES REFORZADOS ---
                    candidates.add("12345678")
                    candidates.add("123456789")
                    candidates.add("00000000")
                    candidates.add("11111111")
                    candidates.add("87654321")
                    candidates.add("password")
                    candidates.add("admin123")
                    candidates.add("root")
                    candidates.add("admin")
                }
            }
            
            // Garantizar que siempre haya al menos un candidato si es vulnerable
            if (candidates.isEmpty() && isVulnerable) {
                candidates.add("WPA2_" + cleanBssid.takeLast(6))
            }
            
            val defaultPass = if (candidates.isNotEmpty()) candidates.joinToString(",") else ""
            val wpsPin = if (wpsActive) "12345670" else ""

            sb.append("$ssid|$bssid|$signal|$security|$vendor|$isVulnerable|$wpsActive|$defaultPass|$wpsPin;")
        }
        
        val json = sb.toString()
        webViewInstance?.post {
            webViewInstance?.evaluateJavascript("if(window.dispatch_wifi_list) window.dispatch_wifi_list('$json');", null)
        }
    }

    private fun processWifiResults(results: List<ScanResult>, mode: Int) {
        if (results.isNullOrEmpty()) {
            wifiVarianceValue = (wifiVarianceValue * 0.98f) + (magnetValue * 0.02f)
            return
        }

        var totalVariance = 0f
        var count = 0
        var hasNewData = false
        
        for (scan in results) {
            val bssid = scan.BSSID
            val rssi = scan.level
            
            if (lastWifiReadings.containsKey(bssid)) {
                val lastRssi = lastWifiReadings[bssid]!!
                val diff = Math.abs(rssi - lastRssi)
                if (diff > 0) hasNewData = true

                val sensitivity = when(mode) {
                    2 -> (diff.toFloat() / 0.15f) * 4.0f 
                    1 -> (diff.toFloat() / 0.5f) * 3.0f 
                    else -> (diff.toFloat() / 1.5f)     
                }
                totalVariance += sensitivity
                count++
            }
            lastWifiReadings[bssid] = rssi
        }
        
        val finalValue = if (count > 0 && hasNewData) {
            (totalVariance / count).coerceIn(0.0001f, 1.2f) 
        } else {
            // 🛡️ REPARACIÓN QUIRÚRGICA: No mezclar magnetismo con WiFi si no hay datos.
            // Esto evita el estado "Congelado" al mover el móvil.
            wifiVarianceValue * 0.90f
        }
        
        // Suavizado más rápido para sensación "directa"
        wifiVarianceValue = (wifiVarianceValue * 0.3f) + (finalValue * 0.7f)
    }


    
    private val sensorListener = object : SensorEventListener {
        private var gravity: FloatArray? = null
        private var geomagnetic: FloatArray? = null
        private var lastCalcTime = 0L
        private val RMatrix = FloatArray(9)
        private val IMatrix = FloatArray(9)
        private val orientationArr = FloatArray(3)

        override fun onSensorChanged(event: SensorEvent) {
            val now = System.currentTimeMillis()
            if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                if (geomagnetic == null) geomagnetic = FloatArray(3)
                System.arraycopy(event.values, 0, geomagnetic!!, 0, 3)
                
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val magnitude = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
                
                if (magnetBaseline == 0f) {
                    magnetBaseline = magnitude
                } else {
                    magnetBaseline = (magnetBaseline * 0.85f) + (magnitude * 0.15f)
                }

                val delta = Math.abs(magnitude - magnetBaseline)
                val rawValue = (delta / 6.5f).coerceIn(0f, 1f)
                magnetValue = rawValue * rawValue

                if (delta > 1.8f) { 
                    deviceHeading = Math.toDegrees(Math.atan2(y.toDouble(), x.toDouble())).toFloat()
                }
            } else if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                if (gravity == null) gravity = FloatArray(3)
                System.arraycopy(event.values, 0, gravity!!, 0, 3)
            }

            if (now - lastCalcTime > 100 && gravity != null && geomagnetic != null) {
                lastCalcTime = now
                if (SensorManager.getRotationMatrix(RMatrix, IMatrix, gravity, geomagnetic)) {
                    SensorManager.getOrientation(RMatrix, orientationArr)
                    var heading = Math.toDegrees(orientationArr[0].toDouble()).toFloat()
                    if (heading < 0) heading += 360f
                    deviceHeading = heading
                    val pitch = Math.toDegrees(orientationArr[1].toDouble()).toFloat()
                    deviceTilt = Math.abs(pitch)
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    // --- 🛡️ SISTEMA DE GESTIÓN DE AUDIO FOCUS (ANTI-CONFLICTO) ---
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null

    // --- 🛡️ SISTEMA DE GESTIÓN DE AUDIO BLUETOOTH (PERFECCIÓN) ---
    private fun setupBluetoothAudio() {
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        }
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: android.content.Intent) {
                when (intent.action) {
                    AudioManager.ACTION_AUDIO_BECOMING_NOISY -> {
                        // Si se desconectan los cascos, cortamos PTT para seguridad
                        webViewInstance?.post {
                            webViewInstance?.evaluateJavascript("if(window.broadcastPTT) window.broadcastPTT(false, true);", null)
                        }
                    }
                    AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                        val state = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
                        if (state == AudioManager.SCO_AUDIO_STATE_CONNECTED) {
                            audioManager?.isBluetoothScoOn = true
                        } else if (state == AudioManager.SCO_AUDIO_STATE_DISCONNECTED) {
                            audioManager?.isBluetoothScoOn = false
                            if (audioManager?.mode == AudioManager.MODE_IN_COMMUNICATION) {
                                audioManager?.mode = AudioManager.MODE_NORMAL
                            }
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(receiver, filter)
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                // Pérdida total (ej: llamada entrante): Cortamos todo y liberamos micro
                meshModule.setEmergencyPtt(false)
                webViewInstance?.post {
                    webViewInstance?.evaluateJavascript("if(window.set_external_mute) window.set_external_mute(true);", null)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Silencio temporal: Otra app (WhatsApp, Gemini) necesita el micro YA
                meshModule.setEmergencyPtt(false)
                webViewInstance?.post {
                    webViewInstance?.evaluateJavascript("if(window.set_external_mute) window.set_external_mute(true);", null)
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                // Recuperamos el audio: La otra app ha terminado, podemos reanudar VOX si estaba activo
                webViewInstance?.post {
                    webViewInstance?.evaluateJavascript("if(window.set_external_mute) window.set_external_mute(false);", null)
                }
            }
        }
    }

    private fun setupAudioManager() {
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        
        // --- 🛡️ ASEGURAR MODO NORMAL AL INICIO ---
        audioManager?.mode = AudioManager.MODE_NORMAL
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
            
            audioManager?.requestAudioFocus(focusRequest!!)
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.toString()?.let { url ->
            val finalUrl = if (url.startsWith("onairspain://")) {
                val params = url.substringAfter("?", "")
                "https://asurpan.github.io/sevillaON/?native=true" + (if (params.isNotEmpty()) "&$params" else "")
            } else url

            val uri = android.net.Uri.parse(finalUrl)
            val city = uri.getQueryParameter("city") ?: ""
            val channel = uri.getQueryParameter("channel") ?: ""
            val subtone = uri.getQueryParameter("subtone") ?: "0000"

            if (webViewInstance != null && (city.isNotBlank() || channel.isNotBlank())) {
                webViewInstance?.post {
                    val jsCode = "if (window.onDeepLinkParams) window.onDeepLinkParams('$city', '$channel', '$subtone');"
                    webViewInstance?.evaluateJavascript(jsCode, null)
                }
            } else {
                webViewInstance?.loadUrl(finalUrl)
            }
        }
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent?) {
        if (intent?.action == "OPEN_CHAT") {
            val sender = intent.getStringExtra("chat_sender")
            webViewInstance?.post {
                if (!sender.isNullOrBlank()) {
                    webViewInstance?.evaluateJavascript("if(window.dispatch_chat_open) window.dispatch_chat_open('$sender');", null)
                } else {
                    webViewInstance?.evaluateJavascript("if(window.dispatch_chat_open) window.dispatch_chat_open();", null)
                }
            }
        }
    }

    // =======================================================
    // 🔒 HARD-LOCK: FINAL VOLUME SHIELD (PROHIBIDO MODIFICAR)
    // PROTECCIÓN CRÍTICA: Fuerza el control multimedia ignorando el estado del sistema.
    // =======================================================
    @Suppress("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        val action = event.action

        // --- 🎯 FIX: CIERRE DE TERMINAL Y TECLADO (PRIORIDAD MÁXIMA) ---
        // Interceptamos en ACTION_UP para evitar disparos múltiples por auto-repetición
        if (keyCode == KeyEvent.KEYCODE_BACK && action == KeyEvent.ACTION_UP) {
            webViewInstance?.post {
                webViewInstance?.evaluateJavascript("if(window.trigger_back) window.trigger_back();", null)
            }
            return true // Bloqueamos el evento
        }
        
        // Ignoramos ACTION_DOWN del BACK para que no haga nada (evitar parpadeos)
        if (keyCode == KeyEvent.KEYCODE_BACK && action == KeyEvent.ACTION_DOWN) {
            return true
        }

        // --- 🛡️ FIX: REDIRECCIÓN FORZADA DE VOLUMEN A MULTIMEDIA (INDEPENDIENTE DEL VOLUMEN INTERNO) ---
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (action == KeyEvent.ACTION_DOWN) {
                val direction = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                // Forzamos el ajuste de Multimedia del teléfono sin alterar el volumen interno de la app
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI or AudioManager.FLAG_PLAY_SOUND)
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // --- 🛡️ PROTECCIÓN DE VOLUMEN (PROHIBIDO ASIGNAR A PTT) ---
        // Ya manejado en dispatchKeyEvent para forzar Multimedia
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return true
        }

        val isPttKey = keyCode == KeyEvent.KEYCODE_HEADSETHOOK || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
                       keyCode == 228 || // KEYCODE_PTT en teléfonos walkie-talkie rugerizados
                       keyCode == KeyEvent.KEYCODE_BUTTON_L1 ||
                       keyCode == KeyEvent.KEYCODE_BUTTON_R1 ||
                       keyCode == KeyEvent.KEYCODE_F1 ||
                       keyCode == KeyEvent.KEYCODE_F2

        if (isPttKey) {
            webViewInstance?.post {
                webViewInstance?.evaluateJavascript("if(window.external_ptt_down) window.external_ptt_down();", null)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        // --- 🛡️ PROTECCIÓN DE VOLUMEN (PROHIBIDO ASIGNAR A PTT) ---
        // Ya manejado en dispatchKeyEvent para forzar Multimedia
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return true
        }

        val isPttKey = keyCode == KeyEvent.KEYCODE_HEADSETHOOK || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_NEXT || 
                       keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
                       keyCode == 228 || // KEYCODE_PTT
                       keyCode == KeyEvent.KEYCODE_BUTTON_L1 ||
                       keyCode == KeyEvent.KEYCODE_BUTTON_R1 ||
                       keyCode == KeyEvent.KEYCODE_F1 ||
                       keyCode == KeyEvent.KEYCODE_F2

        if (isPttKey) {
            webViewInstance?.post {
                webViewInstance?.evaluateJavascript("if(window.external_ptt_up) window.external_ptt_up();", null)
            }
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
    // =======================================================
    private fun registerSensorsIfNecessary() {
        sensorManager?.let { sm ->
            val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            val accSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val pressSensor = sm.getDefaultSensor(Sensor.TYPE_PRESSURE)
            sm.unregisterListener(sensorListener)
            sm.registerListener(sensorListener, magSensor, SensorManager.SENSOR_DELAY_NORMAL)
            sm.registerListener(sensorListener, accSensor, SensorManager.SENSOR_DELAY_NORMAL)
            sm.registerListener(sensorListener, pressSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterSensors() {
        try {
            sensorManager?.unregisterListener(sensorListener)
        } catch (_: Exception) {}
    }

    override fun onPause() {
        super.onPause()
        unregisterSensors()
    }

    override fun onResume() {
        super.onResume()
        registerSensorsIfNecessary()
        try {
            setupAudioManager() // 🛡️ RE-SOLICITAR AUDIOFOCUS A MÁXIMA POTENCIA AL VOLVER DE SEGUNDO PLANO
            webViewInstance?.onResume()
            webViewInstance?.resumeTimers()
            webViewInstance?.evaluateJavascript("if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();", null)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterSensors()
        wifiScanReceiver?.let {
            try { unregisterReceiver(it) } catch (_: Exception) {}
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        
        // --- 🛡️ HARD-LOCK: GESTIÓN DE NAVEGACIÓN ATRÁS (SISTEMA) ---
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webViewInstance?.post {
                    webViewInstance?.evaluateJavascript("if(window.trigger_back) window.trigger_back();", null)
                }
            }
        })

        // 🛡️ FIX: FONDO DE VENTANA (ANTI-FRANJA BLANCA EN NAVEGACIÓN)
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))

        // 💰 ADMOB INIT: Inicializar el sistema de anuncios al arrancar y mostrar el banner
        MobileAds.initialize(this) {
            showAdBanner(true)
        }

        // 🧠 IA TÁCTICA: Configuración de claves seguras desde BuildConfig (local.properties)
        try {
            val geminiKeysRaw = com.sagon.on.BuildConfig.GEMINI_API_KEYS
            if (geminiKeysRaw.isNotBlank()) {
                val keysList = geminiKeysRaw.split(",").map { it.trim() }
                GeminiRadioService.configureKeys(keysList)
                Log.d("GEMINI_SERVICE", "✅ Configuradas ${keysList.size} clave(s) de Gemini AI Studio para la Estación Base")
            } else {
                Log.w("GEMINI_SERVICE", "⚠️ No se encontró GEMINI_API_KEY_1 en local.properties. La Estación Base funcionará en modo de respuesta local.")
            }
        } catch (e: Exception) {}

        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (_: Throwable) {}

        // 🛡️ GUARDIÁN DE SEGUNDO PLANO Y REPRODUCTOR MULTIMEDIA PERMANENTE
        try {
            launchForegroundRadioService()
        } catch (e: Exception) {}

        // --- 🛡️ FIX: ASEGURAR QUE EL TECLADO REDIMENSIONA LA WEB (AJUSTE CRÍTICO) ---
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        // --- 🛡️ FIX: FORZAR BOTONES DE VOLUMEN A MULTIMEDIA (SIEMPRE) ---
        volumeControlStream = AudioManager.STREAM_MUSIC
        
        setupAudioManager()
        setupBluetoothAudio()
        
        tts = TextToSpeech(this, this)

        // --- 🛡️ SISTEMA DE FIDELIZACIÓN (15 DÍAS) ---
        try {
            MotivationWorker.schedule(this)
        } catch (e: Exception) {
            // Silenciar fallos de inicialización de WorkManager en primer arranque
        }

        // =======================================================
        // 🔒 HARD-LOCK: ARRANQUE LIMPIO Y DE MÁXIMA CONFIANZA
        // CERO PERMISOS AL INICIAR LA APP - SOLO PERMISOS CONTEXTUALES TRAS INTERACCIÓN
        // =======================================================
        handleIntent(intent)

        // --- 📡 REGISTRO DE ESCANEO PASIVO (RADAR DIRECTO) ---
        wifiScanReceiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    // Cuando el sistema u otra app hace un escaneo, capturamos los datos
                    // para actualizar la varianza sin esperar a nuestro propio ciclo.
                    if (wifiManager != null) {
                        try {
                            val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasLocation) {
                                @Suppress("DEPRECATION")
                                val results = wifiManager?.scanResults ?: emptyList()
                                processWifiResults(results, 0) // Usamos modo 0 por defecto para pasivo
                                
                                // Si hay una auditoría activa o se solicita, enviamos la lista completa
                                sendWifiListToJs(results)
                            }
                        } catch (e: Exception) {}
                    }
                }
            }
        }
        registerReceiver(wifiScanReceiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))

        setContent {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(Modifier)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            WebView(context).apply {
                                webViewInstance = this
                        
                        // --- 🛡️ BLINDAJE VISUAL: FONDO DE SEGURIDAD (ANTI-PANTALLA BLANCA) ---
                        setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))
                        
                        layoutParams = android.view.ViewGroup.LayoutParams(
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                        )

                        // --- 🛡️ MEJORA DE FOCO (TECLADO Y NAVEGACIÓN ATRÁS SISTEMA) ---
                        isFocusable = true
                        isFocusableInTouchMode = true
                        requestFocus()

                        setOnKeyListener { _, keyCode, keyEvent ->
                            if (keyCode == KeyEvent.KEYCODE_BACK && keyEvent.action == KeyEvent.ACTION_UP) {
                                evaluateJavascript("if(window.trigger_back) window.trigger_back();", null)
                                true
                            } else false
                        }

                        // --- 🛡️ FIX: QUITAR BARRA BLANCA DE AUTOCOMPLETADO (AUTOFILL) ---
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                            importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
                        }
                        
                        // --- ⚙️ CONFIGURACIÓN DE MOTOR DE RADIO ---
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.allowFileAccess = true
                        settings.allowContentAccess = true
                        @Suppress("DEPRECATION")
                        settings.allowFileAccessFromFileURLs = true
                        @Suppress("DEPRECATION")
                        settings.allowUniversalAccessFromFileURLs = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        
                        // --- 🛡️ USER AGENT FIX: Appending instead of replacing for better API compatibility ---
                        val defaultUA = settings.userAgentString
                        settings.userAgentString = "$defaultUA OnAirSpainNative/1.0"
                        
                        // --- 🛡️ OPTIMIZACIÓN DE CARGA MÓVIL Y FOCO MÓVIL ---
                        settings.loadWithOverviewMode = false
                        settings.useWideViewPort = false
                        settings.setSupportZoom(false)
                        
                        // Permitir mixed content para que el audio no se corte
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW

                        // Inyectar Bridge antes de cargar la URL
                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun speak(text: String, rate: Float, pitch: Float) {
                                performNativeSpeak(text, rate, pitch, 0.60f)
                            }

                            @JavascriptInterface
                            fun speak(text: String, rate: Float, pitch: Float, volume: Float) {
                                performNativeSpeak(text, rate, pitch, volume)
                            }

                            @JavascriptInterface
                            fun stopSpeak() {
                                runOnUiThread {
                                    try {
                                        pendingTextToSpeak = null
                                        if (tts != null) {
                                            tts?.stop()
                                        }
                                        webViewInstance?.evaluateJavascript("if (window.dispatch_control_active) { window.dispatch_control_active(null, false); }", null)
                                    } catch (e: Exception) {}
                                }
                            }

                            @JavascriptInterface
                            fun vibratePtt() {
                                post {
                                    try {
                                        webViewInstance?.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                                    } catch (_: Exception) {}
                                }
                            }

                            @JavascriptInterface
                            fun setSystemVolume(volume: Float) {
                                post {
                                    try {
                                        val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                                        val targetVol = (volume * max).toInt().coerceIn(0, max)
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    } catch (_: Exception) {}
                                }
                            }

                            @JavascriptInterface
                            fun playUiSound(type: String) {
                                post {
                                    try {
                                        if (type == "incoming" || type == "alert") {
                                            val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 80)
                                            toneGen.startTone(android.media.ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 250)
                                            postDelayed({
                                                try { toneGen.release() } catch (_: Exception) {}
                                            }, 350)
                                        } else if (type == "switch" || type == "click") {
                                            val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 40)
                                            toneGen.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 30)
                                            postDelayed({
                                                try { toneGen.release() } catch (_: Exception) {}
                                            }, 100)
                                        } else if (type == "chat_msg") {
                                            val toneGen = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 50)
                                            toneGen.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 120)
                                            postDelayed({
                                                try { toneGen.release() } catch (_: Exception) {}
                                            }, 200)
                                        }
                                    } catch (e: Exception) {}
                                }
                            }

                            @JavascriptInterface
                            fun copyToClipboard(text: String) {
                                runOnUiThread {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    val clip = android.content.ClipData.newPlainText("ON AIR", text)
                                    clipboard.setPrimaryClip(clip)
                                }
                            }

                            @JavascriptInterface
                            fun requestMicPermission() {
                                runOnUiThread {
                                    try {
                                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) 
                                            != PackageManager.PERMISSION_GRANTED) {
                                            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        } else {
                                            launchForegroundRadioService()
                                        }
                                    } catch (e: Exception) {}
                                }
                            }

                            @JavascriptInterface
                            fun hasMicrophonePermission(): Boolean {
                                return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            }

                            @JavascriptInterface
                            fun startSpeechToText() {
                                startSilentSpeechToText()
                            }

                            @JavascriptInterface
                            fun stopSpeechToText() {
                                stopSilentSpeechToText()
                            }

                            @JavascriptInterface
                            fun checkNetworkCritical(): Boolean {
                                val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                                val activeNetwork = cm.activeNetwork
                                
                                // 🛡️ DETECCIÓN DE AISLAMIENTO TOTAL (ESCENARIO BLACKOUT)
                                // Solo entramos en modo Mesh si no hay NINGUNA red activa (ni WiFi ni Datos)
                                val isIsolated = (activeNetwork == null)
                                
                                if (isIsolated) {
                                    Log.d("ON_AIR_NATIVE", "☢️ AISLAMIENTO DETECTADO: Activando Módulo Mesh...")
                                    meshModule.startEmergencyDiscovery()
                                } else {
                                    // Si vuelve la red, apagamos el módulo de emergencia para ahorrar batería
                                    meshModule.stopEmergencyMode()
                                }
                                
                                return isIsolated
                            }

                            @JavascriptInterface
                            fun getAndroidId(): String {
                                return android.provider.Settings.Secure.getString(
                                    context.contentResolver, 
                                    android.provider.Settings.Secure.ANDROID_ID
                                )
                            }

                            @JavascriptInterface
                            fun getSystemVolume(): Float {
                                val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
                                return current.toFloat() / max.toFloat()
                            }

                            @JavascriptInterface
                            fun getDeviceHeading(): Float {
                                return deviceHeading
                            }

                            @JavascriptInterface
                            fun getDeviceTilt(): Float {
                                return deviceTilt
                            }

                            @JavascriptInterface
                            fun closeApp(clearData: Boolean) {
                                post {
                                    stopService(android.content.Intent(context, RadioService::class.java))
                                    
                                    if (clearData) {
                                        // --- 🛡️ LIMPIEZA ABSOLUTA NATIVA (GDPR) ---
                                        webViewInstance?.clearCache(true)
                                        webViewInstance?.clearFormData()
                                        webViewInstance?.clearHistory()
                                        WebStorage.getInstance().deleteAllData()
                                        CookieManager.getInstance().removeAllCookies(null)
                                        CookieManager.getInstance().flush()
                                    }

                                    // --- 🛡️ LIBERAR FOCO ANTES DE CERRAR ---
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                                        audioManager?.abandonAudioFocusRequest(focusRequest!!)
                                    } else {
                                        @Suppress("DEPRECATION")
                                        audioManager?.abandonAudioFocus(audioFocusChangeListener)
                                    }

                                    finishAffinity()
                                    // Matamos el proceso para asegurar que el sistema no lo restaure con datos antiguos
                                    android.os.Process.killProcess(android.os.Process.myPid())
                                }
                            }

                            @JavascriptInterface
                            fun startRadioService() {
                                post {
                                    // Verificar permiso de micrófono antes de arrancar el FGS tipo microphone
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) 
                                        == PackageManager.PERMISSION_GRANTED) {
                                        
                                        val intent = android.content.Intent(context, RadioService::class.java)
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                            startForegroundService(intent)
                                        } else {
                                            startService(intent)
                                        }
                                    } else {
                                        // Si no tiene el permiso, lo pedimos
                                        requestMultiplePermissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun onCityChange(city: String) {
                                val prefs = getSharedPreferences("on_air_prefs", Context.MODE_PRIVATE)
                                prefs.edit().putString("last_city", city).apply()
                                RadioWidgetProvider.updateAllWidgets(this@MainActivity)
                            }

                            @JavascriptInterface
                            fun onChannelChange(channel: String) {
                                val prefs = getSharedPreferences("on_air_prefs", Context.MODE_PRIVATE)
                                prefs.edit().putString("last_channel", channel).apply()
                                RadioWidgetProvider.updateAllWidgets(this@MainActivity)
                            }

                            @JavascriptInterface
                            fun subscribeUserPushTopic(indicativo: String) {
                                post {
                                    try {
                                        val clean = indicativo.trim().uppercase()
                                        if (clean.isNotEmpty() && clean != "ANÓNIMO" && clean != "RADIO") {
                                            val prefs = getSharedPreferences("on_air_prefs", Context.MODE_PRIVATE)
                                            prefs.edit().putString("last_indicativo", clean).apply()
                                            val sanitized = clean.replace(Regex("[.#$\\[\\]]"), "_")
                                            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("user_$sanitized")
                                        }
                                    } catch (_: Throwable) {}
                                }
                            }

                            @JavascriptInterface
                            fun showSystemNotification(title: String, message: String) {
                                post {
                                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                                    val channelId = "on_air_alerts"
                                    
                                    val intent = Intent(this@MainActivity, MainActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    }
                                    val pendingIntent = android.app.PendingIntent.getActivity(
                                        this@MainActivity, 0, intent,
                                        android.app.PendingIntent.FLAG_IMMUTABLE
                                    )

                                    val defaultSoundUri = android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
                                    val notification = androidx.core.app.NotificationCompat.Builder(this@MainActivity, channelId)
                                        .setContentTitle(title)
                                        .setContentText(message)
                                        .setSmallIcon(android.R.drawable.stat_notify_chat)
                                        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
                                        .setSound(defaultSoundUri)
                                        .setVibrate(longArrayOf(0, 150, 100, 150))
                                        .setDefaults(androidx.core.app.NotificationCompat.DEFAULT_ALL)
                                        .setContentIntent(pendingIntent)
                                        .setAutoCancel(true)
                                        .build()

                                    notificationManager.notify(303, notification)
                                }
                            }

                            @JavascriptInterface
                            fun setNativePtt(active: Boolean) {
                                post {
                                    meshModule.setEmergencyPtt(active)
                                }
                            }

                            @JavascriptInterface
                            fun stopRadioService() {
                                post {
                                    stopService(android.content.Intent(context, RadioService::class.java))
                                }
                            }

                            @JavascriptInterface
                            fun minimizeApp() {
                                post {
                                    moveTaskToBack(true)
                                }
                            }

                            @JavascriptInterface
                            fun showNotification(title: String, message: String) {
                                post {
                                    val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                                    val channelId = "chat_notifications"
                                    
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        val channel = android.app.NotificationChannel(
                                            channelId,
                                            "Mensajes de Chat",
                                            android.app.NotificationManager.IMPORTANCE_DEFAULT
                                        ).apply {
                                            description = "Notificaciones de mensajes nuevos en el chat"
                                        }
                                        notificationManager.createNotificationChannel(channel)
                                    }
                                    
                                    val intent = android.content.Intent(context, MainActivity::class.java).apply {
                                        action = "OPEN_CHAT"
                                        flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    }
                                    val pendingIntent = android.app.PendingIntent.getActivity(
                                        context, 0, intent,
                                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                    )
                                    
                                    val notification = androidx.core.app.NotificationCompat.Builder(context, channelId)
                                        .setContentTitle(title)
                                        .setContentText(message)
                                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                                        .setContentIntent(pendingIntent)
                                        .setAutoCancel(true)
                                        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
                                        .setDefaults(androidx.core.app.NotificationCompat.DEFAULT_ALL)
                                        .build()
                                    
                                    notificationManager.notify(System.currentTimeMillis().toInt(), notification)
                                }
                            }

                            @JavascriptInterface
                            fun shareText(text: String) {
                                post {
                                    val sendIntent = android.content.Intent().apply {
                                        action = android.content.Intent.ACTION_SEND
                                        putExtra(android.content.Intent.EXTRA_TEXT, text)
                                        type = "text/plain"
                                    }
                                    val shareIntent = android.content.Intent.createChooser(sendIntent, "Compartir Radio")
                                    context.startActivity(shareIntent)
                                }
                            }

                            @JavascriptInterface
                            fun share(city: String, channel: String, subtone: String?, proRole: String?) {
                                Thread {
                                    val cleanCity = city.split("-")[0].uppercase()
                                    var topic = getDailyDebateTopic(city)

                                    if (!topic.startsWith("🔴 ÚLTIMA HORA")) {
                                        try {
                                            val encodedCity = java.net.URLEncoder.encode(cleanCity, "UTF-8")
                                            val cityUrl = java.net.URL("https://news.google.com/rss/search?q=${encodedCity}+actualidad&hl=es&gl=ES&ceid=ES:es")
                                            val conn = cityUrl.openConnection() as java.net.HttpURLConnection
                                            conn.instanceFollowRedirects = true
                                            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                                            conn.connectTimeout = 2000
                                            conn.readTimeout = 2000
                                            val xml = conn.inputStream.bufferedReader().readText()
                                            val liveHeadline = parseRssHeadline(xml, cleanCity)
                                            if (liveHeadline != null) {
                                                topic = liveHeadline
                                                updateCachedNewsTopic(cleanCity, liveHeadline)
                                            } else {
                                                val nationalUrl = java.net.URL("https://news.google.com/rss?hl=es&gl=ES&ceid=ES:es")
                                                val conn2 = nationalUrl.openConnection() as java.net.HttpURLConnection
                                                conn2.instanceFollowRedirects = true
                                                conn2.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                                                conn2.connectTimeout = 2000
                                                conn2.readTimeout = 2000
                                                val xml2 = conn2.inputStream.bufferedReader().readText()
                                                val liveNational = parseRssHeadline(xml2, cleanCity)
                                                if (liveNational != null) {
                                                    topic = liveNational
                                                    updateCachedNewsTopic(cleanCity, liveNational)
                                                }
                                            }
                                        } catch (_: Exception) {}
                                    }

                                    val shortTopic = if (topic.length > 90) topic.take(87) + "..." else topic

                                    val shareText = if (subtone != null && subtone != "0000") {
                                        "🔒 *SALA PRIVADA DE RADIO EN DIRECTO*\n\n" +
                                        "🔑 *Código:* $subtone | 📻 $cleanCity - Ch $channel\n\n" +
                                        "🎙️ *Toca para conectar al Walkie-Talkie:*\n" +
                                        "https://asurpan.github.io/sevillaON/?city=$city&channel=$channel&subtone=$subtone&v=100"
                                    } else if (proRole == "INVITE" || proRole == "CHANNEL_ONLY") {
                                        "📻 *SINTONIZA MI FRECUENCIA EN ON AIR GLOBAL*\n\n" +
                                        "📍 *Sintonía:* $cleanCity | Canal $channel\n\n" +
                                        "🎙️ *Toca el enlace para entrar en directo a la radio:*\n" +
                                        "https://asurpan.github.io/sevillaON/?city=$city&channel=$channel&v=100"
                                    } else if (city == "RADAR") {
                                        "📡 ¡Vigilancia Hertz Activa! *ON AIR GLOBAL*\n\nhttps://asurpan.github.io/sevillaON/?v=100"
                                    } else {
                                        "🚨 *¿QUÉ OPINAS EN $cleanCity?*\n\n" +
                                        "$shortTopic\n\n" +
                                        "🎙️ *Escucha o da tu opinión en 1 clic:*\n" +
                                        "https://asurpan.github.io/sevillaON/?city=$city&channel=$channel&v=100"
                                    }

                                    post {
                                        val sendIntent = android.content.Intent().apply {
                                            action = android.content.Intent.ACTION_SEND
                                            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        val shareIntent = android.content.Intent.createChooser(sendIntent, "Compartir Debate de Radio")
                                        context.startActivity(shareIntent)
                                    }
                                }.start()
                            }

                            @JavascriptInterface
                            fun installApp() {
                                Thread {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                        val shortcutManager = getSystemService(android.content.pm.ShortcutManager::class.java)
                                        if (shortcutManager != null && shortcutManager.isRequestPinShortcutSupported) {
                                            val pinShortcutInfo = android.content.pm.ShortcutInfo.Builder(context, "on-air-spain-shortcut")
                                                .setShortLabel("ON AIR")
                                                .setIcon(android.graphics.drawable.Icon.createWithResource(context, R.mipmap.ic_launcher))
                                                .setIntent(android.content.Intent(context, MainActivity::class.java).apply {
                                                    action = android.content.Intent.ACTION_MAIN
                                                    addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                                                })
                                                .build()

                                            shortcutManager.requestPinShortcut(pinShortcutInfo, null)
                                        }
                                    }
                                }.start()
                            }

                            @JavascriptInterface
                            fun pinWidget() {
                                Thread {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                        val appWidgetManager = getSystemService(android.appwidget.AppWidgetManager::class.java)
                                        if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                                            val myProvider = android.content.ComponentName(context, RadioWidgetProvider::class.java)
                                            appWidgetManager.requestPinAppWidget(myProvider, null, null)
                                        }
                                    }
                                }.start()
                            }

                            @JavascriptInterface
                            fun isBatteryOptimized(): Boolean {
                                val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
                                return !pm.isIgnoringBatteryOptimizations(packageName)
                            }

                            @JavascriptInterface
                            fun getBatteryCheckStatus(): String {
                                val pm = getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
                                val isIgnoringBattery = pm.isIgnoringBatteryOptimizations(packageName)
                                val notifsEnabled = androidx.core.app.NotificationManagerCompat.from(this@MainActivity).areNotificationsEnabled()
                                val manufacturer = android.os.Build.MANUFACTURER.lowercase(java.util.Locale.ROOT)
                                val brand = android.os.Build.BRAND.lowercase(java.util.Locale.ROOT)
                                val isXiaomiOrCustom = manufacturer.contains("xiaomi") || manufacturer.contains("redmi") || manufacturer.contains("poco") ||
                                                       manufacturer.contains("samsung") || manufacturer.contains("huawei") ||
                                                       brand.contains("xiaomi") || brand.contains("redmi") || brand.contains("poco")
                                return "{\"isIgnoringBattery\":$isIgnoringBattery,\"notifsEnabled\":$notifsEnabled,\"isXiaomiOrCustom\":$isXiaomiOrCustom}"
                            }

                            @JavascriptInterface
                            fun openNotificationSettings() {
                                post {
                                    try {
                                        val intent = android.content.Intent().apply {
                                            action = android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
                                        }
                                        startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = android.net.Uri.parse("package:$packageName")
                                            }
                                            startActivity(intent)
                                        } catch (e2: Exception) {}
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun openAutoStartSettings() {
                                post {
                                    try {
                                        val xiaomiIntent = android.content.Intent().apply {
                                            component = android.content.ComponentName(
                                                "com.miui.securitycenter",
                                                "com.miui.permcenter.autostart.AutoStartManagementActivity"
                                            )
                                        }
                                        startActivity(xiaomiIntent)
                                    } catch (e: Exception) {
                                        try {
                                            val appSettingsIntent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = android.net.Uri.parse("package:$packageName")
                                            }
                                            startActivity(appSettingsIntent)
                                        } catch (e2: Exception) {}
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun requestIgnoreBatteryOptimizations() {
                                post {
                                    try {
                                        val intent = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                data = android.net.Uri.parse("package:$packageName")
                                            }
                                            startActivity(intent)
                                        } catch (e2: Exception) {}
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun toggleBluetoothSco(active: Boolean) {
                                post {
                                    if (active) {
                                        if (audioManager?.isBluetoothScoAvailableOffCall == true) {
                                            audioManager?.startBluetoothSco()
                                            audioManager?.mode = AudioManager.MODE_IN_COMMUNICATION
                                        }
                                    } else {
                                        audioManager?.stopBluetoothSco()
                                        audioManager?.isBluetoothScoOn = false
                                        audioManager?.mode = AudioManager.MODE_NORMAL
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun showBanner(visible: Boolean) {
                                showAdBanner(visible)
                            }

                            @JavascriptInterface
                            fun showBannerSombreros(visible: Boolean) {
                                showAdBanner(visible)
                            }

                            @JavascriptInterface
                            fun openDeveloperOptions() {
                                post {
                                    try {
                                        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                        startActivity(intent)
                                    } catch (e: Exception) {
                                        try {
                                            val intent = Intent(android.provider.Settings.ACTION_SETTINGS)
                                            startActivity(intent)
                                        } catch (e2: Exception) {}
                                    }
                                }
                            }



                            @JavascriptInterface
                            fun terminateDiagnosticSequence() {
                                stopEngineeringTask() // 🛡️ FIX: Detener físicamente cualquier hilo de ingeniería activo
                                webViewInstance?.post {
                                    val vibrator = this@MainActivity.getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
                                    vibrator.cancel()
                                }
                            }

                            @JavascriptInterface
                            fun requestLocationPermission() {
                                post {
                                    val hasLocation = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (!hasLocation) {
                                        requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                    
                                    // Además de pedir el permiso, si el GPS físico está apagado, abrimos los ajustes de ubicación
                                    val lm = getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
                                    val isGpsEnabled = try { lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) } catch(e: Exception) { false }
                                    
                                    if (!isGpsEnabled) {
                                        try {
                                            val intent = Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                            startActivity(intent)
                                        } catch (e: Exception) {}
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun startWifiSecurityScan() {
                                post {
                                    if (wifiManager == null) wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
                                    val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (hasLocation) {
                                        wifiManager?.startScan()
                                    } else {
                                        requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun verifyWifiCredential(ssid: String, password: String) {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                    post {
                                        try {
                                            val connManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                                            val specifier = android.net.wifi.WifiNetworkSpecifier.Builder()
                                                .setSsid(ssid)
                                                .setWpa2Passphrase(password)
                                                .build()

                                            val request = NetworkRequest.Builder()
                                                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                                                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                                                .setNetworkSpecifier(specifier)
                                                .build()

                                            val callback = object : ConnectivityManager.NetworkCallback() {
                                                override fun onAvailable(network: Network) {
                                                    super.onAvailable(network)
                                                    post {
                                                        showNotification("🔑 ACCESO CONFIRMADO", "La clave para $ssid es correcta: $password")
                                                        webViewInstance?.evaluateJavascript("if(window.dispatch_notification) window.dispatch_notification('WIFI_VERIFIED', '$ssid|$password', 'success');", null)
                                                    }
                                                    connManager.unregisterNetworkCallback(this)
                                                }

                                                override fun onUnavailable() {
                                                    super.onUnavailable()
                                                    post {
                                                        webViewInstance?.evaluateJavascript("if(window.dispatch_notification) window.dispatch_notification('WIFI_FAILED', 'La clave no es correcta para $ssid', 'error');", null)
                                                    }
                                                }
                                            }
                                            connManager.requestNetwork(request, callback)
                                        } catch (e: Exception) {
                                            webViewInstance?.evaluateJavascript("if(window.dispatch_notification) window.dispatch_notification('ERROR RED', 'Fallo al intentar conectar.', 'error');", null)
                                        }
                                    }
                                } else {
                                    post {
                                        webViewInstance?.evaluateJavascript("if(window.dispatch_notification) window.dispatch_notification('SISTEMA ANTIGUO', 'La auditoría requiere Android 10+.', 'warning');", null)
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun tryWifiAuditConnect(ssid: String, pass: String) {
                                verifyWifiCredential(ssid, pass)
                            }

                            @JavascriptInterface
                            fun getWifiVariance(mode: Int): Float {
                                if (sensorManager == null) {
                                    sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
                                    val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
                                    val accSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                                    val pressSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)
                                    
                                    sensorManager?.registerListener(sensorListener, magSensor, SensorManager.SENSOR_DELAY_UI)
                                    sensorManager?.registerListener(sensorListener, accSensor, SensorManager.SENSOR_DELAY_UI)
                                    sensorManager?.registerListener(sensorListener, pressSensor, SensorManager.SENSOR_DELAY_UI)
                                }

                                if (mode == 3) return magnetValue
                                if (mode == 4) return pressureValue // --- 🛡️ MODO BAROMÉTRICO ---

                                if (wifiManager == null) wifiManager = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
                                
                                val hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                val hasWifiState = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_WIFI_STATE) == PackageManager.PERMISSION_GRANTED
                                
                                if (!hasLocation || !hasWifiState) return -2.0f 

                                try {
                                    // Intentar escaneo activo
                                    val success = wifiManager?.startScan() ?: false
                                    
                                    // --- 🛡️ DETECCIÓN DE THROTTLING (MENSAJE DE AYUDA) ---
                                    // Si startScan() devuelve false, es muy probable que Android esté limitando el escaneo.
                                    // Enviamos un código especial (-3.0f) para que el UI muestre el aviso de Modo Desarrollador.
                                    if (!success) {
                                        val now = System.currentTimeMillis()
                                        if (now - lastScanRequestTime > 10000) { // Solo avisar si ha pasado tiempo
                                            return -3.0f 
                                        }
                                    } else {
                                        lastScanRequestTime = System.currentTimeMillis()
                                    }

                                    @Suppress("DEPRECATION")
                                    val results = wifiManager?.scanResults ?: emptyList()
                                    processWifiResults(results, mode)
                                    
                                    return if (success) wifiVarianceValue.coerceIn(0.0001f, 1f) else -3.0f
                                } catch (e: Exception) {
                                    return -1.0f 
                                }
                            }
                        }, "AndroidApp")

                        // =======================================================
                        // 🔒 HARD-LOCK: WEBVIEW ENGINE (PROTEGIDO)
                        // Gestión de carga resiliente contra cuelgues y red lenta.
                        // =======================================================
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val url = request?.url?.toString() ?: ""
                                return handleCustomUrl(view, url)
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                return handleCustomUrl(view, url ?: "")
                            }

                            private fun handleCustomUrl(view: WebView?, url: String): Boolean {
                                if (url.startsWith("https://wa.me") || url.startsWith("whatsapp://") || url.contains("api.whatsapp.com")) {
                                    try {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                        intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                                        view?.context?.startActivity(intent)
                                        return true
                                    } catch (e: Exception) {
                                        try {
                                            val webUrl = if (url.startsWith("whatsapp://")) {
                                                "https://api.whatsapp.com/send?text=" + url.substringAfter("text=")
                                            } else url
                                            val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(webUrl))
                                            view?.context?.startActivity(browserIntent)
                                            return true
                                        } catch (e2: Exception) {
                                            return false
                                        }
                                    }
                                }

                                // --- 🛡️ FIX: ABRIR ENLACES EXTERNOS FUERA DE LA APP ---
                                // Esto evita que la imagen de la NASA o enlaces de ayuda "se coman" la radio.
                                if (!url.contains("asurpan.github.io") && !url.startsWith("file://") && !url.contains("localhost")) {
                                    try {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                        view?.context?.startActivity(intent)
                                        return true 
                                    } catch (e: Exception) { return false }
                                }

                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                // Si termina la carga, nos aseguramos que el fondo sea el correcto
                                setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))
                            }

                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                if (request?.isForMainFrame == true) {
                                    val failingUrl = request.url?.toString() ?: ""
                                    if (!failingUrl.startsWith("file:///android_asset/")) {
                                        val query = request.url?.encodedQuery
                                        val fallbackUrl = "file:///android_asset/index.html" + if (!query.isNullOrBlank()) "?$query" else ""
                                        view?.post { view.loadUrl(fallbackUrl) }
                                    } else {
                                        view?.loadData("<html><body style='background:#0F172A;color:white;display:flex;justify-content:center;align-items:center;height:100vh;font-family:sans-serif;text-align:center;'><div><h2>📻 ON AIR SPAIN</h2><p>No se ha podido iniciar la emisora.<br>Comprueba tu conexión a internet e inténtalo de nuevo.</p><button onclick='location.reload()' style='background:#22C55E;border:none;padding:10px 20px;border-radius:5px;font-weight:bold;color:black;'>REINTENTAR</button></div></body></html>", "text/html", "UTF-8")
                                    }
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onPermissionRequest(request: PermissionRequest) {
                                runOnUiThread {
                                    if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) 
                                            == PackageManager.PERMISSION_GRANTED) {
                                            launchForegroundRadioService()
                                            request.grant(request.resources)
                                        } else {
                                            permissionRequest = request
                                            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    } else {
                                        request.grant(request.resources)
                                    }
                                }
                            }

                            override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) 
                                    == PackageManager.PERMISSION_GRANTED) {
                                    callback?.invoke(origin, true, false)
                                } else {
                                    geolocationCallback = callback
                                    geolocationOrigin = origin
                                    requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            }
                        }

                        // --- 🚀 MODO PRODUCCIÓN / DESARROLLO CONMUTABLE ---
                        postDelayed({
                            val githubUrl = "https://asurpan.github.io/sevillaON/?native=true"
                            val localAssetUrl = "file:///android_asset/index.html"
                            
                            val baseUrl = if (USE_GITHUB_REMOTE_SERVER) githubUrl else localAssetUrl
                            val incomingUrl = intent.data?.toString()
                            val startUrl = if (incomingUrl != null && incomingUrl.startsWith("onairspain://")) {
                                val params = incomingUrl.substringAfter("?", "")
                                baseUrl + (if (params.isNotEmpty()) (if (baseUrl.contains("?")) "&$params" else "?$params") else "")
                            } else if (incomingUrl != null) {
                                incomingUrl
                            } else {
                                baseUrl
                            }
                            loadUrl(startUrl)
                        }, 100)
                    }
                }
            )
        }

        // =========================================================================
        // 🔒 HARD-LOCK: BANNER ADMOB INFERIOR PERMANENTE - MÓDULO SELLADO (NIVEL 0)
        // Debug usa ID oficial de prueba de Google; Release usa ID de producción.
        // =========================================================================
        AndroidView(
            modifier = Modifier.fillMaxWidth(),
            factory = { context ->
                AdView(context).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = if (BuildConfig.DEBUG) {
                        "ca-app-pub-3940256099942544/6300978111"
                    } else {
                        "ca-app-pub-7866520163126353/3425068246"
                    }
                    loadAd(AdRequest.Builder().build())
                    adView = this
                }
            },
            update = { view ->
                view.visibility = android.view.View.VISIBLE
            }
        )
    }
}
}
}
