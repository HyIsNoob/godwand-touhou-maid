package net.godwand.tlm.mixin;

import net.godwand.skill.SupernovaManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Queue;

@Mixin(value = SupernovaManager.class, remap = false)
public interface SupernovaTasks {
    @Accessor("ACTIVE_TASKS")
    static Queue<SupernovaManager.SupernovaTask> godwandTlm$getActiveTasks() {
        throw new AssertionError();
    }
}
