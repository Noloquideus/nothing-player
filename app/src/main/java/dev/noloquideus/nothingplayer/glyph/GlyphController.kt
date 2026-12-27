package dev.noloquideus.nothingplayer.glyph

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.nothing.ketchum.Common
import com.nothing.ketchum.GlyphManager
import com.nothing.ketchum.GlyphMatrixManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface GlyphStatus {
    data object Disabled : GlyphStatus
    data object Connecting : GlyphStatus
    data object Ready : GlyphStatus
    data object Active : GlyphStatus
    data object Background : GlyphStatus
    data object SystemDisabled : GlyphStatus
    data object UnsupportedDevice : GlyphStatus
    data object DeviceMismatch : GlyphStatus
    data object UpdateRequired : GlyphStatus
    data class Error(val message: String) : GlyphStatus
}

/** All SDK operations run at a single hardware boundary, on the main looper. */
interface GlyphDevice : AutoCloseable {
    val status: StateFlow<GlyphStatus>
    val detectedProfile: GlyphPhoneProfile?
    fun setProfile(profile: GlyphPhoneProfile)
    fun setVisible(value: Boolean)
    fun setSystemEnabled(value: Boolean)
    fun initializeIfSupported()
    fun send(frame: GlyphFrame, intensity: Float)
    fun clear(closeSession: Boolean = false)
}

class GlyphController(context: Context) : GlyphDevice {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val matrixManager by lazy { GlyphMatrixManager.getInstance(appContext) }
    private val zoneManager by lazy { GlyphManager.getInstance(appContext) }
    override val detectedProfile: GlyphPhoneProfile? by lazy { detectPhone() }
    private val _status = MutableStateFlow<GlyphStatus>(GlyphStatus.Disabled)
    override val status: StateFlow<GlyphStatus> = _status.asStateFlow()
    private var profile = GlyphPhoneProfile.DEFAULT
    private var initialized = false
    private var connected = false
    private var visible = false
    private var systemEnabled = true
    private var epoch = 0L
    private var lastFrameAt = 0L
    private var pendingSend: Runnable? = null

    override fun setProfile(profile: GlyphPhoneProfile) {
        main.post {
            if (this.profile == profile) return@post
            releaseHardware()
            this.profile = profile
            _status.value = idleStatus()
        }
    }

    override fun setVisible(value: Boolean) {
        main.post {
            if (visible == value) return@post
            visible = value
            if (!visible) releaseHardware()
            _status.value = idleStatus()
        }
    }

    override fun setSystemEnabled(value: Boolean) {
        main.post {
            if (systemEnabled == value) return@post
            systemEnabled = value
            releaseHardware()
            _status.value = idleStatus()
        }
    }

    override fun initializeIfSupported() {
        main.post {
            if (initialized || !visible || !systemEnabled) return@post
            val detected = detectedProfile
            if (!profile.hasHardwareSdk || detected == null) {
                _status.value = GlyphStatus.UnsupportedDevice
                return@post
            }
            if (!profile.matchesDevice(detected)) {
                _status.value = GlyphStatus.DeviceMismatch
                return@post
            }
            val minimumApi = if (profile == GlyphPhoneProfile.PHONE_4A_PRO) 36 else 34
            if (Build.VERSION.SDK_INT < minimumApi ||
                (profile.isMatrix && firmwareDate()?.let { it < MINIMUM_MATRIX_BUILD } == true)) {
                _status.value = GlyphStatus.UpdateRequired
                return@post
            }
            val ticket = ++epoch
            initialized = true
            _status.value = GlyphStatus.Connecting
            runCatching {
                if (profile.isMatrix) {
                    matrixManager.init(object : GlyphMatrixManager.Callback {
                        override fun onServiceConnected(componentName: ComponentName?) = onConnected(ticket)
                        override fun onServiceDisconnected(componentName: ComponentName?) = onDisconnected(ticket)
                    })
                } else {
                    zoneManager.init(object : GlyphManager.Callback {
                        override fun onServiceConnected(componentName: ComponentName?) = onConnected(ticket)
                        override fun onServiceDisconnected(componentName: ComponentName?) = onDisconnected(ticket)
                    })
                }
            }.onFailure { fail(it, "Glyph initialization failed") }
        }
    }

