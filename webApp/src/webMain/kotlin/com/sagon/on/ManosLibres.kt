package com.sagon.on

/**
 * 🔒 HARD-LOCK: MOTOR DE MANOS LIBRES (VOX) PROFESIONAL v11.0
 * ESTADO: SELLADO TOTAL - CARRIER STRENGTH & MULTI-USER OVERRIDE
 * 
 * ⚠️ ESTE MÓDULO GESTIONA LA MODULACIÓN VISUAL (LEDs):
 * - Representa la Portadora (Carrier) según la potencia del emisor.
 * - La voz oscila únicamente en los segmentos rojos finales.
 * - Soporta el efecto de "pisarse" entre varios usuarios.
 */
object ManosLibres {
    fun install() {
        js("""
            var counter = 0;
            var isTransmitting = false;
            var noiseFloor = 0.01; 

            window.manosLibres_requestMic = function() {
                if (!window.app) return Promise.resolve(false);
                if (window.app.rawStream && window.app.rawStream.getAudioTracks().length > 0) {
                    if (window.RadioAudioEngine) window.RadioAudioEngine.connectVoiceChain();
                    return Promise.resolve(true);
                }
                if (window.app.isRequestingMic) return Promise.resolve(false);
                try {
                    if (window.AndroidApp && window.AndroidApp.hasMicrophonePermission && !window.AndroidApp.hasMicrophonePermission()) {
                        return Promise.resolve(false);
                    }
                } catch(e) {}
                window.app.isRequestingMic = true;

                if (!window.app.ctx && window.initAudio && !window.app.isInitializingAudio) {
                    window.initAudio();
                }
                
                var constraints = { 
                    audio: { 
                        echoCancellation: true, 
                        noiseSuppression: true, 
                        autoGainControl: true, 
                        channelCount: 1 
                    } 
                };

                return navigator.mediaDevices.getUserMedia(constraints)
                .then(function(stream) {
                    window.app.isRequestingMic = false;
                    console.log("🛡️ AUDITORÍA: Micrófono concedido. Tracks:", stream.getAudioTracks().length);
                    if (stream.getAudioTracks().length > 0) {
                        var track = stream.getAudioTracks()[0];
                        console.log("🛡️ AUDITORÍA: Track Local:", track.label, "Habilitado:", track.enabled);
                        window.app.diag.micPermission = "granted";
                    }

                    window.app.rawStream = stream;
                    if (window.app.ctx.state !== 'running') window.app.ctx.resume();
                    var micSrc = window.app.ctx.createMediaStreamSource(stream);
                    var voiceFilter = window.app.ctx.createBiquadFilter();
                    voiceFilter.type = "highpass"; voiceFilter.frequency.value = 120; voiceFilter.Q.value = 0.7;
                    var sensorGain = window.app.ctx.createGain();
                    sensorGain.gain.value = 1.8; 
                    var compressor = window.app.ctx.createDynamicsCompressor();
                    compressor.threshold.value = -18; compressor.knee.value = 12; compressor.ratio.value = 3.5; compressor.attack.value = 0.01; compressor.release.value = 0.2;
                    window.app.micAnalyser = window.app.ctx.createAnalyser();
                    window.app.micAnalyser.fftSize = 256;
                    micSrc.connect(voiceFilter);
                    voiceFilter.connect(sensorGain);
                    sensorGain.connect(window.app.micAnalyser);
                    sensorGain.connect(compressor);
                    
                    // 🚀 VOICE BOOST FINAL: Nivel de potencia limpio sin saturación antes de enviar a la red
                    var voiceBoost = window.app.ctx.createGain();
                    voiceBoost.gain.value = 1.15; 
                    compressor.connect(voiceBoost);

                    window.app.voiceBoost = voiceBoost;

                    if (window.app.moniGainNode) try { voiceBoost.connect(window.app.moniGainNode); } catch(e){}
                    if (window.app.txGate) try { voiceBoost.connect(window.app.txGate); } catch(e){}
                    if (window.app.masterRecordBus) try { voiceBoost.connect(window.app.masterRecordBus); } catch(e){}
                    if (window.updatePeerSenders) try { window.updatePeerSenders(); } catch(e){}
                    
                    return true;
                }).catch(function(err) {
                    window.app.isRequestingMic = false;
                    if (window.app.diag) {
                        window.app.diag.micPermission = "denied";
                        window.app.diag.lastError = (err && (err.name || err.message)) || "mic_error";
                    }
                    console.warn("🎙️ Error de acceso al micrófono:", err);
                    return false;
                });
            };

            var lastDispatchedLevel = -1.0;
            var lastDispatchTime = 0;
            var micDomainData = new Uint8Array(256);
            var remoteDomainData = new Uint8Array(256);

            function loop() {
                if(!window.app) {
                    requestAnimationFrame(loop);
                    return;
                }

                var peakLevel = 0;
                var hasValidData = false;
                
                if (window.app.micAnalyser) {
                    window.app.micAnalyser.getByteTimeDomainData(micDomainData);
                    var max = 0; var sum = 0;
                    for(var i=0; i<micDomainData.length; i++) { 
                        var v = Math.abs(micDomainData[i]-128); if(v > max) max = v; sum += micDomainData[i];
                    }
                    if (sum > 0) { peakLevel = max / 128; hasValidData = true; }
                }
                window.app.currentMicLevel = peakLevel;

                var manualPtt = window.app.pttStateInternal && !isTransmitting;
                var rxActive = window.app.rxActiveInternal || false;
                
                if (hasValidData && !isTransmitting && !rxActive) {
                    noiseFloor = (peakLevel * 0.02) + (noiseFloor * 0.98);
                }

                if (window.app.voxActive && !rxActive && !window.app.isBeeping && !manualPtt && hasValidData) {
                    var sens = (window.app.voxSens !== undefined) ? window.app.voxSens : 0.5;
                    var baseThreshold = 0.55 * Math.pow(0.005, sens); 
                    var finalThreshold = baseThreshold + (noiseFloor * 0.5);
                    
                    if (peakLevel > finalThreshold) {
                        counter = 18; 
                        if (!isTransmitting) {
                            isTransmitting = true;
                            if(window.broadcastPTT) window.broadcastPTT(true, window.app.rogerEnabled);
                        }
                    } else if (isTransmitting) {
                        counter--;
                        if (counter <= 0) {
                            isTransmitting = false;
                            if(window.broadcastPTT) window.broadcastPTT(false, window.app.rogerEnabled);
                        }
                    }
                } else if (isTransmitting) {
                    isTransmitting = false;
                    if(window.broadcastPTT) window.broadcastPTT(false, window.app.rogerEnabled);
                }

                // --- 📟 LÓGICA DE LEDs PROFESIONAL (CARRIER + MODULACIÓN) ---
                var finalLevel = 0;
                var isTransInternal = window.app.isTransmittingInternal || false;
                if (isTransInternal || window.app.isBeeping) {
                    finalLevel = window.app.isBeeping ? 1.0 : 0.75 + Math.min(0.25, peakLevel * 0.8);
                } else {
                    if (rxActive) {
                        var maxRxMod = 0;
                        var maxPwr = 0;
                        
                        Object.keys(window.app.remoteAnalysers).forEach(function(id) {
                            var ana = window.app.remoteAnalysers[id];
                            var pwr = window.app.remotePowers[id] || 0.7;
                            
                            ana.getByteTimeDomainData(remoteDomainData);
                            var m = 0; for(var i=0; i<remoteDomainData.length; i++) { var v = Math.abs(remoteDomainData[i]-128); if(v>m) m=v; }
                            var mod = (m / 128);
                            
                            if (pwr > maxPwr) {
                                maxPwr = pwr;
                                maxRxMod = mod;
                            }
                        });

                        var carrierLevel = Math.min(0.8, maxPwr); 
                        var voiceOscillation = Math.min(0.2, maxRxMod * 0.5);
                        
                        finalLevel = carrierLevel + voiceOscillation;
                    }
                }

                // 🛡️ REGLA ANTI-SISTEMA CONGELADO: Cuantizar y limitar actualizaciones a Compose (Max 10 fps)
                var quantizedLevel = Math.round(finalLevel * 20) / 20.0; // Pasos de 0.05
                var nowTime = Date.now();
                if (Math.abs(quantizedLevel - lastDispatchedLevel) >= 0.05 || (nowTime - lastDispatchTime > 150)) {
                    lastDispatchedLevel = quantizedLevel;
                    lastDispatchTime = nowTime;
                    if (window.dispatch_mic) window.dispatch_mic(quantizedLevel);
                }

                requestAnimationFrame(loop);
            }
            loop();
        """)
    }
}
