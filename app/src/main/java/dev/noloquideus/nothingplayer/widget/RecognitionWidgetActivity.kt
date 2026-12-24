package dev.noloquideus.nothingplayer.widget

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import dev.noloquideus.nothingplayer.R

/** Only shown if Android needs to ask for microphone permission. Never opens MainActivity. */
class RecognitionWidgetActivity : Activity() {
    private var requested = false
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = savedInstanceState?.getBoolean("requested") == true
        started = savedInstanceState?.getBoolean("started") == true
    }

    override fun onPostResume() {
        super.onPostResume()
        if (started) { finish(); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startCapture()
        } else if (!requested) {
            requested = true
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 100)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != 100) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            // Some Android implementations deliver the result after onPostResume.
            if (hasWindowFocus()) startCapture()
        } else {
            RecognitionWidgetProvider.publish(this, WidgetRecognitionState.message(R.string.widget_recognition_permission))
            finish()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && requested && !started && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startCapture()
    }

    private fun startCapture() {
        if (started || isFinishing) return
        started = true
        try {
            startForegroundService(Intent(this, RecognitionWidgetService::class.java).setAction(RecognitionWidgetService.START))
        } catch (_: RuntimeException) {
            RecognitionWidgetProvider.publish(this, WidgetRecognitionState.message(R.string.widget_recognition_failed))
        }
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("requested", requested)
        outState.putBoolean("started", started)
        super.onSaveInstanceState(outState)
    }
}
