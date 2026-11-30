package dev.noloquideus.nothingplayer.glyph

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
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
    data object UnsupportedDevice : GlyphStatus
    data object UpdateRequired : GlyphStatus
    data class Error(val message: String) : GlyphStatus
}

class GlyphController(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val manager by lazy { GlyphMatrixManager.getInstance(appContext) }
    private val _status = MutableStateFlow<GlyphStatus>(GlyphStatus.Disabled)
    val status: StateFlow<GlyphStatus> = _status.asStateFlow()
    private var initialized = false
    private var connected = false
    private var visible = false
    private var lastFrameAt = 0L
    private var matrixSize = 13

    private val callback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(componentName: ComponentName?) {
            runCatching {
                if (!manager.register(Glyph.DEVICE_25111p)) error("Glyph registration rejected")
                matrixSize = Common.getDeviceMatrixLength().takeIf { it > 0 } ?: Glyph.DEVICE_25111p_MATRIX_LENGTH
                require(matrixSize == 13) { "Unexpected matrix size: $matrixSize" }
                connected = true
                _status.value = GlyphStatus.Ready
            }.onFailure { _status.value = GlyphStatus.Error(it.message ?: "Glyph connection failed") }
        }

        override fun onServiceDisconnected(componentName: ComponentName?) {
            connected = false
            _status.value = GlyphStatus.Error("Glyph service disconnected")
        }
    }

    fun setVisible(value: Boolean) {
        visible = value
        if (!value) {
            clear(closeSession = true)
            if (_status.value !is GlyphStatus.UnsupportedDevice) _status.value = GlyphStatus.Background
        } else if (connected) {
            _status.value = GlyphStatus.Ready
        }
    }

    fun initializeIfSupported() {
        main.post {
            if (initialized) return@post
            if (Build.VERSION.SDK_INT < 36 || firmwareDate()?.let { it < MINIMUM_SYSTEM_BUILD } == true) {
                _status.value = GlyphStatus.UpdateRequired
                return@post
            }
            if (!runCatching { Common.is25111p() }.getOrDefault(false)) {
                _status.value = GlyphStatus.UnsupportedDevice
                return@post
            }
            initialized = true
            _status.value = GlyphStatus.Connecting
            runCatching { manager.init(callback) }
                .onFailure { _status.value = GlyphStatus.Error(it.message ?: "Glyph initialization failed") }
        }
    }

    fun send(frame: GlyphFrame, intensity: Float) {
        if (!visible || !connected || frame.width != matrixSize || frame.height != matrixSize) return
        val now = System.currentTimeMillis()
        if (now - lastFrameAt < FRAME_INTERVAL_MS) return
        lastFrameAt = now
        val values = frame.asBrightnessArray(intensity)
        main.post {
            runCatching { manager.setAppMatrixFrame(values) }
                .onSuccess { _status.value = GlyphStatus.Active }
                .onFailure { _status.value = GlyphStatus.Error(it.message ?: "Glyph frame failed") }
        }
    }

    fun clear(closeSession: Boolean = false) {
        if (!connected) return
        main.post {
            runCatching { manager.setAppMatrixFrame(IntArray(matrixSize * matrixSize)) }
            if (closeSession) runCatching { manager.closeAppMatrix() }
            if (visible) _status.value = GlyphStatus.Ready
        }
    }

    override fun close() {
        clear(closeSession = true)
        main.post {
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
