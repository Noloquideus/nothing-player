package dev.noloquideus.nothingplayer.widget

import org.junit.Assert.*
import org.junit.Test

class RecognitionWidgetLaunchRequestsTest {
    @Test fun widgetRequestIsOneShot() {
        val requests = RecognitionWidgetLaunchRequests()
        assertNull(requests.request.value)
        requests.enqueue()
        val id = requireNotNull(requests.request.value)
        assertTrue(requests.consume(id))
        assertNull(requests.request.value)
        assertFalse(requests.consume(id))
    }

    @Test fun previousRequestCannotLaunchOrConsumeNewTap() {
        val requests = RecognitionWidgetLaunchRequests()
        requests.enqueue()
        val previous = requireNotNull(requests.request.value)
        requests.enqueue()
        val current = requireNotNull(requests.request.value)
        assertNotEquals(previous, current)
        assertFalse(requests.consume(previous))
        assertEquals(current, requests.request.value)
        assertTrue(requests.consume(current))
    }
}