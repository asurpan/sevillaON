package com.sagon.on

/**
 * 🔒 WEBAPP ENTRY POINT - ARQUITECTURA MODULAR
 * ESTADO: PROTECTED CORE - VERSIÓN 9.5 (PURE RADIO)
 */

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.browser.localStorage
import kotlinx.coroutines.delay
import kotlin.js.Date

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val win: dynamic = window
    val root = document.getElementById("radio-root") ?: document.body!!
    
    if (win.app_initialized == true) return
    win.app_initialized = true

    win.getGeminiRadioResponse = { city: String, nick: String, msg: dynamic, isBeacon: Boolean, callback: (String) -> Unit ->
        val safeMsg = msg?.toString()
        GeminiRadioService.processRadioMessage(city, nick, safeMsg, isBeacon) { response ->
            callback(response)
        }
    }

    // 🛡️ CREACIÓN INMEDIATA DEL OBJETO APP Y CONTROL DE PESTAÑA ÚNICA
    js("""
        window.app = window.app || { 
            activeCalls: {}, remoteSources: {}, remoteAnalysers: {}, 
            remoteGains: {}, remotePowers: {} 
        };

        // 🛡️ GUARDIÁN DE PESTAÑA ÚNICA (PREVIENE DUPLICADOS Y ECOS)
        var tabId = "tab_" + Math.random().toString(36).substring(2, 10);
        window.currentTabId = tabId;
        window.isDuplicateTab = false;

        function claimTab() {
            localStorage.setItem("active_radio_tab", tabId);
            localStorage.setItem("active_radio_hb", Date.now().toString());
            window.isDuplicateTab = false;
        }

        claimTab();
        setInterval(function() {
            var activeTab = localStorage.getItem("active_radio_tab");
            var lastHb = parseInt(localStorage.getItem("active_radio_hb") || "0", 10);
            if (activeTab === tabId) {
                localStorage.setItem("active_radio_hb", Date.now().toString());
                window.isDuplicateTab = false;
            } else if (Date.now() - lastHb > 4000) {
                claimTab();
            } else {
                window.isDuplicateTab = true;
                if (window.dispatch_duplicate_tab) window.dispatch_duplicate_tab(true);
            }
        }, 1500);

        window.claimTabControl = claimTab;

        window.checkHardwareRestore = function(onRestored) {
            var hwID = (window.AndroidApp && window.AndroidApp.getAndroidId) ? window.AndroidApp.getAndroidId() : localStorage.getItem("web_device_id");
            if (!hwID || !window.app || !window.app.db) return;
            window.app.db.ref("registered_devices/" + hwID).once("value").then(function(snapshot) {
                var val = snapshot.val();
                if (val && val.nick && val.nick.trim() !== "") {
                    var restoredNick = val.nick.trim().toUpperCase();
                    console.log("📻 Auto-Restauración Hardware via registered_devices:", restoredNick);
                    localStorage.setItem("indicativo", restoredNick);
                    if (window.dispatch_hardware_restored) {
                        window.dispatch_hardware_restored(restoredNick);
                    }
                    if (onRestored) onRestored(restoredNick);
                } else {
                    var savedLocalNick = localStorage.getItem("indicativo");
                    if (savedLocalNick && savedLocalNick.trim() !== "") {
                        var localNickClean = savedLocalNick.trim().toUpperCase();
                        window.app.db.ref("registered_devices/" + hwID).set({
                            nick: localNickClean,
                            deviceId: hwID,
                            updatedAt: Date.now()
                        });
                        if (window.dispatch_hardware_restored) {
                            window.dispatch_hardware_restored(localNickClean);
                        }
                        if (onRestored) onRestored(localNickClean);
                    }
                }
            });
        };

        window.remoteTxStates = {};
        window.connectRadio = function(nick) {
            var hwID = (window.AndroidApp && window.AndroidApp.getAndroidId) ? window.AndroidApp.getAndroidId() : null;
            var deviceID = hwID || localStorage.getItem("web_device_id") || ("web_" + Math.random().toString(36).substring(2, 12));
            localStorage.setItem("web_device_id", deviceID);

            var initialNick = (nick || localStorage.getItem("indicativo") || "RADIO").toString().replace(/[.#${'$'}\[\]]/g, "_").toUpperCase();
            var peerInitialSafeNick = initialNick.replace(/[^A-Z0-9_-]/gi, "_");
            if (peerInitialSafeNick.length === 0) peerInitialSafeNick = "RADIO";
            var initialSessionID = (peerInitialSafeNick + "_" + deviceID).trim();
            window.app.nick = initialNick;
            window.app.deviceID = deviceID;
            window.app.sessionID = initialSessionID;

            function doConnect(finalNick) {
                var cleanNick = (finalNick || "RADIO").toString().replace(/[.#${'$'}\[\]]/g, "_").toUpperCase();
                if (cleanNick.length > 14) cleanNick = cleanNick.substring(0, 14);
                localStorage.setItem("indicativo", cleanNick); 
                if (window.dispatch_hardware_restored) {
                    window.dispatch_hardware_restored(cleanNick);
                }
                
                var peerSafeNick = cleanNick.replace(/[^A-Z0-9_-]/gi, "_");
                if (peerSafeNick.length === 0) peerSafeNick = "RADIO";
                var sessionID = (peerSafeNick + "_" + deviceID).trim();
                window.app.nick = cleanNick;
                window.app.deviceID = deviceID;
                window.app.sessionID = sessionID;

                var oldPeerId = (window.app.peer && !window.app.peer.destroyed) ? window.app.peer.id : null;
                if (window.app.peer && !window.app.peer.destroyed && oldPeerId === sessionID) {
                    if (window.app.peer.disconnected) {
                        try { window.app.peer.reconnect(); } catch(e){}
                    }
                    return;
                }
                if (window.app.peer && !window.app.peer.destroyed && oldPeerId && oldPeerId !== sessionID) {
                    console.log("🔄 Cambiando sesión de", oldPeerId, "a", sessionID);
                    try {
                        if (window.app.db) window.app.db.ref("users/" + oldPeerId).remove();
                    } catch(e){}
                    try {
                        var oldCallKeys = Object.keys(window.app.activeCalls || {});
                        for (var ci = 0; ci < oldCallKeys.length; ci++) {
                            var oc = window.app.activeCalls[oldCallKeys[ci]];
                            if (oc && oc.close) try { oc.close(); } catch(e){}
                            delete window.app.activeCalls[oldCallKeys[ci]];
                        }
                    } catch(e){}
                    try { window.app.peer.destroy(); } catch(e){}
                    window.app.peer = null;
                }
                
                console.log("🚀 Iniciando Radio (Pure-Link):", sessionID);
                if (window.initAudio) window.initAudio();
                
                var initCity = localStorage.getItem("lastCity") || "SEVILLA";
                var initChannel = localStorage.getItem("lastChannel") || initCity;
                var initSubtone = localStorage.getItem("lastSubtone") || "0000";
                window.app.currentCity = initCity;
                window.app.currentChannel = initChannel;
                window.app.currentSubtone = initSubtone;

                if (window.app.db) {
                    window.app.db.ref("users/" + sessionID).set({
                        nick: cleanNick,
                        deviceId: deviceID,
                        city: initCity,
                        channel: initChannel,
                        subtone: initSubtone,
                        tx: false,
                        pwr: parseFloat(localStorage.getItem("vetPwr_" + cleanNick)) || 0.02,
                        roger: (localStorage.getItem("roger") === "true"),
                        lastSeen: Date.now()
                    });
                    window.app.db.ref("registered_devices/" + deviceID).set({
                        nick: cleanNick,
                        deviceId: deviceID,
                        updatedAt: Date.now()
                    });
                    window.app.db.ref("users/" + sessionID).onDisconnect().remove();

                    if (window.app.heartbeatTimer) {
                        clearInterval(window.app.heartbeatTimer);
                    }
                    window.app.heartbeatTimer = setInterval(function() {
                        if(window.app.db && window.app.sessionID && window.app.sessionID !== "undefined") {
                            var updates = { lastSeen: Date.now() };
                            if (window.app.pttStateInternal) {
                                var currentNick = window.app.nick || "RADIO";
                                var oldPwr = parseFloat(localStorage.getItem("vetPwr_" + currentNick)) || 0.02;
                                var oldWatt = Math.floor(oldPwr * 50);
                                if (oldPwr < 1.0) {
                                    var newPwr = Math.min(1.0, oldPwr + 0.00000833);
                                    var newWatt = Math.floor(newPwr * 50);
                                    localStorage.setItem("vetPwr_" + currentNick, newPwr.toString());
                                    localStorage.setItem("vetPwr", newPwr.toString());
                                    updates.pwr = newPwr;
                                    
                                    // ⚡ GAMIFICACIÓN / RECOMPENSA DOPAMINA AL SUBIR DE VATIO
                                    if (newWatt > oldWatt && newWatt <= 50) {
                                        if (window.dispatch_notification) {
                                            window.dispatch_notification("⚡ ¡AUMENTO DE POTENCIA!", "¡Felicidades! Tu emisora ha alcanzado los " + newWatt + " Watts de potencia.", "success");
                                        }
                                        if (window.playUiSound) window.playUiSound("roger");
                                    }
                                }
                            }
                            window.app.db.ref("users/" + window.app.sessionID).update(updates);
                        }
                    }, 5000);
                    if (window.initFirebaseListener) window.initFirebaseListener();
                    if (window.updateChatListener) window.updateChatListener(null);
                }
                
                if (typeof Peer !== 'undefined') {
                    var initPeerWithIce = function(iceList) {
                        if (window.app.sessionID !== sessionID) return;
                        if (window.app.peer && !window.app.peer.destroyed && window.app.peer.id === sessionID) return;
                        window.app.peer = new Peer(sessionID, { 
                            secure: true,
                            config: { 
                                'iceServers': iceList,
                                'iceTransportPolicy': 'all',
                                'iceCandidatePoolSize': 6,
                                'bundlePolicy': 'max-bundle',
                                'sdpSemantics': 'unified-plan'
                            }
                        });

                        window.app.peer.on('disconnected', function() {
                            console.warn("⚠️ PeerJS desconectado de señalización, reconectando...");
                            setTimeout(function() {
                                if (window.app.peer && !window.app.peer.destroyed && window.app.peer.disconnected) {
                                    try { window.app.peer.reconnect(); } catch(e){}
                                }
                            }, 1500);
                        });

                        window.app.peer.on('error', function(err) {
                            console.error("🛑 PeerJS Error:", err.type);
                            if (err.type === 'disconnected' || err.type === 'network' || err.type === 'socket-error' || err.type === 'socket-closed') {
                                try { window.app.peer.destroy(); } catch(e){}
                                setTimeout(function() { window.connectRadio(window.app.nick); }, 3000);
                            } else if (err.type === 'unavailable-id') {
                                console.warn("⚠️ PeerJS ID Ocupado. Reintentando reconexión...");
                                try { window.app.peer.destroy(); } catch(e){}
                                setTimeout(function() { window.connectRadio(window.app.nick); }, 2000);
                            } else if (err.type === 'invalid-id') {
                                console.error("🛑 PeerJS ID No Válido. Re-sanitizando...");
                                try { window.app.peer.destroy(); } catch(e){}
                                setTimeout(function() { window.connectRadio(window.app.nick); }, 2000);
                            }
                        });

                        window.app.peer.on("call", function(call) {
                            console.log("🚀 PeerJS: Recibiendo de:", call.peer);
                            if (window.app.activeCalls[call.peer] && window.app.activeCalls[call.peer] !== call) {
                                try {
                                    if (window.app.activeCalls[call.peer]._onAirCleanup) window.app.activeCalls[call.peer]._onAirCleanup();
                                    else window.app.activeCalls[call.peer].close();
                                } catch(e){}
                            }
                            if (window.initAudio) try { window.initAudio(); } catch(e){}
                            window.app.activeCalls[call.peer] = call;
                            try {
                                call.answer(window.getStream());
                            } catch(e) {
                                console.warn("Error al responder llamada:", e);
                            }
                            if (window.setupCallStream) window.setupCallStream(call);
                        });
                    };

                    var baseStunServers = [
                        { 'urls': 'stun:stun.l.google.com:19302' },
                        { 'urls': 'stun:stun1.l.google.com:19302' },
                        { 'urls': 'stun:stun.cloudflare.com:3478' },
                        { 'urls': 'stun:stun.relay.metered.ca:80' }
                    ];

                    var resolveIceAndStart = function() {
                        if (window.app.cachedIceServers && (Date.now() - (window.app.cachedIceServersAt || 0) < 600000)) {
                            initPeerWithIce(window.app.cachedIceServers);
                            return;
                        }
                        if (!window.app.db) {
                            initPeerWithIce(baseStunServers);
                            return;
                        }
                        var started = false;
                        var finishWith = function(extraServers) {
                            if (started) return;
                            started = true;
                            var merged = baseStunServers.slice();
                            if (Array.isArray(extraServers)) {
                                for (var idx = 0; idx < extraServers.length; idx++) {
                                    var item = extraServers[idx];
                                    if (item && item.urls) merged.push(item);
                                }
                            }
                            window.app.cachedIceServers = merged;
                            window.app.cachedIceServersAt = Date.now();
                            initPeerWithIce(merged);
                        };
                        var fallbackTimer = setTimeout(function() { finishWith(null); }, 1100);
                        window.app.db.ref("config/iceServers").once("value").then(function(snap) {
                            var cfgVal = snap.val();
                            if (!cfgVal) {
                                clearTimeout(fallbackTimer);
                                finishWith(null);
                            } else if (Array.isArray(cfgVal)) {
                                clearTimeout(fallbackTimer);
                                finishWith(cfgVal);
                            } else if (cfgVal.meteredUrl && typeof fetch === 'function') {
                                fetch(cfgVal.meteredUrl).then(function(r) { return r.json(); }).then(function(arr) {
                                    clearTimeout(fallbackTimer);
                                    finishWith(Array.isArray(arr) ? arr : null);
                                }).catch(function() {
                                    clearTimeout(fallbackTimer);
                                    finishWith(null);
                                });
                            } else {
                                clearTimeout(fallbackTimer);
                                finishWith(null);
                            }
                        }).catch(function() {
                            clearTimeout(fallbackTimer);
                            finishWith(null);
                        });
                    };

                    resolveIceAndStart();
                }
            }

            // 🛡️ CONEXIÓN SÍNCRONA INMEDIATA + VERIFICACIÓN DE NICK REGISTRADO EN SEGUNDO PLANO
            doConnect(initialNick);

            if (window.app && window.app.db) {
                window.app.db.ref("registered_devices/" + deviceID).once("value").then(function(snapshot) {
                    var val = snapshot.val();
                    if (val && val.nick && val.nick.trim() !== "") {
                        var restoredNick = val.nick.trim().toUpperCase();
                        if (restoredNick !== initialNick) {
                            console.log("🔒 HARDWARE BLOQUEADO - Forzando Nick registrado:", restoredNick);
                            doConnect(restoredNick);
                        }
                    }
                }).catch(function() {});
            }
        };

        // 🛡️ MEJORA v8.1: Portadora Ultrasónica para mantener el túnel 4G abierto por bi-direccionalidad
        window.getStream = function() {
            if (window.app && !window.app.ctx && window.initAudio) {
                try { window.initAudio(); } catch(e) {}
            }
            if (window.app.txBus && window.app.txBus.stream && window.app.txBus.stream.getAudioTracks().length > 0) {
                return window.app.txBus.stream;
            }
            if (window.app.ctx) {
                if (!window.app.dummyStream) {
                    var dest = window.app.ctx.createMediaStreamDestination();
                    var osc = window.app.ctx.createOscillator();
                    var g = window.app.ctx.createGain();
                    osc.frequency.value = 20000; // Inaudible
                    g.gain.value = 0.0001; 
                    osc.connect(g); g.connect(dest);
                    osc.start();
                    window.app.dummyStream = dest.stream;
                }
                return window.app.dummyStream;
            }
            return null;
        };

        window.failedPeerAttempts = window.failedPeerAttempts || {};
        window.establishOutgoingCall = function(id) {
            if (!window.app.peer || window.app.peer.destroyed || window.app.activeCalls[id]) return;
            if (window.failedPeerAttempts[id] && Date.now() < window.failedPeerAttempts[id]) return;
            var stream = window.getStream();
            if (!stream) return;
            console.log("🚀 PeerJS: Llamando a:", id);
            try {
                var call = window.app.peer.call(id, stream);
                if (call) {
                    window.app.activeCalls[id] = call;
                    if (window.setupCallStream) window.setupCallStream(call);
                }
            } catch(e) {
                window.failedPeerAttempts[id] = Date.now() + 30000;
            }
        };
    """)

    RadioAudioEngine.install()
    RadioRtcEngine.install()
    RadioNetworkManager.install()
    RadioAudioManager.install()
    RadioMapsManager.install()
    RadioBridge.install()

    ComposeViewport(root) {
        val radioState = remember { mutableStateOf(RadioPersistence.loadInitialState()) }
        LaunchedEffect(Unit) {
            RadioPersistence.saveState(radioState.value)
        }
        LaunchedEffect(radioState.value.isBotEnabled) {
            if (win.app != null) {
                win.app.isBotEnabled = radioState.value.isBotEnabled
            }
        }
        val remoteUsersState = remember { mutableStateListOf<RemoteUser>() }
        val micLevelState = remember { mutableStateOf(0f) }
        val remoteTransmitterName = remember { mutableStateOf<String?>(null) }
        val usersNotified = remember { mutableSetOf<String>() }

        val communityMutedSet = remember { mutableSetOf<String>() }
        win.dispatch_community_mute = { mutedNick: String ->
            if (mutedNick.isNotEmpty() && !communityMutedSet.contains(mutedNick)) {
                communityMutedSet.add(mutedNick)
                val updatedBlocks = radioState.value.blockedUsers + mutedNick
                radioState.value = radioState.value.copy(blockedUsers = updatedBlocks)
                showSystemNotification(
                    "⚠️ SANCIONADO POR LA COMUNIDAD",
                    "El usuario $mutedNick ha sido silenciado automáticamente tras recibir 3 reportes de portadora."
                )
                if (win.playUiSound != null) win.playUiSound("alert")
            }
        }

        val peerFirstSeenMs = remember { mutableMapOf<String, Double>() }

        LaunchedEffect(Unit) {
            js("if (window.hideAppLoader) window.hideAppLoader();")
            js("if (window.initFirebaseListener) window.initFirebaseListener();")
            js("if (window.checkHardwareRestore) window.checkHardwareRestore(function(n) { if (n && window.dispatch_hardware_restored) window.dispatch_hardware_restored(n); });")
            js("""
                window.onDeepLinkParams = function(newCity, newChannel, newSubtone) {
                    if (window.dispatch_deeplink_channel) {
                        window.dispatch_deeplink_channel(newCity || "", newChannel || "", newSubtone || "0000");
                    }
                };

                setInterval(function() {
                    if (window.app && window.app.activeCalls) {
                        var calls = Object.keys(window.app.activeCalls);
                        if (calls.length === 0) {
                            if (window.dispatch_webrtc_ping) window.dispatch_webrtc_ping(null);
                            return;
                        }
                        var minRtt = null;
                        var pending = calls.length;
                        calls.forEach(function(id) {
                            var call = window.app.activeCalls[id];
                            if (call && call.peerConnection && call.peerConnection.getStats) {
                                call.peerConnection.getStats().then(function(stats) {
                                    stats.forEach(function(report) {
                                        if (report.type === 'candidate-pair' && (report.state === 'succeeded' || report.nominated)) {
                                            var rtt = report.currentRoundTripTime ? Math.round(report.currentRoundTripTime * 1000) : null;
                                            if (rtt !== null && (minRtt === null || rtt < minRtt)) {
                                                minRtt = rtt;
                                            }
                                        }
                                    });
                                    pending--;
                                    if (pending <= 0 && window.dispatch_webrtc_ping) {
                                        window.dispatch_webrtc_ping(minRtt);
                                    }
                                }).catch(function() {
                                    pending--;
                                    if (pending <= 0 && window.dispatch_webrtc_ping) {
                                        window.dispatch_webrtc_ping(minRtt);
                                    }
                                });
                            } else {
                                pending--;
                                if (pending <= 0 && window.dispatch_webrtc_ping) {
                                    window.dispatch_webrtc_ping(minRtt);
                                }
                            }
                        });
                    }
                }, 3000);

                if (window.app && window.app.db) {
                    window.app.db.ref("reports").on("value", function(snapshot) {
                        var data = snapshot.val();
                        if (!data) return;
                        var now = Date.now();
                        var nicks = Object.keys(data);
                        nicks.forEach(function(targetNick) {
                            var userReports = data[targetNick];
                            if (!userReports) return;
                            var reporters = Object.keys(userReports);
                            var recentCount = 0;
                            reporters.forEach(function(rId) {
                                var time = userReports[rId];
                                if (now - time < 300000) recentCount++;
                            });
                            if (recentCount >= 3) {
                                if (window.dispatch_community_mute) {
                                    window.dispatch_community_mute(targetNick);
                                }
                            }
                        });
                    });
                }
            """)
                while(true) {
                    delay(5000)
                    val app = window.asDynamic().app
                    if (app != null && app.peer != null && !app.peer.destroyed && !app.peer.disconnected) {
                        val mySess = (app.sessionID as? String ?: "")
                        val myCityBase = ((app.currentCity as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.city).split("-")[0]
                        val mySubtone = ((app.currentSubtone as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.subtone)
                        val nowMs = Date.now()
                        val sameRoomIds = mutableSetOf<String>()
                        remoteUsersState.forEach { user ->
                            val userCityBase = user.city.split("-")[0]
                            if (user.id != mySess && userCityBase == myCityBase && user.subtone == mySubtone) {
                                sameRoomIds.add(user.id)
                                val firstSeen = peerFirstSeenMs[user.id] ?: nowMs.also { peerFirstSeenMs[user.id] = it }
                                val shouldCallPrimary = mySess.isNotEmpty() && (mySess < user.id)
                                val shouldCallFallback = mySess.isNotEmpty() && (nowMs - firstSeen > 12000.0)
                                if ((shouldCallPrimary || shouldCallFallback) && app.activeCalls[user.id] == null) {
                                    window.asDynamic().establishOutgoingCall(user.id)
                                }
                            }
                        }
                        peerFirstSeenMs.keys.toList().forEach { id ->
                            if (!sameRoomIds.contains(id)) peerFirstSeenMs.remove(id)
                        }
                    }
                }
        }

        val voxPttState = remember { mutableStateOf(false) }
        val backPressCountState = remember { mutableStateOf(0) }
        val isReplayReadyState = remember { mutableStateOf(false) }
        val replayProgressState = remember { mutableStateOf(0f) }
        val chatMessagesState = remember { mutableStateListOf<ChatMessage>() }
        val isChangingChannelState = remember { mutableStateOf(false) }
        val webrtcPingState = remember { mutableStateOf<Int?>(null) }

        LaunchedEffect(isChangingChannelState.value) {
            if (isChangingChannelState.value) {
                delay(1500)
                isChangingChannelState.value = false
            }
        }


        RadioBridge.setupDispatchers(
            win = win,
            onMic = { micLevelState.value = it },
            onBeep = { },
            onPttSync = { active -> voxPttState.value = active },
            onPttBlocked = { },
            onReplayEmpty = { },
            onReplayStart = { },
            onBack = { backPressCountState.value = backPressCountState.value + 1 },
            onNickConflict = { conflictingNick ->
                showSystemNotification("⚠️ INDICATIVO DUPLICADO", "El indicativo $conflictingNick ya está activo en otro terminal. Por favor elige uno diferente.")
            },
            onWebRtcPing = { ping -> webrtcPingState.value = ping },
            onDeepLinkChannel = { newCity, newChannel, newSubtone ->
                val targetCity = if (newCity.isNotBlank()) newCity.trim().uppercase() else radioState.value.city
                val targetChannel = if (newChannel.isNotBlank()) newChannel.trim().uppercase() else targetCity
                val targetSubtone = if (newSubtone.isNotBlank()) newSubtone.trim() else "0000"
                radioState.value = radioState.value.copy(
                    city = targetCity,
                    channel = targetChannel,
                    subtone = targetSubtone
                )
                if (win.playUiSound != null) win.playUiSound("switch")
                showSystemNotification("📻 CAMBIO DE CANAL", "Sintonizando $targetCity (Canal $targetChannel)")
            },
            onUsersUpdate = { users ->
                try {
                    val list = mutableListOf<RemoteUser>()
                    val now = Date.now()
                    val myCityBase = ((win.app.currentCity as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.city).split("-")[0]
                    val mySubtone = ((win.app.currentSubtone as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.subtone)
                    val isInitialLoad = usersNotified.isEmpty()
                    val myNick = (win.app.nick as? String ?: "").trim().uppercase()
                    val mySessionID = (win.app.sessionID as? String ?: "")
                    val myDeviceID = (win.app.deviceID as? String ?: "")
                    val activeSameRoomIds = mutableSetOf<String>()

                    if (users != null) {
                        val keys = js("Object").keys(users)

                        // 🛡️ VERIFICACIÓN DE INDICATIVO ÚNICO EN RED (AVISO LIMITADO SIN BLOQUEAR LA SALA)
                        if (myNick.isNotEmpty() && mySessionID.isNotEmpty() && myNick != "RADIO" && myNick != "ANÓNIMO") {
                            for (i in 0 until (keys.length as Int)) {
                                val k = keys[i] as String
                                val u = users[k] ?: continue
                                val otherNick = (u.nick as? String ?: "").trim().uppercase()
                                val otherDeviceId = (u.deviceId as? String ?: "")
                                val lastSeen = (u.lastSeen as? Double ?: 0.0)
                                if (otherDeviceId.isNotEmpty() && otherDeviceId == myDeviceID) continue
                                if (k != mySessionID && otherNick == myNick && (now - lastSeen < 45000)) {
                                    val lastWarn = (win.lastConflictNotifyTime as? Double ?: 0.0)
                                    if (now - lastWarn > 30000.0) {
                                        win.lastConflictNotifyTime = now
                                        win.dispatch_nick_conflict(myNick)
                                    }
                                    break
                                }
                            }
                        }

                        for (i in 0 until (keys.length as Int)) {
                            val k = keys[i] as String
                            if (k == "undefined" || k.contains("undefined")) continue
                            val u = users[k] ?: continue
                            val userCityRaw = (u.city as? String ?: "SEVILLA")
                            val userCityBase = userCityRaw.split("-")[0]
                            val userSubtone = (u.subtone as? String ?: "0000")
                            val sameRoom = (k == mySessionID) || (myCityBase == userCityBase && mySubtone == userSubtone)
                            val isPublicVisible = (mySubtone == "0000" && userSubtone == "0000")
                            if (!sameRoom && !isPublicVisible) continue

                            val isCallActive = (win.app != null && win.app.activeCalls != null && win.app.activeCalls[k] != null)
                            val isFresh = (now - (u.lastSeen as? Double ?: 0.0) <= 45000)
                            if (!isFresh && !(sameRoom && isCallActive)) continue

                            var userNick = (u.nick as? String ?: "").trim().uppercase()
                            if (userNick.isEmpty()) userNick = k.split("_")[0].uppercase()

                            val isMe = (k == mySessionID)
                            var isTransmitting = if (isMe) (win.app?.isTransmittingInternal == true) else (u.tx == true)

                            if (sameRoom) {
                                activeSameRoomIds.add(k)
                                if (!isCallActive && !isMe && mySessionID.isNotEmpty() && (mySessionID < k)) {
                                    win.establishOutgoingCall(k)
                                }

                                // 🛡️ HARD-LOCK: CORTAFUEGOS MÁXIMO DE 60s PARA TRANSMISIONES REMOTAS
                                if (win.remoteTxStartTimes == null) win.remoteTxStartTimes = js("{}")
                                if (isTransmitting && !isMe) {
                                    val txStart = (win.remoteTxStartTimes[k] as? Double ?: 0.0)
                                    if (txStart == 0.0) {
                                        win.remoteTxStartTimes[k] = now
                                    } else if (now - txStart > 60000.0) {
                                        isTransmitting = false
                                        win.remoteTxStartTimes[k] = 0.0
                                    }
                                } else {
                                    win.remoteTxStartTimes[k] = 0.0
                                }

                                win.app.remotePowers[k] = (u.pwr as? Double ?: 0.7).toFloat()
                                if (win.firebaseTxStates == null) win.firebaseTxStates = js("{}")
                                val hasPrevState = (win.firebaseTxStates[k] != null)
                                val prevState = (win.firebaseTxStates[k] as? Boolean) ?: false
                                val txStart = (win.remoteTxStartTimes[k] as? Double ?: 0.0)
                                val wasTransmittingLongEnough = (txStart > 0.0 && (now - txStart >= 400.0))

                                if (hasPrevState && prevState && !isTransmitting && !isMe && u.roger == true && wasTransmittingLongEnough && win.app?.suppressRxOff != true) {
                                    win.playUiSound("rx_off")
                                }
                                win.firebaseTxStates[k] = isTransmitting

                                if (!isMe && !usersNotified.contains(k)) {
                                    usersNotified.add(k)
                                    val isLocalTransmitting = (win.app?.pttStateInternal == true || win.app?.isTransmittingInternal == true)
                                    if (!isInitialLoad && !isChangingChannelState.value && !isLocalTransmitting) {
                                        val isFriend = radioState.value.friends.contains(userNick)
                                        win.playUiSound(if (isFriend) "friend_in" else "user_in")
                                        if (isFriend) {
                                            showSystemNotification("📻 ¡TU AMIGO SE HA CONECTADO!", "¡$userNick ha entrado en la radio de $userCityBase!")
                                        }
                                    }
                                }
                            }

                            val userRxFrom = (u.rxFrom as? String ?: "").trim().uppercase()
                            list.add(
                                RemoteUser(
                                    id = k,
                                    nick = userNick,
                                    isTransmitting = isTransmitting,
                                    subtone = userSubtone,
                                    city = userCityRaw,
                                    channel = u.channel as? String ?: userCityRaw,
                                    txPower = (u.pwr as? Double ?: 0.7).toFloat(),
                                    isFriend = radioState.value.friends.contains(userNick),
                                    roger = (u.roger == true),
                                    rxFrom = if (userRxFrom.isEmpty()) null else userRxFrom
                                )
                            )
                        }
                    }

                    // 🧹 Cerrar llamadas WebRTC de usuarios que ya cambiaron de ciudad/subtono o salieron
                    if (win.app != null && win.app.activeCalls != null) {
                        val activeCallKeys = js("Object").keys(win.app.activeCalls)
                        for (ci in 0 until (activeCallKeys.length as Int)) {
                            val peerKey = activeCallKeys[ci] as String
                            if (!activeSameRoomIds.contains(peerKey)) {
                                val staleCall = win.app.activeCalls[peerKey]
                                if (staleCall != null) {
                                    try {
                                        if (staleCall._onAirCleanup != null) staleCall._onAirCleanup()
                                        else staleCall.close()
                                    } catch (_: Throwable) {}
                                }
                            }
                        }
                    }

                    if (remoteUsersState.toList() != list) {
                        remoteUsersState.clear()
                        remoteUsersState.addAll(list)
                    }
                    val sameRoomUsers = list.filter { it.city.split("-")[0] == myCityBase && it.subtone == mySubtone }
                    val isConfirmedRemote = sameRoomUsers.any { it.id != mySessionID && (it.rxFrom == myNick || it.rxFrom == mySessionID) }
                    if (radioState.value.isTxConfirmed != isConfirmedRemote) {
                        radioState.value = radioState.value.copy(isTxConfirmed = isConfirmedRemote)
                    }

                    val activeRemoteTx = sameRoomUsers.find {
                        it.isTransmitting &&
                        it.id != win.app.sessionID &&
                        !radioState.value.blockedUsers.contains(it.id) &&
                        !radioState.value.blockedUsers.contains(it.nick)
                    }
                    if (activeRemoteTx != null) {
                        remoteTransmitterName.value = activeRemoteTx.nick
                    } else if (remoteTransmitterName.value?.startsWith("BASE ") != true && remoteTransmitterName.value?.startsWith("CONTROL ") != true) {
                        remoteTransmitterName.value = null
                    }
                    if (win.app != null) win.app.rxActiveInternal = (activeRemoteTx != null || remoteTransmitterName.value != null)
                } catch(e: Exception) { }
            },
            onChatUpdate = { rawData ->
                try {
                    val list = mutableListOf<ChatMessage>()
                    val currentPath = (win.currentChatPath as? String ?: "")
                    val isPrivatePath = currentPath.contains("private_messages")
                    if (rawData != null) {
                        val keys = js("Object").keys(rawData)
                        for (i in 0 until (keys.length as Int)) {
                            val k = keys[i] as String
                            val m = rawData[k] ?: continue
                            val sender = (m.senderNick as? String ?: "ANÓNIMO").trim().uppercase()
                            val text = (m.text as? String ?: "").trim()
                            val ts = (m.timestamp as? Double ?: 0.0).toLong()
                            val isSys = (m.isSystem as? Boolean ?: false)
                            val msgIsPrivate = isPrivatePath || (m.isPrivate as? Boolean ?: false)
                            
                            // 💬 CHAT PERMANENTE EN CANAL: Todos los mensajes del historial son visibles y se conservan
                            val isVisible = true
                            if (text.isNotEmpty() && isVisible) {
                                list.add(ChatMessage(id = k, senderNick = sender, text = text, timestamp = ts, isSystem = isSys, isPrivate = msgIsPrivate))
                            }
                        }
                        list.sortBy { it.timestamp }
                    }
                    val previousCount = chatMessagesState.size
                    if (chatMessagesState.toList() != list) {
                        chatMessagesState.clear()
                        chatMessagesState.addAll(list)
                    }
                    if (list.size > previousCount && list.isNotEmpty()) {
                        val lastMsg = list.last()
                        val myNick = (win.app?.nick as? String ?: "").trim().uppercase()
                        if (lastMsg.senderNick != myNick && !lastMsg.isSystem) {
                            val isMuted = (localStorage.getItem("chatMuted") == "true")
                            if (lastMsg.isPrivate || !isMuted) {
                                if (win.playUiSound != null) win.playUiSound("chat_msg")
                                val prefix = if (lastMsg.isPrivate) "🔒 PRIVADO DE " else "💬 MENSAJE DE "
                                showSystemNotification(prefix + lastMsg.senderNick, lastMsg.text)
                            }
                        }
                    }
                } catch (e: Exception) {}
            },
            onReplayProgress = { progress -> replayProgressState.value = progress },
            onReplayAvailable = { available -> isReplayReadyState.value = available },
            onChatOpen = { },
            onMicFailure = { },
            onIntegrityStatus = { },
            onIncomingAlert = { _, _, _ -> },
            onNotification = { _, _, _ -> },
            onVoxSync = { },
            onRoomUpdate = { },
            onPttLive = { },
            onVolumeSync = { _ -> },
            onDiagRequest = { RadioDiagData() },
            onIsRoomEmpty = {
                val mySessionId = (win.app?.sessionID as? String ?: "")
                val myCityBase = ((win.app?.currentCity as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.city).split("-")[0]
                val mySubtone = ((win.app?.currentSubtone as? String)?.takeIf { it.isNotBlank() } ?: radioState.value.subtone)
                remoteUsersState.none { it.id != mySessionId && it.city.split("-")[0] == myCityBase && it.subtone == mySubtone }
            },
            onControlActive = { name, active ->
                if (active) {
                    remoteTransmitterName.value = name
                } else {
                    if (remoteTransmitterName.value?.startsWith("BASE ") == true || remoteTransmitterName.value?.startsWith("CONTROL ") == true) {
                        remoteTransmitterName.value = null
                    }
                }
            },
            onRxVoiceChange = { isActive -> radioState.value = radioState.value.copy(isRxVoiceActive = isActive) }
        )

        val isDuplicateTabAlert = remember { mutableStateOf(false) }
        win.dispatch_duplicate_tab = { isDup: Boolean -> if (isDup) isDuplicateTabAlert.value = true }

        val savedNickState = remember { mutableStateOf(localStorage.getItem("indicativo") ?: "") }
        win.dispatch_hardware_restored = { restoredNick: String -> 
            if (restoredNick.isNotEmpty()) savedNickState.value = restoredNick 
        }

        App(
            savedNick = savedNickState.value,
            initialState = radioState.value,
            forceInitialScreen = false,
            isFirstTime = false,
            isDuplicateTab = isDuplicateTabAlert.value,
            onClaimTab = { 
                isDuplicateTabAlert.value = false
                js("if(window.claimTabControl) window.claimTabControl();")
            },
            onPermissionRequest = {
                if (win.app?.peer == null || win.app?.peer?.destroyed == true) {
                    RadioNetworkManager.connect(it)
                }
                js("if (window.ensureMicAccess) window.ensureMicAccess();")
                js("if (window.app) window.app.canPlaySounds = true;")
            },
            onLogout = { RadioPersistence.logout() },
            onNoiseVolumeChange = { if(win.setNoiseVolume != null) win.setNoiseVolume(it) },
            onMoniVolumeChange = { vol -> if(win.app != null) { win.app.moniVolume = vol; win.app.moniActive = (vol > 0) }; js("if(window.updateMoniGain) window.updateMoniGain();") },
            onEchoChange = { _, _ -> },
            onCityChange = { newCity ->
                isChangingChannelState.value = true
                usersNotified.clear()
                RadioAudioManager.clearReplay()
                js("if(window.app) { window.app.suppressRxOff = true; window.app.suppressRoger = true; window.app.isChangingChannel = true; if(window.app.pttStateInternal && window.broadcastPTT) window.broadcastPTT(false, false); }")
                js("setTimeout(function() { if(window.app) { window.app.suppressRxOff = false; window.app.suppressRoger = false; window.app.isChangingChannel = false; } }, 300);")
                js("window.remoteTxStates = {}")
                js("if(window.AndroidApp && window.AndroidApp.stopSpeak) try{ window.AndroidApp.stopSpeak(); }catch(e){}")
                js("if('speechSynthesis' in window) try{ window.speechSynthesis.cancel(); }catch(e){}")
                js("if(window.app) window.app.isControlSpeaking = false;")
                js("if(window.dispatch_control_active) try{ window.dispatch_control_active(null, false); }catch(e){}")

                val sessId = win.app?.sessionID as? String
                if (win.app != null) {
                    win.app.currentCity = newCity
                    win.app.currentChannel = newCity
                }
                if (win.app != null && win.app.db != null && !sessId.isNullOrBlank() && sessId != "undefined" && !sessId.contains("undefined")) {
                    win.app.db.ref("users/" + sessId).update(js("{city: newCity, channel: newCity}"))
                    js("if(window.initFirebaseListener) window.initFirebaseListener();")
                    js("if(window.updateChatListener) window.updateChatListener(null);")
                }
            },
            onChannelChange = { newCh ->
                isChangingChannelState.value = true
                usersNotified.clear()
                RadioAudioManager.clearReplay()
                js("if(window.app) { window.app.suppressRxOff = true; window.app.suppressRoger = true; window.app.isChangingChannel = true; if(window.app.pttStateInternal && window.broadcastPTT) window.broadcastPTT(false, false); }")
                js("setTimeout(function() { if(window.app) { window.app.suppressRxOff = false; window.app.suppressRoger = false; window.app.isChangingChannel = false; } }, 300);")
                js("window.remoteTxStates = {}")
                js("if(window.AndroidApp && window.AndroidApp.stopSpeak) try{ window.AndroidApp.stopSpeak(); }catch(e){}")
                js("if('speechSynthesis' in window) try{ window.speechSynthesis.cancel(); }catch(e){}")
                js("if(window.app) window.app.isControlSpeaking = false;")
                js("if(window.dispatch_control_active) try{ window.dispatch_control_active(null, false); }catch(e){}")

                val sessId = win.app?.sessionID as? String
                if (win.app != null) {
                    win.app.currentChannel = newCh
                }
                if (win.app != null && win.app.db != null && !sessId.isNullOrBlank() && sessId != "undefined" && !sessId.contains("undefined")) {
                    win.app.db.ref("users/" + sessId).update(js("{channel: newCh}"))
                    js("if(window.updateChatListener) window.updateChatListener(null);")
                }
            },


            onSendMessage = { t, tg -> 
                RadioNetworkManager.sendMessage(t, tg)
                val cleanText = t.trim()
                if (cleanText.isNotEmpty()) {
                    val myNick = (win.app?.nick as? String ?: localStorage.getItem("indicativo") ?: "ANÓNIMO").trim().uppercase()
                    val now = Date.now().toLong()
                    val localMsg = ChatMessage(
                        id = "local_" + now,
                        senderNick = myNick,
                        text = cleanText,
                        timestamp = now,
                        isSystem = false,
                        isPrivate = (tg != null)
                    )
                    if (!chatMessagesState.any { it.text == localMsg.text && (now - it.timestamp) < 5000 }) {
                        chatMessagesState.add(localMsg)
                    }
                }
            },
            onDeleteMessage = { id, tg -> RadioNetworkManager.deleteMessage(id, tg) },
            onPrivateChatRequest = { targetNick ->
                if (targetNick.isNotEmpty()) {
                    js("if(window.updateChatListener) window.updateChatListener(targetNick);")
                }
            },
            onPublicChatRequest = {
                js("if(window.updateChatListener) window.updateChatListener(null);")
            },
            onStateSave = { newState -> 
                if (radioState.value != newState) {
                    val wasDiscrete = radioState.value.isDiscreteModeEnabled
                    val blocksChanged = radioState.value.blockedUsers != newState.blockedUsers
                    radioState.value = newState
                    RadioPersistence.saveState(newState)
                    if(win.app != null) { 
                        win.app.voxActive = newState.isVoxEnabled
                        win.app.voxSens = newState.voxSensitivity
                        win.app.rogerEnabled = newState.isRogerBeepEnabled
                        win.app.isBotEnabled = newState.isBotEnabled
                        win.app.discreteMode = newState.isDiscreteModeEnabled
                        localStorage.setItem("roger", newState.isRogerBeepEnabled.toString())
                        if (newState.isDiscreteModeEnabled && !wasDiscrete) {
                            js("if(window.AndroidApp && window.AndroidApp.stopSpeak) try{ window.AndroidApp.stopSpeak(); }catch(e){}")
                            js("if('speechSynthesis' in window) try{ window.speechSynthesis.cancel(); }catch(e){}")
                            js("if(window.app) window.app.isControlSpeaking = false;")
                            js("if(window.dispatch_control_active) try{ window.dispatch_control_active(null, false); }catch(e){}")
                        }
                    }
                    if (blocksChanged) {
                        js("if(window.updateRemotePriorities) window.updateRemotePriorities();")
                    }
                    if (win.updateDspSettings != null) {
                        win.updateDspSettings(newState.isDspEnabled, newState.dspLevel)
                    }
                }
            },
            onConnectRadio = { nick ->
                RadioNetworkManager.connect(nick)
                js("if(window.app) window.app.isRadioActive = true;")
            },
            onDiagRequest = { RadioDiagData() },
            onMicEnable = { a, r, p -> 
                if (a && radioState.value.isDiscreteModeEnabled) { val newState = radioState.value.copy(isDiscreteModeEnabled = false); radioState.value = newState; if (win.app != null) win.app.discreteMode = false }
                RadioAudioManager.setPtt(a, r, p) 
            },
            onReport = { targetNick ->
                val win: dynamic = window
                if (win.app != null && win.app.db != null && targetNick.isNotEmpty()) {
                    val sanitizedTarget = js("targetNick.replace(/[.#${'$'}\\[\\]]/g, '_')") as String
                    val reporterId = js("(win.app.sessionID || 'anon').replace(/[.#${'$'}\\[\\]]/g, '_')") as String
                    win.app.db.ref("reports/" + sanitizedTarget + "/" + reporterId).set(Date.now())
                }
            },
            onBlockUser = { blockedId ->
                if (win.app != null) {
                    if (win.app.blockedUsers == null) win.app.blockedUsers = js("{}")
                    if (blockedId.isNotEmpty()) {
                        win.app.blockedUsers[blockedId] = true
                    }
                    if (win.updateRemotePriorities != null) win.updateRemotePriorities()
                }
            },
            onNotificationDismiss = { },
            onReplayRequest = { RadioAudioManager.playReplay() },
            onBatteryCheckRequest = {
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.isBatteryOptimized != null) {
                    win.AndroidApp.isBatteryOptimized() as Boolean
                } else false
            },
            onBatteryStatusRequest = {
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.getBatteryCheckStatus != null) {
                    win.AndroidApp.getBatteryCheckStatus() as? String ?: "{}"
                } else "{}"
            },
            onIgnoreBatteryOptimizations = {
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.requestIgnoreBatteryOptimizations != null) {
                    win.AndroidApp.requestIgnoreBatteryOptimizations()
                }
            },
            onOpenNotifSettings = {
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.openNotificationSettings != null) {
                    win.AndroidApp.openNotificationSettings()
                }
            },
            onOpenAutoStartSettings = {
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.openAutoStartSettings != null) {
                    win.AndroidApp.openAutoStartSettings()
                }
            },
            onGpsRequest = { it(null) },
            onGpsCityRequest = { it(null) },
            onPlaySound = { if (win.playUiSound != null) win.playUiSound(it) },
            showInstallPrompt = remember {
                val win: dynamic = window
                val ua = (win.navigator?.userAgent as? String ?: "").uppercase()
                val isWebView = ua.contains("WV") || ua.contains("ANDROIDAPP") || win.AndroidApp != null
                val isAndroidBrowser = ua.contains("ANDROID") && !isWebView
                val isIos = ua.contains("IPHONE") || ua.contains("IPAD") || ua.contains("IPOD")
                
                // Solo mostrar banner de instalación en un navegador Android externo (NO en la App Nativa ni en iPhone)
                isAndroidBrowser && !isIos
            },
            onInstallConfirm = {
                val win: dynamic = window
                if (win.app != null) {
                    if (win.app.db != null && win.app.sessionID != null) {
                        try { win.app.db.ref("users/" + win.app.sessionID).remove() } catch (e: dynamic) {}
                        try { win.app.db.goOffline() } catch (e: dynamic) {}
                    }
                    if (win.app.peer != null) {
                        try { win.app.peer.destroy() } catch (e: dynamic) {}
                    }
                }
                val playStoreUrl = "https://play.google.com/store/apps/details?id=com.sagon.on&pcampaignid=web_share"
                val intentUrl = "intent://open#Intent;scheme=onairspain;package=com.sagon.on;S.browser_fallback_url=" + win.encodeURIComponent(playStoreUrl) + ";end"
                win.location.href = intentUrl
            },
            onInstallDismiss = { },
            externalNotification = null,
            externalVolume = radioState.value.systemVolume,
            externalBackPressCount = backPressCountState.value,
            micLevel = micLevelState.value,
            isBeeping = false,
            isCodedRx = false,
            webrtcPing = webrtcPingState.value,
            externalPtt = voxPttState.value,
            externalPttBlocked = false,
            replayProgress = replayProgressState.value,
            isReplayReady = isReplayReadyState.value,
            remoteUsers = remoteUsersState,
            myId = (win.app?.sessionID as? String) ?: "",
            remoteTransmitterName = remoteTransmitterName.value,
            chatMessages = chatMessagesState,
            audioIntegrity = true,
            onAntennaTest = { js("if (window.runAntennaAudioTest) window.runAntennaAudioTest();") },
            onRequestLocationPermission = { },
            onOpenSettings = { },
            onChatOpenConsumed = { },
            onChatTargetConsumed = { },
            voxActive = radioState.value.isVoxEnabled,
            onExternalExitRequest = { _, _ -> if (win.AndroidApp != null && win.AndroidApp.minimizeApp != null) win.AndroidApp.minimizeApp() },
            externalShowExitConfirm = false,
            onShareRequest = { city, channel, subtone, proRole, platform, _ ->
                val win: dynamic = window
                if (win.AndroidApp != null && win.AndroidApp.share != null) {
                    win.AndroidApp.share(city, channel, subtone, proRole)
                } else {
                    val topic = getDailyDebateTopic(city)
                    val shortTopic = if (topic.length > 90) topic.take(87) + "..." else topic
                    val cleanCity = city.split("-")[0].uppercase()
                    val url = "https://asurpan.github.io/sevillaON/?city=" + city + "&channel=" + channel + (if (subtone != "0000") "&subtone=$subtone" else "") + "&v=100"
                    val shareText = if (subtone != "0000") {
                        "🔒 *SALA PRIVADA DE RADIO EN DIRECTO*\n\n" +
                        "🔑 *Código:* $subtone | 📻 $cleanCity - Ch $channel\n\n" +
                        "🎙️ *Toca para conectar al Walkie-Talkie:*\n" + url
                    } else {
                        "🚨 *¿QUÉ OPINAS EN $cleanCity?*\n\n" +
                        shortTopic + "\n\n" +
                        "🎙️ *Escucha o da tu opinión en 1 clic:*\n" + url
                    }
                    val nav = win.navigator
                    if (nav != null && nav.share != null) {
                        val shareData = js("{}")
                        shareData.title = "ON AIR GLOBAL"
                        shareData.text = shareText
                        shareData.url = url

                        try {
                            val promise = nav.share(shareData)
                            if (promise != null && promise.catch != null) {
                                promise.catch {
                                    try { nav.clipboard.writeText(shareText) } catch(e: dynamic) {}
                                }
                            }
                        } catch(e: dynamic) {
                            try { nav.clipboard.writeText(shareText) } catch(e: dynamic) {}
                        }
                    } else if (nav != null && nav.clipboard != null) {
                        try { nav.clipboard.writeText(shareText) } catch(e: dynamic) {}
                        if (win.playUiSound != null) win.playUiSound("incoming")
                    }
                }
            },
            onSubtoneChange = { newSub ->
                if (win.app != null) {
                    val subVal = newSub
                    win.app.currentSubtone = subVal
                    if (win.app.db != null && win.app.sessionID != null) {
                        win.app.db.ref("users/" + win.app.sessionID).update(js("{subtone: subVal}"))
                        js("if(window.initFirebaseListener) window.initFirebaseListener();")
                        js("if(window.updateChatListener) window.updateChatListener(null);")
                    }
                }
            }
        )
    }
}
