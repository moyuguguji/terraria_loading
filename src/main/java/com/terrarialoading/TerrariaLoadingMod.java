package com.terrarialoading;

import com.terrarialoading.client.WorldLoadingEventHandler;
import com.terrarialoading.config.TerrariaLoadingConfig;
import com.terrarialoading.tips.TipManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(TerrariaLoadingMod.MOD_ID)
public final class TerrariaLoadingMod {
    public static final String MOD_ID = "terraria_loading";

    public TerrariaLoadingMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, TerrariaLoadingConfig.SPEC);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            modEventBus.addListener(this::onClientSetup);
            NeoForge.EVENT_BUS.register(WorldLoadingEventHandler.class);
        }
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(TipManager::ensureDefaultTipsFileExists);
    }
}
