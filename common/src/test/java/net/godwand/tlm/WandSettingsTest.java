package net.godwand.tlm;

import net.godwand.api.GodWandSkill;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.godwand.tlm.SkillSelector.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

class WandSettingsTest {
    @Test
    void menuStateFitsVanillaDataSlotAndRoundTripsEveryCombination() {
        for (var mode : SkillSelector.Mode.values()) {
            for (int mask = 0; mask <= WandSettings.ALL_SKILLS; mask++) {
                for (boolean terrain : new boolean[] { false, true }) {
                    for (boolean retaliation : new boolean[] { false, true }) {
                        var settings = new WandSettings(mode, terrain, mask, retaliation);
                        short wire = (short) (settings.encode() | WandSettings.EDITABLE | WandSettings.DIRTY);
                        assertNotEquals(WandSettings.SYNC_PENDING, wire);
                        assertEquals(settings, WandSettings.decode(wire, (short) settings.blacklist()));
                        assertEquals(WandSettings.EDITABLE | WandSettings.DIRTY,
                                wire & (WandSettings.EDITABLE | WandSettings.DIRTY));
                    }
                }
            }
        }
    }

    @Test
    void menuTogglesOnlyTheRequestedSetting() {
        var settings = WandSettings.from(ESCALATE, false, List.of("ATOMIC", "SUPERNOVA"), false);
        assertEquals(CHAOS, settings.edit(WandSettings.MODE_BUTTON).mode());
        assertEquals(settings, settings.edit(WandSettings.MODE_BUTTON).edit(WandSettings.MODE_BUTTON).edit(WandSettings.MODE_BUTTON));
        assertTrue(settings.edit(WandSettings.TERRAIN_BUTTON).terrainDamage());
        var retaliation = settings.edit(WandSettings.RETALIATION_BUTTON);
        assertTrue(retaliation.pvpRetaliation());
        assertEquals(settings.mode(), retaliation.mode());
        assertEquals(settings.terrainDamage(), retaliation.terrainDamage());
        assertEquals(settings.blacklist(), retaliation.blacklist());
        assertEquals(settings, retaliation.edit(WandSettings.RETALIATION_BUTTON));
        int atomic = WandSettings.SKILLS.indexOf(GodWandSkill.ATOMIC.name());
        var edited = settings.edit(WandSettings.FIRST_SKILL_BUTTON + atomic);
        assertEquals(Set.of("SUPERNOVA"), Set.copyOf(edited.disabledSkills()));
        assertEquals(ESCALATE, edited.mode());
        assertFalse(edited.terrainDamage());
        assertNull(settings.edit(-1));
        assertNull(settings.edit(WandSettings.SAVE_BUTTON));
        assertNull(settings.edit(WandSettings.TARGETS_BUTTON));
        assertNull(settings.edit(127));
    }

    @Test
    void everyMaidSkillCanBeToggledAndWrittenAsAConfigName() {
        var settings = WandSettings.from(WAND_MODE, true, List.of(), true);
        int expected = SkillSelector.ENUMA_SKILL == null ? 12 : 13;
        assertEquals(expected, WandSettings.SKILLS.size());
        assertEquals(SkillSelector.ENUMA_SKILL != null, WandSettings.SKILLS.contains("ENUMA_ELISH"));
        assertTrue(WandSettings.SKILLS.containsAll(List.of("ICE_DOMAIN", "CRIMSON_SHRINE", "EVENT_HORIZON")));
        assertFalse(WandSettings.SKILLS.contains("SPATIAL_PATH"));
        assertFalse(WandSettings.SKILLS.contains("SINGULARITY"));
        for (int i = 0; i < WandSettings.SKILLS.size(); i++) {
            settings = settings.edit(WandSettings.FIRST_SKILL_BUTTON + i);
            assertTrue(settings.isBlocked(i));
        }
        assertEquals(WandSettings.ALL_SKILLS, settings.blacklist());
        assertEquals(expected, settings.disabledSkills().size());
        assertTrue(settings.disabledSkills().stream().allMatch(SkillSelector::isCastableName));
        assertEquals(settings, WandSettings.from(WAND_MODE, true, settings.disabledSkills(), true));
    }
}
