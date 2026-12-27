package net.godwand.tlm;

import net.godwand.api.GodWandSkill;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static net.godwand.api.CastOptions.*;
import static net.godwand.api.GodWandSkill.*;
import static net.godwand.tlm.SkillSelector.Mode.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class SkillSelectorTest {
    private static final Set<GodWandSkill> ORDINARY = Set.of(STONE_CANNON, BLOCK_DOMINION, PURPLE, EARTH_DRILL, ICE_DOMAIN, CRIMSON_SHRINE);
    private static final Set<GodWandSkill> TOUGH = Set.of(EARTH_DRILL, SILENT_GATE, SWORD_RAIN, FUGA, PURPLE, ICE_DOMAIN, CRIMSON_SHRINE);
    private static final Set<GodWandSkill> BOSS = Stream.of(ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA, PURPLE, ICE_DOMAIN,
            CRIMSON_SHRINE, SkillSelector.ENUMA_SKILL).filter(Objects::nonNull).collect(Collectors.toSet());
    private static final SkillSelector.IceContext ICE_READY = new SkillSelector.IceContext(64, false, ICE_DOMAIN_CAST, true);
    private static final SkillSelector.DomainContext DOMAINS_DISABLED = new SkillSelector.DomainContext(false, 0, false, false);

    @Test
    void wandModeUsesSelectedSkillAndRespectsRestrictions() {
        assertEquals(FUGA, pick(WAND_MODE, FUGA, 20, 1, false, Set.of(GodWandSkill.values())).skill());
        assertNull(pick(WAND_MODE, FUGA, 20, 1, false, Set.of(STONE_CANNON)));
        assertNull(pick(WAND_MODE, null, 20, 1, false, Set.of(STONE_CANNON)));
    }

    @Test
    void skillsEntitiesCannotCastFallBackAndAreNeverPicked() {
        for (GodWandSkill skill : GodWandSkill.values()) {
            if (skill.supportsEntityCast()) continue;
            assertEquals(STONE_CANNON, pick(WAND_MODE, skill, 20, 1, false, Set.of(skill, STONE_CANNON)).skill());
            assertNull(pick(CHAOS, skill, 20, 1, false, Set.of(skill)));
            assertNull(pick(ESCALATE, skill, 500, 1, false, Set.of(skill)));
            assertFalse(WandSettings.SKILLS.contains(skill.name()));
        }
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
        assertTrue(sample(ESCALATE, 150, 1, false).stream()
                .filter(cast -> cast.skill() != ICE_DOMAIN && cast.skill() != CRIMSON_SHRINE)
                .allMatch(SkillSelector.Cast::ultimate));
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
        all.removeIf(skill -> !skill.supportsEntityCast());
        assertEquals(all, skills(sample(CHAOS, 20, 1, false)));
        assertEquals(Set.of(PURPLE_SHOT, PURPLE_RED, PURPLE_NUKE, PURPLE_SMALL, PURPLE_BLUE),
                variants(sample(CHAOS, 20, 1, false), PURPLE));
        assertEquals(ATOMIC, pick(CHAOS, null, 20, 1, false, Set.of(ATOMIC, SPATIAL_PATH)).skill());
        assertNull(pick(CHAOS, null, 20, 1, false, Set.of()));
    }

    @Test
    void crimsonRotatesAllThreeAttacksAndOnlyOpeningCountsAsUltimate() {
        int previous = CRIMSON_DOMAIN_CAST;
        for (int expected : new int[]{CRIMSON_REND, CRIMSON_CLEAVE, CRIMSON_WORLD_SLASH, CRIMSON_REND}) {
            var cast = SkillSelector.select(WAND_MODE, CRIMSON_SHRINE, 20, 1, false, false, s -> true,
                    i -> 0, ICE_READY, new SkillSelector.DomainContext(true, previous, false, false));
            assertEquals(new SkillSelector.Cast(CRIMSON_SHRINE, expected), cast);
            assertFalse(cast.ultimate());
            previous = expected;
        }
        var ready = new SkillSelector.DomainContext(false, 0, true, true);
        var shrine = SkillSelector.select(WAND_MODE, CRIMSON_SHRINE, 20, 1, false, true, s -> true, i -> 0, ICE_READY, ready);
        assertEquals(new SkillSelector.Cast(CRIMSON_SHRINE, CRIMSON_DOMAIN_CAST), shrine);
        assertTrue(shrine.ultimate());
        assertTrue(shrine.opensDomain());
    }

    @Test
    void horizonUsesPurpleAndRespectsTheUltimateSlotAndBlacklist() {
        var ready = new SkillSelector.DomainContext(false, 0, true, true);
        var opening = new SkillSelector.Cast(PURPLE, PURPLE_EVENT_HORIZON);
        assertTrue(opening.ultimate());
        assertTrue(opening.opensDomain());
        assertEquals(opening, SkillSelector.select(WAND_MODE, PURPLE, 20, 1, false, true, s -> true, i -> 0, ICE_READY, ready));
        assertEquals(PURPLE_SHOT, SkillSelector.select(WAND_MODE, PURPLE, 20, 1, false, false,
                s -> true, i -> 0, ICE_READY, ready).subAction());
        var horizonOff = new SkillSelector.DomainContext(false, 0, true, false);
        assertNull(SkillSelector.select(WAND_MODE, PURPLE, 20, 1, false, true, s -> false, i -> 0, ICE_READY, horizonOff));
        assertEquals(PURPLE_SHOT, pick(WAND_MODE, PURPLE, 20, 1, false, Set.of(PURPLE)).subAction());
    }

    @Test
    void horizonAloneStillCastsWithPurpleAndEverythingElseDisabled() {
        var ready = new SkillSelector.DomainContext(false, 0, true, true);
        var opening = new SkillSelector.Cast(PURPLE, PURPLE_EVENT_HORIZON);
        for (var mode : SkillSelector.Mode.values()) {
            assertEquals(opening, SkillSelector.select(mode, mode == WAND_MODE ? PURPLE : null, 20, 1, false, true,
                    s -> false, i -> 0, ICE_READY, ready), mode.name());
        }
        assertEquals(opening, SkillSelector.select(CHAOS, null, 20, 1, false, true,
                s -> s == PURPLE, size -> size - 1, ICE_READY, ready));
        assertEquals(opening, SkillSelector.select(ESCALATE, null, 150, 1, false, true,
                s -> s == PURPLE, size -> size - 1, ICE_READY, ready));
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
    void enumaIsABossUltimateOnceGodWandLetsEntitiesCastIt() {
        // The name stays valid in configs on older versions.
        assertTrue(SkillSelector.isCastableName("ENUMA_ELISH"));
        GodWandSkill enuma = SkillSelector.ENUMA_SKILL;
        assumeTrue(enuma != null, "This God Wand version has no entity cast for Ea");
        var cast = new SkillSelector.Cast(enuma, 0);
        assertTrue(cast.ultimate());
        assertFalse(cast.opensDomain());
        assertEquals(cast, pick(WAND_MODE, enuma, 20, 1, false, Set.of(enuma)));
        assertEquals(cast, pick(CHAOS, null, 20, 1, false, Set.of(enuma)));
        assertEquals(cast, pick(ESCALATE, null, 150, 1, false, Set.of(enuma)));
        assertNull(pick(ESCALATE, null, 60, 3, false, Set.of(enuma)));
        assertNull(SkillSelector.select(WAND_MODE, enuma, 150, 1, false, false, s -> true, i -> 0, ICE_READY, DOMAINS_DISABLED));
    }

    @Test
    void legacySingularitySettingDoesNotAllowCasting() {
        assertTrue(SkillSelector.isCastableName("SINGULARITY"));
        assertFalse(SkillSelector.isAllowed(SINGULARITY, Set.of("SINGULARITY"), Set.of(), skill -> true));
        assertNull(pick(WAND_MODE, SINGULARITY, 20, 1, false, Set.of(SINGULARITY)));
    }

    @Test
    void atCapacityAutomaticModesCanUseLighterSpellsAndFollowWandWaits() {
        assertNull(SkillSelector.select(WAND_MODE, SUPERNOVA, 150, 1, false, false, skill -> true, i -> 0, ICE_READY, DOMAINS_DISABLED));
        var fallback = SkillSelector.select(ESCALATE, null, 150, 1, false, false, skill -> skill == PURPLE, i -> 0, ICE_READY, DOMAINS_DISABLED);
        assertNotNull(fallback);
        assertFalse(fallback.ultimate());
        for (int seed = 0; seed < 50; seed++) {
            var cast = SkillSelector.select(CHAOS, null, 150, 1, false, false, skill -> true, new Random(seed)::nextInt, ICE_READY, DOMAINS_DISABLED);
            assertFalse(cast.ultimate());
        }
    }

    @Test
    void onlyOpeningIceDomainCountsAsAnUltimate() {
        assertTrue(new SkillSelector.Cast(ICE_DOMAIN, ICE_DOMAIN_CAST).ultimate());
        for (int action : Set.of(ICE_LANCE, ICE_AURA, ICE_SLASH)) {
            assertFalse(new SkillSelector.Cast(ICE_DOMAIN, action).ultimate());
        }
    }

    @Test
    void escalateUsesIceAbilitiesAppropriateToEachThreat() {
        assertEquals(Set.of(ICE_LANCE, ICE_AURA), variants(sample(ESCALATE, 20, 1, false), ICE_DOMAIN));
        assertEquals(Set.of(ICE_LANCE, ICE_AURA, ICE_SLASH), variants(sample(ESCALATE, 20, 3, false), ICE_DOMAIN));
        var all = Set.of(ICE_DOMAIN_CAST, ICE_LANCE, ICE_AURA, ICE_SLASH);
        assertEquals(all, variants(sample(ESCALATE, 150, 1, false), ICE_DOMAIN));
        assertEquals(all, variants(sample(ESCALATE, 20, 1, true), ICE_DOMAIN));
    }

    @Test
    void chaosAndBossEscalateKeepTheSmallAbilitiesWhenTheUltimateIsUnavailable() {
        for (var mode : Set.of(CHAOS, ESCALATE)) {
            assertEquals(Set.of(ICE_DOMAIN_CAST, ICE_LANCE, ICE_AURA, ICE_SLASH),
                    iceVariants(mode, true, false, true));
            assertEquals(Set.of(ICE_LANCE, ICE_AURA, ICE_SLASH), iceVariants(mode, false, false, true));
            assertEquals(Set.of(ICE_LANCE, ICE_AURA, ICE_SLASH), iceVariants(mode, true, false, false));
        }
    }

    @Test
    void followWandOpensOnceThenRotatesNearbyAbilitiesAndPrefersRangeOrCrowds() {
        assertEquals(ICE_DOMAIN_CAST, followIce(8, 1, true, false, ICE_DOMAIN_CAST, true));
        assertEquals(ICE_AURA, followIce(8, 1, true, true, ICE_DOMAIN_CAST, true));
        assertEquals(ICE_SLASH, followIce(8, 1, false, true, ICE_AURA, false));
        assertEquals(ICE_LANCE, followIce(8, 1, false, true, ICE_SLASH, false));
        assertEquals(ICE_AURA, followIce(8, 1, false, true, ICE_LANCE, false));
        assertEquals(ICE_SLASH, followIce(12, 1, false, false, ICE_DOMAIN_CAST, true));
        assertEquals(ICE_SLASH, followIce(22, 3, false, false, ICE_DOMAIN_CAST, true));
        assertEquals(ICE_LANCE, followIce(22, 1, true, false, ICE_DOMAIN_CAST, false));
    }

    @Test
    void activeDomainPrioritizesTheComboInAutomaticModesWhileRespectingTheBlacklist() {
        for (var mode : Set.of(CHAOS, ESCALATE)) {
            var ice = new SkillSelector.IceContext(64, true, ICE_DOMAIN_CAST, true);
            assertEquals(new SkillSelector.Cast(ICE_DOMAIN, ICE_AURA),
                    SkillSelector.select(mode, null, 20, 1, false, true, s -> true, i -> 0, ice, DOMAINS_DISABLED));
            assertEquals(STONE_CANNON,
                    SkillSelector.select(mode, null, 20, 1, false, true, s -> s == STONE_CANNON, i -> 0, ice, DOMAINS_DISABLED).skill());
        }
        assertFalse(SkillSelector.isAllowed(ICE_DOMAIN, Set.of(), Set.of("ICE_DOMAIN"), s -> true));
        assertTrue(SkillSelector.isAllowed(ICE_DOMAIN, Set.of("ICE_DOMAIN"), Set.of(), s -> true));
    }

    private static Set<Integer> iceVariants(SkillSelector.Mode mode, boolean ultimates, boolean active, boolean ready) {
        Random random = new Random(42);
        var ice = new SkillSelector.IceContext(64, active, ICE_DOMAIN_CAST, ready);
        return IntStream.range(0, 100).mapToObj(i -> SkillSelector.select(mode, null, 150, 1, false, ultimates,
                        s -> s == ICE_DOMAIN, random::nextInt, ice, DOMAINS_DISABLED))
                .map(SkillSelector.Cast::subAction).collect(Collectors.toSet());
    }

    private static int followIce(double range, int count, boolean ultimates, boolean active, int previous, boolean ready) {
        return SkillSelector.select(WAND_MODE, ICE_DOMAIN, 150, count, false, ultimates, s -> s == ICE_DOMAIN,
                i -> 0, new SkillSelector.IceContext(range * range, active, previous, ready), DOMAINS_DISABLED).subAction();
    }

    private static SkillSelector.Cast pick(SkillSelector.Mode mode, GodWandSkill wand, float health, int count,
                                           boolean revenge, Set<GodWandSkill> available) {
        return SkillSelector.select(mode, wand, health, count, revenge, true, available::contains, new Random(42)::nextInt, ICE_READY, DOMAINS_DISABLED);
    }

    private static Set<SkillSelector.Cast> sample(SkillSelector.Mode mode, float health, int count, boolean revenge) {
        Random random = new Random(42);
        return IntStream.range(0, 1_000)
                .mapToObj(i -> SkillSelector.select(mode, null, health, count, revenge, true, skill -> true, random::nextInt, ICE_READY, DOMAINS_DISABLED))
                .collect(Collectors.toSet());
    }

    private static Set<GodWandSkill> skills(Set<SkillSelector.Cast> casts) {
        return casts.stream().map(SkillSelector.Cast::skill).collect(Collectors.toSet());
    }

    private static Set<Integer> variants(Set<SkillSelector.Cast> casts, GodWandSkill skill) {
        return casts.stream().filter(cast -> cast.skill() == skill).map(SkillSelector.Cast::subAction).collect(Collectors.toSet());
    }
}
