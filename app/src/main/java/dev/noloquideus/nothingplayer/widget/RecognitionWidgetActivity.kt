package dev.noloquideus.nothingplayer.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import dev.noloquideus.nothingplayer.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

/** Transient one-shot requests. No exported activity intent can directly enable the mic. */
internal class RecognitionWidgetLaunchRequests {
    private val counter = AtomicInteger()
    private val pending = MutableStateFlow<Int?>(null)
    val request = pending.asStateFlow()

    fun enqueue() { pending.value = counter.incrementAndGet() }
    fun consume(id: Int) = pending.compareAndSet(id, null)
}

internal val recognitionWidgetLaunchRequests = RecognitionWidgetLaunchRequests()

/** A private widget tap forwards only an in-process request to the existing player activity. */
class RecognitionWidgetActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        recognitionWidgetLaunchRequests.enqueue()
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}