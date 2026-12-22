package com.sagon.on

import kotlinx.browser.window

/**
 * 🎙️ RADIO AUDIO MANAGER: MOTOR DE SONIDO PROFESIONAL
 * 🔒 HARD-LOCK: PROTECTED CORE - SELLADO TOTAL v9.8
 * ⚠️ AVISO: Lógica WebRTC y Ruteo Blindada. NO MODIFICAR.
 */
object RadioAudioManager {
    fun install() {
        js(
            """
            window.app = window.app || {};
            window.app.activeCalls = window.app.activeCalls || {};
            window.app.remoteSources = window.app.remoteSources || {};
            window.app.remoteAnalysers = window.app.remoteAnalysers || {};
            window.app.remoteGains = window.app.remoteGains || {};
            window.app.remotePowers = window.app.remotePowers || {};
            window.app.remoteDummies = window.app.remoteDummies || {};
            window.app.remoteSinks = window.app.remoteSinks || {};
            
            // 🛡️ MOTOR DE DIAGNÓSTICO WEBRTC
            window.app.diag = {
                micPermission: "unknown",
                ctxState: "none",
                txPackets: 0,
                rxPackets: {},
                lastError: null,
                inputDevice: "default",
                outputDevice: "default"
            };

            window.app.currentNoiseTarget = window.app.currentNoiseTarget || 0;

            window.setNoiseVolume = function(v) {
                var target = (v <= 0) ? 0 : (v * 0.22);
                window.app.currentNoiseTarget = target;
                if (!window.app.noise || !window.app.ctx || window.app.isTransmittingInternal || window.app.isBeeping) return;
                var now = window.app.ctx.currentTime;
                // 🛡️ RAMPA SUAVE EXPONENCIAL (50ms): Elimina chasquidos y clicks al deslizar el Squelch
                window.app.noise.gain.setTargetAtTime(target, now, 0.05);
            };

            // 🚀 RE-ARMADO INSTANTÁNEO DE TARJETA Y MOTOR AL VOLVER DEL SEGUNDO PLANO
            window.wakeUpAudioEngine = function() {
                try {
                    if (!window.app || !window.app.ctx) return;
                    var now = window.app.ctx.currentTime;
                    
                    if (window.app.ctx.state !== 'running') {
                        window.app.ctx.resume().then(() => {
                            console.log("🔊 AudioContext re-armado instantáneamente desde segundo plano.");
                        }).catch(e=>{});
                    }

                    // 🛡️ LIMPIEZA DE RAMPAS CONGELADAS EN SEGUNDO PLANO (CANCEL SCHEDULED VALUES)
                    [window.app.masterOut, window.app.masterRxGain, window.app.txGate, window.app.moniGainNode].forEach(function(node) {
                        if (node && node.gain) {
                            try { node.gain.cancelScheduledValues(now); } catch(e){}
                        }
                    });

                    if (window.app.masterOut && window.app.masterOut.gain) {
                        try {
                            window.app.masterOut.connect(window.app.ctx.destination);
                            window.app.masterOut.gain.setValueAtTime(window.app.currentMasterGain || 1.0, now);
                        } catch(e){}
                    }

                    if (window.app.masterRxGain && window.app.masterRxGain.gain) {
                        try {
                            var rxGainTarget = (window.app.pttStateInternal || window.app.isBeeping) ? 0 : 1.2;
                            window.app.masterRxGain.gain.cancelScheduledValues(now);
                            window.app.masterRxGain.gain.setValueAtTime(rxGainTarget, now);
                        } catch(e){}
                    }

                    if (window.app.txGate && window.app.txGate.gain) {
                        try {
                            window.app.txGate.gain.setValueAtTime(window.app.pttStateInternal ? 1.2 : 0, now);
                        } catch(e){}
                    }

                    if (window.app.noise && window.app.noise.gain) {
                        try {
                            var noiseTarget = (window.app.pttStateInternal || window.app.isBeeping || window.app.lastDispatchedRxVoice) ? 0 : (window.app.currentNoiseTarget || 0);
                            window.app.noise.gain.cancelScheduledValues(now);
                            window.app.noise.gain.setTargetAtTime(noiseTarget, now, 0.05);
                        } catch(e){}
                    }

                    if (window.RadioAudioEngine) {
                        window.RadioAudioEngine.connectVoiceChain();
                    }

                    if (window.app.remoteSinks) {
                        Object.keys(window.app.remoteSinks).forEach(function(k) {
                            var el = window.app.remoteSinks[k];
                            if (el) {
                                if (el.srcObject && !window.app.remoteSources[k] && window.attachRemoteStreamToDsp) {
                                    window.attachRemoteStreamToDsp(k, el.srcObject);
                                }
                                try { el.play().catch(e=>{}); } catch(e){}
                            }
                        });
                    }
                } catch(e) {}
            };

            document.addEventListener('visibilitychange', function() {
                if (!document.hidden) {
                    if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();
                }
            });

            window.addEventListener('pageshow', function() {
                if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();
            });

            window.addEventListener('focus', function() {
                if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();
            });

            // 🔓 DESBLOQUEO AUTOMÁTICO DE AUDIO EN AUTOPLAY (LOGIN AUTOMÁTICO / WEBVIEW / iOS / CHROME)
            function unlockAudioOnGesture() {
                try {
                    if (window.app && window.app.ctx && window.app.ctx.state === 'suspended') {
                        window.app.ctx.resume().then(function() {
                            if (window.resumeRemoteAudios) window.resumeRemoteAudios();
                            if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();
                        }).catch(function(){});
                    } else if (window.resumeRemoteAudios) {
                        window.resumeRemoteAudios();
                        if (window.wakeUpAudioEngine) window.wakeUpAudioEngine();
                    }
                    if (window.installIosKeepAlive) window.installIosKeepAlive();
                } catch(e) {}
            }
            ['pointerdown', 'touchstart', 'click', 'keydown'].forEach(function(evtName) {
                document.addEventListener(evtName, unlockAudioOnGesture, { passive: true, capture: true });
            });

            //  BUCLE DE MANTENIMIENTO EN SEGUNDO PLANO PARA iOS / SAFARI (MEDIA SESSION API)
            window.installIosKeepAlive = function() {
                try {
                    var ua = navigator.userAgent || "";
                    var isIos = /iPad|iPhone|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
                    console.log("🍏 Detección de Dispositivo iOS/iPhone:", isIos);

                    if ('mediaSession' in navigator) {
                        navigator.mediaSession.metadata = new MediaMetadata({
                            title: 'ON AIR SPAIN — Radio CB en Directo',
                            artist: 'Frecuencia Abierta 27MHz',
                            album: 'Emisora Digital España',
                            artwork: [
                                { src: 'https://asurpan.github.io/sevillaON/logo.png', sizes: '192x192', type: 'image/png' }
                            ]
                        });
                        navigator.mediaSession.setActionHandler('play', function() {
                            if (window.app && window.app.ctx && window.app.ctx.state === 'suspended') {
                                window.app.ctx.resume();
                            }
                        });
                        navigator.mediaSession.setActionHandler('pause', function() { });
                    }

                    if (!window.app.silentAudioLoop) {
                        var audio = document.createElement('audio');
                        audio.setAttribute('loop', 'true');
                        audio.setAttribute('playsinline', 'true');
                        audio.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEARKwAAIhYAQACABAAZGF0YQAAAAA=';
                        audio.volume = 0.01;
                        audio.play().catch(function(e) {});
                        window.app.silentAudioLoop = audio;
                    }
                } catch(e) {}
            };

            window.initAudio = function() {
                if (!window.app) return;
                if (window.app.isInitializingAudio) return;
                window.app.isInitializingAudio = true;

                try {
                    if (window.app.ctx) {
                        if (window.app.ctx.state === 'suspended') {
                            window.app.ctx.resume().then(() => { console.log("🔊 AudioContext reanudado."); });
                        }
                        if (window.installIosKeepAlive) window.installIosKeepAlive();
                        if (!window.app.rawStream && typeof window.manosLibres_requestMic === 'function' && !window.app.isRequestingMic) {
                            window.manosLibres_requestMic();
                        }
                        if (window.RadioAudioEngine) window.RadioAudioEngine.connectVoiceChain();
                        window.app.isInitializingAudio = false;
                        return;
                    }
                    console.log("🏗️ Inicializando Motor de Audio...");
                    if (window.installIosKeepAlive) window.installIosKeepAlive();
                    var AC = window.AudioContext || window.webkitAudioContext;
                    window.app.ctx = new AC({ latencyHint: 'interactive' });
                    window.app.diag.ctxState = window.app.ctx.state;
                    
                    // --- 🏗️ ARQUITECTURA DE SALIDA (REFUERZO v8.8) ---
                    window.app.masterOut = window.app.ctx.createGain();
                    window.app.masterOut.connect(window.app.ctx.destination);
                    window.app.masterOut.gain.setValueAtTime(1.0, window.app.ctx.currentTime);
                    
                    window.app.masterRxGain = window.app.ctx.createGain();
                    window.app.masterRxGain.gain.value = 1.2; 
                    
                    window.app.mainCompressor = window.app.ctx.createDynamicsCompressor();
                    window.app.mainCompressor.threshold.value = -16; 
                    window.app.mainCompressor.knee.value = 12;
                    window.app.mainCompressor.ratio.value = 3.2; 
                    window.app.mainCompressor.attack.value = 0.015; 
                    window.app.mainCompressor.release.value = 0.25; 

                    window.app.filter = window.app.ctx.createBiquadFilter();
                    window.app.filter.type = "lowpass"; 
                    window.app.filter.frequency.value = 5200; 
                    window.app.filter.Q.value = 0.707; 

                    window.app.rxHighPass = window.app.ctx.createBiquadFilter();
                    window.app.rxHighPass.type = "highpass";
                    window.app.rxHighPass.frequency.value = 100;
                    window.app.rxHighPass.Q.value = 0.707;

                    // --- 🎛️ FILTRO DE PRESENCIA DSP DE VOZ NATURAL ---
                    window.app.dspPresence = window.app.ctx.createBiquadFilter();
                    window.app.dspPresence.type = "peaking";
                    window.app.dspPresence.frequency.value = 2400;
                    window.app.dspPresence.Q.value = 0.85;
                    window.app.dspPresence.gain.value = 1.5; 

                    window.app.filter.connect(window.app.rxHighPass);
                    window.app.rxHighPass.connect(window.app.dspPresence);
                    window.app.dspPresence.connect(window.app.masterRxGain);
                    window.app.masterRxGain.connect(window.app.mainCompressor);
                    window.app.mainCompressor.connect(window.app.masterOut);

                    window.updateDspSettings = function(enabled, level) {
                        if (!window.app || !window.app.ctx) return;
                        var now = window.app.ctx.currentTime;
                        var lvl = (level !== undefined) ? level : 0.5;

                        window.app.dspEnabled = enabled;
                        window.app.dspLevel = lvl;

                        if (window.app.filter) {
                            if (enabled) {
                                // 🎙️ VOZ CLARA STUDIO: Paso-bajo limpio sin resonancias nasales (4200Hz - 6200Hz)
                                window.app.filter.type = "lowpass";
                                var lpFreq = 6200 - (lvl * 2000); 
                                window.app.filter.frequency.setTargetAtTime(lpFreq, now, 0.03);
                                window.app.filter.Q.setTargetAtTime(0.707, now, 0.03);
                            } else {
                                window.app.filter.type = "allpass";
                            }
                        }

                        if (window.app.rxHighPass) {
                            if (enabled) {
                                window.app.rxHighPass.type = "highpass";
                                window.app.rxHighPass.frequency.setTargetAtTime(95 + (lvl * 45), now, 0.03);
                                window.app.rxHighPass.Q.setTargetAtTime(0.707, now, 0.03);
                            } else {
                                window.app.rxHighPass.type = "allpass";
                            }
                        }

                        if (window.app.dspPresence) {
                            if (enabled) {
                                window.app.dspPresence.type = "peaking";
                                window.app.dspPresence.frequency.setTargetAtTime(2400, now, 0.03);
                                window.app.dspPresence.gain.setTargetAtTime(0.5 + (lvl * 2.0), now, 0.03);
                            } else {
                                window.app.dspPresence.gain.setTargetAtTime(0, now, 0.03);
                            }
                        }

                        if (window.app.mainCompressor) {
                            if (enabled) {
                                window.app.mainCompressor.threshold.setTargetAtTime(-14 - (lvl * 4), now, 0.03);
                                window.app.mainCompressor.ratio.setTargetAtTime(2.5 + (lvl * 1.5), now, 0.03);
                            } else {
                                window.app.mainCompressor.threshold.setTargetAtTime(0, now, 0.03);
                                window.app.mainCompressor.ratio.setTargetAtTime(1, now, 0.03);
                            }
                        }
                    };
                    
                    console.log("🔊 Nodos de Audio Conectados v8.5");
                    
                    window.app.currentMasterGain = 1.0; 

                    window.app.silenceKeepAlive = window.app.ctx.createOscillator();
                    window.app.silenceKeepAlive.frequency.value = 5;
                    window.app.silenceKeepAliveGain = window.app.ctx.createGain();
                    window.app.silenceKeepAliveGain.gain.value = 0;
                    window.app.silenceKeepAlive.connect(window.app.silenceKeepAliveGain);
                    window.app.silenceKeepAliveGain.connect(window.app.masterOut);
                    window.app.silenceKeepAlive.start();

                    window.app.androidKeepAlive = window.app.ctx.createOscillator();
                    window.app.androidKeepAlive.frequency.value = 20500; 
                    window.app.androidKeepAliveGain = window.app.ctx.createGain();
                    window.app.androidKeepAliveGain.gain.value = 0.00005; // 🛡️ Silencio absoluto para el oído humano
                    var lfoA16 = window.app.ctx.createOscillator();
                    lfoA16.frequency.value = 0.5; 
                    var lfoA16Gain = window.app.ctx.createGain();
                    lfoA16Gain.gain.value = 100; 
                    lfoA16.connect(lfoA16Gain);
                    lfoA16Gain.connect(window.app.androidKeepAlive.frequency);
                    window.app.androidKeepAlive.connect(window.app.androidKeepAliveGain);
                    window.app.androidKeepAliveGain.connect(window.app.ctx.destination); 
                    window.app.androidKeepAlive.start();
                    lfoA16.start();
                    
                    // 🛡️ SISTEMA DITHER (v9.8): Ruido Oculto Ultra-Suave e inaudible
                    var ditherSize = window.app.ctx.sampleRate;
                    var ditherBuffer = window.app.ctx.createBuffer(1, ditherSize, window.app.ctx.sampleRate);
                    var ditherData = ditherBuffer.getChannelData(0);
                    for (var i = 0; i < ditherSize; i++) { ditherData[i] = (Math.random() * 2 - 1) * 0.05; }
                    var ditherSource = window.app.ctx.createBufferSource();
                    ditherSource.buffer = ditherBuffer;
                    ditherSource.loop = true;
                    var ditherGain = window.app.ctx.createGain();
                    ditherGain.gain.value = 0.00005; // 🛡️ Reducido 100 veces para silencio total
                    ditherSource.connect(ditherGain);
                    ditherGain.connect(window.app.masterOut);
                    ditherSource.start();
                    
                    // 📻 RUIDO ATMOSFÉRICO QRM 27MHz (RUIDO ROSA SEDOSO Y CÁLIDO CB ANALÓGICO)
                    var bufferSize = 2 * window.app.ctx.sampleRate,
                        noiseBuffer = window.app.ctx.createBuffer(1, bufferSize, window.app.ctx.sampleRate),
                        output = noiseBuffer.getChannelData(0);

                    // Generador de Ruido Rosa Voss-McCartney (1/f): Elimina el soplido metálico áspero y crea el murmullo sedoso real
                    var b0 = 0, b1 = 0, b2 = 0, b3 = 0, b4 = 0, b5 = 0, b6 = 0;
                    for (var i = 0; i < bufferSize; i++) {
                        var white = Math.random() * 2 - 1;
                        b0 = 0.99886 * b0 + white * 0.0555179;
                        b1 = 0.99332 * b1 + white * 0.0750759;
                        b2 = 0.96900 * b2 + white * 0.1538520;
                        b3 = 0.86650 * b3 + white * 0.3104856;
                        b4 = 0.55000 * b4 + white * 0.5329522;
                        b5 = -0.7616 * b5 - white * 0.0168980;
                        output[i] = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362;
                        output[i] *= 0.11; 
                        b6 = white * 0.115926;
                    }

                    var noiseSource = window.app.ctx.createBufferSource();
                    noiseSource.buffer = noiseBuffer;
                    noiseSource.loop = true;

                    window.app.noise = window.app.ctx.createGain();
                    window.app.noise.gain.value = 0; 

                    // Filtro Paso Bajo Cálido (1800Hz): Recorte de agudos ásperos para resonancia analógica
                    var noiseFilter = window.app.ctx.createBiquadFilter();
                    noiseFilter.type = "lowpass";
                    noiseFilter.frequency.value = 1800; 
                    noiseFilter.Q.value = 0.7;

                    window.app.lfo = window.app.ctx.createOscillator();
                    window.app.lfo.frequency.value = 0.05; 
                    window.app.lfoGain = window.app.ctx.createGain();
                    window.app.lfoGain.gain.value = 0; 
                    window.app.lfo.connect(window.app.lfoGain);
                    window.app.lfoGain.connect(window.app.noise.gain);
                    window.app.lfo.start();

                    noiseSource.connect(noiseFilter);
                    noiseFilter.connect(window.app.noise);
                    window.app.noise.connect(window.app.filter); 
                    noiseSource.start();

                    if (window.app.currentNoiseTarget > 0 && !window.app.isTransmittingInternal && !window.app.isBeeping) {
                        window.app.noise.gain.setTargetAtTime(window.app.currentNoiseTarget, window.app.ctx.currentTime, 0.08);
                    }

                    window.setMasterVolume = function(v) {
                        if (!window.app || !window.app.masterOut) return;
                        var gainVal = (v <= 0) ? 0 : v;
                        window.app.currentMasterGain = gainVal; 
                        if (!window.app.pttStateInternal) {
                            window.app.masterOut.gain.setTargetAtTime(gainVal, window.app.ctx.currentTime, 0.05);
                        }
                    };

                    window.updateMasterVolume = function() {
                        if (window.app && window.app.masterOut && window.app.ctx) {
                            if (window.app.pttStateInternal) return;
                            try { window.app.masterOut.connect(window.app.ctx.destination); } catch(e) {}
                            window.app.masterOut.gain.setTargetAtTime(window.app.currentMasterGain || 1.0, window.app.ctx.currentTime, 0.1);
                        }
                    };

                    window.app.txBus = window.app.ctx.createMediaStreamDestination();
                    window.app.txGate = window.app.ctx.createGain();
                    window.app.txGate.gain.value = 0;
                    window.app.txGate.connect(window.app.txBus);

                    if (window.app.voiceBoost) {
                        try { window.app.voiceBoost.connect(window.app.txGate); } catch(e){}
                    }

                    window.updatePeerSenders = function() {
                        if (!window.app || !window.app.activeCalls) return;
                        var txStream = (window.app.txBus && window.app.txBus.stream && window.app.txBus.stream.getAudioTracks().length > 0) ? window.app.txBus.stream : null;
                        if (!txStream) return;
                        var newTrack = txStream.getAudioTracks()[0];
                        if (!newTrack) return;

                        var peerIds = Object.keys(window.app.activeCalls);
                        peerIds.forEach(function(id) {
                            var call = window.app.activeCalls[id];
                            if (call && call.peerConnection) {
                                try {
                                    var senders = call.peerConnection.getSenders();
                                    senders.forEach(function(sender) {
                                        if (sender && sender.track) {
                                            if (sender.track.id !== newTrack.id) {
                                                console.log("🚀 WebRTC: Reemplazando pista remota con txBus track para:", id);
                                                sender.replaceTrack(newTrack).catch(function(e){ console.error("replaceTrack error:", e); });
                                            }
                                        } else if (sender && !sender.track) {
                                            sender.replaceTrack(newTrack).catch(function(e){ console.error("replaceTrack error:", e); });
                                        }
                                    });
                                } catch(e) {}
                            }
                        });
                    };

                    window.app.keepAlive = window.app.ctx.createOscillator();
                    window.app.keepAlive.frequency.value = 20000;
                    window.app.keepAliveGain = window.app.ctx.createGain();
                    window.app.keepAliveGain.gain.value = 0.01; 
                    window.app.keepAlive.connect(window.app.keepAliveGain);
                    window.app.keepAliveGain.connect(window.app.txBus);
                    window.app.keepAlive.start();

                    window.app.moniGainNode = window.app.ctx.createGain();
                    window.app.moniGainNode.gain.value = 0;
                    window.app.moniGainNode.connect(window.app.masterOut);

                    // 🎙️ BUS DE GRABACIÓN MASTER PARA REPLAY (PTT PROPIO + RX REMOTO)
                    window.app.masterRecordBus = window.app.ctx.createGain();
                    window.app.masterRecordBus.gain.value = 1.5;

                    if (window.app.txGate) window.app.txGate.connect(window.app.masterRecordBus);
                    if (window.app.masterRxGain) window.app.masterRxGain.connect(window.app.masterRecordBus);
                    if (window.app.voiceBoost) {
                        try { window.app.voiceBoost.connect(window.app.moniGainNode); } catch(e){}
                        try { window.app.voiceBoost.connect(window.app.masterRecordBus); } catch(e){}
                    }

                    window.app.replayCompressor = window.app.ctx.createDynamicsCompressor();
                    window.app.replayCompressor.threshold.value = -24;
                    window.app.replayCompressor.ratio.value = 8;
                    window.app.masterRecordBus.connect(window.app.replayCompressor);

                    if (!window.app.rawStream && typeof window.manosLibres_requestMic === 'function' && !window.app.isRequestingMic) {
                        window.manosLibres_requestMic();
                    }
                    if (window.RadioAudioEngine) window.RadioAudioEngine.connectVoiceChain();
                } catch(e) { }
                window.app.isInitializingAudio = false;
            };

            window.stopCurrentRogerBeep = function() {
                if (!window.app) return;
                window.app.isBeeping = false;
                if (window.app.currentRogerOsc) {
                    try {
                        window.app.currentRogerOsc.stop();
                        window.app.currentRogerOsc.disconnect();
                    } catch(e) {}
                    window.app.currentRogerOsc = null;
                }
                if (window.app.currentRogerGain) {
                    try { window.app.currentRogerGain.disconnect(); } catch(e) {}
                    window.app.currentRogerGain = null;
                }
                if (window.app.currentLocalRogerGain) {
                    try { window.app.currentLocalRogerGain.disconnect(); } catch(e) {}
                    window.app.currentLocalRogerGain = null;
                }
            };

            window.playRogerBeepTone = function(sendToTxBus) {
                if (!window.app || !window.app.ctx) return;
                if (window.stopCurrentRogerBeep) window.stopCurrentRogerBeep();

                var doPlay = function() {
                    if (!window.app || !window.app.ctx) return;
                    try {
                        var ctx = window.app.ctx;
                        var bTime = ctx.currentTime + 0.01;

                        var beepOsc = ctx.createOscillator();
                        var localBeepGain = ctx.createGain();

                        beepOsc.type = "triangle";
                        beepOsc.frequency.setValueAtTime(1955, bTime);

                        localBeepGain.gain.cancelScheduledValues(bTime);
                        localBeepGain.gain.setValueAtTime(0.50, bTime);
                        localBeepGain.gain.setValueAtTime(0.50, bTime + 0.292);
                        localBeepGain.gain.linearRampToValueAtTime(0.001, bTime + 0.30);
                        localBeepGain.gain.setValueAtTime(0, bTime + 0.305);

                        if (window.app.masterOut) localBeepGain.connect(window.app.masterOut);

                        if (sendToTxBus && window.app.txBus) {
                            var txBeepGain = ctx.createGain();
                            txBeepGain.gain.cancelScheduledValues(bTime);
                            txBeepGain.gain.setValueAtTime(0.50, bTime);
                            txBeepGain.gain.setValueAtTime(0.50, bTime + 0.292);
                            txBeepGain.gain.linearRampToValueAtTime(0.001, bTime + 0.30);
                            txBeepGain.gain.setValueAtTime(0, bTime + 0.305);

                            beepOsc.connect(txBeepGain);
                            txBeepGain.connect(window.app.txBus);
                            window.app.currentLocalRogerGain = txBeepGain;
                        }

                        beepOsc.connect(localBeepGain);

                        window.app.currentRogerOsc = beepOsc;
                        window.app.currentRogerGain = localBeepGain;
                        window.app.isBeeping = true;

                        beepOsc.start(bTime);
                        beepOsc.stop(bTime + 0.30);

                        setTimeout(function() {
                            if (window.app && window.app.currentRogerOsc === beepOsc) {
                                window.stopCurrentRogerBeep();
                            }
                        }, 350);

                    } catch(e) {
                        console.error("RogerBeep error", e);
                        if (window.app) window.app.isBeeping = false;
                    }
                };

                if (window.app.ctx.state !== 'running') {
                    window.app.ctx.resume().then(doPlay).catch(doPlay);
                } else {
                    doPlay();
                }
            };

            window.resumeRemoteAudios = function() {
                if (!window.app || !window.app.remoteSinks) return;
                try {
                    Object.keys(window.app.remoteSinks).forEach(function(peerId) {
                        var audioEl = window.app.remoteSinks[peerId];
                        if (audioEl && audioEl.paused) {
                            audioEl.play().catch(function(e){});
                        }
                    });
                } catch(e) {}
            };

            window.broadcastPTT = function(active, roger, power) {
                try {
                    if(!window.app) return;
                    if (!window.app.ctx && window.initAudio) { try { window.initAudio(); } catch(e){} }
                    
                    var now = (window.app.ctx && typeof window.app.ctx.currentTime === 'number') ? window.app.ctx.currentTime : 0;
                    var nowTime = Date.now();
                    var sessionRef = (window.app.db && window.app.sessionID && window.app.sessionID !== "undefined" && window.app.sessionID.indexOf("undefined") === -1) ? window.app.db.ref("users/" + window.app.sessionID) : null;
                    var wasTransmitting = (window.app.pttStateInternal === true || window.app.isTransmittingInternal === true);

                    // 🛡️ COMPROBACIÓN DE COOLDOWN ANTI-PORTADORA (5s)
                    if (active && window.app.pttCooldownUntil && nowTime < window.app.pttCooldownUntil) {
                        var remainingSec = Math.ceil((window.app.pttCooldownUntil - nowTime) / 1000);
                        if (window.playUiSound) try { window.playUiSound("ptt_blocked"); } catch(e){}
                        if (window.dispatch_notification) try { window.dispatch_notification("⏳ COOLDOWN ANTI-PORTADORA", "Espera " + remainingSec + "s antes de transmitir de nuevo.", "warning"); } catch(e){}
                        return;
                    }

                    if (active) {
                        if (window.stopCurrentRogerBeep) window.stopCurrentRogerBeep();
                        if (window.resumeRemoteAudios) window.resumeRemoteAudios();
                        if (window.app.ctx && window.app.ctx.state !== 'running') {
                            try { window.app.ctx.resume(); } catch(e){}
                        }

                        // 🛡️ VERIFICACIÓN E INYECCIÓN DE VOZ EN PTT
                        if (window.app.rawStream && window.app.rawStream.getAudioTracks().length > 0) {
                            if (window.app.voiceBoost && window.app.txGate) {
                                try { window.app.voiceBoost.connect(window.app.txGate); } catch(e){}
                            }
                        } else if (window.app.diag && window.app.diag.micPermission === "denied") {
                            if (window.dispatch_notification) {
                                try {
                                    window.dispatch_notification(
                                        "🎙️ MICRÓFONO BLOQUEADO",
                                        "Activa el permiso de micrófono en los ajustes para transmitir tu voz.",
                                        "warning"
                                    );
                                } catch(e){}
                            }
                        } else if (typeof window.ensureMicAccess === 'function') {
                            window.ensureMicAccess();
                        } else if (typeof window.manosLibres_requestMic === 'function') {
                            window.manosLibres_requestMic().then(function() {
                                if (window.app.voiceBoost && window.app.txGate) {
                                    try { window.app.voiceBoost.connect(window.app.txGate); } catch(e){}
                                }
                            });
                        }

                        // 🛡️ CORTE RADICAL E INMEDIATO DE VOZ Y PORTADORA DEL BOT AL PULSAR PTT
                        window.app.isControlSpeaking = false;
                        window.app.isSpeechCancelled = true;
                        try { if (window.speechSynthesis) window.speechSynthesis.cancel(); } catch(e) {}
                        try { if (window.AndroidApp && window.AndroidApp.stopSpeak) window.AndroidApp.stopSpeak(); } catch(e) {}
                        if (window.dispatch_control_active) try { window.dispatch_control_active(null, false); } catch(e) {}

                        if (window.app.rogerReleaseTimeout) {
                            clearTimeout(window.app.rogerReleaseTimeout);
                            window.app.rogerReleaseTimeout = null;
                        }
                        window.app.pttStateInternal = true; 
                        window.app.isTransmittingInternal = true; 
                        window.app.hasUserModulated = true; // 🎙️ MARCAR QUE EL USUARIO HA INTERACTUADO CON EL PTT
                        window.app.isBeeping = false;

                        // 1. TEMPORIZADOR DE CORTE AUTOMÁTICO DE 60 SEGUNDOS (MAX PTT TIMEOUT)
                        if (window.app.txMaxTimeout) clearTimeout(window.app.txMaxTimeout);
                        window.app.txMaxTimeout = setTimeout(function() {
                            if (window.dispatch_notification) try { window.dispatch_notification("⏱️ CAMBIO AUTOMÁTICO (60s)", "Tiempo de cambio alcanzado.", "info"); } catch(e){}
                            if (window.playUiSound) try { window.playUiSound("ptt_off"); } catch(e){}
                            window.broadcastPTT(false, true, power);
                        }, 60000);

                        // 🔴 NOTIFICAR A COMPOSE UI (PANTALLA Y BOTÓN EN ROJO "AIRE")
                        if (window.dispatch_ptt_sync) try { window.dispatch_ptt_sync(true); } catch(e) {}
                        if (window.dispatch_ptt_live) try { window.dispatch_ptt_live(true); } catch(e) {}

                        try { if (sessionRef) sessionRef.update({ tx: true, pwr: power || 0.7 }); } catch(e) {}
                        if (!window.app.rawStream && typeof window.manosLibres_requestMic === 'function') {
                            try { window.manosLibres_requestMic(); } catch(e){}
                        }
                        if (window.app.voiceBoost && window.app.txGate) {
                            try { window.app.voiceBoost.connect(window.app.txGate); } catch(e){}
                        }
                        try {
                            if (window.app.txGate && window.app.ctx) {
                                window.app.txGate.gain.cancelScheduledValues(now);
                                window.app.txGate.gain.setValueAtTime(window.app.txGate.gain.value, now);
                                window.app.txGate.gain.setTargetAtTime(1.2, now, 0.03);
                            }
                        } catch(e) {}
                        if (window.updatePeerSenders) try { window.updatePeerSenders(); } catch(e) {}
                        try {
                            if (window.app.masterRxGain && window.app.ctx) {
                                window.app.masterRxGain.gain.cancelScheduledValues(now);
                                window.app.masterRxGain.gain.setValueAtTime(window.app.masterRxGain.gain.value, now);
                                window.app.masterRxGain.gain.setTargetAtTime(0, now, 0.04);
                            }
                        } catch(e) {}
                        try {
                            if (window.app.noise && window.app.ctx) {
                                window.app.noise.gain.cancelScheduledValues(now);
                                window.app.noise.gain.setValueAtTime(window.app.noise.gain.value, now);
                                window.app.noise.gain.setTargetAtTime(0, now, 0.04);
                            }
                        } catch(e) {}
                        try { if (window.updateMoniGain) window.updateMoniGain(); } catch(e) {}
                    } else {
                        window.app.pttStateInternal = false;

                        if (window.app.txMaxTimeout) { clearTimeout(window.app.txMaxTimeout); window.app.txMaxTimeout = null; }
                        if (window.app.silenceCheckInterval) { clearInterval(window.app.silenceCheckInterval); window.app.silenceCheckInterval = null; }
                        window.app.silenceStartTime = null;

                        try {
                            if (window.app.txGate && window.app.ctx) {
                                window.app.txGate.gain.cancelScheduledValues(now);
                                window.app.txGate.gain.setValueAtTime(window.app.txGate.gain.value, now);
                                window.app.txGate.gain.setTargetAtTime(0, now, 0.03);
                            }
                        } catch(e) {}

                        if (window.app.ctx && window.app.ctx.state !== 'running') {
                            try { window.app.ctx.resume(); } catch(e){}
                        }

                        var isChanging = (window.app && window.app.isChangingChannel === true);
                        var isSuppressed = (window.app && window.app.suppressRoger === true);
                        var isRogerConfigured = (roger !== false && (window.app && window.app.rogerEnabled !== false));
                        var shouldPlayRoger = (wasTransmitting === true && isRogerConfigured && !isChanging && !isSuppressed);

                        if (shouldPlayRoger && window.app.ctx) {
                            if (window.playRogerBeepTone) window.playRogerBeepTone(true);

                            if (window.app.rogerReleaseTimeout) clearTimeout(window.app.rogerReleaseTimeout);
                            window.app.rogerReleaseTimeout = setTimeout(function() {
                                window.app.isTransmittingInternal = false;
                                window.app.isBeeping = false;
                                if (window.stopCurrentRogerBeep) window.stopCurrentRogerBeep();
                                if (window.dispatch_ptt_sync) try { window.dispatch_ptt_sync(false); } catch(e) {}
                                if (window.dispatch_ptt_live) try { window.dispatch_ptt_live(false); } catch(e) {}
                                try { if (sessionRef) sessionRef.update({ tx: false }); } catch(e) {}
                                try {
                                    var endNow = window.app.ctx ? window.app.ctx.currentTime : now;
                                    if (window.app.masterRxGain && window.app.ctx && !window.app.pttStateInternal) {
                                        window.app.masterRxGain.gain.cancelScheduledValues(endNow);
                                        window.app.masterRxGain.gain.setValueAtTime(window.app.masterRxGain.gain.value, endNow);
                                        window.app.masterRxGain.gain.setTargetAtTime(1.2, endNow + 0.02, 0.05);
                                    }
                                    if (window.app.noise && window.app.ctx && !window.app.pttStateInternal) {
                                        window.app.noise.gain.cancelScheduledValues(endNow);
                                        window.app.noise.gain.setValueAtTime(window.app.noise.gain.value, endNow);
                                        window.app.noise.gain.setTargetAtTime(window.app.currentNoiseTarget || 0, endNow + 0.02, 0.05);
                                    }
                                    if (window.updateMoniGain) window.updateMoniGain();
                                } catch(e) {}
                            }, 660);
                        } else {
                            window.app.isTransmittingInternal = false;
                            window.app.isBeeping = false;
                            if (window.dispatch_ptt_sync) try { window.dispatch_ptt_sync(false); } catch(e) {}
                            if (window.dispatch_ptt_live) try { window.dispatch_ptt_live(false); } catch(e) {}
                            try { if (sessionRef) sessionRef.update({ tx: false }); } catch(e) {}
                            try {
                                var endNow = window.app.ctx ? window.app.ctx.currentTime : now;
                                if (window.app.masterRxGain && window.app.ctx) {
                                    window.app.masterRxGain.gain.cancelScheduledValues(endNow);
                                    window.app.masterRxGain.gain.setValueAtTime(window.app.masterRxGain.gain.value, endNow);
                                    window.app.masterRxGain.gain.setTargetAtTime(1.2, endNow, 0.06);
                                }
                                if (window.app.noise && window.app.ctx) {
                                    window.app.noise.gain.cancelScheduledValues(endNow);
                                    window.app.noise.gain.setValueAtTime(window.app.noise.gain.value, endNow);
                                    window.app.noise.gain.setTargetAtTime(window.app.currentNoiseTarget || 0, endNow, 0.06);
                                }
                                if (window.updateMoniGain) window.updateMoniGain();
                            } catch(e) {}
                            if (window.checkControlStationResponse) try { window.checkControlStationResponse(); } catch(e) {}
                        }
                    }
                } catch(fatalErr) {
                    console.error("broadcastPTT error", fatalErr);
                    if (window.app) {
                        window.app.pttStateInternal = false;
                        window.app.isTransmittingInternal = false;
                        window.app.isBeeping = false;
                    }
                    if (window.dispatch_ptt_sync) try { window.dispatch_ptt_sync(false); } catch(e) {}
                    if (window.dispatch_ptt_live) try { window.dispatch_ptt_live(false); } catch(e) {}
                }
            };

            window.attachRemoteStreamToDsp = function(peerId, remoteStream) {
                try {
                    if (!window.app || !window.app.ctx || !remoteStream) return false;
                    // Evitar nodos huérfanos si PeerJS dispara 'stream' más de una vez
                    try { if (window.app.remoteSources[peerId]) window.app.remoteSources[peerId].disconnect(); } catch(e){}
                    try { if (window.app.remoteGains[peerId]) window.app.remoteGains[peerId].disconnect(); } catch(e){}

                    var source = window.app.ctx.createMediaStreamSource(remoteStream);
                    var analyser = window.app.ctx.createAnalyser();
                    var gainNode = window.app.ctx.createGain();
                    analyser.fftSize = 256;

                    source.connect(analyser);
                    source.connect(gainNode);

                    // 🎛️ CONEXIÓN DSP: La voz remota DEBE pasar por el filtro DSP para que el deslizador tenga efecto directo
                    if (window.app.filter) {
                        gainNode.connect(window.app.filter);
                    } else if (window.app.masterRxGain) {
                        gainNode.connect(window.app.masterRxGain);
                    }

                    // 🛡️ REPLAY RECORDING: Conectar audio remoto al bus de grabación para Replay
                    if (window.app.masterRecordBus) gainNode.connect(window.app.masterRecordBus);

                    window.app.remoteSources[peerId] = source;
                    window.app.remoteAnalysers[peerId] = analyser;
                    window.app.remoteGains[peerId] = gainNode;
                    window.app.remoteNicks = window.app.remoteNicks || {};
                    window.app.remoteNicks[peerId] = peerId.split("_")[0].toUpperCase();
                    if (window.updatePeerSenders) try { window.updatePeerSenders(); } catch(e) {}
                    if (window.app.masterOut) {
                        try { window.app.masterOut.connect(window.app.ctx.destination); } catch(e) {}
                    }
                    return true;
                } catch(e) {
                    console.warn("attachRemoteStreamToDsp fallback:", e);
                    return false;
                }
            };

            window.setupCallStream = function(call) {
                console.log("🛡️ AUDITORÍA: Vinculando flujo WebRTC:", call.peer);
                var cleaned = false;
                var streamTimeout = null;
                var iceDisconnectTimer = null;

                var remoteAudio = document.createElement("audio");
                remoteAudio.setAttribute("autoplay", "true");
                remoteAudio.setAttribute("playsinline", "true");
                remoteAudio.muted = false;
                remoteAudio.volume = Math.min(1.0, (window.app && typeof window.app.currentMasterGain === 'number') ? window.app.currentMasterGain : 0.90);
                remoteAudio.style.cssText = "position:fixed;width:1px;height:1px;top:0;left:0;opacity:0.001;pointer-events:none;z-index:-1";
                document.body.appendChild(remoteAudio);
                window.app.remoteSinks = window.app.remoteSinks || {};
                window.app.remoteSinks[call.peer] = remoteAudio;

                function cleanupCall() {
                    if (cleaned) return;
                    cleaned = true;
                    if (streamTimeout) { clearTimeout(streamTimeout); streamTimeout = null; }
                    if (iceDisconnectTimer) { clearTimeout(iceDisconnectTimer); iceDisconnectTimer = null; }
                    try { if (window.app.remoteSources[call.peer]) window.app.remoteSources[call.peer].disconnect(); } catch(e){}
                    try { if (window.app.remoteGains[call.peer]) window.app.remoteGains[call.peer].disconnect(); } catch(e){}
                    try { if (window.app.remoteSinks && window.app.remoteSinks[call.peer]) window.app.remoteSinks[call.peer].remove(); } catch(e){}
                    try { remoteAudio.remove(); } catch(e){}
                    try { call.close(); } catch(e){}
                    delete window.app.remoteSources[call.peer];
                    delete window.app.remoteGains[call.peer];
                    delete window.app.remoteAnalysers[call.peer];
                    if (window.app.remoteSinks) delete window.app.remoteSinks[call.peer];
                    delete window.app.activeCalls[call.peer];
                }
                call._onAirCleanup = cleanupCall;

                // 🛡️ ANTI-ZOMBIE: Si no llega audio en 12s o ICE falla, limpiar para permitir reconexión automática
                streamTimeout = setTimeout(function() {
                    var hasSinkStream = !!(window.app.remoteSinks && window.app.remoteSinks[call.peer] && window.app.remoteSinks[call.peer].srcObject);
                    if (!cleaned && !window.app.remoteSources[call.peer] && !hasSinkStream) {
                        console.warn("⏱️ Timeout WebRTC sin stream remoto para:", call.peer);
                        window.failedPeerAttempts = window.failedPeerAttempts || {};
                        window.failedPeerAttempts[call.peer] = Date.now() + 8000;
                        cleanupCall();
                    }
                }, 12000);

                function attachIceMonitor() {
                    var pc = call.peerConnection;
                    if (!pc || pc._onAirIceMonitored) return;
                    pc._onAirIceMonitored = true;
                    pc.addEventListener('iceconnectionstatechange', function() {
                        var st = pc.iceConnectionState;
                        if (st === 'failed' || st === 'closed') {
                            console.warn("⚠️ ICE estado terminal (" + st + ") con:", call.peer);
                            window.failedPeerAttempts = window.failedPeerAttempts || {};
                            window.failedPeerAttempts[call.peer] = Date.now() + 5000;
                            cleanupCall();
                        } else if (st === 'disconnected') {
                            if (!iceDisconnectTimer) {
                                iceDisconnectTimer = setTimeout(function() {
                                    if (!cleaned && pc.iceConnectionState === 'disconnected') {
                                        console.warn("⚠️ ICE desconectado > 4s, reiniciando enlace con:", call.peer);
                                        cleanupCall();
                                    }
                                }, 4000);
                            }
                        } else if (st === 'connected' || st === 'completed') {
                            if (iceDisconnectTimer) { clearTimeout(iceDisconnectTimer); iceDisconnectTimer = null; }
                        }
                    });
                }
                attachIceMonitor();
                
                call.on('stream', function(remoteStream) {
                    if (streamTimeout) { clearTimeout(streamTimeout); streamTimeout = null; }
                    attachIceMonitor();
                    console.log("🔊 VOZ RECIBIDA. Tracks:", remoteStream.getAudioTracks().length);
                    
                    if (remoteStream.getAudioTracks().length === 0) console.error("⚠️ ALERTA: Stream recibido pero tiene 0 pistas de audio.");
                    remoteAudio.srcObject = remoteStream;
                    window.app.remoteSinks = window.app.remoteSinks || {};
                    window.app.remoteSinks[call.peer] = remoteAudio;
                    window.app.remoteNicks = window.app.remoteNicks || {};
                    window.app.remoteNicks[call.peer] = call.peer.split("_")[0].toUpperCase();

                    if (!window.app.ctx && window.initAudio) window.initAudio();

                    var dspAttached = false;
                    if (window.app.ctx) {
                        dspAttached = window.attachRemoteStreamToDsp(call.peer, remoteStream);
                    }

                    // 🛡️ FALLBACK GARANTIZADO: Solo bajar el <audio> nativo si WebAudio está en 'running'
                    var dspActive = dspAttached && window.app.ctx && window.app.ctx.state === 'running';
                    var fallbackVol = Math.min(1.0, (window.app && typeof window.app.currentMasterGain === 'number') ? window.app.currentMasterGain : 0.90);
                    remoteAudio.volume = dspActive ? 0.001 : fallbackVol;
                    remoteAudio.play().catch(function(e) { console.error("Autoplay play error", e); });
                    
                    if (window.app.ctx && window.app.ctx.state !== 'running') {
                        window.app.ctx.resume().then(function() {
                            if (!window.app.remoteSources[call.peer] && window.attachRemoteStreamToDsp) {
                                window.attachRemoteStreamToDsp(call.peer, remoteStream);
                            }
                            remoteAudio.volume = window.app.remoteSources[call.peer] ? 0.001 : fallbackVol;
                            remoteAudio.play().catch(function(e) {});
                        }).catch(function(){});
                    }
                });

                call.on('close', cleanupCall);
                call.on('error', function(err) {
                    console.error("❌ ERROR WebRTC en llamada:", err);
                    cleanupCall();
                });
            };

            window.app.discreteBeepPlayed = {};
            window.app.lastDispatchedRxVoice = false;

            function updateRemotePriorities() {
                if(!window.app || !window.app.ctx) return;
                
                if (window.app.ctx.state !== 'running') window.app.ctx.resume().catch(e=>{});

                var peers = Object.keys(window.app.remoteSources);
                var rxActive = window.app.rxActiveInternal || false;
                var blockedMap = window.app.blockedUsers || {};

                var isLocalTransmitting = (window.app && (window.app.pttStateInternal === true || window.app.isTransmittingInternal === true));
                var ctxRunning = (window.app.ctx.state === 'running');
                var fallbackMasterVol = Math.min(1.0, (window.app && typeof window.app.currentMasterGain === 'number') ? window.app.currentMasterGain : 0.90);

                // 🛡️ Mantener <audio> sincronizado como fallback audible si AudioContext no está running o falta DSP
                if (window.app.remoteSinks) {
                    Object.keys(window.app.remoteSinks).forEach(function(id) {
                        var sink = window.app.remoteSinks[id];
                        if (!sink) return;
                        var pNick = (window.app.remoteNicks && window.app.remoteNicks[id]) ? window.app.remoteNicks[id] : id.split("_")[0].toUpperCase();
                        var blocked = !!(blockedMap[id] || blockedMap[pNick]);
                        var isDiscrete = window.app.discreteMode === true;
                        if (blocked || isDiscrete || isLocalTransmitting) {
                            sink.volume = 0;
                        } else if (ctxRunning && window.app.remoteSources[id]) {
                            sink.volume = 0.001;
                        } else {
                            if (sink.srcObject && !window.app.remoteSources[id] && window.attachRemoteStreamToDsp) {
                                window.attachRemoteStreamToDsp(id, sink.srcObject);
                            }
                            sink.volume = fallbackMasterVol;
                            if (sink.paused && sink.srcObject) sink.play().catch(function(){});
                        }
                    });
                }

                if (window.app.noise) {
                    var now = window.app.ctx.currentTime;
                    if (rxActive || isLocalTransmitting) window.app.noise.gain.setTargetAtTime(0, now, 0.05);
                    else if (window.app.currentNoiseTarget > 0 && !isLocalTransmitting && !window.app.isBeeping) window.app.noise.gain.setTargetAtTime(window.app.currentNoiseTarget, now, 0.2);
                }

                if (window.app.masterRxGain) {
                    if (isLocalTransmitting) {
                        // 🎙️ SILENCIO TRANSMISIÓN LOCAL (HALF-DUPLEX RADIO CB): Al pulsar PTT, silenciar la recepción de otros hablantes
                        window.app.masterRxGain.gain.setTargetAtTime(0.0, window.app.ctx.currentTime, 0.03);
                    } else if (!window.app.isBeeping) {
                        if (window.app.masterRxGain.gain.value < 1.0) {
                            window.app.masterRxGain.gain.setTargetAtTime(1.2, window.app.ctx.currentTime, 0.1);
                        }
                    }
                }

                if (window.app.masterOut && !isLocalTransmitting) {
                    try { window.app.masterOut.connect(window.app.ctx.destination); } catch(e) {}
                    if (window.app.masterOut.gain.value < 0.1) {
                        window.app.masterOut.gain.setTargetAtTime(window.app.currentMasterGain || 1.0, window.app.ctx.currentTime, 0.1);
                    }
                }

                var anyRealVoice = false;

                peers.forEach(id => {
                    var gain = window.app.remoteGains[id];
                    var source = window.app.remoteSources[id];
                    var ana = window.app.remoteAnalysers[id];
                    if(!gain || !source || !ana) return;

                    var peerNick = (window.app.remoteNicks && window.app.remoteNicks[id]) ? window.app.remoteNicks[id] : id.split("_")[0].toUpperCase();
                    var isUserBlocked = !!(blockedMap[id] || blockedMap[peerNick]);
                    if (isUserBlocked) {
                        gain.gain.setTargetAtTime(0, window.app.ctx.currentTime, 0.03);
                        if (window.remoteTxStates) {
                            window.remoteTxStates[id] = false;
                            window.remoteTxStates[peerNick] = false;
                        }
                        return;
                    }

                    // 🎙️ DETECCIÓN DUAL: Medir energía real de audio en el canal WebRTC
                    var audioVol = 0;
                    if (ana) {
                        var buf = new Uint8Array(ana.fftSize);
                        ana.getByteTimeDomainData(buf);
                        var maxDev = 0;
                        for (var i = 0; i < buf.length; i++) {
                            var dev = Math.abs(buf[i] - 128);
                            if (dev > maxDev) maxDev = dev;
                        }
                        audioVol = maxDev / 128.0;
                    }

                    var hasVoiceAudio = (audioVol > 0.05);
                    if (hasVoiceAudio && !isLocalTransmitting) anyRealVoice = true;
                    var firebaseTx = (window.remoteTxStates && (window.remoteTxStates[id] === true || window.remoteTxStates[peerNick] === true));

                    // Si hay voz en la llamada WebRTC O Firebase marca tx, la portadora DEBE encenderse
                    var isTx = firebaseTx || hasVoiceAudio;
                    if (window.remoteTxStates) {
                        window.remoteTxStates[id] = isTx;
                        window.remoteTxStates[peerNick] = isTx;
                    }

                    // 📡 HANDSHAKE CONFIRMACIÓN DE RECEPCIÓN REAL EN DESTINO
                    if (isTx && window.app && window.app.db && window.app.sessionID && window.app.sessionID !== "undefined") {
                        if (!window.lastAckTime || Date.now() - window.lastAckTime > 800) {
                            window.lastAckTime = Date.now();
                            try { window.app.db.ref("users/" + window.app.sessionID).update({ rxFrom: peerNick }); } catch(e){}
                        }
                    } else if (!isTx && window.lastAckTime && Date.now() - window.lastAckTime > 1500) {
                        window.lastAckTime = 0;
                        try { window.app.db.ref("users/" + window.app.sessionID).update({ rxFrom: null }); } catch(e){}
                    }

                    // 🎛️ FIX BANDA CIUDADANA: El Squelch NUNCA silencia transmisiones de voz activas (isTx)
                    var isBlockedByDiscrete = window.app.discreteMode === true;

                    if (isBlockedByDiscrete || isLocalTransmitting) {
                        // 👂 MODO DISCRETO O TRANSMISIÓN LOCAL ACTIVADA: Silenciar voz entrante
                        gain.gain.setTargetAtTime(0, window.app.ctx.currentTime, 0.03);
                        if (isBlockedByDiscrete && isTx && !window.app.discreteBeepPlayed[id]) {
                            window.app.discreteBeepPlayed[id] = true;
                            if (window.playUiSound) window.playUiSound("incoming");
                        } else if (!isTx) {
                            window.app.discreteBeepPlayed[id] = false;
                        }
                    } else {
                        window.app.discreteBeepPlayed[id] = false;
                        // Ganancia limpia y equilibrada sin saturar el compresor
                        gain.gain.setTargetAtTime(isTx ? 1.35 : 1.0, window.app.ctx.currentTime, 0.05);
                    }
                });

                if (anyRealVoice !== window.app.lastDispatchedRxVoice) {
                    window.app.lastDispatchedRxVoice = anyRealVoice;
                    if (window.dispatch_rx_voice) try { window.dispatch_rx_voice(anyRealVoice); } catch(e){}
                }


                // 📻 BATIDO HETERODINO DE RF EN PISOTONES (ZUMBIDO OSCILANTE DE 27MHz)
                var activeTxPeers = peers.filter(p => window.remoteTxStates && window.remoteTxStates[p] === true);
                if (activeTxPeers.length >= 2 && !window.app.pttStateInternal) {
                    var ctx = window.app.ctx;
                    var now = ctx.currentTime;
                    if (!window.app.heterodyneOsc) {
                        var osc = ctx.createOscillator();
                        var lfo = ctx.createOscillator();
                        var lfoGain = ctx.createGain();
                        var gain = ctx.createGain();

                        osc.type = "sawtooth"; 
                        osc.frequency.setValueAtTime(780, now);

                        lfo.type = "sine";
                        lfo.frequency.setValueAtTime(3.8, now);
                        lfoGain.gain.setValueAtTime(140, now);
                        lfo.connect(lfoGain);
                        lfoGain.connect(osc.frequency);

                        gain.gain.value = 0;
                        osc.connect(gain);
                        if (window.app.masterOut) gain.connect(window.app.masterOut);

                        osc.start(now);
                        lfo.start(now);

                        window.app.heterodyneOsc = osc;
                        window.app.heterodyneGain = gain;
                    }

                    var p1 = (window.app.remotePowers && window.app.remotePowers[activeTxPeers[0]]) ? window.app.remotePowers[activeTxPeers[0]] : 0.7;
                    var p2 = (window.app.remotePowers && window.app.remotePowers[activeTxPeers[1]]) ? window.app.remotePowers[activeTxPeers[1]] : 0.7;
                    var powerDiff = Math.abs(p1 - p2);

                    var targetGain = (powerDiff < 0.25) ? 0.08 : 0.02;
                    if (window.app.heterodyneGain) window.app.heterodyneGain.gain.setTargetAtTime(targetGain, now, 0.08);
                } else {
                    if (window.app.heterodyneGain) {
                        window.app.heterodyneGain.gain.setTargetAtTime(0, window.app.ctx.currentTime, 0.08);
                    }
                }
            }
            setInterval(updateRemotePriorities, 100);

            window.onNativeMicPermissionResult = function(granted) {
                if (granted) {
                    if (window.app && window.app.diag) window.app.diag.micPermission = "granted";
                    if (window.app && window.app.ctx && window.app.ctx.state !== 'running') {
                        window.app.ctx.resume().then(function() {
                            if (typeof window.manosLibres_requestMic === 'function') window.manosLibres_requestMic();
                        }).catch(function() {
                            if (typeof window.manosLibres_requestMic === 'function') window.manosLibres_requestMic();
                        });
                    } else if (typeof window.manosLibres_requestMic === 'function') {
                        window.manosLibres_requestMic();
                    }
                } else {
                    if (window.app && window.app.diag) window.app.diag.micPermission = "denied";
                    if (window.dispatch_notification) {
                        window.dispatch_notification(
                            "🎙️ PERMISO DE MICRÓFONO DENEGADO",
                            "Actívalo en los ajustes de la aplicación para poder transmitir tu voz.",
                            "warning"
                        );
                    }
                }
            };

            window.ensureMicAccess = function() {
                console.log("🎙️ Solicitando acceso al micrófono...");
                if (window.initAudio) window.initAudio();
                var needsNativePrompt = false;
                try {
                    if (window.AndroidApp && window.AndroidApp.hasMicrophonePermission && !window.AndroidApp.hasMicrophonePermission()) {
                        needsNativePrompt = true;
                        if (window.AndroidApp.requestMicPermission) {
                            window.AndroidApp.requestMicPermission();
                        }
                    }
                } catch(e) {}
                // 🛡️ Evitar doble diálogo simultáneo (Android RECORD_AUDIO + WebChromeClient getUserMedia)
                if (needsNativePrompt) return;
                if (window.app.ctx && window.app.ctx.state !== 'running') {
                    window.app.ctx.resume().then(function() {
                        console.log("🔊 AudioContext reanudado por usuario.");
                        if (typeof window.manosLibres_requestMic === 'function') window.manosLibres_requestMic();
                    }).catch(function() {
                        if (typeof window.manosLibres_requestMic === 'function') window.manosLibres_requestMic();
                    });
                } else {
                    if (typeof window.manosLibres_requestMic === 'function') window.manosLibres_requestMic();
                }
            };

            window.runAntennaAudioTest = function() {
                if (window.ensureMicAccess) window.ensureMicAccess();
                if (!window.app.ctx) return;
                if (window.app.ctx.state !== 'running') window.app.ctx.resume();

                var hasMic = !!(window.app.rawStream && window.app.rawStream.getAudioTracks().length > 0);
                var hasTxGate = !!(window.app.txGate && window.app.txBus);
                var hasBoost = !!window.app.voiceBoost;

                console.log("📡 DIAGNÓSTICO DE ANTENA / VOZ:", { mic: hasMic, txGate: hasTxGate, voiceBoost: hasBoost });

                if (hasMic && hasTxGate && hasBoost) {
                    if (window.app.moniGainNode) {
                        window.app.moniGainNode.gain.setTargetAtTime(1.0, window.app.ctx.currentTime, 0.05);
                        setTimeout(function() {
                            if (window.app && window.app.moniGainNode && !window.app.moniActive) {
                                window.app.moniGainNode.gain.setTargetAtTime(0, window.app.ctx.currentTime, 0.1);
                            }
                        }, 4000);
                    }
                    if (window.dispatch_notification) {
                        window.dispatch_notification(
                            "📡 PRUEBA DE ANTENA OK",
                            "¡Modulación y tubería de voz WebRTC 100% calibradas! Habla ahora para escuchar tu retorno local.",
                            "success"
                        );
                    }
                    if (window.playUiSound) window.playUiSound("incoming");
                } else {
                    if (window.dispatch_notification) {
                        window.dispatch_notification(
                            "⚠️ COMPROBANDO MICRÓFONO",
                            "Concede permiso de micrófono y vuelve a pulsar para completar la calibración.",
                            "warning"
                        );
                    }
                    if (window.playUiSound) window.playUiSound("alert");
                }
            };
        """)
        ManosLibres.install()
        RadioSignaling.install()
        MoniGuard.install()
        ReplayEngine.install()
    }

