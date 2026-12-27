package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.api.task.IRangedAttackTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.init.InitSounds;
import com.github.tartaricacid.touhoulittlemaid.util.SoundUtil;
import com.mojang.datafixers.util.Pair;
import net.godwand.api.CastOptions;
import net.godwand.api.GodWandApi;
import net.godwand.api.GodWandSkill;
import net.godwand.config.GodWandConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.declarative.BehaviorBuilder;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

final class GodWandCasterTask implements IRangedAttackTask {
    private static final ResourceLocation UID = ResourceLocation.tryParse("godwand_tlm:god_wand_caster");
    private static final ResourceLocation WAND_ITEM = ResourceLocation.tryParse("godwand:god_wand");
    private static final String NEXT_CAST_TICK = "godwand_tlm:next_cast_tick";
    private static final String NEXT_ICE_DOMAIN_TICK = "godwand_tlm:next_ice_domain_tick";
    private static final String LAST_ICE_ACTION = "godwand_tlm:last_ice_action";
    private static final String NEXT_DOMAIN_TICK = "godwand_tlm:next_companion_domain_tick";
    private static final String LAST_CRIMSON_ACTION = "godwand_tlm:last_crimson_action";
    private static final String COOLDOWN_AFTER_CHANNEL = "godwand_tlm:cooldown_after_channel";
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
        if (maid.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            return SoundUtil.attackSound(maid, InitSounds.MAID_RANGE_ATTACK.get(), 0.5F);
        }
        return SoundUtil.environmentSound(maid, InitSounds.MAID_IDLE.get(), 0.5F);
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
            holdPosition(maid, target);
            var castData = maid.getPersistentData();
            if (castData.getBoolean(COOLDOWN_AFTER_CHANNEL)) {
                castData.putLong(NEXT_CAST_TICK, maid.level().getGameTime() + GodWandTlmMod.CONFIG.ultimateCooldown.get());
            }
            return true;
        }
        if (!holdsWand(maid)) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            return false;
        }

        if (SkillSelector.CRIMSON_SKILL != null && maid.level() instanceof ServerLevel level
                && GodWandApi.hasActiveEventHorizon(maid) && horizonAllowed(maid, GodWandTlmMod.CONFIG)) {
            LivingEntity attacker = recentOwnerAttacker(maid);
            for (LivingEntity trapped : GodWandApi.getEventHorizonTargets(maid)) {
                if (validEnemy(maid, trapped, attacker)) {
                    if (level.getGameTime() >= maid.getPersistentData().getLong(NEXT_CAST_TICK)) {
                        launch(maid, trapped, level, GodWandTlmMod.CONFIG,
                                new SkillSelector.Cast(GodWandSkill.PURPLE, CastOptions.PURPLE_SHOT));
                    }
                    return true;
                }
            }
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
        var castData = maid.getPersistentData();
        long nextCast = castData.getLong(NEXT_CAST_TICK);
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
        var enabled = config.enabledSkills.get();
        var disabled = config.disabledSkills.get();
        GodWandSkill iceSkill = SkillSelector.ICE_SKILL;
        boolean considersIce = (mode != SkillSelector.Mode.WAND_MODE || wandSkill == iceSkill)
                && SkillSelector.isAllowed(iceSkill, enabled, disabled, GodWandApi::isSkillEnabled);
        boolean activeIce = considersIce && GodWandApi.hasActiveIceDomain(maid);
        boolean countForEscalation = mode == SkillSelector.Mode.ESCALATE && !ownerRevenge && maxHealth < 60;
        int nearbyHostiles = countForEscalation || activeIce || considersIce && mode == SkillSelector.Mode.WAND_MODE
                ? countHostiles(maid, target, level) : 0;
        var ice = new SkillSelector.IceContext(maid.distanceToSqr(target), activeIce,
                castData.getInt(LAST_ICE_ACTION), now >= castData.getLong(NEXT_ICE_DOMAIN_TICK));
        boolean newDomains = SkillSelector.CRIMSON_SKILL != null;
        boolean crimsonActive = newDomains && GodWandApi.hasActiveCrimsonShrine(maid);
        boolean domainReady = newDomains && now >= castData.getLong(NEXT_DOMAIN_TICK);
        var domains = new SkillSelector.DomainContext(crimsonActive, castData.getInt(LAST_CRIMSON_ACTION),
                domainReady, domainReady && horizonAllowed(maid, config) && !GodWandApi.hasActiveEventHorizon(maid));
        var ultimates = MaidHooks.ultimateLimit(level.getServer());
        int maximum = config.maxConcurrentUltimates.get();
        var maidId = maid.getUUID();
        SkillSelector.Cast cast = SkillSelector.select(mode, wandSkill, maxHealth, nearbyHostiles,
                ownerRevenge, ultimates.hasRoom(maidId, maximum),
                skill -> SkillSelector.isAllowed(skill, enabled, disabled, GodWandApi::isSkillEnabled),
                maid.getRandom()::nextInt, ice, domains);
        if (cast != null) {
            launch(maid, target, level, config, cast);
        }
    }

    private static void launch(EntityMaid maid, LivingEntity target, ServerLevel level, MaidConfig config, SkillSelector.Cast cast) {
        CastOptions options = CastOptions.of(config.chargeLevel.get(), config.allowTerrainDamage.get())
                .withSubAction(cast.subAction());
        if (cast.skill() == GodWandSkill.FUGA) {
            maid.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
        }
        BooleanSupplier launch = () -> GodWandApi.castAsEntity(maid, cast.skill(), target, options);
        boolean started = cast.ultimate()
                ? MaidHooks.ultimateLimit(level.getServer()).tryStart(maid.getUUID(), config.maxConcurrentUltimates.get(),
                        () -> launch.getAsBoolean() ? MaidHooks.trackUltimate(maid, cast) : null)
                : launch.getAsBoolean();
        if (started) {
            var castData = maid.getPersistentData();
            long now = level.getGameTime();
            long expiry = CastCooldown.afterCast(now, cast, config.normalCooldown.get(), config.ultimateCooldown.get());
            if (cast.opensDomain()) {
                // Cool down the opening separately so the maid can use the other abilities after channeling.
                castData.putLong(cast.opensIceDomain() ? NEXT_ICE_DOMAIN_TICK : NEXT_DOMAIN_TICK, expiry);
                expiry = now + config.normalCooldown.get();
            }
            castData.putLong(NEXT_CAST_TICK, expiry);
            // Ea runs about as long as the default ultimate cooldown, so its cooldown starts when the cast ends.
            castData.putBoolean(COOLDOWN_AFTER_CHANNEL, cast.skill() == SkillSelector.ENUMA_SKILL);
            if (cast.skill() == SkillSelector.ICE_SKILL) {
                castData.putInt(LAST_ICE_ACTION, cast.subAction());
            }
            if (cast.skill() == SkillSelector.CRIMSON_SKILL) {
                castData.putInt(LAST_CRIMSON_ACTION, cast.subAction());
            }
            if (GodWandApi.isEntityCasting(maid)) {
                holdPosition(maid, target);
            }
        }
    }

    private static boolean horizonAllowed(EntityMaid maid, MaidConfig config) {
        // Own toggle: turning Purple off in the maid menu must not block Event Horizon.
        var enabled = config.enabledSkills.get();
        return !config.disabledSkills.get().contains(SkillSelector.EVENT_HORIZON_NAME)
                && (enabled.isEmpty() || enabled.contains(SkillSelector.EVENT_HORIZON_NAME)
                    || enabled.contains(GodWandSkill.PURPLE.name()))
                && (config.selectionMode.get() != SkillSelector.Mode.WAND_MODE
                    || GodWandApi.getSkill(maid.getMainHandItem()) == GodWandSkill.PURPLE)
                && GodWandApi.isSkillEnabled(GodWandSkill.PURPLE);
    }

    private static int countHostiles(EntityMaid maid, LivingEntity target, ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(CROWD_RADIUS),
                candidate -> candidate instanceof Enemy && candidate.isAlive() && !maid.isAlliedTo(candidate)
                        && maid.canAttack(candidate) && candidate.distanceToSqr(target) <= CROWD_RADIUS * CROWD_RADIUS).size();
    }

    private static boolean validTarget(EntityMaid maid, LivingEntity target, LivingEntity attacker) {
        if (target == null || target.level() != maid.level() || !validEnemy(maid, target, attacker)) {
            return false;
        }
        float range = maid.searchRadius();
        if (maid.distanceToSqr(target) > range * range || !maid.isWithinRestriction(target.blockPosition())) {
            return false;
        }
        return maid.hasLineOfSight(target);
    }

    private static boolean validEnemy(EntityMaid maid, LivingEntity target, LivingEntity attacker) {
        return target != maid && target.isAlive() && (target instanceof Enemy || target == attacker)
                && !maid.isAlliedTo(target) && !target.getUUID().equals(maid.getOwnerUUID())
                && (target instanceof Player player ? canRetaliateAgainst(maid, player, attacker) : maid.canAttack(target));
    }

    private static boolean canRetaliateAgainst(EntityMaid maid, Player player, LivingEntity recentAttacker) {
        if (!(maid.level() instanceof ServerLevel level) || !(maid.getOwner() instanceof ServerPlayer owner)
                || player.isCreative() || player.isSpectator() || owner.isAlliedTo(player)) {
            return false;
        }
        // God Wand 1.8.1 exposes its PvP setting through the public server config field.
        return OwnerRetaliation.allowsPlayer(GodWandTlmMod.CONFIG.pvpRetaliation.get(), player == recentAttacker,
                level.getServer().isPvpAllowed(), GodWandConfig.SERVER.pvp) && owner.canHarmPlayer(player);
    }

    private static LivingEntity recentOwnerAttacker(EntityMaid maid) {
        LivingEntity owner = maid.getOwner();
        if (owner == null || owner.level() != maid.level()) {
            return null;
        }
        int age = owner.tickCount - owner.getLastHurtByMobTimestamp();
        return OwnerRetaliation.isRecent(age) ? owner.getLastHurtByMob() : null;
    }

    private static void faceTarget(EntityMaid maid, LivingEntity target) {
        maid.getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private static void holdPosition(EntityMaid maid, LivingEntity target) {
        maid.getNavigation().stop();
        var brain = maid.getBrain();
        brain.eraseMemory(MemoryModuleType.WALK_TARGET);
        if (target != null && target.isAlive() && target.level() == maid.level()) {
            brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, true));
            faceTarget(maid, target);
        }
    }

    private static boolean holdsWand(EntityMaid maid) {
        return GodWandApi.isGodWand(maid.getMainHandItem());
    }
}
