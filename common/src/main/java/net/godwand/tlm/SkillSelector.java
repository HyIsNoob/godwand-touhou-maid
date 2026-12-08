package net.godwand.tlm;

import net.godwand.api.GodWandSkill;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

import static net.godwand.api.CastOptions.*;
import static net.godwand.api.GodWandSkill.*;

final class SkillSelector {
    enum Mode { WAND_MODE, ESCALATE, CHAOS }

    record Cast(GodWandSkill skill, int subAction) {
        boolean ultimate() {
            return isUltimateSkill(skill) || skill == PURPLE && subAction == PURPLE_NUKE;
        }
    }

    private enum Threat {
        ORDINARY(List.of(STONE_CANNON, BLOCK_DOMINION, PURPLE, EARTH_DRILL),
                List.of(PURPLE_RED, PURPLE_SHOT, PURPLE_BLUE)),
        TOUGH(List.of(EARTH_DRILL, SILENT_GATE, SWORD_RAIN, FUGA, PURPLE), List.of(PURPLE_SMALL, PURPLE_NUKE)),
        BOSS(List.of(ATOMIC, SUPERNOVA, SWORD_RAIN, SILENT_GATE, FUGA, PURPLE), List.of(PURPLE_NUKE));

        private final List<GodWandSkill> skills;
        private final List<Integer> purpleActions;

        Threat(List<GodWandSkill> skills, List<Integer> purpleActions) {
            this.skills = skills;
            this.purpleActions = purpleActions;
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
        // Keep old allowlists and blacklists readable after removing Singularity from maid combat.
        return candidate instanceof String name && (SINGULARITY.name().equals(name)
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
                       boolean ultimatesAllowed, Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
        Predicate<GodWandSkill> available = ultimatesAllowed ? enabled : skill -> enabled.test(skill) && !isUltimateSkill(skill);
        return switch (mode) {
            case WAND_MODE -> selectWandSkill(wandSkill, available);
            case CHAOS -> pick(CASTABLE, ALL_PURPLE_ACTIONS, ultimatesAllowed, available, randomIndex);
            case ESCALATE -> escalate(maxHealth, nearbyHostiles, ownerRevenge, ultimatesAllowed, available, randomIndex);
        };
    }

    private static Cast selectWandSkill(GodWandSkill skill, Predicate<GodWandSkill> enabled) {
        if (skill == SPATIAL_PATH) {
            skill = enabled.test(BLOCK_DOMINION) ? BLOCK_DOMINION : STONE_CANNON;
        }
        return isMaidSkill(skill) && enabled.test(skill) ? new Cast(skill, 0) : null;
    }

    private static Cast escalate(float maxHealth, int nearbyHostiles, boolean ownerRevenge,
                                 boolean ultimatesAllowed, Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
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
            Cast cast = pick(candidate.skills, candidate.purpleActions, ultimatesAllowed, enabled, randomIndex);
            if (cast != null) {
                return cast;
            }
        }
        return null;
    }

    private static Cast pick(List<GodWandSkill> pool, List<Integer> purpleActions, boolean ultimatesAllowed,
                             Predicate<GodWandSkill> enabled, IntUnaryOperator randomIndex) {
        List<Integer> purple = ultimatesAllowed ? purpleActions : purpleActions.stream()
                .filter(action -> action != PURPLE_NUKE).toList();
        List<GodWandSkill> available = pool.stream().filter(enabled)
                .filter(skill -> skill != PURPLE || !purple.isEmpty()).toList();
        if (available.isEmpty()) {
            return null;
        }
        GodWandSkill skill = available.get(randomIndex.applyAsInt(available.size()));
        int subAction = switch (skill) {
            case PURPLE -> purple.get(randomIndex.applyAsInt(purple.size()));
            case BLOCK_DOMINION -> DOMINION_ACTIONS.get(randomIndex.applyAsInt(DOMINION_ACTIONS.size()));
            default -> 0;
        };
        return new Cast(skill, subAction);
    }
}