    fun setPtt(active: Boolean, roger: Boolean, power: Float?) {
        val w = window.asDynamic()
        if (w.broadcastPTT != null) w.broadcastPTT(active, roger, power)
    }

    fun playReplay() { js("window.playReplay();") }
    fun clearReplay() { js("if(window.clearReplayBuffer) window.clearReplayBuffer();") }
}

object RadioSignaling {
    fun install() {
        js("""
            window.app.canPlaySounds = true; 
            window.playUiSound = function(type) {
                // 📳 RESPUESTA HÁPTICA / VIBRACIÓN TÁCTIL SUTIL EN PTT Y BOTONES (15 ms)
                try {
                    if (type === "ptt_on" || type === "switch" || type === "ptt_off") {
                        if (navigator.vibrate) navigator.vibrate(15);
                    }
                } catch(e) {}

                if(!window.app.ctx || !window.app.canPlaySounds) return;
                var now = window.app.ctx.currentTime;

                if (type === "chat_msg") {
                    // 💬 SONIDO CRISTALINO Y ARMONIOSO PARA MENSAJES DE CHAT (1046Hz -> 1318Hz -> 1567Hz)
                    var tones = [1046, 1318, 1567];
                    tones.forEach((freq, idx) => {
                        var o = window.app.ctx.createOscillator(); var g = window.app.ctx.createGain();
                        o.type = "sine"; o.frequency.setValueAtTime(freq, now + (idx * 0.05));
                        g.gain.setValueAtTime(0, now + (idx * 0.05));
                        g.gain.linearRampToValueAtTime(0.08, now + (idx * 0.05) + 0.01);
                        g.gain.exponentialRampToValueAtTime(0.001, now + (idx * 0.05) + 0.18);
                        o.connect(g); g.connect(window.app.masterOut); o.start(now + (idx * 0.05)); o.stop(now + (idx * 0.05) + 0.20);
                    });
                    return;
                }

                if (type === "user_in" || type === "friend_in") {
                    if (window.app && (window.app.pttStateInternal || window.app.isTransmittingInternal || window.app.isBeeping || window.app.isChangingChannel)) return;
                    // 🔔 CAMPANILLA CRISTALINA Y MELÓDICA DE BIENVENIDA DE USUARIO (784Hz -> 987Hz)
                    var isFriend = (type === "friend_in");
                    var f1 = isFriend ? 880 : 784; 
                    var f2 = isFriend ? 1046 : 987; 
                    
                    var o1 = window.app.ctx.createOscillator(); var g1 = window.app.ctx.createGain();
                    o1.type = "sine"; o1.frequency.setValueAtTime(f1, now);
                    g1.gain.setValueAtTime(0, now); g1.gain.linearRampToValueAtTime(0.08, now + 0.02);
                    g1.gain.exponentialRampToValueAtTime(0.001, now + 0.22);
                    o1.connect(g1); g1.connect(window.app.masterOut); o1.start(now); o1.stop(now + 0.22);

                    var o2 = window.app.ctx.createOscillator(); var g2 = window.app.ctx.createGain();
                    o2.type = "sine"; o2.frequency.setValueAtTime(f2, now + 0.10);
                    g2.gain.setValueAtTime(0, now + 0.10); g2.gain.linearRampToValueAtTime(0.09, now + 0.12);
                    g2.gain.exponentialRampToValueAtTime(0.001, now + 0.38);
                    o2.connect(g2); g2.connect(window.app.masterOut); o2.start(now + 0.10); o2.stop(now + 0.38);
                    return;
                }

                if (type === "switch") {
                    // 🎛️ CLIC TÁCTIL SUAVE Y AGRADABLE (800Hz / 0.02 - SIN MOLESTAR)
                    var o = window.app.ctx.createOscillator(); var g = window.app.ctx.createGain();
                    o.type = "sine"; o.frequency.setValueAtTime(800, now);
                    g.gain.setValueAtTime(0.02, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.04);
                    o.connect(g); g.connect(window.app.masterOut); o.start(now); o.stop(now + 0.04);
                    return;
                }

                if (type === "incoming") {
                    // 🎶 TONO PIRIPI (MODO OREJA)
                    var pairs = [[697, 1209], [770, 1336], [852, 1477], [941, 1633]];
                    pairs.forEach((f, i) => { f.forEach(freq => { var o = window.app.ctx.createOscillator(); var g = window.app.ctx.createGain(); o.type = "sine"; o.frequency.setValueAtTime(freq, now + (i * 0.12)); g.gain.setValueAtTime(0, now + (i * 0.12)); g.gain.linearRampToValueAtTime(0.15, now + (i * 0.12) + 0.01); g.gain.linearRampToValueAtTime(0, now + (i * 0.12) + 0.1); o.connect(g); g.connect(window.app.masterOut); o.start(now + (i * 0.12)); o.stop(now + (i * 0.12) + 0.12); }); });
                    return;
                }
                if (type === "ptt_off" || type === "rx_off" || type === "roger") {
                    if (window.app && (window.app.suppressRxOff || window.app.isChangingChannel)) return;
                    var fireUiBeep = function() {
                        if (!window.app || !window.app.ctx) return;
                        var bTime = window.app.ctx.currentTime + 0.02;
                        var o = window.app.ctx.createOscillator(); var g = window.app.ctx.createGain(); 
                        o.type = "triangle"; o.frequency.setValueAtTime(1955, bTime); 
                        g.gain.setValueAtTime(0.50, bTime); 
                        g.gain.setValueAtTime(0.50, bTime + 0.292);
                        g.gain.linearRampToValueAtTime(0.001, bTime + 0.30);
                        o.connect(g); g.connect(window.app.masterOut); o.start(bTime); o.stop(bTime + 0.305);
                    };
                    if (window.app.ctx && window.app.ctx.state !== 'running') {
                        window.app.ctx.resume().then(fireUiBeep).catch(fireUiBeep);
                    } else {
                        fireUiBeep();
                    }
                    return;
                }
                if (type === "rx_off") {
                    // 🎛️ COLA DE RECEPCIÓN SILENCIOSA/CLIC SUTIL (SIN BEEP MOLESTO AL CAMBIAR CANAL)
                    var o = window.app.ctx.createOscillator(); var g = window.app.ctx.createGain();
                    o.type = "sine"; o.frequency.setValueAtTime(750, now);
                    g.gain.setValueAtTime(0.015, now); g.gain.exponentialRampToValueAtTime(0.001, now + 0.03);
                    o.connect(g); g.connect(window.app.masterOut); o.start(now); o.stop(now + 0.03);
                    return;
                }

            };
        """)
    }
}

