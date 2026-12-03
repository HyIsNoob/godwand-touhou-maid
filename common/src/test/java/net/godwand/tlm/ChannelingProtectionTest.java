package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChannelingProtectionTest {
    @Test
    void damageProtectionEndsWhenChannelingEnds() {
        assertTrue(ChannelingProtection.blocksDamage(true, false));
        assertFalse(ChannelingProtection.blocksDamage(false, false));
    }

    @Test
    void damageThatBypassesInvulnerabilityStillApplies() {
        assertFalse(ChannelingProtection.blocksDamage(true, true));
        assertFalse(ChannelingProtection.blocksDamage(false, true));
    }
}
