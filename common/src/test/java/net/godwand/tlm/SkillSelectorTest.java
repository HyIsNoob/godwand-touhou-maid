package net.godwand.tlm;

import net.godwand.api.GodWandSkill;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static net.godwand.api.CastOptions.*;
import static net.godwand.api.GodWandSkill.*;
import static net.godwand.tlm.SkillSelector.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

class SkillSelectorTest {
    private static final Set<GodWandSkill> ORDINARY = Set.of(STONE_CANNON, BLOCK_DOMINION, PURPLE, EARTH_DRILL);
    private static final Set<GodWandSkill> TOUGH = Set.of(EARTH_DRILL, SILENT_GATE, SWORD_RAIN, FUGA, PURPLE);
    private static final Set<GodWandSkill> BOSS = Set.of(ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA, PURPLE);

    @Test
    void wandModeUsesSelectedSkillAndRespectsRestrictions() {
        assertEquals(FUGA, pick(WAND_MODE, FUGA, 20, 1, false, Set.of(GodWandSkill.values())).skill());
        assertNull(pick(WAND_MODE, FUGA, 20, 1, false, Set.of(STONE_CANNON)));
        assertNull(pick(WAND_MODE, null, 20, 1, false, Set.of(STONE_CANNON)));
    }

    @Test
    void spatialPathUsesFirstAvailableFallback() {
        assertEquals(BLOCK_DOMINION, pick(WAND_MODE, SPATIAL_PATH, 20, 1, false, Set.of(BLOCK_DOMINION, STONE_CANNON)).skill());
        assertEquals(STONE_CANNON, pick(WAND_MODE, SPATIAL_PATH, 20, 1, false, Set.of(STONE_CANNON)).skill());
        assertNull(pick(WAND_MODE, SPATIAL_PATH, 20, 1, false, Set.of(SPATIAL_PATH)));
    }

    @Test
    void escalateSelectsOrdinarySpellsBelowThresholds() {
        assertEquals(ORDINARY, skills(sample(ESCALATE, 59, 2, false)));
        assertEquals(Set.of(PURPLE_SHOT, PURPLE_BLUE, PURPLE_RED), variants(sample(ESCALATE, 20, 1, false), PURPLE));
        assertEquals(Set.of(DOMINION_SINGLE, DOMINION_VOLLEY), variants(sample(ESCALATE, 20, 1, false), BLOCK_DOMINION));
    }

    @Test
    void escalateUsesCrowdAndToughPools() {
        assertEquals(TOUGH, skills(sample(ESCALATE, 20, 3, false)));
        assertEquals(TOUGH, skills(sample(ESCALATE, 60, 1, false)));
        assertEquals(TOUGH, skills(sample(ESCALATE, 149, 1, false)));
        assertEquals(Set.of(PURPLE_SMALL, PURPLE_NUKE), variants(sample(ESCALATE, 20, 3, false), PURPLE));
    }

    @Test
    void escalateUsesUltimatesForBossesAndOwnerRevenge() {
        assertEquals(BOSS, skills(sample(ESCALATE, 150, 1, false)));
        assertEquals(BOSS, skills(sample(ESCALATE, 20, 1, true)));
        assertEquals(Set.of(PURPLE_NUKE), variants(sample(ESCALATE, 20, 1, true), PURPLE));
        assertTrue(sample(ESCALATE, 150, 1, false).stream().allMatch(SkillSelector.Cast::ultimate));
    }

    @Test
    void escalateFallsBackThroughLowerTiersAndDoesNotEscalateWithoutAThreat() {
        assertEquals(EARTH_DRILL, pick(ESCALATE, null, 150, 1, false, Set.of(EARTH_DRILL)).skill());
        assertEquals(STONE_CANNON, pick(ESCALATE, null, 150, 1, false, Set.of(STONE_CANNON)).skill());
        assertNull(pick(ESCALATE, null, 20, 1, false, Set.of(ATOMIC, SPATIAL_PATH)));
    }