object MoniGuard {
    fun install() {
        js("""
            window.updateMoniGain = function() {
                if(window.app && window.app.moniGainNode) {
                    var now = window.app.ctx.currentTime;
                    var target = (window.app.moniActive && window.app.pttStateInternal) ? (window.app.moniVolume * 0.18) : 0;
                    window.app.moniGainNode.gain.setTargetAtTime(target, now, 0.05);
                }
            };
        """)
    }
}

object ReplayEngine {
    fun install() {
        js("""
            var replayBlobs = [];
            var isPlaying = false;
            var activeRecorder = null;
            var currentChunks = [];
            var silenceTimer = null;
            var isRecordingActive = false;

            window.initReplayRecorder = function() {
                if (!window.app.ctx || !window.app.masterRecordBus || !window.app.replayCompressor) { setTimeout(window.initReplayRecorder, 1000); return; }
                var streamDest = window.app.ctx.createMediaStreamDestination();
                window.app.replayCompressor.connect(streamDest);
                var replayAnalyser = window.app.ctx.createAnalyser();
                replayAnalyser.fftSize = 256;
                window.app.replayCompressor.connect(replayAnalyser);
                var reuseDomainData = new Uint8Array(256);

                function startRecordingSession() {
                    if (isRecordingActive || isPlaying) return;
                    try {
                        var mimeType = "audio/webm;codecs=opus";
                        if (!MediaRecorder.isTypeSupported(mimeType)) mimeType = "audio/webm";
                        currentChunks = [];
                        activeRecorder = new MediaRecorder(streamDest.stream, mimeType ? { mimeType: mimeType } : {});
                        activeRecorder.ondataavailable = function(e) {
                            if (e.data && e.data.size > 0) currentChunks.push(e.data);
                        };
                        activeRecorder.onstop = function() {
                            isRecordingActive = false;
                            if (currentChunks.length > 0) {
                                var blob = new Blob(currentChunks, { type: 'audio/webm' });
                                if (blob.size > 2000) { // Ignorar micro-ruidos < 2KB
                                    replayBlobs.push(blob);
                                    if (replayBlobs.length > 8) replayBlobs.shift();
                                    if (window.dispatch_replay_available) window.dispatch_replay_available(true);
                                }
                            }
                            currentChunks = [];
                            activeRecorder = null;
                        };
                        isRecordingActive = true;
                        activeRecorder.start(250);
                    } catch(e) {
                        isRecordingActive = false;
                        activeRecorder = null;
                    }
                }

                function stopRecordingSession() {
                    if (activeRecorder && activeRecorder.state === "recording") {
                        try { activeRecorder.stop(); } catch(e){}
                    }
                }

                function monitor() { 
                    if (!window.app || isPlaying) return;
                    var isTransmitting = (window.app.pttStateInternal === true);
                    var isReceiving = (window.app.rxActiveInternal === true || window.app.isControlSpeaking === true);
                    var voiceDetected = false;

                    if ((isTransmitting || isReceiving) && replayAnalyser) {
                        replayAnalyser.getByteTimeDomainData(reuseDomainData); 
                        for(var i=0; i<reuseDomainData.length; i++) { 
                            if (Math.abs(reuseDomainData[i] - 128) > 6) { 
                                voiceDetected = true; 
                                break; 
                            } 
                        } 
                    }

                    if (isTransmitting || isReceiving || voiceDetected) {
                        if (silenceTimer) { clearTimeout(silenceTimer); silenceTimer = null; }
                        if (!isRecordingActive) {
                            startRecordingSession();
                        }
                    } else if (isRecordingActive) {
                        if (!silenceTimer) {
                            silenceTimer = setTimeout(function() {
                                stopRecordingSession();
                                silenceTimer = null;
                            }, 1200);
                        }
                    }
                }

                setInterval(monitor, 150);
            };
            window.controlResponseIndex = 0;
            window.lastHourlyBulletinHour = -1;
            window.lastHourlyBulletinTime = 0;

            window.checkControlStationResponse = function() {
                if (!window.app) return;
                if (isPlaying) return; // 🛑 CORTAFUEGOS: NO HABLAR MIENTRAS EL REPLAY ESTÁ EN REPRODUCCIÓN
                if (!window.app.hasUserModulated) return; // 🛡️ EL BOT SOLO HABLA SI EL USUARIO HA INTERACTUADO PULSANDO EL PTT

                // 🛡️ DESACTIVADO POR EL USUARIO EN AJUSTES (COMPROBACIÓN RIGUROSA DE APAGADO)
                var botActive = (window.app && window.app.isBotEnabled !== undefined) ? (window.app.isBotEnabled === true || window.app.isBotEnabled === "true") : (localStorage.getItem("botEnabled") !== "false");
                if (!botActive || window.app.isBotEnabled === false || window.app.isBotEnabled === "false" || localStorage.getItem("botEnabled") === "false") return;

                if (window.dispatch_is_room_empty && !window.dispatch_is_room_empty()) return;
                if (window.app.isControlSpeaking) return;

                var userNick = (window.app.nick || "RADIO").toString().trim().toUpperCase();
                var rawCity = (window.app.currentCity || "SEVILLA").toString().split("-")[0].trim().toUpperCase();
                var userMsg = window.app.lastUserTranscript || null;

                var currentHour = new Date().getHours();
                var isHourlyBulletinDue = (window.lastHourlyBulletinHour !== -1 && window.lastHourlyBulletinHour !== currentHour) || (window.lastHourlyBulletinTime > 0 && Date.now() - window.lastHourlyBulletinTime >= 3600000);

                if (isHourlyBulletinDue) {
                    window.lastHourlyBulletinHour = currentHour;
                    window.lastHourlyBulletinTime = Date.now();
                } else if (window.lastHourlyBulletinHour === -1) {
                    window.lastHourlyBulletinHour = currentHour;
                    window.lastHourlyBulletinTime = Date.now();
                }

                function deliverSpeech(textToSpeak) {
                    if (!textToSpeak) return;

                    // 🛡️ VERIFICACIÓN ESTRICTA DE BOT ACTIVADO
                    var isBotOn = (window.app && window.app.isBotEnabled !== undefined) ? (window.app.isBotEnabled === true || window.app.isBotEnabled === "true") : (localStorage.getItem("botEnabled") !== "false");
                    if (!isBotOn || window.app.isBotEnabled === false || window.app.isBotEnabled === "false" || localStorage.getItem("botEnabled") === "false") return;
                    
                    // 👂 MODO OREJA / DISCRETO ACTIVADO: Silenciar totalmente la voz del Bot
                    if (window.app && window.app.discreteMode) {
                        if (window.playUiSound) try { window.playUiSound("incoming"); } catch(e){}
                        if (window.dispatch_control_active) {
                            try { window.dispatch_control_active("BASE " + (window.app.currentCity || "LOCAL"), true); } catch(e){}
                            setTimeout(function() {
                                try { window.dispatch_control_active(null, false); } catch(e){}
                            }, 3000);
                        }
                        return; // 🛑 CORTAR VOZ DEL BOT EN MODO DISCRETO
                    }

                    setTimeout(function() {
                        var rate = (window.app && typeof window.app.botSpeed === 'number') ? window.app.botSpeed : 0.95;
                        var pitch = (window.app && typeof window.app.botPitch === 'number') ? window.app.botPitch : 0.90;

                        if (window.app && window.app.ttsWatchdogTimer) {
                            clearTimeout(window.app.ttsWatchdogTimer);
                            window.app.ttsWatchdogTimer = null;
                        }
                        if (window.app) {
                            window.app.ttsWatchdogTimer = setTimeout(function() {
                                if (window.app) window.app.isControlSpeaking = false;
                                if (window.dispatch_control_active) try { window.dispatch_control_active(null, false); } catch(e){}
                            }, 20000);
                        }

                        if (window.AndroidApp && window.AndroidApp.speak) {
                            if (window.app) window.app.isControlSpeaking = true;
                            if (window.dispatch_control_active) {
                                try { window.dispatch_control_active("BASE " + (rawCity || "LOCAL"), true); } catch(e){}
                            }
                            try { window.AndroidApp.speak(textToSpeak, rate, pitch, 0.60); } catch(e){
                                if (window.app) window.app.isControlSpeaking = false;
                                if (window.dispatch_control_active) try { window.dispatch_control_active(null, false); } catch(e){}
                            }
                            return;
                        }

                        if (!('speechSynthesis' in window)) {
                            if (window.app) window.app.isControlSpeaking = false;
                            return;
                        }
                        try {
                            window.app.isSpeechCancelled = true;
                            window.speechSynthesis.cancel();
                            var u = new SpeechSynthesisUtterance(textToSpeak);
                            u.lang = 'es-ES';
                            u.rate = rate;
                            u.pitch = pitch;
                            u.volume = 0.60;

                            u.onstart = function() {
                                window.app.isControlSpeaking = true;
                                if (window.dispatch_control_active) {
                                    try { window.dispatch_control_active("BASE " + rawCity, true); } catch(e){}
                                }
                            };

                            u.onend = function() {
                                if (window.app && window.app.ttsWatchdogTimer) { clearTimeout(window.app.ttsWatchdogTimer); window.app.ttsWatchdogTimer = null; }
                                window.app.isControlSpeaking = false;
                                if (!window.app.isSpeechCancelled) {
                                    if (window.playUiSound) try { window.playUiSound("roger"); } catch(e){}
                                    setTimeout(function() {
                                        if (window.dispatch_control_active) {
                                            try { window.dispatch_control_active(null, false); } catch(e){}
                                        }
                                    }, 400);
                                } else {
                                    if (window.dispatch_control_active) {
                                        try { window.dispatch_control_active(null, false); } catch(e){}
                                    }
                                }
                                window.app.isSpeechCancelled = false;
                            };

                            u.onerror = function() {
                                if (window.app && window.app.ttsWatchdogTimer) { clearTimeout(window.app.ttsWatchdogTimer); window.app.ttsWatchdogTimer = null; }
                                window.app.isControlSpeaking = false;
                                window.app.isSpeechCancelled = false;
                                if (window.dispatch_control_active) {
                                    try { window.dispatch_control_active(null, false); } catch(e){}
                                }
                            };

                            window.speechSynthesis.speak(u);
                        } catch(e){
                            if (window.app) window.app.isControlSpeaking = false;
                        }
                    }, 1000);
                }
                window.deliverSpeech = deliverSpeech;

                if (window.getGeminiRadioResponse) {
                    try {
                        window.getGeminiRadioResponse(rawCity, userNick, userMsg, isHourlyBulletinDue, function(aiText) {
                            deliverSpeech(aiText);
                        });
                    } catch(e) {
                        deliverSpeech("Recibido " + userNick + " en " + rawCity + ". Soy la Estación Base, señal correcta y modulación S9. Cambio.");
                    }
                } else {

                    var micGranted = window.app.diag && window.app.diag.micPermission === "granted";
                    var hasAudioTracks = window.app.ctx && window.app.micAnalyser;
                    var micEnergy = window.app.currentMicLevel || 0;
                    var textToSpeak = "";

                    if (!micGranted || !hasAudioTracks) {
                        textToSpeak = "¡Hola " + userNick + "! Soy la Estación Base. Para que podamos escucharnos bien, activa el permiso de micrófono en tu pantalla.";
                        if (window.ensureMicAccess) window.ensureMicAccess();
                    } else if (micEnergy < 0.005) {
                        textToSpeak = "¡Buenas " + userNick + "! Soy la Estación Base. Recibo tu señal pero no sale tu voz. Habla un poco más alto al pulsar el botón.";
                    } else {
                        var idx = window.controlResponseIndex || 0;
                        if (idx === 0) {
                            textToSpeak = "¡Hola " + userNick + "! Soy la Estación Base, te recibo fuerte y claro por " + rawCity + ". ¡Comparte el canal con tus amigos y hablemos! Cambio.";
                        } else {
                            textToSpeak = "¡Buenas " + userNick + "! Soy la Estación Base, señal excelente por la frecuencia de " + rawCity + ". Invita a tus colegas a la frecuencia. ¡Un saludo! Cambio.";
                        }
                        window.controlResponseIndex = idx + 1;
                    }
                    deliverSpeech(textToSpeak);
                }
            };

            setInterval(function() {
                var isBotOn = (window.app && window.app.isBotEnabled !== undefined) ? (window.app.isBotEnabled === true || window.app.isBotEnabled === "true") : (localStorage.getItem("botEnabled") !== "false");
                if (!window.app || !window.app.hasUserModulated || !isBotOn || window.app.isBotEnabled === false || window.app.isBotEnabled === "false" || localStorage.getItem("botEnabled") === "false") return;
                if (window.app.isTransmittingInternal || window.app.isControlSpeaking) return;
                var currentHour = new Date().getHours();
                if (window.lastHourlyBulletinHour !== -1 && window.lastHourlyBulletinHour !== currentHour) {
                    if (window.checkControlStationResponse) {
                        try { window.checkControlStationResponse(); } catch(e){}
                    }
                }
            }, 60000);

            window.clearReplayBuffer = function() {
                replayBlobs = [];
                window.controlResponseIndex = 0;
                if (window.dispatch_replay_available) window.dispatch_replay_available(false);
                if (window.dispatch_replay_progress) window.dispatch_replay_progress(0);
                if (window.dispatch_notification) window.dispatch_notification("🗑️ MEMORIA REPLAY VACIADA", "Se han borrado todas las grabaciones del buffer.", "info");
            };

            window.playReplay = function() {
                if (replayBlobs.length === 0) {
                    if (window.dispatch_notification) {
                        window.dispatch_notification("REPLAY DE VOZ", "No hay grabaciones recientes en el buffer aún. Modula o escucha para guardar bloques.", "info");
                    }
                    return;
                }
                if (isPlaying) return;
                isPlaying = true; 
                
                // 🛑 CORTE INMEDIATO Y MUTE DE LA VOZ DEL BOT FELIPE AL REPRODUCIR REPLAY
                window.app.isSpeechCancelled = true;
                try { if (window.AndroidApp && window.AndroidApp.stopSpeak) window.AndroidApp.stopSpeak(); } catch(e) {}
                try { if (window.speechSynthesis) window.speechSynthesis.cancel(); } catch(e) {}
                if (window.app) window.app.isControlSpeaking = false;
                if (window.dispatch_control_active) try { window.dispatch_control_active(null, false); } catch(e) {}

                // 🎧 DUCKING TÁCTICO: Atenuar voces de radio en directo al 2% para oír el Replay impecable
                if (window.app.masterRxGain) {
                    window.app.masterRxGain.gain.setTargetAtTime(0.02, window.app.ctx.currentTime, 0.05);
                }

                
                var playlist = [...replayBlobs]; 
                replayBlobs = []; 
                if (window.dispatch_replay_available) window.dispatch_replay_available(false);
                var index = 0;
                
                var replaySafetyTimer = setTimeout(function() {
                    if (isPlaying) finishReplay();
                }, 35000);

                function finishReplay() { 
                    if (replaySafetyTimer) { clearTimeout(replaySafetyTimer); replaySafetyTimer = null; }
                    isPlaying = false; 
                    if (window.app.masterRxGain) {
                        window.app.masterRxGain.gain.setTargetAtTime(1.2, window.app.ctx.currentTime, 0.3);
                    }
                    if (window.dispatch_replay_progress) window.dispatch_replay_progress(0);
                }
                function playNext() {
                    if (index >= playlist.length) { finishReplay(); return; }
                    if (window.dispatch_replay_progress) window.dispatch_replay_progress((index + 1) / playlist.length);
                    var currentBlob = playlist[index];
                    if (!currentBlob || currentBlob.size < 1000) {
                        index++;
                        playNext();
                        return;
                    }
                    var url = URL.createObjectURL(currentBlob);
                    var audio = new Audio(url);
                    var source = window.app.ctx.createMediaElementSource(audio);
                    source.connect(window.app.masterOut);
                    audio.playbackRate = 1.12;

                    var isAdvanced = false;
                    function advance() {
                        if (isAdvanced) return;
                        isAdvanced = true;
                        URL.revokeObjectURL(url);
                        try { source.disconnect(); } catch(e){}
                        index++;
                        playNext();
                    }

                    audio.onended = advance;
                    audio.onerror = advance;
                    audio.play().catch(function(e) {
                        console.warn("⚠️ Replay play error, skipping block:", e);
                        advance();
                    });
                }
                playNext();
            };
            setTimeout(window.initReplayRecorder, 3000);
        """)
    }
}
