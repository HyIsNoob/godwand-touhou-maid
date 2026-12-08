package net.godwand.tlm;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod("godwand_tlm")
public final class GodWandTlmMod {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "godwand_tlm");
    static final RegistryObject<MenuType<WandConfigMenu>> WAND_CONFIG = MENUS.register("wand_config", () ->
            IForgeMenuType.create((id, inventory, data) -> new WandConfigMenu(id, inventory, data.readInt())));

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    static final MaidConfig CONFIG = new MaidConfig((key, value) -> option(BUILDER.define(key, value)),
            BUILDER::defineInRange, (key, value) -> option(BUILDER.defineEnum(key, value)),
            key -> option(BUILDER.defineListAllowEmpty(key, List.<String>of(), SkillSelector::isCastableName)));
    private static final ForgeConfigSpec SPEC = BUILDER.build();

    public GodWandTlmMod() {
        MENUS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, MaidConfig.FILE_NAME);
        MaidHooks.register(CONFIG);
        MinecraftForge.EVENT_BUS.addListener(MaidHooks::protectChannelingMaid);
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> MaidHooks.clearUltimateLimit(event.getServer()));
    }

    static void saveWandSettings(WandSettings next) {
        CONFIG.saveWandSettings(next, SPEC::save);
    }

    static void openMaidMenu(ServerPlayer player, MenuProvider menu, int maidId) {
        NetworkHooks.openScreen(player, menu, data -> data.writeInt(maidId));
    }

    private static <T> MaidConfig.Option<T> option(ForgeConfigSpec.ConfigValue<T> value) {
        return new MaidConfig.Option<>(value::get, value::set);
    }
}
