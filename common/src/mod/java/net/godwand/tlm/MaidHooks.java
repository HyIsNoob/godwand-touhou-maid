package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.godwand.api.GodWandApi;
import net.godwand.api.GodWandSkill;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.Villager;

import java.util.Locale;
import java.util.UUID;

final class MaidHooks {
    private MaidHooks() {}

    static void register(MaidConfig config) {
        GodWandApi.registerDamageFilter((target, caster) -> allowsDamage(config, target, caster));
        GodWandApi.registerCastListener((level, caster, skill, position) -> {
            if (caster instanceof EntityMaid maid && maid.getTask() instanceof GodWandCasterTask
                    && config.enableChatBubbles.get() && hasBubble(skill)) {
                maid.getChatBubbleManager().addTextChatBubble("chatbubble.godwand_tlm." + skill.name().toLowerCase(Locale.ROOT));
            }
        });
    }

    private static boolean allowsDamage(MaidConfig config, Entity target, Entity caster) {
        if (target == null || !(caster instanceof EntityMaid maid) || !config.protectOwnerAndAllies.get()) {
            return true;
        }
        UUID targetOwner = target instanceof OwnableEntity pet ? pet.getOwnerUUID() : null;
        return MaidDamageFilter.allows(true, config.protectVillagers.get(), config.protectOtherTamedPets.get(),
                maid.getOwnerUUID(), target.getUUID(), targetOwner, target instanceof Villager);
    }

    private static boolean hasBubble(GodWandSkill skill) {
        return switch (skill) {
            case ATOMIC, SWORD_RAIN, SILENT_GATE, SUPERNOVA, PURPLE, FUGA, EARTH_DRILL -> true;
            default -> false;
        };
    }
}
