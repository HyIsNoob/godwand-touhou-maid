package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnerRetaliationTest {
    @Test
    void attackerIsRecentForFiveSeconds() {
        assertFalse(OwnerRetaliation.isRecent(-1));
        assertTrue(OwnerRetaliation.isRecent(0));
        assertTrue(OwnerRetaliation.isRecent(99));
        assertFalse(OwnerRetaliation.isRecent(100));
    }

    @Test
    void pvpNeedsAnOptInTheRecentAttackerAndBothPvpSettings() {
        assertTrue(OwnerRetaliation.allowsPlayer(true, true, true, true));
        assertFalse(OwnerRetaliation.allowsPlayer(false, true, true, true));
        assertFalse(OwnerRetaliation.allowsPlayer(true, false, true, true));
        assertFalse(OwnerRetaliation.allowsPlayer(true, true, false, true));
        assertFalse(OwnerRetaliation.allowsPlayer(true, true, true, false));
    }
}
