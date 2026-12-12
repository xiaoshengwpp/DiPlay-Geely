package com.shilapi.xcertplay

import com.shilapi.xcertplay.glance.CarPlayGlance
import org.junit.Assert.*
import org.junit.Test

class GeelyDisplayPolicyTest {
    private fun display(id: Int = 4, name: String = "secondary") = GeelyDisplayInfo(
        id, name, 1280, 480, 160, 0, "ON", 8, false, true, true,
    )

    @Test fun noNameOrNumberAutomaticallySelectsOrConfirmsAScreenRole() {
        val displays = listOf(display(1, "HUD"), display(2, "cluster"), display(3, "passenger"))
        val policy = GeelyHudSelectionPolicy()
        assertNull(policy.resolve(displays))
        assertNull(policy.selectedDisplayId())
        assertTrue(displays.all { it.role == "unconfirmed" })
    }

    @Test fun onlyExplicitEligibleSelectionCanResolve() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        assertTrue(policy.select(listOf(target), target.displayId))
        assertEquals(target, policy.resolve(listOf(target)))
        policy.clear()
        assertNull(policy.resolve(listOf(target)))
    }

    @Test fun aHostMoveOntoTheChosenScreenRevokesTheCueEvenWhenBothPanelsAre1920x720() {
        val target = display().copy(width = 1920, height = 720)
        val other = target.copy(displayId = 7)
        val policy = GeelyHudSelectionPolicy()
        assertTrue(policy.select(listOf(target, other), target.displayId))
        val moved = target.copy(isHostDisplay = true)
        assertEquals("current_activity_display", moved.unavailableReason)
        assertNull(policy.resolve(listOf(moved, other)))
        assertNull(policy.selectedDisplayId())
        assertFalse(policy.select(listOf(moved, other), moved.displayId))
        assertNull(policy.resolve(listOf(target, other)))
    }

    @Test fun defaultPrivateUnexposedInvalidOffUnknownAndBadMetricsCannotBeChosen() {
        val target = display()
        val rejected = listOf(
            target.copy(isDefault = true), target.copy(publicPresentation = false),
            target.copy(valid = false), target.copy(state = "OFF"), target.copy(state = "UNKNOWN"),
            target.copy(state = "DOZE"), target.copy(width = 0), target.copy(height = -1),
            target.copy(densityDpi = 0),
        )
        rejected.forEach {
            assertFalse(it.eligibleForManualHud)
            assertNotNull(it.unavailableReason)
            assertFalse(GeelyHudSelectionPolicy().select(listOf(it), it.displayId))
        }
    }

    @Test fun duplicateIdsAndMissingIdsAreRejected() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        assertFalse(policy.select(listOf(target, target), target.displayId))
        assertFalse(policy.select(listOf(target), 99))
    }

    @Test fun disappearanceRequiresANewExplicitSelectionEvenIfTheSameIdReappears() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        policy.select(listOf(target), target.displayId)
        assertNull(policy.resolve(emptyList()))
        assertNull(policy.resolve(listOf(target)))
    }

    @Test fun removalEventPreventsIdReuseWithoutANewSelection() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        policy.select(listOf(target), target.displayId)
        policy.removed(target.displayId)
        assertNull(policy.resolve(listOf(target)))
    }

    @Test fun unrelatedDisplayRemovalDoesNotChangeTheSelectedDisplay() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        policy.select(listOf(target), target.displayId)
        policy.removed(99)
        assertEquals(target, policy.resolve(listOf(target)))
    }

    @Test fun renamedResizedRotatedOrReclassifiedDisplayRequiresSelectionAgain() {
        val target = display()
        val changed = listOf(target.copy(name = "other"), target.copy(width = 1920),
            target.copy(rotation = 1), target.copy(publicPresentation = false), target.copy(state = "OFF"))
        changed.forEach {
            val policy = GeelyHudSelectionPolicy()
            policy.select(listOf(target), target.displayId)
            assertNull(policy.resolve(listOf(it)))
            assertNull(policy.resolve(listOf(target)))
        }
    }

    @Test fun pendingConnectionIsAllowedButDisconnectRevokesSelection() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        policy.select(listOf(target), target.displayId)
        policy.observeConnection(false)
        assertEquals(target, policy.resolve(listOf(target)))
        policy.observeConnection(true)
        policy.observeConnection(false)
        assertNull(policy.resolve(listOf(target)))
        policy.observeConnection(true)
        assertNull(policy.resolve(listOf(target)))
    }

    @Test fun disconnectAndReconnectBetweenPollsRevokesSelection() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        CarPlayGlance.setConnected(true)
        try {
            val before = CarPlayGlance.snapshot()
            policy.select(listOf(target), target.displayId)
            policy.observeConnection(before.connected, before.disconnectEpoch)
            CarPlayGlance.setConnected(false)
            CarPlayGlance.setConnected(true)
            val after = CarPlayGlance.snapshot()
            assertTrue(after.connected)
            assertEquals(before.disconnectEpoch + 1, after.disconnectEpoch)
            policy.observeConnection(after.connected, after.disconnectEpoch)
            assertNull(policy.resolve(listOf(target)))
        } finally {
            CarPlayGlance.setConnected(false)
        }
    }

    @Test fun aPendingSelectionCannotSurviveAnUnobservedEntireConnection() {
        val target = display()
        val policy = GeelyHudSelectionPolicy()
        policy.select(listOf(target), target.displayId)
        policy.observeConnection(false, 3L)
        policy.observeConnection(false, 4L)
        assertNull(policy.resolve(listOf(target)))
    }

    @Test fun aNewProcessStartsDisabled() {
        val target = display()
        GeelyHudSelectionPolicy().select(listOf(target), target.displayId)
        assertNull(GeelyHudSelectionPolicy().resolve(listOf(target)))
    }
}
