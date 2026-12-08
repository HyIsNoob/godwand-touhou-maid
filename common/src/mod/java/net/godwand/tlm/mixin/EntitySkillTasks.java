package net.godwand.tlm.mixin;

import net.godwand.skill.EntitySkillRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;
import java.util.UUID;

@Mixin(value = EntitySkillRunner.class, remap = false)
public interface EntitySkillTasks {
    @Accessor("ACTIVE")
    static Map<UUID, ?> godwandTlm$getActiveTasks() {
        throw new AssertionError();
    }
}
