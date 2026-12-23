package dev.noloquideus.nothingplayer.widget

import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.playback.PureAudioState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Private entry point for configuring the two shortcuts or explicitly confirming Pure Audio. */
class DspQuickWidgetActivity : ComponentActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var dialog: AlertDialog? = null
    private val app get() = application as NothingPlayerApplication
    private val settings get() = DspQuickWidgetSettings(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId !in DspQuickWidgetProvider.widgetIds(this)) { finish(); return }
        when (intent.action) {
            DspQuickWidgetProvider.ACTION_CONFIGURE -> chooseSlot()
            DspQuickWidgetProvider.ACTION_PURE -> confirmPure()
            else -> finish()
        }
    }

    private fun chooseSlot() {
        dialog = AlertDialog.Builder(this).setTitle(R.string.dsp_quick_configure)
            .setItems(arrayOf(getString(R.string.dsp_quick_slot_first), getString(R.string.dsp_quick_slot_second))) { _, slot -> chooseTarget(slot) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }.show()
    }

    private fun chooseTarget(slot: Int) {
        lifecycleScope.launch {
            val profiles = withTimeoutOrNull(4_000L) { app.audioDeviceProfiles.profiles.first() }
            if (isFinishing || isDestroyed) return@launch
            if (profiles == null) {
                Toast.makeText(this@DspQuickWidgetActivity, R.string.dsp_quick_failed, Toast.LENGTH_SHORT).show()
                finish(); return@launch
            }
            val presetChoices = EqualizerPreset.entries.filter { it != EqualizerPreset.CUSTOM }
                .map { DspQuickChoice.Preset(it) to getString(R.string.dsp_quick_eq_option, it.widgetLabel(this@DspQuickWidgetActivity)) }
            val profileChoices = profiles.map { profile -> DspQuickChoice.Profile(profile.id) to getString(R.string.dsp_quick_profile_option, profile.name) }
            val options: List<Pair<DspQuickChoice, String>> = presetChoices + profileChoices
            val checked = options.indexOfFirst { it.first == settings.choice(widgetId, slot) }
            dialog = AlertDialog.Builder(this@DspQuickWidgetActivity).setTitle(R.string.dsp_quick_choose)
                .setSingleChoiceItems(options.map { it.second }.toTypedArray(), checked) { d, which ->
                    settings.save(widgetId, slot, options[which].first)
                    DspQuickWidgetProvider.refresh(app)
                    d.dismiss(); finish()
                }.setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
                .setOnCancelListener { finish() }.show()
        }
    }

    private fun confirmPure() {
        val status = PureAudioState.status.value
        if (status.requested) {
            dialog = AlertDialog.Builder(this).setTitle(R.string.dsp_quick_pure_disable_title)
                .setMessage(R.string.dsp_quick_pure_disable_message)
                .setPositiveButton(R.string.dsp_quick_confirm) { _, _ -> PureAudioState.setRequested(false); finish() }
                .setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
                .setOnCancelListener { finish() }.show()
            return
        }
        if (PureAudioState.requestHandler == null) {
            pureInfo(status.message, R.string.dsp_quick_pure_start_first); return
        }
        if (app.playback.state.value.playWhenReady || app.playbackRuntime.isPlaying.value) {
            pureInfo(status.message, R.string.dsp_quick_pure_pause_first); return
        }
        // Request acceptance is only reported by the real USB negotiation controller.
        dialog = AlertDialog.Builder(this).setTitle(R.string.dsp_quick_pure_enable_title)
            .setMessage(getString(R.string.dsp_quick_pure_warning) + "\n\n" + status.message)
            .setPositiveButton(R.string.dsp_quick_confirm) { _, _ ->
                // State can change while the warning is visible. Never auto-pause to enable it.
                if (PureAudioState.requestHandler != null && !app.playback.state.value.playWhenReady && !app.playbackRuntime.isPlaying.value) {
                    PureAudioState.setRequested(true)
                } else Toast.makeText(this, R.string.dsp_quick_pure_pause_first, Toast.LENGTH_LONG).show()
                finish()
            }.setNegativeButton(android.R.string.cancel) { _, _ -> finish() }
            .setOnCancelListener { finish() }.show()
    }

    private fun pureInfo(status: String, message: Int) {
        dialog = AlertDialog.Builder(this).setTitle(R.string.dsp_quick_pure_enable_title)
            .setMessage(getString(message) + "\n\n" + status)
            .setPositiveButton(android.R.string.ok) { _, _ -> finish() }
            .setOnCancelListener { finish() }.show()
    }

    override fun onDestroy() { dialog?.dismiss(); super.onDestroy() }
}