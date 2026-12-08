package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.Comparator;
import java.util.function.IntConsumer;
import net.godwand.api.client.GodWandConfigApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

final class GodWandAddonConfig {
    // Match the range of Touhou Little Maid's server-side menu check.
    private static final double MENU_RANGE = 5.0;

    static void registerIfAvailable(IntConsumer requestTaskConfig) {
        try {
            Provider.register(requestTaskConfig);
        } catch (LinkageError ignored) {
            // God Wand 1.8.1 predates the Addons tab. Its maid Task Config still works.
        }
    }

    private static void openNearestTaskConfig(IntConsumer requestTaskConfig) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen settings = minecraft.screen;
        LocalPlayer player = minecraft.player;
        if (settings == null) {
            return;
        }

        if (player != null && !player.isSpectator()) {
            EntityMaid nearest = player.level().getEntitiesOfClass(EntityMaid.class,
                            player.getBoundingBox().inflate(MENU_RANGE),
                            maid -> maid.isAlive() && !maid.isSleeping() && maid.isOwnedBy(player)
                                    && MaidHooks.hasGodWandTask(maid) && maid.distanceTo(player) < MENU_RANGE)
                    .stream()
                    .min(Comparator.comparingDouble(player::distanceToSqr))
                    .orElse(null);
            if (nearest != null) {
                // Let God Wand save any pending edits before the server replaces the screen.
                settings.onClose();
                requestTaskConfig.accept(nearest.getId());
                return;
            }
        }

        minecraft.setScreen(new AlertScreen(() -> minecraft.setScreen(settings),
                Component.translatable("gui.godwand_tlm.addons.open"),
                Component.translatable("gui.godwand_tlm.addons.no_maid")));
    }

    private record Provider(IntConsumer requestTaskConfig) implements GodWandConfigApi.AddonConfigProvider {
        static void register(IntConsumer requestTaskConfig) {
            GodWandConfigApi.register(new Provider(requestTaskConfig));
        }

        @Override
        public String id() {
            return "godwand_tlm";
        }

        @Override
        public Component title() {
            return Component.literal("Touhou Little Maid");
        }

        @Override
        public void build(GodWandConfigApi.Builder builder, boolean canEditServer) {
            // The existing menu checks world settings and per-maid permissions on the server.
            builder.action(Component.translatable("gui.godwand_tlm.addons.open"),
                    () -> openNearestTaskConfig(requestTaskConfig), false, true);
        }
    }
}
