package net.godwand.tlm;

import net.godwand.api.GodWandSkill;

import java.util.ArrayList;
import java.util.List;

import static net.godwand.api.GodWandSkill.*;

record WandSettings(SkillSelector.Mode mode, boolean terrainDamage, int blacklist) {
    static final List<GodWandSkill> SKILLS = List.of(ATOMIC, BLOCK_DOMINION, EARTH_DRILL, FUGA, PURPLE,
            SILENT_GATE, SINGULARITY, STONE_CANNON, SUPERNOVA, SWORD_RAIN);
    static final int ALL_SKILLS = (1 << SKILLS.size()) - 1;
    static final int MODE_BUTTON = 0;
    static final int TERRAIN_BUTTON = 1;
    static final int FIRST_SKILL_BUTTON = 2;
    static final int SAVE_BUTTON = FIRST_SKILL_BUTTON + SKILLS.size();
    static final int TARGETS_BUTTON = SAVE_BUTTON + 1;
    static final int EDITABLE = 1 << 13;
    static final int DIRTY = 1 << 14;

    private static final SkillSelector.Mode[] MODES = SkillSelector.Mode.values();

    static WandSettings from(SkillSelector.Mode mode, boolean terrainDamage, List<? extends String> disabled) {
        int blacklist = 0;
        for (int i = 0; i < SKILLS.size(); i++) {
            if (disabled.contains(SKILLS.get(i).name())) {
                blacklist |= 1 << i;
            }
        }
        return new WandSettings(mode, terrainDamage, blacklist);
    }

    boolean isBlocked(int index) {
        return (blacklist & (1 << index)) != 0;
    }

    List<String> disabledSkills() {
        List<String> disabled = new ArrayList<>();
        for (int i = 0; i < SKILLS.size(); i++) {
            if (isBlocked(i)) {
                disabled.add(SKILLS.get(i).name());
            }
        }
        return disabled;
    }

    WandSettings edit(int button) {
        if (button == MODE_BUTTON) {
            return new WandSettings(MODES[(mode.ordinal() + 1) % MODES.length], terrainDamage, blacklist);
        }
        if (button == TERRAIN_BUTTON) {
            return new WandSettings(mode, !terrainDamage, blacklist);
        }
        if (button >= FIRST_SKILL_BUTTON && button < SAVE_BUTTON) {
            return new WandSettings(mode, terrainDamage, blacklist ^ (1 << (button - FIRST_SKILL_BUTTON)));
        }
        return null;
    }

    // Forge 1.20.1 sends menu data as a signed short. Leave two bits for menu flags.
    int encode() {
        return (blacklist << 3) | (terrainDamage ? 4 : 0) | mode.ordinal();
    }

    static WandSettings decode(int data) {
        int mode = data & 3;
        return new WandSettings(mode < MODES.length ? MODES[mode] : SkillSelector.Mode.ESCALATE,
                (data & 4) != 0, (data >>> 3) & ALL_SKILLS);
    }
}
