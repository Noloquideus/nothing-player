package dev.noloquideus.nothingplayer.glyph

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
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
    data object UpdateRequired : GlyphStatus
    data class Error(val message: String) : GlyphStatus
}

/** Hardware boundary. No Nothing SDK types escape this interface. */
interface GlyphDevice : AutoCloseable {
    val status: StateFlow<GlyphStatus>
    fun setVisible(value: Boolean)
    fun setSystemEnabled(value: Boolean)
    fun initializeIfSupported()
    fun send(frame: GlyphFrame, intensity: Float)
    fun clear(closeSession: Boolean = false)
}

class GlyphController(context: Context) : GlyphDevice {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val manager by lazy { GlyphMatrixManager.getInstance(appContext) }
    private val _status = MutableStateFlow<GlyphStatus>(GlyphStatus.Disabled)
    override val status: StateFlow<GlyphStatus> = _status.asStateFlow()
    private var initialized = false
    private var connected = false
    private var visible = false
    private var systemEnabled = true
    private var lastFrameAt = 0L
    private var matrixSize = 13
    private var pendingSend: Runnable? = null

    private val callback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(componentName: ComponentName?) {
            if (!visible || !systemEnabled) return
            runCatching {
                if (!manager.register(Glyph.DEVICE_25111p)) error("Glyph registration rejected")
                matrixSize = Common.getDeviceMatrixLength().takeIf { it > 0 } ?: Glyph.DEVICE_25111p_MATRIX_LENGTH
                require(matrixSize == 13) { "Unexpected matrix size: $matrixSize" }
                connected = true
                _status.value = GlyphStatus.Ready
            }.onFailure {
                connected = false
                initialized = false
                runCatching { manager.unInit() }
                _status.value = GlyphStatus.Error(it.message ?: "Glyph connection failed")
            }
        }

        override fun onServiceDisconnected(componentName: ComponentName?) {
            connected = false
            initialized = false
            _status.value = if (systemEnabled) GlyphStatus.Error("Glyph service disconnected") else GlyphStatus.SystemDisabled
        }
    }

    override fun setVisible(value: Boolean) {
        main.post {
            if (visible == value) return@post
            visible = value
            if (!value) {
                pendingSend?.let(main::removeCallbacks)
                pendingSend = null
                if (connected) {
                    runCatching { manager.setAppMatrixFrame(IntArray(matrixSize * matrixSize)) }
                    runCatching { manager.closeAppMatrix() }
                }
                if (initialized) runCatching { manager.unInit() }
                connected = false
                initialized = false
                if (_status.value !is GlyphStatus.UnsupportedDevice) {
                    _status.value = if (systemEnabled) GlyphStatus.Background else GlyphStatus.SystemDisabled
                }
            } else {
                _status.value = when {
                    !systemEnabled -> GlyphStatus.SystemDisabled
                    connected -> GlyphStatus.Ready
                    else -> GlyphStatus.Disabled
                }
            }
        }
    }

    override fun setSystemEnabled(value: Boolean) {
        main.post {
            if (systemEnabled == value) return@post
            systemEnabled = value
            pendingSend?.let(main::removeCallbacks)
            pendingSend = null
            if (connected) {
                runCatching { manager.setAppMatrixFrame(IntArray(matrixSize * matrixSize)) }
                runCatching { manager.closeAppMatrix() }
            }
            if (initialized) runCatching { manager.unInit() }
            connected = false
            initialized = false
            _status.value = when {
                !value -> GlyphStatus.SystemDisabled
                visible -> GlyphStatus.Disabled
                else -> GlyphStatus.Background
            }
        }
    }

    override fun initializeIfSupported() {
        main.post {
            if (initialized || !visible || !systemEnabled) return@post
            if (!runCatching { Common.is25111p() }.getOrDefault(false)) {
                _status.value = GlyphStatus.UnsupportedDevice
                return@post
            }
            if (Build.VERSION.SDK_INT < 36 || firmwareDate()?.let { it < MINIMUM_SYSTEM_BUILD } == true) {
                _status.value = GlyphStatus.UpdateRequired
                return@post
            }
            initialized = true
            _status.value = GlyphStatus.Connecting
            runCatching { manager.init(callback) }.onFailure {
                initialized = false
                _status.value = GlyphStatus.Error(it.message ?: "Glyph initialization failed")
            }
        }
    }

    override fun send(frame: GlyphFrame, intensity: Float) {
        if (!visible || !systemEnabled || !connected || frame.width != matrixSize || frame.height != matrixSize) return
        val values = frame.asBrightnessArray(intensity)
        main.post {
            pendingSend?.let(main::removeCallbacks)
            val runnable = Runnable {
                pendingSend = null
                if (!visible || !systemEnabled || !connected) return@Runnable
                lastFrameAt = SystemClock.elapsedRealtime()
                runCatching { manager.setAppMatrixFrame(values) }
                    .onSuccess { _status.value = GlyphStatus.Active }
                    .onFailure {
                        // Stop sending immediately when Glyph is disabled by the system or unavailable.
                        // Otherwise the audio callback keeps posting a failing frame every 33 ms.
                        connected = false
                        initialized = false
                        pendingSend = null
                        runCatching { manager.unInit() }
                        _status.value = GlyphStatus.Error(it.message ?: "Glyph frame failed")
                    }
            }
            val delay = (FRAME_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastFrameAt)).coerceAtLeast(0L)
            pendingSend = runnable
            main.postDelayed(runnable, delay)
        }
    }

    override fun clear(closeSession: Boolean) {
        main.post {
            pendingSend?.let(main::removeCallbacks)
            pendingSend = null
            if (connected) {
                runCatching { manager.setAppMatrixFrame(IntArray(matrixSize * matrixSize)) }
                if (closeSession) runCatching { manager.closeAppMatrix() }
            }
            if (visible && connected && systemEnabled) _status.value = GlyphStatus.Ready
        }
    }

    override fun close() {
        main.post {
            pendingSend?.let(main::removeCallbacks)
            pendingSend = null
            if (connected) {
                runCatching { manager.setAppMatrixFrame(IntArray(matrixSize * matrixSize)) }
                runCatching { manager.closeAppMatrix() }
            }
            if (initialized) runCatching { manager.unInit() }
            connected = false
            initialized = false
            _status.value = GlyphStatus.Disabled
        }
    }

    private fun firmwareDate(): Int? = DATE_REGEX.find(Build.VERSION.INCREMENTAL)?.value?.toIntOrNull()

    private companion object {
        const val FRAME_INTERVAL_MS = 33L
        const val MINIMUM_SYSTEM_BUILD = 20250801
        val DATE_REGEX = Regex("20\\d{6}")
    }
}
