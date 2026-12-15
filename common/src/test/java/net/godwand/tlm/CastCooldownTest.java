package net.godwand.tlm;

import org.junit.jupiter.api.Test;

import static net.godwand.api.CastOptions.ICE_DOMAIN_CAST;
import static net.godwand.api.CastOptions.ICE_LANCE;
import static net.godwand.api.CastOptions.ICE_AURA;
import static net.godwand.api.CastOptions.ICE_SLASH;
import static net.godwand.api.CastOptions.PURPLE_NUKE;
import static net.godwand.api.CastOptions.PURPLE_SHOT;
import static net.godwand.api.GodWandSkill.*;
import static org.junit.jupiter.api.Assertions.*;

class CastCooldownTest {
    @Test
    void normalCastAppliesCooldownUntilExactExpiry() {
        long next = CastCooldown.afterCast(100, new SkillSelector.Cast(STONE_CANNON, 0), 80, 600);
        assertFalse(CastCooldown.ready(179, next, false));
        assertTrue(CastCooldown.ready(180, next, false));
        assertTrue(CastCooldown.ready(0, 0, false));
    }

    @Test
    void ultimateAndPurpleNukeApplyUltimateCooldown() {
        assertEquals(700, CastCooldown.afterCast(100, new SkillSelector.Cast(FUGA, 0), 80, 600));
        assertEquals(700, CastCooldown.afterCast(100, new SkillSelector.Cast(PURPLE, PURPLE_NUKE), 80, 600));
        assertEquals(180, CastCooldown.afterCast(100, new SkillSelector.Cast(PURPLE, PURPLE_SHOT), 80, 600));
    }

    @Test
    void channelingAlwaysBlocksAnotherCast() {
        assertFalse(CastCooldown.ready(1_000, 180, true));
    }

    @Test
    void domainUsesTheUltimateCooldownAndIceAbilitiesUseTheNormalCooldown() {
        assertEquals(700, CastCooldown.afterCast(100, new SkillSelector.Cast(ICE_DOMAIN, ICE_DOMAIN_CAST), 80, 600));
        for (int action : new int[]{ICE_LANCE, ICE_AURA, ICE_SLASH}) {
            assertEquals(180, CastCooldown.afterCast(100, new SkillSelector.Cast(ICE_DOMAIN, action), 80, 600));
        }
    }
}
