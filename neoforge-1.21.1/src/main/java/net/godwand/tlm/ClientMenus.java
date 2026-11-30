package net.godwand.tlm;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = "godwand_tlm", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientMenus {
    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(GodWandTlmMod.WAND_CONFIG.get(), WandConfigScreen::new);
    }
}
