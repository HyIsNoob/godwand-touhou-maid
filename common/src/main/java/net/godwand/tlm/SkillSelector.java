package net.godwand.tlm;

import net.godwand.api.GodWandSkill;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static net.godwand.api.CastOptions.*;
import static net.godwand.api.GodWandSkill.*;

final class SkillSelector {
    enum Mode { WAND_MODE, ESCALATE, CHAOS }

    private static final String ICE_DOMAIN_NAME = "ICE_DOMAIN";
    private static final String CRIMSON_SHRINE_NAME = "CRIMSON_SHRINE";
    private static final String ENUMA_ELISH_NAME = "ENUMA_ELISH";
    static final String EVENT_HORIZON_NAME = "EVENT_HORIZON";
    static final GodWandSkill ICE_SKILL = entitySkill(ICE_DOMAIN_NAME);
    // Crimson became entity-castable in the same API revision as Event Horizon.
    static final GodWandSkill CRIMSON_SKILL = entitySkill(CRIMSON_SHRINE_NAME);
    // Null until the installed God Wand lets entities cast Ea.
    static final GodWandSkill ENUMA_SKILL = entitySkill(ENUMA_ELISH_NAME);

    record Cast(GodWandSkill skill, int subAction) {
        boolean opensIceDomain() {
            return skill == ICE_SKILL && subAction == ICE_DOMAIN_CAST;
        }

        boolean opensCrimsonShrine() {
            return skill != null && skill == CRIMSON_SKILL && subAction == CRIMSON_DOMAIN_CAST;
        }

        boolean opensEventHorizon() {
            return skill == PURPLE && subAction == PURPLE_EVENT_HORIZON;
        }

        boolean opensDomain() {
            return opensIceDomain() || opensCrimsonShrine() || opensEventHorizon();
        }

        boolean ultimate() {
            return opensDomain() || isUltimateSkill(skill) || skill == PURPLE && subAction == PURPLE_NUKE;
        }
    }

    record DomainContext(boolean crimsonActive, int previousCrimsonAction, boolean crimsonReady, boolean horizonReady) {}

    record IceContext(double distanceSquared, boolean active, int previousAction, boolean domainOffCooldown) {
        boolean closeEnoughForAura() {
            return distanceSquared <= 8 * 8;
        }

        boolean canOpen(boolean ultimatesAllowed) {
            return ultimatesAllowed && !active && domainOffCooldown;
        }
    }

    private static final List<Integer> ICE_ABILITIES = List.of(ICE_LANCE, ICE_AURA, ICE_SLASH);
    private static final List<Integer> ALL_ICE_ACTIONS = List.of(ICE_DOMAIN_CAST, ICE_LANCE, ICE_AURA, ICE_SLASH);
    private static final List<Integer> CRIMSON_ATTACKS = List.of(CRIMSON_REND, CRIMSON_CLEAVE, CRIMSON_WORLD_SLASH);

    private enum Threat {
        ORDINARY(List.of(STONE_CANNON, BLOCK_DOMINION, PURPLE, EARTH_DRILL),
                List.of(PURPLE_RED, PURPLE_SHOT, PURPLE_BLUE), List.of(ICE_LANCE, ICE_AURA)),
        TOUGH(List.of(EARTH_DRILL, SILENT_GATE, SWORD_RAIN, FUGA, PURPLE), List.of(PURPLE_SMALL, PURPLE_NUKE), ICE_ABILITIES),
        BOSS(Stream.of(ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA, PURPLE, ENUMA_SKILL).filter(s -> s != null).toList(),
                List.of(PURPLE_NUKE), ALL_ICE_ACTIONS);

        private final List<GodWandSkill> skills;
        private final List<Integer> purpleActions;
        private final List<Integer> iceActions;

        Threat(List<GodWandSkill> skills, List<Integer> purpleActions, List<Integer> iceActions) {
            this.skills = Stream.concat(skills.stream(), Stream.of(ICE_SKILL, CRIMSON_SKILL).filter(s -> s != null)).toList();
            this.purpleActions = purpleActions;
            this.iceActions = iceActions;
        }
    }

