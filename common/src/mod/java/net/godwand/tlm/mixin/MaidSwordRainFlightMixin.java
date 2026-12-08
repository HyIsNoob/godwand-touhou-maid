package net.godwand.tlm.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.godwand.api.GodWandApi;
import net.godwand.skill.SwordRainSequence;
import net.godwand.tlm.MaidHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.godwand.skill.EntitySkillRunner$EntitySwordRainTask", remap = false)
abstract class MaidSwordRainFlightMixin {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private Vec3 anchor;
    @Shadow @Final private long started;
    @Shadow private long commandedAt;
    @Shadow public abstract void cancel(ServerLevel world);

    @Unique private boolean godwandTlm$maidCast;
    @Unique private boolean godwandTlm$airborne;
    @Unique private boolean godwandTlm$flightFinished;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void godwandTlm$moveMaid(ServerLevel world, long now, CallbackInfoReturnable<Boolean> result) {
        if (!(caster instanceof EntityMaid maid)) {
            return;
        }
        godwandTlm$maidCast |= MaidHooks.hasGodWandTask(maid);
        if (!godwandTlm$maidCast) {
            return;
        }
        if (!maid.isAlive() || maid.level() != world || !MaidHooks.hasGodWandTask(maid)
                || !GodWandApi.isGodWand(maid.getMainHandItem())) {
            cancel(world);
            result.setReturnValue(false);
            return;
        }
        if (godwandTlm$flightFinished || now < started + SwordRainSequence.JUMP) {
            return;
        }
        if (commandedAt >= 0 && now - commandedAt >= SwordRainSequence.DROP_AT || maid.isPassenger()) {
            godwandTlm$land(world, maid);
            return;
        }
        double lift = SwordRainSequence.hover(world, anchor, now - started, -1);
        AABB path = maid.getBoundingBox().move(anchor.subtract(maid.position())).expandTowards(0, lift, 0);
        if (lift < 0.1 || path.maxY > world.getMaxBuildHeight()
                || world.getBlockCollisions(maid, path).iterator().hasNext()) {
            godwandTlm$land(world, maid);
            return;
        }
        godwandTlm$airborne = true;
        godwandTlm$moveTo(maid, anchor.add(0, lift, 0));
    }

    @Inject(method = "cancel", at = @At("HEAD"))
    private void godwandTlm$landOnCancel(ServerLevel world, CallbackInfo result) {
        if (caster instanceof EntityMaid maid) {
            godwandTlm$land(world, maid);
        }
    }

    @Unique
    private void godwandTlm$land(ServerLevel world, EntityMaid maid) {
        godwandTlm$flightFinished = true;
        if (!godwandTlm$airborne || !maid.isAlive() || maid.level() != world) {
            return;
        }
        godwandTlm$airborne = false;
        if (maid.isPassenger()) {
            maid.stopRiding();
        }
        Vec3 landing = godwandTlm$findLanding(world, maid);
        if (landing != null) {
            godwandTlm$moveTo(maid, landing);
        } else {
            // A cast can dig away the whole platform. Leave gravity on and soften the fall.
            maid.setDeltaMovement(Vec3.ZERO);
            maid.fallDistance = 0;
            maid.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 1200, 0, false, false, false));
        }
    }

    @Unique
    private Vec3 godwandTlm$findLanding(ServerLevel world, EntityMaid maid) {
        BlockPos origin = BlockPos.containing(anchor);
        Vec3 center = godwandTlm$safeSpot(world, maid, origin);
        if (center != null && Math.abs(center.y - anchor.y) < 0.01
                && world.noCollision(maid, maid.getBoundingBox().move(anchor.subtract(maid.position())))) {
            return anchor;
        }
        if (center != null) {
            return center;
        }
        for (int down = 0; down <= 24; down++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    Vec3 spot = godwandTlm$safeSpot(world, maid, origin.offset(x, -down, z));
                    if (spot != null) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    @Unique
    private static Vec3 godwandTlm$safeSpot(ServerLevel world, EntityMaid maid, BlockPos at) {
        if (!world.isInWorldBounds(at) || !world.getWorldBorder().isWithinBounds(at) || !world.hasChunkAt(at)) {
            return null;
        }
        Vec3 spot = DismountHelper.findSafeDismountLocation(maid.getType(), world, at, true);
        return spot != null && world.noCollision(maid, maid.getBoundingBox().move(spot.subtract(maid.position())))
                ? spot : null;
    }

    @Unique
    private static void godwandTlm$moveTo(EntityMaid maid, Vec3 at) {
        maid.setDeltaMovement(Vec3.ZERO);
        maid.fallDistance = 0;
        if (maid.position().distanceToSqr(at) > 0.0001) {
            maid.setPos(at.x, at.y, at.z);
        }
    }
}