    @Test
    void leavingOnlyPurpleEnabledForABossOrRevengeGuaranteesHollowNuke() {
        Set<GodWandSkill> onlyPurple = Set.of(PURPLE);
        var nuke = new SkillSelector.Cast(PURPLE, PURPLE_NUKE);
        assertEquals(nuke, pick(ESCALATE, null, 500, 1, false, onlyPurple));
        assertEquals(nuke, pick(ESCALATE, null, 20, 1, true, onlyPurple));
    }

    @Test
    void chaosCanCastTheWholeEnabledEntityCastableSet() {
        var all = new HashSet<>(Set.of(GodWandSkill.values()));
        all.remove(SPATIAL_PATH);
        all.remove(SINGULARITY);
        assertEquals(all, skills(sample(CHAOS, 20, 1, false)));
        assertEquals(Set.of(PURPLE_SHOT, PURPLE_RED, PURPLE_NUKE, PURPLE_SMALL, PURPLE_BLUE),
                variants(sample(CHAOS, 20, 1, false), PURPLE));
        assertEquals(ATOMIC, pick(CHAOS, null, 20, 1, false, Set.of(ATOMIC, SPATIAL_PATH)).skill());
        assertNull(pick(CHAOS, null, 20, 1, false, Set.of()));
    }

    @Test
    void restrictionsCombineAddonListsAndGodWandSettings() {
        assertTrue(SkillSelector.isAllowed(FUGA, Set.of(), Set.of(), skill -> true));
        assertFalse(SkillSelector.isAllowed(FUGA, Set.of("ATOMIC"), Set.of(), skill -> true));
        assertFalse(SkillSelector.isAllowed(FUGA, Set.of("FUGA"), Set.of("FUGA"), skill -> true));
        assertFalse(SkillSelector.isAllowed(FUGA, Set.of("FUGA"), Set.of(), skill -> false));
        assertFalse(SkillSelector.isAllowed(SPATIAL_PATH, Set.of(), Set.of(), skill -> true));
    }

    @Test
    void legacySingularitySettingDoesNotAllowCasting() {
        assertTrue(SkillSelector.isCastableName("SINGULARITY"));
        assertFalse(SkillSelector.isAllowed(SINGULARITY, Set.of("SINGULARITY"), Set.of(), skill -> true));
        assertNull(pick(WAND_MODE, SINGULARITY, 20, 1, false, Set.of(SINGULARITY)));
    }

    @Test
    void atCapacityAutomaticModesCanUseLighterSpellsAndFollowWandWaits() {
        assertNull(SkillSelector.select(WAND_MODE, SUPERNOVA, 150, 1, false, false, skill -> true, i -> 0));
        var fallback = SkillSelector.select(ESCALATE, null, 150, 1, false, false, skill -> skill == PURPLE, i -> 0);
        assertNotNull(fallback);
        assertFalse(fallback.ultimate());
        for (int seed = 0; seed < 50; seed++) {
            var cast = SkillSelector.select(CHAOS, null, 150, 1, false, false, skill -> true, new Random(seed)::nextInt);
            assertFalse(cast.ultimate());
        }
    }

    private static SkillSelector.Cast pick(SkillSelector.Mode mode, GodWandSkill wand, float health, int count,
                                           boolean revenge, Set<GodWandSkill> available) {
        return SkillSelector.select(mode, wand, health, count, revenge, true, available::contains, new Random(42)::nextInt);
    }

    private static Set<SkillSelector.Cast> sample(SkillSelector.Mode mode, float health, int count, boolean revenge) {
        Random random = new Random(42);
        return IntStream.range(0, 1_000)
                .mapToObj(i -> SkillSelector.select(mode, null, health, count, revenge, true, skill -> true, random::nextInt))
                .collect(Collectors.toSet());
    }

    private static Set<GodWandSkill> skills(Set<SkillSelector.Cast> casts) {
        return casts.stream().map(SkillSelector.Cast::skill).collect(Collectors.toSet());
    }

    private static Set<Integer> variants(Set<SkillSelector.Cast> casts, GodWandSkill skill) {
        return casts.stream().filter(cast -> cast.skill() == skill).map(SkillSelector.Cast::subAction).collect(Collectors.toSet());
    }
}
