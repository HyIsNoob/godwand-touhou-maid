package net.godwand.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.TabIndex;
import com.github.tartaricacid.touhoulittlemaid.network.message.OpenMaidGuiPackage;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "godwand_tlm", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientMenus {
    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(GodWandTlmMod.WAND_CONFIG.get(), WandConfigScreen::new);
        GodWandAddonConfig.registerIfAvailable(maidId ->
                PacketDistributor.sendToServer(new OpenMaidGuiPackage(maidId, TabIndex.TASK_CONFIG)));
    }
}
