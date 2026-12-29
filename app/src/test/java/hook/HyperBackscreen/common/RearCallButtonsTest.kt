package hook.HyperBackscreen.common

import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RearCallButtonsTest {
    @Test fun onlyConfirmedVersionIsAffected() {
        assertTrue(RearCallButtons.affected(426121015))
        for (version in listOf(-1L, 0L, 426091816L, 426121014L, 426121016L, Long.MAX_VALUE)) {
            assertFalse(RearCallButtons.affected(version))
        }
    }

    @Test fun templateBelongsToCurrentUserAndSystemPhone() {
        val path = "/data/system/theme_magic/users/10/subscreencenter/smart_assistant/phone"
        assertTrue(RearCallButtons.isPhonePath(path, 10))
        assertFalse(RearCallButtons.isPhonePath(path, 0))
        assertFalse(RearCallButtons.isPhonePath("$path.bak", 10))
        assertFalse(RearCallButtons.isPhonePath(null, 10))
        assertFalse(RearCallButtons.matchesTemplate(ByteArrayInputStream(ByteArray(201701))))
    }

    @Test fun ringingAndConnectedUseDifferentCommands() {
        val prefix = "com.android.incallui.ACTION_REAR_"
        assertEquals(prefix + "ANSWER_INCOMING_CALL", RearCallButtons.action("onAnswer", 0.0))
        assertEquals(prefix + "REJECT_INCOMING_CALL", RearCallButtons.action("onEnd", 0.0))
        assertEquals(prefix + "HANG_UP_CALL", RearCallButtons.action("onEnd", 1.0))
        assertEquals(prefix + "SPEAKER", RearCallButtons.action("onSpeaker", 1.0))
        assertNull(RearCallButtons.action("onAnswer", 1.0))
        assertNull(RearCallButtons.action("onSpeaker", 0.0))
    }

    @Test fun unsupportedEventsAreLeftToHost() {
        for (value in listOf(-1.0, 0.5, 2.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            for (button in listOf("onEnd", "onSpeaker", "onAnswer")) assertNull(RearCallButtons.action(button, value))
        }
        for (event in listOf("onEndCancel", "onAnswerDown", "onSpeakerCancel", "initData", null)) {
            assertNull(RearCallButtons.action(event, 0.0))
            assertNull(RearCallButtons.action(event, 1.0))
        }
    }
}
