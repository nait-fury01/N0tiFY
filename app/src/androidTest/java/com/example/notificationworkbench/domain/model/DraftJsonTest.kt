package com.example.notificationworkbench.domain.model

import com.example.notificationworkbench.data.presets.DraftJson
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DraftJsonTest {
    @Test fun roundTripsNestedDraftAndActions() {
        val draft = NotificationDraft(
            id = "204", tag = "lab", title = "Synthetic sample", style = NotificationStyle.MESSAGING,
            channel = ChannelDraft(id = "messages.lab", importance = 4, vibration = true),
            actions = listOf(ActionDraft(label = "Reply", kind = ActionKind.REPLY, replyLabel = "Type a reply")),
        )
        val decoded = DraftJson.decode(DraftJson.encode(draft))
        assertEquals(draft.id, decoded.id)
        assertEquals(draft.channel, decoded.channel)
        assertEquals(draft.actions, decoded.actions)
        assertEquals(draft.style, decoded.style)
    }

    @Test fun ignoresUnknownFieldsAndRejectsFutureSchemaVersions() {
        val known = DraftJson.toObject(NotificationDraft()).put("futureField", "ignored")
        assertTrue(DraftJson.decode(known.toString()).id == "1001")
        val future = DraftJson.toObject(NotificationDraft()).put("schemaVersion", DraftJson.CURRENT_VERSION + 1)
        assertThrows(IllegalArgumentException::class.java) { DraftJson.decode(future.toString()) }
    }

    @Test fun rejectsUnknownEnumValuesWithFieldName() {
        val invalid = DraftJson.toObject(NotificationDraft()).put("style", "FUTURE_STYLE")
        val error = assertThrows(IllegalArgumentException::class.java) { DraftJson.decode(invalid.toString()) }
        assertTrue(error.message.orEmpty().contains("style"))
    }
}