    private static final List<Threat> ESCALATION = List.of(Threat.ORDINARY, Threat.TOUGH, Threat.BOSS);
    private static final List<GodWandSkill> CASTABLE = Arrays.stream(GodWandSkill.values())
            .filter(SkillSelector::isMaidSkill).toList();
    private static final List<Integer> ALL_PURPLE_ACTIONS = List.of(PURPLE_SHOT, PURPLE_RED, PURPLE_NUKE, PURPLE_SMALL, PURPLE_BLUE);
    private static final List<Integer> DOMINION_ACTIONS = List.of(DOMINION_VOLLEY, DOMINION_SINGLE);

    private SkillSelector() {}

    private static GodWandSkill entitySkill(String name) {
        return Arrays.stream(GodWandSkill.values()).filter(skill -> name.equals(skill.name()) && skill.supportsEntityCast())
                .findFirst().orElse(null);
    }

    private static boolean isUltimateSkill(GodWandSkill skill) {
        return switch (skill) {
            case ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA -> true;
            default -> skill == ENUMA_SKILL;
        };
    }

    static boolean isCastableName(Object candidate) {
        // Keep lists readable when switching God Wand versions and preserve older Singularity entries.
        return candidate instanceof String name && (SINGULARITY.name().equals(name) || ICE_DOMAIN_NAME.equals(name)
                || CRIMSON_SHRINE_NAME.equals(name) || EVENT_HORIZON_NAME.equals(name) || ENUMA_ELISH_NAME.equals(name)
                || CASTABLE.stream().anyMatch(skill -> skill.name().equals(name)));
    }

    static boolean isAllowed(GodWandSkill skill, Collection<? extends String> enabled,
                             Collection<? extends String> disabled, Predicate<GodWandSkill> godWandEnabled) {
        return isMaidSkill(skill) && (enabled.isEmpty() || enabled.contains(skill.name()))
                && !disabled.contains(skill.name()) && godWandEnabled.test(skill);
    }

    private static boolean isMaidSkill(GodWandSkill skill) {
        return skill != null && skill != SINGULARITY && skill.supportsEntityCast();
    }

    static Cast select(Mode mode, GodWandSkill wandSkill, float maxHealth, int nearbyHostiles, boolean ownerRevenge,
                       boolean ultimatesAllowed, Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex,
                       IceContext ice, DomainContext domains) {
        Predicate<GodWandSkill> available = ultimatesAllowed ? enabled : skill -> enabled.test(skill) && !isUltimateSkill(skill);
        boolean iceAllowed = ICE_SKILL != null && available.test(ICE_SKILL);
        boolean openIce = ice.canOpen(ultimatesAllowed);
        boolean openCrimson = ultimatesAllowed && domains.crimsonReady() && !domains.crimsonActive();
        boolean openHorizon = ultimatesAllowed && domains.horizonReady() && CRIMSON_SKILL != null;
        if (CRIMSON_SKILL != null && (mode == Mode.WAND_MODE ? wandSkill == CRIMSON_SKILL : domains.crimsonActive())
                && available.test(CRIMSON_SKILL)) {
            return new Cast(CRIMSON_SKILL, openCrimson ? CRIMSON_DOMAIN_CAST
                    : nextAction(CRIMSON_ATTACKS, domains.previousCrimsonAction()));
        }
        // Event Horizon has its own toggle (checked in horizonReady), so it does not need Purple enabled.
        if (mode == Mode.WAND_MODE && wandSkill == PURPLE && openHorizon) {
            return new Cast(PURPLE, PURPLE_EVENT_HORIZON);
        }
        if (mode == Mode.WAND_MODE && ICE_SKILL != null && wandSkill == ICE_SKILL) {
            if (!iceAllowed) {
                return null;
            }
            return openIce ? new Cast(ICE_SKILL, ICE_DOMAIN_CAST) : iceFollowUp(nearbyHostiles, ice);
        }
        if (mode != Mode.WAND_MODE && ice.active() && iceAllowed) {
            return iceFollowUp(nearbyHostiles, ice);
        }
        return switch (mode) {
            case WAND_MODE -> selectWandSkill(wandSkill, available);
            case CHAOS -> pick(CASTABLE, ALL_PURPLE_ACTIONS, ALL_ICE_ACTIONS, ultimatesAllowed, openIce,
                    openCrimson, openHorizon, ice, available, randomIndex);
            case ESCALATE -> escalate(maxHealth, nearbyHostiles, ownerRevenge, ultimatesAllowed, openIce,
                    openCrimson, openHorizon, ice, available, randomIndex);
        };
    }

