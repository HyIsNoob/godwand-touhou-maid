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
    static final GodWandSkill ICE_SKILL = Arrays.stream(GodWandSkill.values())
            .filter(skill -> ICE_DOMAIN_NAME.equals(skill.name()) && skill.supportsEntityCast())
            .findFirst().orElse(null);

    record Cast(GodWandSkill skill, int subAction) {
        boolean opensIceDomain() {
            return skill == ICE_SKILL && subAction == ICE_DOMAIN_CAST;
        }

        boolean ultimate() {
            return isUltimateSkill(skill) || skill == PURPLE && subAction == PURPLE_NUKE || opensIceDomain();
        }
    }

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

    private enum Threat {
        ORDINARY(List.of(STONE_CANNON, BLOCK_DOMINION, PURPLE, EARTH_DRILL),
                List.of(PURPLE_RED, PURPLE_SHOT, PURPLE_BLUE), List.of(ICE_LANCE, ICE_AURA)),
        TOUGH(List.of(EARTH_DRILL, SILENT_GATE, SWORD_RAIN, FUGA, PURPLE), List.of(PURPLE_SMALL, PURPLE_NUKE), ICE_ABILITIES),
        BOSS(List.of(ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA, PURPLE), List.of(PURPLE_NUKE), ALL_ICE_ACTIONS);

        private final List<GodWandSkill> skills;
        private final List<Integer> purpleActions;
        private final List<Integer> iceActions;

        Threat(List<GodWandSkill> skills, List<Integer> purpleActions, List<Integer> iceActions) {
            this.skills = Stream.concat(skills.stream(), Stream.ofNullable(ICE_SKILL)).toList();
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

    private static boolean isUltimateSkill(GodWandSkill skill) {
        return switch (skill) {
            case ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA -> true;
            default -> false;
        };
    }

    static boolean isCastableName(Object candidate) {
        // Keep lists readable when switching God Wand versions and preserve older Singularity entries.
        return candidate instanceof String name && (SINGULARITY.name().equals(name) || ICE_DOMAIN_NAME.equals(name)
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
                       boolean ultimatesAllowed, Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex, IceContext ice) {
        Predicate<GodWandSkill> available = ultimatesAllowed ? enabled : skill -> enabled.test(skill) && !isUltimateSkill(skill);
        boolean iceAllowed = ICE_SKILL != null && available.test(ICE_SKILL);
        boolean openIce = ice.canOpen(ultimatesAllowed);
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
            case CHAOS -> pick(CASTABLE, ALL_PURPLE_ACTIONS, ALL_ICE_ACTIONS, ultimatesAllowed, openIce, ice, available, randomIndex);
            case ESCALATE -> escalate(maxHealth, nearbyHostiles, ownerRevenge, ultimatesAllowed, openIce, ice, available, randomIndex);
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
        int next = (priority.indexOf(ice.previousAction()) + 1) % priority.size();
        return new Cast(ICE_SKILL, priority.get(next));
    }

    private static Cast selectWandSkill(GodWandSkill skill, Predicate<GodWandSkill> enabled) {
        if (skill == SPATIAL_PATH) {
            skill = enabled.test(BLOCK_DOMINION) ? BLOCK_DOMINION : STONE_CANNON;
        }
        return isMaidSkill(skill) && enabled.test(skill) ? new Cast(skill, 0) : null;
    }

    private static Cast escalate(float maxHealth, int nearbyHostiles, boolean ownerRevenge,
                                 boolean ultimatesAllowed, boolean openIce, IceContext ice,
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
                    ultimatesAllowed, openIce, ice, enabled, randomIndex);
            if (cast != null) {
                return cast;
            }
        }
        return null;
    }

    private static Cast pick(List<GodWandSkill> pool, List<Integer> purpleActions, List<Integer> iceActions,
                             boolean ultimatesAllowed, boolean openIce, IceContext ice,
                             Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
        List<Integer> purple = ultimatesAllowed ? purpleActions : purpleActions.stream()
                .filter(action -> action != PURPLE_NUKE).toList();
        List<GodWandSkill> available = pool.stream().filter(enabled)
                .filter(skill -> skill != PURPLE || !purple.isEmpty()).toList();
        if (available.isEmpty()) {
            return null;
        }
        GodWandSkill skill = available.get(randomIndex.applyAsInt(available.size()));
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
