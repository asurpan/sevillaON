package com.sagon.on

/**
 * 🔒 HARD-LOCK: PROTECTED CORE - LÓGICA DE APLICACIÓN Y PERSISTENCIA
 * ESTADO: SELLADO TOTAL - VERSIÓN ESTABLE 6.0 (RADIO PURA)
 */

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

import org.jetbrains.compose.resources.painterResource
import on.shared.generated.resources.Res
import on.shared.generated.resources.logo

@Composable
fun App(
    savedNick: String,
    isFirstTime: Boolean,
    onOnboardingFinish: () -> Unit = {},
    onPermissionRequest: (String) -> Unit,
    onLogout: () -> Unit,
    onInstallRequest: () -> Unit = {},
    externalShowExitConfirm: Boolean,
    onExternalExitRequest: (Boolean, Boolean) -> Unit,
    onShareRequest: (String, String, String, String?, String?, String?) -> Unit,
    onNoiseVolumeChange: (Float) -> Unit,
    onMoniVolumeChange: (Float) -> Unit,
    onEchoChange: (Boolean, Float) -> Unit,
    onCityChange: (String) -> Unit,
    onSubtoneChange: (String) -> Unit,
    onChannelChange: (String) -> Unit,
    onSendMessage: (String, String?) -> Unit,
    onDeleteMessage: (String, String?) -> Unit = { _, _ -> },
    onPrivateChatRequest: (String) -> Unit = {},
    onPublicChatRequest: () -> Unit,
    onStateSave: (RadioState) -> Unit,
    onConnectRadio: (String) -> Unit = {},
    onMicEnable: (Boolean, Boolean, Float) -> Unit,
    onReport: (String) -> Unit,
    onBlockUser: (String) -> Unit = {},
    onNotificationDismiss: () -> Unit,
    onNotificationPermissionRequest: () -> Unit = {},
    onReplayRequest: () -> Unit = {},
    onBatteryCheckRequest: () -> Boolean = { false },
    onBatteryStatusRequest: () -> String = { "{}" },
    onIgnoreBatteryOptimizations: () -> Unit = {},
    onOpenNotifSettings: () -> Unit = {},
    onOpenAutoStartSettings: () -> Unit = {},
    onGpsRequest: (callback: (String?) -> Unit) -> Unit = { it(null) },
    onGpsCityRequest: (callback: (String?) -> Unit) -> Unit = { it(null) },
    onPlaySound: (String) -> Unit = {},
    onDiagRequest: () -> RadioDiagData = { RadioDiagData() },
    showInstallPrompt: Boolean = false,
    onInstallConfirm: () -> Unit = {},
    onInstallDismiss: () -> Unit = {},
    externalNotification: AppNotification?,
    externalBackPressCount: Int = 0,
    externalVolume: Float = 0.7f,
    micLevel: Float,
    isBeeping: Boolean,
    isCodedRx: Boolean = false,
    webrtcPing: Int? = null,
    externalPtt: Boolean = false,
    externalPttBlocked: Boolean = false,
    replayProgress: Float = 0f,
    isReplayReady: Boolean = false,
    remoteUsers: List<RemoteUser>,
    remoteTransmitterName: String?,
    myId: String = "",
    chatMessages: List<ChatMessage>,
    forceInitialScreen: Boolean,
    forceChatOpen: Boolean = false,
    forceChatTarget: String? = null,
    audioIntegrity: Boolean = true,
    onAntennaTest: (Boolean) -> Unit = {},
    onRequestLocationPermission: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onChatOpenConsumed: () -> Unit = {},
    onChatTargetConsumed: () -> Unit = {},
    voxActive: Boolean = false,
    initialState: RadioState,
    isDuplicateTab: Boolean = false,
    onClaimTab: () -> Unit = {}
) {
    var screenState by remember { mutableStateOf(if (savedNick.isNotBlank()) Screen.RadioCB else Screen.Welcome) }

    var channelToDelete by remember { mutableStateOf<String?>(null) }
    var isAppReady by remember { mutableStateOf(true) }
    var nick by remember { mutableStateOf(savedNick) }
    var radioState by remember { mutableStateOf(initialState) }
    var localNotification by remember { mutableStateOf<AppNotification?>(null) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showNotificationConsent by remember { mutableStateOf(false) }
    var showBatteryWarning by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var lastBackPressTime by remember { mutableStateOf(0L) }
    var pendingDialog by remember { mutableStateOf<RadioDialogType?>(null) }

    // 🛡️ AUTO-RESTAURACIÓN DE NICK VINCULADO AL DISPOSITIVO
    LaunchedEffect(savedNick) {
        if (savedNick.isNotBlank()) {
            nick = savedNick
            screenState = Screen.RadioCB
        }
    }

    // 🛡️ CONEXIÓN ÚNICA: Solo conectar al estar dentro de la pantalla de Radio (Screen.RadioCB)
    LaunchedEffect(nick, screenState) {
        if (nick.isNotBlank() && screenState == Screen.RadioCB) {
            delay(1000) // Esperar estabilidad
            onConnectRadio(nick)
        }
    }

    // 🛡️ DETECCIÓN AUTOMÁTICA DE AHORRO DE BATERÍA AL ENTRAR EN LA RADIO (sin pisar otros diálogos)
    LaunchedEffect(screenState, radioState.hasAcceptedMicExplain) {
        if (screenState == Screen.RadioCB && radioState.hasAcceptedMicExplain) {
            delay(1800)
            if (!showNotificationConsent && !showPrivacy && pendingDialog == null && onBatteryCheckRequest()) {
                showBatteryWarning = true
            }
        }
    }

    // 🛡️ AUTO-DISMISS PARA NOTIFICACIONES LOCALES
    LaunchedEffect(localNotification) {
        if (localNotification != null) {
            delay(6000) // 6 segundos de visibilidad
            localNotification = null
        }
    }

    LaunchedEffect(Unit) {
        while(true) {
            val hour = getCurrentHour()
            val isNight = hour >= 22 || hour < 7
            if (radioState.isNightMode != isNight) {
                radioState = radioState.copy(isNightMode = isNight)
            }
            delay(60000)
        }
    }
    
    LaunchedEffect(externalVolume) {
        if (radioState.systemVolume != externalVolume) {
            radioState = radioState.copy(systemVolume = externalVolume)
        }
    }
    
    val notificationToShow = externalNotification ?: localNotification
    
    LaunchedEffect(externalBackPressCount) {
        val now = getTimeMillis()
        if (externalBackPressCount > 0 && (now - lastBackPressTime) > 500) {
            lastBackPressTime = now
            when {
                pendingDialog != null -> pendingDialog = null
                showPrivacy -> showPrivacy = false
                showNotificationConsent -> showNotificationConsent = false
                showBatteryWarning -> showBatteryWarning = false
                localNotification != null -> localNotification = null
                radioState.isChatVisible -> radioState = radioState.copy(isChatVisible = false)
                showExitDialog -> {
                    onExternalExitRequest(false, false) 
                    showExitDialog = false
                }
                screenState == Screen.RadioCB -> showExitDialog = true
                screenState == Screen.Welcome -> onExternalExitRequest(false, false)
                else -> screenState = Screen.RadioCB
            }
        }
    }

    val startPermissionFlow = {
        if (isFirstTime) {
            onOnboardingFinish()
            if (nick.isNotBlank()) screenState = Screen.RadioCB
        } else {
            if (nick.isNotBlank()) screenState = Screen.RadioCB
        }
    }

    LaunchedEffect(screenState, radioState.hasAcceptedMicExplain) {
        if (screenState == Screen.RadioCB && !radioState.hasAcceptedMicExplain) {
            delay(2000)
            if (!showBatteryWarning && !showPrivacy && pendingDialog == null) {
                showNotificationConsent = true
            }
        }
    }

    LaunchedEffect(screenState, radioState.hasPromptedWidgetPin, radioState.hasAcceptedMicExplain, showBatteryWarning, showNotificationConsent) {
        val isNativeAndroid = getPlatform().name.contains("OnAirSpainNative", ignoreCase = true)
        if (isNativeAndroid && screenState == Screen.RadioCB && !radioState.hasPromptedWidgetPin && radioState.hasAcceptedMicExplain && !showBatteryWarning && !showNotificationConsent && !showPrivacy) {
            delay(4000)
            if (pendingDialog == null && !showBatteryWarning && !showNotificationConsent && !showPrivacy) {
                pendingDialog = RadioDialogType.WIDGET_PROMPT
            }
        }
    }

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            val latest = chatMessages.last()
            val myNick = nick.trim().uppercase()
            if (latest.senderNick.trim().uppercase() != myNick && latest.timestamp > (getTimeMillis() - 3000)) {
                if (latest.isPrivate || !radioState.isChatMuted) {
                    if (!radioState.isChatVisible) {
                        radioState = radioState.copy(unreadCount = radioState.unreadCount + 1)
                        triggerUiSound("click")
                        val notifTitle = if (latest.isPrivate) "🔒 PRIVADO DE ${latest.senderNick}" else "💬 MENSAJE DE ${latest.senderNick}"
                        localNotification = AppNotification(
                            title = notifTitle,
                            message = latest.text,
                            type = if (latest.isPrivate) NotificationType.Warning else NotificationType.Info,
                            actionLabel = "ABRIR",
                            onAction = {
                                radioState = radioState.copy(isChatVisible = true, unreadCount = 0)
                                localNotification = null
                            }
                        )
                    }
                }
            }
        }
    }

    LaunchedEffect(radioState.isChatVisible) {
        if (radioState.isChatVisible) {
            radioState = radioState.copy(unreadCount = 0)
        }
    }

    LaunchedEffect(forceInitialScreen) {
        if (forceInitialScreen) {
            screenState = Screen.Welcome
        }
    }

    LaunchedEffect(radioState.hasAcceptedMicExplain, screenState) {
        if (radioState.hasAcceptedMicExplain && nick.isNotBlank() && (screenState == Screen.RadioCB)) {
            onPermissionRequest(nick)
        }
    }

    LaunchedEffect(
        radioState.city, radioState.channel, radioState.subtone,
        radioState.voxSensitivity, radioState.monitorVolume, radioState.rfGain,
        radioState.isRogerBeepEnabled, radioState.isVoxEnabled, radioState.isMonitorEnabled,
        radioState.isEcoMode, radioState.isInterfaceLocked, radioState.veteranPower,
        radioState.isDspEnabled, radioState.isBotEnabled, radioState.botGender,
        radioState.botSpeed, radioState.botPitch, radioState.activeProfile,
        radioState.isDiscreteModeEnabled, radioState.isChatMuted, radioState.isNotificationsEnabled,
        radioState.squelch, radioState.systemVolume, radioState.hasAcceptedMicExplain,
        radioState.backgroundStyle
    ) {
        onStateSave(radioState)
    }
    LaunchedEffect(radioState.city) { onCityChange(radioState.city) }
    LaunchedEffect(radioState.subtone) { onSubtoneChange(radioState.subtone) }
    LaunchedEffect(radioState.channel) { onChannelChange(radioState.channel) }

    // 🔒 PROTECCIÓN: Silenciar QRM en pantallas de login/landing
    LaunchedEffect(screenState) {
        if (screenState == Screen.Welcome) {
            onNoiseVolumeChange(0f)
        }
    }

    LaunchedEffect(radioState.isMonitorEnabled, radioState.monitorVolume) {
        onMoniVolumeChange(if (radioState.isMonitorEnabled) radioState.monitorVolume else 0f)
    }

    LaunchedEffect(radioState.isReverbEnabled, radioState.reverbLevel) {
        onEchoChange(radioState.isReverbEnabled, radioState.reverbLevel)
    }

    MaterialTheme(colorScheme = LuxeColors.Scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = LuxeColors.Slate900) {
            val background = if (radioState.isNightMode) LuxeColors.NightGradient else LuxeColors.BackgroundGradient
            Box(Modifier.fillMaxSize().background(background)) {
                
                if (showPrivacy) {
                    PrivacyConsentDialog(
                        onAccept = { 
                            showPrivacy = false
                            if (nick.isNotBlank()) screenState = Screen.RadioCB
                        },
                        onDismiss = { showPrivacy = false }
                    )
                }

                if (showNotificationConsent) {
                    NotificationConsentDialog(
                        onAccept = {
                            showNotificationConsent = false
                            val newState = radioState.copy(hasAcceptedMicExplain = true)
                            radioState = newState
                            onStateSave(newState)
                            onNotificationPermissionRequest()
                            if (onBatteryCheckRequest()) showBatteryWarning = true
                        },
                        onDismiss = { 
                            showNotificationConsent = false
                            val newState = radioState.copy(hasAcceptedMicExplain = true)
                            radioState = newState
                            onStateSave(newState)
                            if (onBatteryCheckRequest()) showBatteryWarning = true
                        }
                    )
                }

                if (showBatteryWarning) {
                    BatteryChecklistDialog(
                        statusJsonProvider = { onBatteryStatusRequest() },
                        onIgnoreBattery = { onIgnoreBatteryOptimizations() },
                        onOpenNotif = { onOpenNotifSettings() },
                        onOpenAutoStart = { onOpenAutoStartSettings() },
                        onDismiss = { showBatteryWarning = false }
                    )
                }

                if (isDuplicateTab) {
                    AlertDialog(
                        onDismissRequest = {},
                        containerColor = LuxeColors.DeepSea,
                        modifier = Modifier.padding(16.dp).border(2.dp, LuxeColors.Gold, RoundedCornerShape(24.dp)),
                        icon = { Icon(Icons.Rounded.Warning, null, tint = LuxeColors.Gold, modifier = Modifier.size(40.dp)) },
                        title = { Text("RADIO ABIERTA EN OTRA PESTAÑA", fontWeight = FontWeight.Black, fontSize = 16.sp, color = LuxeColors.Gold, textAlign = TextAlign.Center) },
                        text = {
                            Text(
                                "La emisora ya se encuentra conectada en otra pestaña de tu navegador.\n\nPara evitar interferencias y ecos, cierra la otra pestaña o pulsa el botón para usar la radio en esta ventana.",
                                color = Color.White,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        },
                        confirmButton = {
                            LuxeButton(
                                text = "USAR EN ESTA PESTAÑA",
                                onClick = onClaimTab,
                                enabled = true,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).wrapContentHeight(),
                                containerColor = LuxeColors.Gold,
                                contentColor = Color.Black
                            )
                        }
                    )
                }



                val currentScreen = if (!isAppReady) null else screenState
                if (currentScreen == null) {
                    LoadingScreen(radioState.isNightMode)
                } else {
                    when (currentScreen) {
                        Screen.Welcome -> WelcomeScreen(
                            nick = nick, 
                            onNickChange = { nick = it }, 
                            totalUsers = remoteUsers.size,
                            hasAcceptedMic = radioState.hasAcceptedMicExplain,
                            onMicAccept = {
                                radioState = radioState.copy(hasAcceptedMicExplain = true)
                                screenState = Screen.RadioCB
                            },
                            onConnect = { 
                                if (nick.isNotBlank()) {
                                    screenState = Screen.RadioCB
                                    onConnectRadio(nick)
                                    startPermissionFlow()
                                }
                            },
                            isNightMode = radioState.isNightMode
                        )
                        Screen.RadioCB -> RadioPanel(
                            nick = nick,
                            mic = micLevel, 
                            users = remoteUsers, 
                            myId = myId,
                            rx = remoteTransmitterName != null, 
                            transmitterNick = remoteTransmitterName,
                            isBeeping = isBeeping,
                            webrtcPing = webrtcPing,
                            onNoise = onNoiseVolumeChange, 
                            onMic = { active, power -> onMicEnable(active, radioState.isRogerBeepEnabled, power) },
                            onShare = { channel, subtone, proRole, platform -> onShareRequest(radioState.city, channel, subtone, proRole, platform, null) },
                            onExit = { showExitDialog = true },
                            state = radioState,
                            onStateChange = { radioState = it },
                            externalPtt = externalPtt,
                            externalPttBlocked = externalPttBlocked,
                            replayProgress = replayProgress,
                            isReplayReady = isReplayReady,
                            chatMessages = chatMessages,
                            onSendMessage = onSendMessage,
                            onReport = onReport,
                            onBlock = { id -> 
                                radioState = radioState.copy(blockedUsers = radioState.blockedUsers + id)
                                onBlockUser(id)
                            },
                            onReplay = onReplayRequest,
                            onNotification = { t, m, type -> 
                                localNotification = AppNotification(t, m, type)
                            },
                            onPlaySound = onPlaySound,
                            pendingDialog = pendingDialog,
                            onPendingDialogChange = { dialog, payload -> 
                                pendingDialog = dialog
                                if (payload != null) channelToDelete = payload
                            }
                        )
                    }
                }

                LuxeNotificationOverlay(
                    notification = notificationToShow,
                    onDismiss = { 
                        if (externalNotification != null) onNotificationDismiss()
                        else localNotification = null 
                    }
                )

                if (showExitDialog) {
                    AlertDialog(
                        onDismissRequest = { showExitDialog = false },
                        containerColor = LuxeColors.DeepSea,
                        titleContentColor = LuxeColors.Gold,
                        textContentColor = Color.White,
                        modifier = Modifier.border(1.dp, LuxeColors.GlassBorder, RoundedCornerShape(12.dp)),
                        title = { 
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Rounded.ExitToApp, null, tint = Color(0xFF00E5FF))
                                Spacer(Modifier.width(12.dp))
                                Text("ESTADO DE LA RADIO", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFF00E5FF))
                            }
                        },
                        text = { 
                            Text("La radio seguirá funcionando en segundo plano.", fontSize = 13.sp, color = Color.White.copy(0.7f))
                        },
                        confirmButton = {
                            LuxeButton(
                                text = "MINIMIZAR RADIO",
                                onClick = { 
                                    onExternalExitRequest(false, false) 
                                    showExitDialog = false
                                },
                                enabled = true,
                                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).wrapContentHeight(),
                                containerColor = Color(0xFF00E5FF),
                                contentColor = Color.Black
                            )
                        },
                        dismissButton = {
                            TextButton(onClick = { showExitDialog = false }) { 
                                Text("CANCELAR", color = Color.White.copy(0.4f), fontWeight = FontWeight.Bold) 
                            }
                        }
                    )
                }

                if (pendingDialog != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(0.3f))
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = { 
                                    pendingDialog = null
                                    channelToDelete = null
                                }
                            )
                    ) {
                        RadioDialogs(
                            type = pendingDialog,
                            onDismiss = { 
                                pendingDialog = null
                                channelToDelete = null
                            },
                            state = radioState,
                            onStateChange = { radioState = it },
                            onAntennaTest = onAntennaTest,
                            onReplay = onReplayRequest,
                            onPublicChat = onPublicChatRequest,
                            onPrivateChat = onPrivateChatRequest,
                            onShare = { c, s, u, g -> onShareRequest(radioState.city, c, s, u, g, null) },
                            onNotification = { localNotification = it },
                            onLogoutConfirm = onLogout,
                            onMic = { a, p -> onMicEnable(a, radioState.isRogerBeepEnabled, p) },
                            onPendingDialogChange = { dialog, payload -> 
                                pendingDialog = dialog
                                if (payload != null) channelToDelete = payload
                            },
                            onNickChange = { nick = it },
                            onReport = onReport,
                            users = remoteUsers,
                            nick = nick,
                            channelToDelete = channelToDelete,
                            onDiagRequest = onDiagRequest
                        )
                    }
                }
            }
        }
    }
}
