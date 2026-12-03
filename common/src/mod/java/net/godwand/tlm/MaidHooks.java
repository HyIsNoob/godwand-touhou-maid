package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAttackEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.godwand.api.GodWandApi;
import net.godwand.api.GodWandSkill;
import net.godwand.config.GodWandConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.UUID;

public final class MaidHooks {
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

    public static boolean isChanneling(EntityMaid maid) {
        return maid.level() instanceof ServerLevel && maid.getTask() instanceof GodWandCasterTask
                && GodWandApi.isEntityCasting(maid);
    }

    public static LivingEntity fugaTarget(EntityMaid maid) {
        return maid.getTask() instanceof GodWandCasterTask
                ? maid.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : null;
    }

    static void protectChannelingMaid(MaidAttackEvent event) {
        if (ChannelingProtection.blocksDamage(isChanneling(event.getMaid()),
                event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))) {
            event.setCanceled(true);
        }
    }

    private static boolean allowsDamage(MaidConfig config, Entity target, Entity caster) {
        if (target == null || !(caster instanceof EntityMaid maid)) {
            return true;
        }
        if (target instanceof Player player) {
            // Vanilla sees the maid as the attacker and doesn't apply her owner's PvP rules.
            return maid.level() instanceof ServerLevel level && level.getServer().isPvpAllowed()
                    && GodWandConfig.SERVER.pvp && maid.getOwner() instanceof ServerPlayer owner
                    && !player.getUUID().equals(owner.getUUID())
                    && !owner.isAlliedTo(player) && !maid.isAlliedTo(player) && owner.canHarmPlayer(player);
        }
        if (!config.protectOwnerAndAllies.get()) {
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
