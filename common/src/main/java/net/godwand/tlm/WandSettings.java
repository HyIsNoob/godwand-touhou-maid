package net.godwand.tlm;

import net.godwand.api.GodWandSkill;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static net.godwand.api.GodWandSkill.*;

record WandSettings(SkillSelector.Mode mode, boolean terrainDamage, int blacklist, boolean pvpRetaliation) {
    static final List<String> SKILLS = Stream.concat(Stream.concat(
            Stream.of(ATOMIC, BLOCK_DOMINION, EARTH_DRILL, FUGA, PURPLE, SILENT_GATE, STONE_CANNON, SUPERNOVA, SWORD_RAIN),
            Stream.of(SkillSelector.ICE_SKILL, SkillSelector.CRIMSON_SKILL, SkillSelector.ENUMA_SKILL).filter(skill -> skill != null))
            .map(GodWandSkill::name), SkillSelector.CRIMSON_SKILL == null ? Stream.empty()
                    : Stream.of(SkillSelector.EVENT_HORIZON_NAME)).toList();
    static final int ALL_SKILLS = (1 << SKILLS.size()) - 1;
    static final int MODE_BUTTON = 0;
    static final int TERRAIN_BUTTON = 1;
    static final int FIRST_SKILL_BUTTON = 2;
    static final int SAVE_BUTTON = FIRST_SKILL_BUTTON + SKILLS.size();
    static final int TARGETS_BUTTON = SAVE_BUTTON + 1;
    static final int RETALIATION_BUTTON = TARGETS_BUTTON + 1;
    static final int SYNC_PENDING = -1;
    static final int EDITABLE = 1 << 13;
    static final int DIRTY = 1 << 14;
    private static final int PVP_RETALIATION = 1 << 15;

    private static final SkillSelector.Mode[] MODES = SkillSelector.Mode.values();

    static WandSettings from(SkillSelector.Mode mode, boolean terrainDamage, List<? extends String> disabled,
                             boolean pvpRetaliation) {
        int blacklist = 0;
        for (int i = 0; i < SKILLS.size(); i++) {
            if (disabled.contains(SKILLS.get(i))) {
                blacklist |= 1 << i;
            }
        }
        return new WandSettings(mode, terrainDamage, blacklist, pvpRetaliation);
    }

    boolean isBlocked(int index) {
        return (blacklist & (1 << index)) != 0;
    }

    List<String> disabledSkills() {
        List<String> disabled = new ArrayList<>();
        for (int i = 0; i < SKILLS.size(); i++) {
            if (isBlocked(i)) {
                disabled.add(SKILLS.get(i));
            }
        }
        return disabled;
    }

    WandSettings edit(int button) {
        if (button == MODE_BUTTON) {
            return new WandSettings(MODES[(mode.ordinal() + 1) % MODES.length], terrainDamage, blacklist, pvpRetaliation);
        }
        if (button == TERRAIN_BUTTON) {
            return new WandSettings(mode, !terrainDamage, blacklist, pvpRetaliation);
        }
        if (button >= FIRST_SKILL_BUTTON && button < SAVE_BUTTON) {
            return new WandSettings(mode, terrainDamage, blacklist ^ (1 << (button - FIRST_SKILL_BUTTON)), pvpRetaliation);
        }
        if (button == RETALIATION_BUTTON) {
            return new WandSettings(mode, terrainDamage, blacklist, !pvpRetaliation);
        }
        return null;
    }

    // The blacklist travels in a separate DataSlot because Forge sends signed shorts.
    int encode() {
        return (pvpRetaliation ? PVP_RETALIATION : 0) | (terrainDamage ? 4 : 0) | mode.ordinal();
    }

    static WandSettings decode(int data, int blacklist) {
        int mode = data & 3;
        return new WandSettings(mode < MODES.length ? MODES[mode] : SkillSelector.Mode.ESCALATE,
                (data & 4) != 0, blacklist & ALL_SKILLS, (data & PVP_RETALIATION) != 0);
    }
}