    private static Cast iceFollowUp(int nearbyHostiles, IceContext ice) {
        List<Integer> priority;
        if (ice.closeEnoughForAura()) {
            priority = List.of(ICE_AURA, ICE_SLASH, ICE_LANCE);
        } else if (nearbyHostiles >= 3 || ice.distanceSquared() <= 16 * 16) {
            priority = List.of(ICE_SLASH, ICE_LANCE);
        } else {
            priority = List.of(ICE_LANCE, ICE_SLASH);
        }
        return new Cast(ICE_SKILL, nextAction(priority, ice.previousAction()));
    }

    private static int nextAction(List<Integer> actions, int previous) {
        return actions.get((actions.indexOf(previous) + 1) % actions.size());
    }

    private static Cast selectWandSkill(GodWandSkill skill, Predicate<GodWandSkill> enabled) {
        // Skills entities cannot cast (Spatial Path, Ki) fall back so the maid still fights.
        if (skill != null && !skill.supportsEntityCast()) {
            skill = enabled.test(BLOCK_DOMINION) ? BLOCK_DOMINION : STONE_CANNON;
        }
        return isMaidSkill(skill) && enabled.test(skill) ? new Cast(skill, 0) : null;
    }

    private static Cast escalate(float maxHealth, int nearbyHostiles, boolean ownerRevenge,
                                 boolean ultimatesAllowed, boolean openIce, boolean openCrimson, boolean openHorizon, IceContext ice,
                                 Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
        Threat threat;
        if (ownerRevenge || maxHealth >= 150) {
            threat = Threat.BOSS;
        } else if (nearbyHostiles >= 3 || maxHealth >= 60) {
            threat = Threat.TOUGH;
        } else {
            threat = Threat.ORDINARY;
        }
        for (int tier = threat.ordinal(); tier >= 0; tier--) {
            Threat candidate = ESCALATION.get(tier);
            Cast cast = pick(candidate.skills, candidate.purpleActions, candidate.iceActions,
                    ultimatesAllowed, openIce, openCrimson && candidate == Threat.BOSS,
                    openHorizon && candidate == Threat.BOSS, ice, enabled, randomIndex);
            if (cast != null) {
                return cast;
            }
        }
        // Horizon is boss-tier, but if it is the only thing left enabled the maid should still open it.
        return openHorizon ? new Cast(PURPLE, PURPLE_EVENT_HORIZON) : null;
    }

    private static Cast pick(List<GodWandSkill> pool, List<Integer> purpleActions, List<Integer> iceActions,
                             boolean ultimatesAllowed, boolean openIce, boolean openCrimson, boolean openHorizon, IceContext ice,
                             Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
        List<Integer> purple = !enabled.test(PURPLE) ? List.of() : ultimatesAllowed ? purpleActions : purpleActions.stream()
                .filter(action -> action != PURPLE_NUKE).toList();
        if (openHorizon) {
            purple = Stream.concat(purple.stream(), Stream.of(PURPLE_EVENT_HORIZON)).toList();
        }
        boolean purpleAvailable = !purple.isEmpty();
        List<GodWandSkill> available = pool.stream()
                .filter(skill -> skill == PURPLE ? purpleAvailable : enabled.test(skill)).toList();
        if (available.isEmpty()) {
            return null;
        }
        GodWandSkill skill = available.get(randomIndex.applyAsInt(available.size()));
        if (skill == CRIMSON_SKILL) {
            int action = randomIndex.applyAsInt(CRIMSON_ATTACKS.size() + (openCrimson ? 1 : 0));
            return new Cast(skill, action == CRIMSON_ATTACKS.size() ? CRIMSON_DOMAIN_CAST : CRIMSON_ATTACKS.get(action));
        }
        if (skill == ICE_SKILL) {
            List<Integer> actions = iceActions.stream()
                    .filter(action -> action != ICE_DOMAIN_CAST || openIce)
                    .filter(action -> action != ICE_AURA || ice.closeEnoughForAura()).toList();
            return new Cast(skill, actions.get(randomIndex.applyAsInt(actions.size())));
        }
        int subAction = switch (skill) {
            case PURPLE -> purple.get(randomIndex.applyAsInt(purple.size()));
            case BLOCK_DOMINION -> DOMINION_ACTIONS.get(randomIndex.applyAsInt(DOMINION_ACTIONS.size()));
            default -> 0;
        };
        return new Cast(skill, subAction);
    }
}
