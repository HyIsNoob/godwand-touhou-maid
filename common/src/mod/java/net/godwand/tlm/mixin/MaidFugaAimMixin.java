package net.godwand.tlm.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.godwand.network.FugaFxPayload;
import net.godwand.skill.FugaSequence;
import net.godwand.tlm.MaidHooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.godwand.skill.EntitySkillRunner$EntityFugaTask", remap = false)
abstract class MaidFugaAimMixin {
    @Shadow @Final private LivingEntity caster;
    @Shadow @Final private long started;
    @Shadow private Vec3 target;
    @Shadow public abstract void cancel(ServerLevel world);

    @Unique private LivingEntity godwandTlm$aim;

    @Inject(method = "broadcast", at = @At("HEAD"))
    private void godwandTlm$lockTarget(int phase, CallbackInfo callback) {
        if (phase == FugaFxPayload.CHARGE && caster instanceof EntityMaid maid) {
            godwandTlm$aim = MaidHooks.fugaTarget(maid);
            if (godwandTlm$aim != null) {
                // God Wand extends short shots to its maximum range for generic entity casts.
                target = godwandTlm$center(godwandTlm$aim);
            }
        }
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/godwand/skill/FugaSequence;ready(JJ)Z"),
            cancellable = true)
    private void godwandTlm$updateReleaseAim(ServerLevel world, long now, CallbackInfoReturnable<Boolean> callback) {
        LivingEntity aim = godwandTlm$aim;
        if (aim == null || !FugaSequence.ready(now, started) || !(caster instanceof EntityMaid maid)) {
            return;
        }
        godwandTlm$aim = null;
        float range = maid.searchRadius();
        if (!aim.isAlive() || aim.level() != world || maid.distanceToSqr(aim) > range * range
                || !maid.hasLineOfSight(aim)) {
            cancel(world);
            callback.setReturnValue(false);
            return;
        }
        target = godwandTlm$center(aim);
    }

    @Unique
    private static Vec3 godwandTlm$center(LivingEntity entity) {
        return entity.position().add(0, entity.getBbHeight() * 0.5, 0);
    }
}
