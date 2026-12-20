package com.terrarialoading.client;

import com.terrarialoading.config.TerrariaLoadingConfig;
import com.terrarialoading.loading.ChunkProgressAnalyzer;
import com.terrarialoading.loading.WorldLoadingState;
import com.terrarialoading.mixin.LevelLoadingScreenAccessor;
import com.terrarialoading.mixin.ReceivingLevelScreenAccessor;
import javax.annotation.Nullable;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

public final class WorldLoadingEventHandler {
    private static final int ENTERING_WORLD_STAGE_ORDER = 12;

    private WorldLoadingEventHandler() {
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (next == null
                || next instanceof TitleScreen
                || next instanceof SelectWorldScreen
                || next instanceof CreateWorldScreen) {
            WorldLoadingState.get().endSession();
            return;
        }

        if (!TerrariaLoadingConfig.ENABLED.get()) {
            return;
        }

        if (next instanceof LevelLoadingScreen) {
            WorldLoadingState.get().beginSessionIfNeeded(false);
        } else if (next instanceof GenericMessageScreen generic && TerrariaLoadingConfig.ENABLE_ON_PREPARING_SCREENS.get()) {
            PreparingPhase phase = matchPreparingPhase(generic.getTitle());
            if (phase != null) {
                WorldLoadingState.get().beginSessionIfNeeded(phase.isCreationPhase);
            }
        }
    }

    @SubscribeEvent
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (!TerrariaLoadingConfig.ENABLED.get()) {
            return;
        }

        Screen screen = event.getScreen();
        if (screen instanceof LevelLoadingScreen levelLoadingScreen) {
            WorldLoadingState state = WorldLoadingState.get();
            state.beginSessionIfNeeded(false);

            StoringChunkProgressListener listener =
                    ((LevelLoadingScreenAccessor) levelLoadingScreen).terrariaLoading$getProgressListener();
            ChunkProgressAnalyzer.ProgressSnapshot snapshot =
                    ChunkProgressAnalyzer.analyze(listener, state.isNewWorld());

            boolean includePrep = TerrariaLoadingConfig.ENABLE_ON_PREPARING_SCREENS.get();
            float mappedMain = includePrep
                    ? (snapshot.mainProgress() >= 1.0f ? 0.96f : 0.08f + snapshot.mainProgress() * 0.88f)
                    : snapshot.mainProgress();

            ChunkProgressAnalyzer.ProgressSnapshot mappedSnapshot = new ChunkProgressAnalyzer.ProgressSnapshot(
                    mappedMain,
                    snapshot.subProgress(),
                    snapshot.stageTranslationKey(),
                    snapshot.stageOrder(),
                    snapshot.estimatedSubProgress()
            );

            TerrariaLoadingRenderer.render(
                    screen,
                    event.getGuiGraphics(),
                    event.getMouseX(),
                    event.getMouseY(),
                    event.getPartialTick(),
                    mappedSnapshot,
                    listener
            );
            event.setCanceled(true);
            return;
        }

        if (!TerrariaLoadingConfig.ENABLE_ON_PREPARING_SCREENS.get()) {
            return;
        }

        if (screen instanceof GenericMessageScreen generic) {
            PreparingPhase phase = matchPreparingPhase(generic.getTitle());
            if (phase != null) {
                WorldLoadingState.get().beginSessionIfNeeded(phase.isCreationPhase);
                ChunkProgressAnalyzer.ProgressSnapshot snapshot = new ChunkProgressAnalyzer.ProgressSnapshot(
                        phase.progressFraction,
                        0.0f,
                        phase.stageKey,
                        phase.stageOrder,
                        true
                );
                TerrariaLoadingRenderer.render(
                        screen,
                        event.getGuiGraphics(),
                        event.getMouseX(),
                        event.getMouseY(),
                        event.getPartialTick(),
                        snapshot,
                        null
                );
                event.setCanceled(true);
            }
            return;
        }

        if (screen instanceof ReceivingLevelScreen receiving) {
            ReceivingLevelScreen.Reason reason =
                    ((ReceivingLevelScreenAccessor) receiving).terrariaLoading$getReason();
            if (reason == ReceivingLevelScreen.Reason.OTHER && WorldLoadingState.get().isSessionActive()) {
                ChunkProgressAnalyzer.ProgressSnapshot snapshot = new ChunkProgressAnalyzer.ProgressSnapshot(
                        1.0f,
                        1.0f,
                        "terraria_loading.stage.entering_world",
                        ENTERING_WORLD_STAGE_ORDER,
                        false
                );
                TerrariaLoadingRenderer.render(
                        screen,
                        event.getGuiGraphics(),
                        event.getMouseX(),
                        event.getMouseY(),
                        event.getPartialTick(),
                        snapshot,
                        null
                );
                event.setCanceled(true);
            }
        }
    }

    @Nullable
    static PreparingPhase matchPreparingPhase(Component title) {
        if (title != null && title.getContents() instanceof TranslatableContents translatable) {
            return switch (translatable.getKey()) {
                case "selectWorld.data_read" -> PreparingPhase.READING_WORLD;
                case "createWorld.preparing" -> PreparingPhase.CREATING_PREPARE;
                case "dataPack.validation.working" -> PreparingPhase.VALIDATING_DATAPACKS;
                case "selectWorld.resource_load" -> PreparingPhase.LOADING_RESOURCES;
                default -> null;
            };
        }
        return null;
    }

    enum PreparingPhase {
        READING_WORLD("terraria_loading.stage.reading_world", 0.03f, -4, false),
        CREATING_PREPARE("terraria_loading.stage.preparing_world", 0.05f, -3, true),
        VALIDATING_DATAPACKS("terraria_loading.stage.validating_datapacks", 0.06f, -2, false),
        LOADING_RESOURCES("terraria_loading.stage.loading_resources", 0.08f, -1, false);

        final String stageKey;
        final float progressFraction;
        final int stageOrder;
        final boolean isCreationPhase;

        PreparingPhase(String stageKey, float progressFraction, int stageOrder, boolean isCreationPhase) {
            this.stageKey = stageKey;
            this.progressFraction = progressFraction;
            this.stageOrder = stageOrder;
            this.isCreationPhase = isCreationPhase;
        }
    }
}
