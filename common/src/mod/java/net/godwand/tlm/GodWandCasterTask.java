package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.api.task.IRangedAttackTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.datafixers.util.Pair;
import net.godwand.api.CastOptions;
import net.godwand.api.GodWandApi;
import net.godwand.api.GodWandSkill;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class GodWandCasterTask implements IRangedAttackTask {
    private static final ResourceLocation UID = ResourceLocation.tryParse("godwand_tlm:god_wand_caster");
    private static final ResourceLocation WAND_ITEM = ResourceLocation.tryParse("godwand:god_wand");
    private static final String NEXT_CAST_TICK = "godwand_tlm:next_cast_tick";
    private static final int REVENGE_TICKS = 5 * 20;
    private static final int TARGET_REFRESH_TICKS = 10;
    private static final double CROWD_RADIUS = 8.0;

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public MenuProvider getTaskConfigGuiProvider(EntityMaid maid) {
        return new SimpleMenuProvider((id, inventory, player) -> new WandConfigMenu(id, inventory, maid.getId()),
                Component.translatable("gui.godwand_tlm.settings.title"));
    }

    MenuProvider getTargetRulesGuiProvider(EntityMaid maid) {
        return IRangedAttackTask.super.getTaskConfigGuiProvider(maid);
    }

    @Override
    public ItemStack getIcon() {
        return BuiltInRegistries.ITEM.get(WAND_ITEM).getDefaultInstance();
    }

    @Override
    public SoundEvent getAmbientSound(EntityMaid maid) {
        return null;
    }

    @Override
    public boolean isWeapon(EntityMaid maid, ItemStack stack) {
        return GodWandApi.isGodWand(stack);
    }

    @Override
    public List<Pair<String, Predicate<EntityMaid>>> getConditionDescription(EntityMaid maid) {
        return List.of(Pair.of("has_god_wand", GodWandCasterTask::holdsWand));
    }

    @Override
    public boolean enableLookAndRandomWalk(EntityMaid maid) {
        return !maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && !GodWandApi.isEntityCasting(maid);
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
        BehaviorControl<EntityMaid> combat = BehaviorBuilder.create(behavior ->
                behavior.point((level, caster, now) -> tickCombat(caster)));
        // Touhou Little Maid appends its work behaviors to this list.
        return new ArrayList<>(List.of(Pair.of(5, combat)));
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createRideBrainTasks(EntityMaid maid) {
        return createBrainTasks(maid);
    }

    private boolean tickCombat(EntityMaid maid) {
        var brain = maid.getBrain();
        LivingEntity target = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (GodWandApi.isEntityCasting(maid)) {
            if (target != null && target.isAlive()) {
                faceTarget(maid, target);
            }
            return true;
        }
        if (!holdsWand(maid)) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            return false;
        }

        if (maid.tickCount % TARGET_REFRESH_TICKS == 0) {
            target = findTarget(maid, target);
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
        if (target == null || !target.isAlive()) {
            return false;
        }
        faceTarget(maid, target);
        performRangedAttack(maid, target, 1.0F);
        return true;
    }

    private LivingEntity findTarget(EntityMaid maid, LivingEntity current) {
        LivingEntity attacker = recentOwnerAttacker(maid);
        if (validTarget(maid, attacker, attacker)) {
            return attacker;
        }
        if (validTarget(maid, current, attacker)) {
            return current;
        }
        for (LivingEntity candidate : maid.getBrain().getMemory(MemoryModuleType.NEAREST_LIVING_ENTITIES).orElse(List.of())) {
            if (validTarget(maid, candidate, attacker)) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    public void performRangedAttack(EntityMaid maid, LivingEntity target, float distanceFactor) {
        if (!(maid.level() instanceof ServerLevel level) || !holdsWand(maid)) {
            return;
        }
        long now = level.getGameTime();
        long nextCast = maid.getPersistentData().getLong(NEXT_CAST_TICK);
        if (!CastCooldown.ready(now, nextCast, GodWandApi.isEntityCasting(maid))) {
            return;
        }
        LivingEntity attacker = recentOwnerAttacker(maid);
        if (attacker != target && validTarget(maid, attacker, attacker)) {
            target = attacker;
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
            faceTarget(maid, target);
        }
        if (!validTarget(maid, target, attacker)) {
            return;
        }

        MaidConfig config = GodWandTlmMod.CONFIG;
        SkillSelector.Mode mode = config.selectionMode.get();
        GodWandSkill wandSkill = mode == SkillSelector.Mode.WAND_MODE ? GodWandApi.getSkill(maid.getMainHandItem()) : null;
        float maxHealth = target.getMaxHealth();
        boolean ownerRevenge = target == attacker;
        int nearbyHostiles = mode == SkillSelector.Mode.ESCALATE && !ownerRevenge && maxHealth < 60
                ? countHostiles(maid, target, level) : 0;
        var enabled = config.enabledSkills.get();
        var disabled = config.disabledSkills.get();
        SkillSelector.Cast cast = SkillSelector.select(mode, wandSkill, maxHealth, nearbyHostiles,
                ownerRevenge, skill -> SkillSelector.isAllowed(skill, enabled, disabled, GodWandApi::isSkillEnabled),
                maid.getRandom()::nextInt);
        if (cast == null) {
            return;
        }

        CastOptions options = CastOptions.of(config.chargeLevel.get(), config.allowTerrainDamage.get())
                .withSubAction(cast.subAction());
        if (GodWandApi.castAsEntity(maid, cast.skill(), target, options)) {
            long expiry = CastCooldown.afterCast(now, cast, config.normalCooldown.get(), config.ultimateCooldown.get());
            maid.getPersistentData().putLong(NEXT_CAST_TICK, expiry);
        }
    }

    private static int countHostiles(EntityMaid maid, LivingEntity target, ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(CROWD_RADIUS),
                candidate -> candidate instanceof Enemy && candidate.isAlive() && !maid.isAlliedTo(candidate)
                        && maid.canAttack(candidate) && candidate.distanceToSqr(target) <= CROWD_RADIUS * CROWD_RADIUS).size();
    }

    private static boolean validTarget(EntityMaid maid, LivingEntity target, LivingEntity attacker) {
        if (target == null || target == maid || !target.isAlive() || target.level() != maid.level()
                || (!(target instanceof Enemy) && target != attacker) || maid.isAlliedTo(target)
                || target.getUUID().equals(maid.getOwnerUUID())) {
            return false;
        }
        float range = maid.searchRadius();
        return maid.distanceToSqr(target) <= range * range && maid.isWithinRestriction(target.blockPosition())
                && maid.canAttack(target) && maid.hasLineOfSight(target);
    }

    private static LivingEntity recentOwnerAttacker(EntityMaid maid) {
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != maid.level()) {
            return null;
        }
        int age = owner.tickCount - owner.getLastHurtByMobTimestamp();
        return age >= 0 && age < REVENGE_TICKS ? owner.getLastHurtByMob() : null;
    }

    private static void faceTarget(EntityMaid maid, LivingEntity target) {
        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private static boolean holdsWand(EntityMaid maid) {
        return GodWandApi.isGodWand(maid.getMainHandItem());
    }
}
