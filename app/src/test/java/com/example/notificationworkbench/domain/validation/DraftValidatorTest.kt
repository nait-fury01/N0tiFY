package com.example.notificationworkbench.domain.validation

import com.example.notificationworkbench.domain.model.NotificationDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftValidatorTest {
    @Test fun defaultDraftPassesCoreValidation() {
        assertTrue(DraftValidator.validate(NotificationDraft()).errors.toString(), DraftValidator.validate(NotificationDraft()).isValid)
    }

    @Test fun invalidIdentityAndColorAreReportedByField() {
        val draft = NotificationDraft(id = "one", appearance = NotificationDraft().appearance.copy(accentColor = "green"))
        val errors = DraftValidator.validate(draft).errors
        assertTrue(errors.containsKey("id"))
        assertTrue(errors.containsKey("accentColor"))
    }

    @Test fun progressCannotExceedMaximum() {
        val draft = NotificationDraft(appearance = NotificationDraft().appearance.copy(progressMax = "5", progress = "8"))
        assertEquals("Progress cannot exceed the maximum.", DraftValidator.validate(draft).errors["progress"])
    }

    @Test fun groupingOptionsRequireAGroupKey() {
        val draft = NotificationDraft(appearance = NotificationDraft().appearance.copy(groupSummary = true))
        assertTrue(DraftValidator.validate(draft).errors.containsKey("groupKey"))
    }

    @Test fun parsesRgbAndArgbColorsAndRejectsNames() {
        assertEquals(0xFFFF0000.toInt(), DraftValidator.parseColor("#FF0000"))
        assertEquals(0x80112233.toInt(), DraftValidator.parseColor("#80112233"))
        assertNull(DraftValidator.parseColor("green"))
    }
}
