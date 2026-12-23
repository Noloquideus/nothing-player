package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioDeviceInfo
import android.os.Bundle
import android.widget.RemoteViews
import android.widget.Toast
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.AudioOutputIdentity
import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.defaultGains
import dev.noloquideus.nothingplayer.playback.PureAudioPhase
import dev.noloquideus.nothingplayer.playback.PureAudioState
import dev.noloquideus.nothingplayer.playback.PureAudioStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Per-widget shortcuts select the existing global EQ or a saved, route-compatible correction. */
internal sealed interface DspQuickChoice {
    data class Preset(val value: EqualizerPreset) : DspQuickChoice
    data class Profile(val id: String) : DspQuickChoice

    fun encode(): String = when (this) {
        is Preset -> "eq:${value.name}"
        is Profile -> "profile:$id"
    }

    companion object {
        fun decode(raw: String?): DspQuickChoice? = when {
            raw?.startsWith("eq:") == true -> EqualizerPreset.entries
                .firstOrNull { it.name == raw.removePrefix("eq:") && it != EqualizerPreset.CUSTOM }
                ?.let(::Preset)
            raw?.startsWith("profile:") == true -> raw.removePrefix("profile:").takeIf { it.isNotBlank() }?.let(::Profile)
            else -> null
        }
        fun default(slot: Int): DspQuickChoice = Preset(if (slot == 0) EqualizerPreset.WIRED_HEADPHONES else EqualizerPreset.SPEAKER)
    }
}

internal class DspQuickWidgetSettings(context: Context) {
    private val prefs = context.getSharedPreferences("dsp_quick_widget", Context.MODE_PRIVATE)
    private fun key(widgetId: Int, slot: Int) = "$widgetId:$slot"
    fun choice(widgetId: Int, slot: Int): DspQuickChoice = DspQuickChoice.decode(prefs.getString(key(widgetId, slot), null)) ?: DspQuickChoice.default(slot)
    fun save(widgetId: Int, slot: Int, choice: DspQuickChoice) { prefs.edit().putString(key(widgetId, slot), choice.encode()).apply() }
    fun delete(widgetId: Int) { prefs.edit().remove(key(widgetId, 0)).remove(key(widgetId, 1)).apply() }
}

internal fun AudioDeviceProfile.allowedOn(output: AudioOutputIdentity): Boolean =
    isVirtual || (output.type != AudioDeviceInfo.TYPE_UNKNOWN && (deviceKind == output.kind || deviceKind == output.category) &&
        (deviceAddress.isBlank() || deviceAddress == output.address))

internal fun EqualizerPreset.widgetLabel(context: Context): String = context.getString(when (this) {
    EqualizerPreset.FLAT -> R.string.dsp_quick_flat
    EqualizerPreset.BASS -> R.string.dsp_quick_bass
    EqualizerPreset.VOCAL -> R.string.dsp_quick_vocal
    EqualizerPreset.ROCK -> R.string.dsp_quick_rock
    EqualizerPreset.ELECTRONIC -> R.string.dsp_quick_electronic
    EqualizerPreset.NOTHING_EARBUDS -> R.string.dsp_quick_earbuds
    EqualizerPreset.SPEAKER -> R.string.dsp_quick_speaker
    EqualizerPreset.WIRED_HEADPHONES -> R.string.dsp_quick_headphones
    EqualizerPreset.BLUETOOTH -> R.string.dsp_quick_bluetooth
    EqualizerPreset.USB_DAC -> R.string.dsp_quick_usb
    EqualizerPreset.CUSTOM -> R.string.dsp_quick_custom
})

private data class DspWidgetBase(
    val profiles: List<AudioDeviceProfile>,
    val output: AudioOutputIdentity,
    val activeProfile: AudioDeviceProfile?,
    val global: EqualizerSettings,
    val effectiveBase: EqualizerSettings,
)
private data class DspWidgetSnapshot(val base: DspWidgetBase, val pure: PureAudioStatus)

class DspQuickWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext as NothingPlayerApplication
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                val state = withTimeoutOrNull(4_000L) { snapshots(app).first() }
                if (state != null) ids.forEach { render(app, manager, it, state) }
            } catch (error: Exception) {
                android.util.Log.w("DspQuickWidget", "Could not update widget", error)
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, options: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, options)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach(DspQuickWidgetSettings(context)::delete)
        super.onDeleted(context, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SWITCH) { super.onReceive(context, intent); return }
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val slot = intent.getIntExtra(EXTRA_SLOT, -1)
        if (slot !in 0..1 || id !in widgetIds(context)) return
        val pending = goAsync()
        val app = context.applicationContext as NothingPlayerApplication
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                // Global mutex shared by receiver instances, not one per broadcast.
                withTimeoutOrNull(7_000L) {
                    pressLock.withLock {
                        val choice = DspQuickWidgetSettings(app).choice(id, slot)
                        when {
                            PureAudioState.status.value.requested -> showToast(app, R.string.dsp_quick_disable_pure_first)
                            choice is DspQuickChoice.Preset -> {
                                app.equalizerSettings.setPreset(choice.value, choice.value.defaultGains())
                                app.equalizerSettings.setEnabled(true)
                                showToast(app, R.string.dsp_quick_global_selected, choice.value.widgetLabel(app))
                            }
                            choice is DspQuickChoice.Profile -> {
                                val profile = app.audioDeviceProfiles.profiles.first().firstOrNull { it.id == choice.id }
                                when {
                                    profile == null -> showToast(app, R.string.dsp_quick_profile_missing)
                                    !profile.allowedOn(app.audioDeviceProfiles.currentOutput.first()) -> showToast(app, R.string.dsp_quick_wrong_route)
                                    else -> {
                                        app.audioDeviceProfiles.selectProfile(profile.id)
                                        showToast(app, if (profile.correctionEnabled && profile.correctionStrength > 0f) R.string.dsp_quick_profile_selected else R.string.dsp_quick_profile_disabled, profile.name)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (error: Exception) { showToast(app, R.string.dsp_quick_failed) }
            finally { refresh(app); pending.finish() }
        }
    }

    companion object {
        internal const val ACTION_SWITCH = "dev.noloquideus.nothingplayer.widget.DSP_QUICK_SWITCH"
        internal const val ACTION_CONFIGURE = "dev.noloquideus.nothingplayer.widget.DSP_QUICK_CONFIGURE"
        internal const val ACTION_PURE = "dev.noloquideus.nothingplayer.widget.DSP_QUICK_PURE"
        private const val EXTRA_SLOT = "slot"
        private val pressLock = Mutex()
        private val normalColor = Color.rgb(245, 245, 245)
        private val selectedColor = Color.rgb(255, 68, 61)

        private fun snapshots(app: NothingPlayerApplication) = combine(
            app.audioDeviceProfiles.profiles, app.audioDeviceProfiles.currentOutput, app.audioDeviceProfiles.activeProfile,
            app.equalizerSettings.settings, app.playbackRuntime.baseEqualizerSettings,
        ) { profiles, output, active, global, base -> DspWidgetBase(profiles, output, active, global, base) }
            .combine(PureAudioState.status) { base, pure -> DspWidgetSnapshot(base, pure) }.distinctUntilChanged()

        /** Application-level observer also refreshes changes made inside Studio or by route selection. */
        fun observe(app: NothingPlayerApplication, scope: CoroutineScope) = scope.launch(Dispatchers.Main.immediate) {
            snapshots(app).collect { snapshot ->
                runCatching {
                    val manager = AppWidgetManager.getInstance(app)
                    widgetIds(app).forEach { render(app, manager, it, snapshot) }
                }.onFailure { android.util.Log.w("DspQuickWidget", "Could not refresh widget", it) }
            }
        }

        internal fun widgetIds(context: Context): IntArray = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, DspQuickWidgetProvider::class.java))

        fun refresh(context: Context) {
            val ids = widgetIds(context)
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, DspQuickWidgetProvider::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }

        private fun showToast(context: Context, res: Int, vararg args: Any) = Toast.makeText(context, context.getString(res, *args), Toast.LENGTH_SHORT).show()

        private fun render(context: Context, manager: AppWidgetManager, id: Int, state: DspWidgetSnapshot) {
            val views = RemoteViews(context.packageName, R.layout.widget_dsp_quick)
            val choices = DspQuickWidgetSettings(context)
            val base = state.base
            val pure = state.pure
            val override = base.effectiveBase != base.global
            views.setTextViewText(R.id.dsp_quick_header, context.getString(if (override) R.string.dsp_quick_override_header else R.string.dsp_quick_header))
            views.setOnClickPendingIntent(R.id.dsp_quick_header, activityIntent(context, id, ACTION_CONFIGURE))
            for (slot in 0..1) {
                val buttonId = if (slot == 0) R.id.dsp_quick_first else R.id.dsp_quick_second
                val choice = choices.choice(id, slot)
                val profile = (choice as? DspQuickChoice.Profile)?.let { option -> base.profiles.firstOrNull { it.id == option.id } }
                val label = when (choice) {
                    is DspQuickChoice.Preset -> choice.value.widgetLabel(context)
                    is DspQuickChoice.Profile -> profile?.name ?: context.getString(R.string.dsp_quick_missing_label)
                }
                val selected = !pure.requested && when (choice) {
                    is DspQuickChoice.Preset -> base.global.enabled && base.global.preset == choice.value && !override
                    is DspQuickChoice.Profile -> profile != null && base.activeProfile?.id == profile.id && profile.allowedOn(base.output) && profile.correctionEnabled && profile.correctionStrength > 0f
                }
                val detail = when {
                    pure.requested -> R.string.dsp_quick_bypassed
                    choice is DspQuickChoice.Preset && override -> R.string.dsp_quick_global_inactive
                    choice is DspQuickChoice.Profile && (profile == null || !profile.allowedOn(base.output)) -> R.string.dsp_quick_route_inactive
                    selected -> R.string.dsp_quick_selected
                    else -> R.string.dsp_quick_available
                }
                views.setTextViewText(buttonId, (if (selected) "● " else "○ ") + label)
                views.setTextColor(buttonId, if (selected) selectedColor else normalColor)
                views.setContentDescription(buttonId, "$label, ${context.getString(detail)}")
                views.setOnClickPendingIntent(buttonId, PendingIntent.getBroadcast(context, id * 31 + slot,
                    Intent(context, DspQuickWidgetProvider::class.java).setAction(ACTION_SWITCH)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(EXTRA_SLOT, slot), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            val pureLabel = when (pure.phase) {
                PureAudioPhase.OFF -> R.string.dsp_quick_pure_off
                PureAudioPhase.WAITING -> R.string.dsp_quick_pure_wait
                PureAudioPhase.UNSUPPORTED -> R.string.dsp_quick_pure_unavailable
                PureAudioPhase.REQUEST_ACCEPTED -> R.string.dsp_quick_pure_mixer
                PureAudioPhase.TRACK_CONFIGURED -> R.string.dsp_quick_pure_matched
            }
            views.setTextViewText(R.id.dsp_quick_pure, context.getString(pureLabel))
            views.setTextColor(R.id.dsp_quick_pure, if (pure.requested) selectedColor else normalColor)
            views.setContentDescription(R.id.dsp_quick_pure, "${context.getString(pureLabel)}. ${pure.message}")
            views.setOnClickPendingIntent(R.id.dsp_quick_pure, activityIntent(context, id, ACTION_PURE))
            manager.updateAppWidget(id, views)
        }

        private fun activityIntent(context: Context, id: Int, action: String) = PendingIntent.getActivity(context, id,
            Intent(context, DspQuickWidgetActivity::class.java).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}