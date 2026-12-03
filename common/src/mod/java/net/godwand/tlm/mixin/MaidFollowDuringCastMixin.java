package net.godwand.tlm.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerTask;
import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.task.MaidFollowOwnerVehicleTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.godwand.tlm.MaidHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {MaidFollowOwnerTask.class, MaidFollowOwnerVehicleTask.class}, remap = false)
abstract class MaidFollowDuringCastMixin {
    @Inject(method = "maidStateConditions", at = @At("HEAD"), cancellable = true, remap = false)
    private void godwandTlm$pauseFollowing(EntityMaid maid, CallbackInfoReturnable<Boolean> result) {
        if (MaidHooks.isChanneling(maid)) {
            result.setReturnValue(false);
        }
    }
}
