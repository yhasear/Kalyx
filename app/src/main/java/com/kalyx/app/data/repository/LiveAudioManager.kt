package com.kalyx.app.data.repository

import android.content.Context
import android.media.AudioManager
import com.google.firebase.database.*
import com.kalyx.app.data.model.LiveAudioState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.webrtc.*

class LiveAudioManager(
    private val context: Context,
    private val chatId: String,
    private val currentUid: String,
    private val currentName: String
) {
    private val db = FirebaseDatabase.getInstance()
    private val roomRef: DatabaseReference = db.getReference("live_audio").child(chatId)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _state = MutableStateFlow(LiveAudioState())
    val state: StateFlow<LiveAudioState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private var remoteStateListener: ValueEventListener? = null
    private var offerListener: ValueEventListener? = null
    private var answerListener: ValueEventListener? = null
    private var candidateListener: ChildEventListener? = null

    private var isCaller = false
    private var isRemoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        // For 4G mobile data behind carrier NAT, add your free Metered TURN servers here:
        // PeerConnection.IceServer.builder("turn:a.relay.metered.ca:80")
        //     .setUsername("YOUR_USERNAME")
        //     .setPassword("YOUR_PASSWORD")
        //     .createIceServer(),
        // PeerConnection.IceServer.builder("turn:a.relay.metered.ca:443?transport=tcp")
        //     .setUsername("YOUR_USERNAME")
        //     .setPassword("YOUR_PASSWORD")
        //     .createIceServer()
    )

    init {
        observeRemoteAudioPresence()
    }

    private fun observeRemoteAudioPresence() {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val active = snapshot.child("active").getValue(Boolean::class.java) == true
                val callerUid = snapshot.child("callerUid").getValue(String::class.java).orEmpty()
                val callerName = snapshot.child("callerName").getValue(String::class.java).orEmpty()

                val peerIsLive = active && callerUid != currentUid
                _state.update {
                    it.copy(
                        peerActive = peerIsLive,
                        callerUid = if (active) callerUid else "",
                        callerName = if (active) callerName else ""
                    )
                }

                // If the remote peer ended the room while we were in it, clean up gracefully
                if (!active && _state.value.active && !isCaller) {
                    stopInternal(clearRemote = false)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        remoteStateListener = listener
        roomRef.addValueEventListener(listener)
    }

    fun startOrJoin() {
        if (_state.value.active) return

        isRemoteDescriptionSet = false
        pendingRemoteCandidates.clear()

        initWebRtc()
        setSpeakerphone(true)
        _state.update { it.copy(active = true, isConnected = false, isMuted = false, isSpeakerOn = true, error = null) }

        roomRef.get().addOnSuccessListener { snap ->
            val remoteActive = snap.child("active").getValue(Boolean::class.java) == true
            val existingCaller = snap.child("callerUid").getValue(String::class.java).orEmpty()

            if (remoteActive && existingCaller.isNotBlank() && existingCaller != currentUid) {
                isCaller = false
                joinAsCallee()
            } else {
                isCaller = true
                startAsCaller()
            }
        }.addOnFailureListener { e ->
            _state.update { it.copy(error = e.localizedMessage ?: "Failed to start audio.") }
            stop()
        }
    }

    private fun initWebRtc() {
        if (factory == null) {
            val initOptions = PeerConnectionFactory.InitializationOptions.builder(context)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(initOptions)

            factory = PeerConnectionFactory.builder()
                .setOptions(PeerConnectionFactory.Options())
                .createPeerConnectionFactory()
        }

        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }

        audioSource = factory?.createAudioSource(constraints)
        localAudioTrack = factory?.createAudioTrack("kalyx_audio_$currentUid", audioSource)?.apply {
            setEnabled(true)
        }

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        peerConnection = factory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                val role = if (isCaller) "caller" else "callee"
                val payload = mapOf(
                    "sdpMid" to candidate.sdpMid,
                    "sdpMLineIndex" to candidate.sdpMLineIndex,
                    "sdp" to candidate.sdp
                )
                roomRef.child("candidates").child(role).push().setValue(payload)
            }

            override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
                val connected = newState == PeerConnection.PeerConnectionState.CONNECTED
                _state.update {
                    it.copy(
                        isConnected = connected,
                        error = if (newState == PeerConnection.PeerConnectionState.FAILED) {
                            "Connection failed (check network / TURN)."
                        } else {
                            it.error
                        }
                    )
                }
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                val connected = newState == PeerConnection.IceConnectionState.CONNECTED ||
                    newState == PeerConnection.IceConnectionState.COMPLETED
                if (connected) {
                    _state.update { it.copy(isConnected = true, error = null) }
                } else if (newState == PeerConnection.IceConnectionState.FAILED) {
                    _state.update { it.copy(isConnected = false, error = "ICE connection failed.") }
                }
            }

            override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
            override fun onAddStream(p0: MediaStream?) = Unit
            override fun onRemoveStream(p0: MediaStream?) = Unit
            override fun onDataChannel(p0: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
        })

        localAudioTrack?.let { track ->
            peerConnection?.addTrack(track, listOf("kalyx_stream"))
        }
    }

    private fun startAsCaller() {
        val roomData = mapOf(
            "active" to true,
            "callerUid" to currentUid,
            "callerName" to currentName,
            "updatedAt" to ServerValue.TIMESTAMP
        )

        // Wait for room write to finish before writing offer/candidates so nothing gets wiped
        roomRef.setValue(roomData).addOnSuccessListener {
            roomRef.onDisconnect().removeValue()

            val mediaConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            }

            peerConnection?.createOffer(object : SimpleSdpObserver() {
                override fun onCreateSuccess(desc: SessionDescription) {
                    peerConnection?.setLocalDescription(object : SimpleSdpObserver() {
                        override fun onSetFailure(error: String?) {
                            _state.update { it.copy(error = error ?: "Failed to set local offer.") }
                        }
                    }, desc)
                    roomRef.child("offer").setValue(
                        mapOf("type" to desc.type.canonicalForm(), "sdp" to desc.description)
                    )
                }

                override fun onCreateFailure(error: String?) {
                    _state.update { it.copy(error = error ?: "Failed to create offer.") }
                }
            }, mediaConstraints)

            listenForAnswer()
            listenRemoteCandidates("callee")
        }.addOnFailureListener { e ->
            _state.update { it.copy(error = e.localizedMessage ?: "Failed to create audio room.") }
            stopInternal(clearRemote = false)
        }
    }

    private fun listenForAnswer() {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val sdp = snapshot.child("sdp").getValue(String::class.java) ?: return
                if (!isRemoteDescriptionSet) {
                    val answer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                    peerConnection?.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            isRemoteDescriptionSet = true
                            flushPendingCandidates()
                        }

                        override fun onSetFailure(error: String?) {
                            _state.update { it.copy(error = error ?: "Failed to set remote answer.") }
                        }
                    }, answer)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        answerListener = listener
        roomRef.child("answer").addValueEventListener(listener)
    }

    private fun joinAsCallee() {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val sdp = snapshot.child("sdp").getValue(String::class.java) ?: return
                if (!isRemoteDescriptionSet) {
                    val offer = SessionDescription(SessionDescription.Type.OFFER, sdp)
                    peerConnection?.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            isRemoteDescriptionSet = true
                            flushPendingCandidates()

                            val constraints = MediaConstraints().apply {
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            }
                            peerConnection?.createAnswer(object : SimpleSdpObserver() {
                                override fun onCreateSuccess(desc: SessionDescription) {
                                    peerConnection?.setLocalDescription(object : SimpleSdpObserver() {
                                        override fun onSetFailure(error: String?) {
                                            _state.update { it.copy(error = error ?: "Failed to set local answer.") }
                                        }
                                    }, desc)
                                    roomRef.child("answer").setValue(
                                        mapOf("type" to desc.type.canonicalForm(), "sdp" to desc.description)
                                    )
                                }

                                override fun onCreateFailure(error: String?) {
                                    _state.update { it.copy(error = error ?: "Failed to create answer.") }
                                }
                            }, constraints)
                        }

                        override fun onSetFailure(error: String?) {
                            _state.update { it.copy(error = error ?: "Failed to set remote offer.") }
                        }
                    }, offer)
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        offerListener = listener
        roomRef.child("offer").addValueEventListener(listener)

        listenRemoteCandidates("caller")
    }

    private fun listenRemoteCandidates(remoteRole: String) {
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val sdpMid = snapshot.child("sdpMid").getValue(String::class.java) ?: return
                val sdpMLineIndex = snapshot.child("sdpMLineIndex").getValue(Long::class.java)?.toInt() ?: return
                val sdp = snapshot.child("sdp").getValue(String::class.java) ?: return
                val candidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)

                if (isRemoteDescriptionSet) {
                    peerConnection?.addIceCandidate(candidate)
                } else {
                    synchronized(pendingRemoteCandidates) {
                        pendingRemoteCandidates.add(candidate)
                    }
                }
            }

            override fun onChildChanged(p0: DataSnapshot, p1: String?) = Unit
            override fun onChildRemoved(p0: DataSnapshot) = Unit
            override fun onChildMoved(p0: DataSnapshot, p1: String?) = Unit
            override fun onCancelled(p0: DatabaseError) = Unit
        }
        candidateListener = listener
        roomRef.child("candidates").child(remoteRole).addChildEventListener(listener)
    }

    private fun flushPendingCandidates() {
        val toAdd = synchronized(pendingRemoteCandidates) {
            val copy = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
            copy
        }
        toAdd.forEach { peerConnection?.addIceCandidate(it) }
    }

    fun toggleMute() {
        val next = !_state.value.isMuted
        localAudioTrack?.setEnabled(!next)
        _state.update { it.copy(isMuted = next) }
    }

    fun toggleSpeaker() {
        val next = !_state.value.isSpeakerOn
        setSpeakerphone(next)
        _state.update { it.copy(isSpeakerOn = next) }
    }

    @Suppress("DEPRECATION")
    private fun setSpeakerphone(enabled: Boolean) {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = enabled
    }

    fun stop() {
        stopInternal(clearRemote = true)
    }

    private fun stopInternal(clearRemote: Boolean) {
        offerListener?.let { roomRef.child("offer").removeEventListener(it) }
        answerListener?.let { roomRef.child("answer").removeEventListener(it) }
        candidateListener?.let {
            val remoteRole = if (isCaller) "callee" else "caller"
            roomRef.child("candidates").child(remoteRole).removeEventListener(it)
        }
        offerListener = null
        answerListener = null
        candidateListener = null

        isRemoteDescriptionSet = false
        synchronized(pendingRemoteCandidates) { pendingRemoteCandidates.clear() }

        localAudioTrack?.dispose()
        audioSource?.dispose()
        peerConnection?.close()
        peerConnection?.dispose()
        localAudioTrack = null
        audioSource = null
        peerConnection = null

        audioManager.mode = AudioManager.MODE_NORMAL
        if (clearRemote) {
            roomRef.removeValue()
        }

        _state.update { it.copy(active = false, isConnected = false, isMuted = false) }
    }

    fun release() {
        remoteStateListener?.let { roomRef.removeEventListener(it) }
        stopInternal(clearRemote = isCaller && _state.value.active)
        factory?.dispose()
        factory = null
    }
}

open class SimpleSdpObserver : SdpObserver {
    override fun onCreateSuccess(desc: SessionDescription) = Unit
    override fun onSetSuccess() = Unit
    override fun onCreateFailure(error: String?) = Unit
    override fun onSetFailure(error: String?) = Unit
}
