package com.terrarialoading.mixin;

import com.terrarialoading.loading.WorldLoadingState;
import net.minecraft.client.Minecraft;
import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftDoWorldLoadMixin {
    @Inject(method = "doWorldLoad", at = @At("HEAD"))
    private void terrariaLoading$onDoWorldLoad(
            LevelStorageSource.LevelStorageAccess levelStorage,
            PackRepository packRepository,
            WorldStem worldStem,
            boolean newWorld,
            CallbackInfo ci
    ) {
        WorldLoadingState.get().markWorldLoadStarted(newWorld);
    }
}
