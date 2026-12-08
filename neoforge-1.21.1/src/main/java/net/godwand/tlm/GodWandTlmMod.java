package net.godwand.tlm;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

@Mod("godwand_tlm")
public final class GodWandTlmMod {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "godwand_tlm");
    static final Supplier<MenuType<WandConfigMenu>> WAND_CONFIG = MENUS.register("wand_config", () ->
            IMenuTypeExtension.create((id, inventory, data) -> new WandConfigMenu(id, inventory, data.readInt())));

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    static final MaidConfig CONFIG = new MaidConfig((key, value) -> option(BUILDER.define(key, value)),
            BUILDER::defineInRange, (key, value) -> option(BUILDER.defineEnum(key, value)),
            key -> option(BUILDER.defineListAllowEmpty(key, List.<String>of(), () -> "STONE_CANNON", SkillSelector::isCastableName)));
    private static final ModConfigSpec SPEC = BUILDER.build();

    public GodWandTlmMod(ModContainer container, IEventBus modBus) {
        MENUS.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, SPEC, MaidConfig.FILE_NAME);
        MaidHooks.register(CONFIG);
        NeoForge.EVENT_BUS.addListener(MaidHooks::protectChannelingMaid);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> MaidHooks.clearUltimateLimit(event.getServer()));
    }

    static void saveWandSettings(WandSettings next) {
        CONFIG.saveWandSettings(next, SPEC::save);
    }

    static void openMaidMenu(ServerPlayer player, MenuProvider menu, int maidId) {
        player.openMenu(menu, data -> data.writeInt(maidId));
    }

    private static <T> MaidConfig.Option<T> option(ModConfigSpec.ConfigValue<T> value) {
        return new MaidConfig.Option<>(value::get, value::set);
    }
}