    private fun onConnected(ticket: Long) {
        main.post {
            if (ticket != epoch || !initialized || !visible || !systemEnabled) return@post
            runCatching {
                val device = requireNotNull(profile.sdkDevice)
                if (profile.isMatrix) {
                    check(matrixManager.register(device)) { "Glyph registration rejected" }
                    val side = Common.getDeviceMatrixLength()
                    check(side == profile.matrixSide) { "Unexpected Glyph Matrix size: " + side }
                } else {
                    check(zoneManager.register(device)) { "Glyph registration rejected (check Nothing OS and SDK access)" }
                    zoneManager.openSession()
                }
                connected = true
                _status.value = GlyphStatus.Ready
            }.onFailure { fail(it, "Glyph connection failed") }
        }
    }

    private fun onDisconnected(ticket: Long) {
        main.post {
            if (ticket != epoch) return@post
            releaseHardware()
            _status.value = if (systemEnabled) GlyphStatus.Error("Glyph service disconnected") else GlyphStatus.SystemDisabled
        }
    }

    override fun send(frame: GlyphFrame, intensity: Float) {
        main.post {
            if (!visible || !systemEnabled || !connected) return@post
            pendingSend?.let(main::removeCallbacks)
            val ticket = epoch
            val runnable = Runnable {
                pendingSend = null
                if (ticket != epoch || !visible || !systemEnabled || !connected) return@Runnable
                lastFrameAt = SystemClock.elapsedRealtime()
                runCatching {
                    val values = GlyphDeviceRenderer.hardwareValues(frame, profile, intensity)
                    if (profile.isMatrix) matrixManager.setAppMatrixFrame(values)
                    else zoneManager.setFrameColors(values)
                }.onSuccess { _status.value = GlyphStatus.Active }
                    .onFailure { fail(it, "Glyph frame failed") }
            }
            val delay = (FRAME_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastFrameAt)).coerceAtLeast(0L)
            pendingSend = runnable
            main.postDelayed(runnable, delay)
        }
    }

    override fun clear(closeSession: Boolean) {
        main.post {
            cancelPending()
            if (closeSession) {
                releaseHardware()
                _status.value = idleStatus()
            } else if (connected) {
                blankHardware()
                if (visible && systemEnabled) _status.value = GlyphStatus.Ready
            }
        }
    }

    override fun close() {
        main.post {
            visible = false
            releaseHardware()
            _status.value = GlyphStatus.Disabled
        }
    }

    private fun idleStatus(): GlyphStatus = when {
        !systemEnabled -> GlyphStatus.SystemDisabled
        !visible -> GlyphStatus.Background
        connected -> GlyphStatus.Ready
        else -> GlyphStatus.Disabled
    }

    private fun cancelPending() {
        pendingSend?.let(main::removeCallbacks)
        pendingSend = null
    }

    private fun blankHardware() {
        if (profile.isMatrix) runCatching { matrixManager.setAppMatrixFrame(IntArray(profile.matrixSide * profile.matrixSide)) }
        else runCatching { zoneManager.setFrameColors(IntArray(profile.zoneCount)) }
    }

    private fun releaseHardware() {
        ++epoch // Ignore delayed callbacks and frames from the old model/session.
        cancelPending()
        if (connected) {
            blankHardware()
            if (profile.isMatrix) runCatching { matrixManager.closeAppMatrix() }
            else runCatching { zoneManager.closeSession() }
        }
        if (initialized) {
            if (profile.isMatrix) runCatching { matrixManager.unInit() }
            else runCatching { zoneManager.unInit() }
        }
        connected = false
        initialized = false
        lastFrameAt = 0L
    }

    private fun fail(error: Throwable, fallback: String) {
        releaseHardware()
        _status.value = GlyphStatus.Error(error.message ?: fallback)
    }

    private fun detectPhone(): GlyphPhoneProfile? = runCatching {
        when {
            Common.is25111p() -> GlyphPhoneProfile.PHONE_4A_PRO
            Common.is23112() -> GlyphPhoneProfile.PHONE_3
            Common.is25131() -> GlyphPhoneProfile.PHONE_4B
            Common.is25111() -> GlyphPhoneProfile.PHONE_4A
            Common.is24111() -> GlyphPhoneProfile.PHONE_3A
            Common.is23113() -> GlyphPhoneProfile.PHONE_2A_PLUS
            Common.is23111() -> GlyphPhoneProfile.PHONE_2A
            Common.is22111() -> GlyphPhoneProfile.PHONE_2
            Common.is20111() -> GlyphPhoneProfile.PHONE_1
            else -> null
        }
    }.getOrNull()

    private fun firmwareDate(): Int? = DATE_REGEX.find(Build.VERSION.INCREMENTAL)?.value?.toIntOrNull()

    private companion object {
        const val FRAME_INTERVAL_MS = 33L
        const val MINIMUM_MATRIX_BUILD = 20250801
        val DATE_REGEX = Regex("20\\d{6}")
    }
}
