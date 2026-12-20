package com.terrarialoading.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.terrarialoading.config.TerrariaLoadingConfig;
import com.terrarialoading.loading.ChunkProgressAnalyzer;
import com.terrarialoading.loading.WorldLoadingState;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Renders the world loading screen using Minecraft Java 26.3 (25w31a+) loading bar style:
 * <ul>
 *     <li>Above: large stage title + numeric loading percentage</li>
 *     <li>Center: vanilla chunk loading colormap grid + ultra-slim 200x2 smooth green progress bar below it</li>
 *     <li>Below: customizable, auto-rotating loading tips</li>
 * </ul>
 */
public final class TerrariaLoadingRenderer {
    private static final int PROGRESS_BAR_BG_COLOR = 0xFF000000;
    private static final int PROGRESS_BAR_FILL_COLOR = 0xFF55FF55;
    private static final int PERCENT_TEXT_COLOR = 0xFF55FF55;

    private static final int MAP_TO_BAR_GAP = 14;

    private TerrariaLoadingRenderer() {
    }

    public static void render(
            Screen screen,
            GuiGraphics guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick,
            ChunkProgressAnalyzer.ProgressSnapshot snapshot,
            @Nullable StoringChunkProgressListener chunkListener
    ) {
        WorldLoadingState state = WorldLoadingState.get();
        state.updateProgress(snapshot);
        state.updateLastChunkListener(chunkListener);

        // 1. Vanilla 1.21.1 rotating blurred panorama & menu background
        screen.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int width = screen.width;
        int height = screen.height;

        // Subtle atmospheric vignette so the chunk map, slim bar, and text pop clearly
        if (TerrariaLoadingConfig.DARKEN_BACKGROUND.get()) {
            guiGraphics.fillGradient(0, 0, width, height / 2, 0x6606080F, 0x2806080F);
            guiGraphics.fillGradient(0, height / 2, width, height, 0x2806080F, 0x8006080F);
        }

        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;

        float barScale = TerrariaLoadingConfig.BAR_SCALE.get().floatValue();
        float titleScale = TerrariaLoadingConfig.TITLE_SCALE.get().floatValue();
        int chunkPixelSize = TerrariaLoadingConfig.CHUNK_PIXEL_SIZE.get();

        int barWidth = Mth.clamp(
                Math.round(TerrariaLoadingConfig.PROGRESS_BAR_WIDTH.get() * barScale),
                80,
                Math.max(80, width - 32)
        );
        int barHeight = Math.max(1, Math.round(TerrariaLoadingConfig.PROGRESS_BAR_HEIGHT.get() * barScale));

        StoringChunkProgressListener displayListener = chunkListener != null ? chunkListener : state.getLastChunkListener();
        boolean hasChunkMap = displayListener != null && displayListener.getDiameter() > 0;
        int chunkMapSize = hasChunkMap ? displayListener.getDiameter() * chunkPixelSize : 0;

        int centerX = width / 2;
        int contentCenterY = Mth.clamp((int) (height * 0.46f), 74, height - 80);

        int contentTopY;
        int barY;
        int barBottomY;

        if (hasChunkMap) {
            int totalCenterH = chunkMapSize + MAP_TO_BAR_GAP + barHeight;
            int chunkMapTopY = contentCenterY - totalCenterH / 2;
            int chunkMapCenterY = chunkMapTopY + chunkMapSize / 2;
            int chunkMapBottomY = chunkMapTopY + chunkMapSize;

            contentTopY = chunkMapTopY;
            barY = chunkMapBottomY + MAP_TO_BAR_GAP;
            barBottomY = barY + barHeight;

            // 2a. Central Java 26.3 Chunk Loading Map
            LevelLoadingScreen.renderChunks(guiGraphics, displayListener, centerX, chunkMapCenterY, chunkPixelSize, 0);
        } else {
            contentTopY = contentCenterY - barHeight / 2;
            barY = contentTopY;
            barBottomY = barY + barHeight;
        }

        float displayMain = state.getDisplayMainProgress();
        int displayPercent = Mth.clamp(Math.round(displayMain * 100.0f), 0, 100);

        // 2b. Top Stage Title & Percentage (Above the chunk map / progress bar)
        renderHeader(guiGraphics, font, centerX, contentTopY, titleScale, state.getActiveStageKey(), displayPercent);

        // 3. Java 26.3 (25w31a+) Ultra-Slim Smooth Progress Bar below the chunk map
        renderVanilla263ProgressBar(guiGraphics, centerX, barY, barWidth, barHeight, displayMain);

        // 4. Bottom Custom Tips (Below the progress bar)
        if (TerrariaLoadingConfig.SHOW_TIPS.get()) {
            renderTips(guiGraphics, font, width, height, barBottomY, state);
        }
    }

    private static void renderHeader(
            GuiGraphics guiGraphics,
            Font font,
            int centerX,
            int contentTopY,
            float titleScale,
            String stageTranslationKey,
            int percent
    ) {
        boolean showStage = TerrariaLoadingConfig.SHOW_STAGE_TITLE.get();
        boolean showPercent = TerrariaLoadingConfig.SHOW_PERCENTAGE.get();
        if (!showStage && !showPercent) {
            return;
        }

        int percentY = contentTopY - 16;

        if (showStage && showPercent) {
            Component stageText = Component.translatable(stageTranslationKey);
            Component percentText = Component.translatable("terraria_loading.progress.percent", percent);

            int titleHeight = Math.round(font.lineHeight * titleScale);
            int titleY = percentY - titleHeight - 6;

            drawScaledCenteredString(guiGraphics, font, stageText, centerX, titleY, titleScale, 0xFFFFFF);
            guiGraphics.drawCenteredString(font, percentText, centerX, percentY, PERCENT_TEXT_COLOR);
        } else if (showStage) {
            Component stageText = Component.translatable(stageTranslationKey);
            int titleHeight = Math.round(font.lineHeight * titleScale);
            drawScaledCenteredString(guiGraphics, font, stageText, centerX, contentTopY - titleHeight - 12, titleScale, 0xFFFFFF);
        } else {
            Component percentText = Component.translatable("terraria_loading.progress.percent", percent);
            int titleHeight = Math.round(font.lineHeight * titleScale);
            drawScaledCenteredString(guiGraphics, font, percentText, centerX, contentTopY - titleHeight - 12, titleScale, PERCENT_TEXT_COLOR);
        }
    }

    /**
     * Draws the minimalist Java 26.3 (25w31a+) world loading progress bar:
     * a crisp 200x2 black track filled smoothly left-to-right in vanilla green.
     */
    private static void renderVanilla263ProgressBar(
            GuiGraphics guiGraphics,
            int centerX,
            int barY,
            int barWidth,
            int barHeight,
            float smoothedProgress
    ) {
        int barLeft = centerX - barWidth / 2;
        int barRight = barLeft + barWidth;
        int barBottom = barY + barHeight;

        guiGraphics.fill(barLeft, barY, barRight, barBottom, PROGRESS_BAR_BG_COLOR);

        int filledWidth = Mth.clamp(Math.round(smoothedProgress * barWidth), 0, barWidth);
        if (filledWidth > 0) {
            guiGraphics.fill(barLeft, barY, barLeft + filledWidth, barBottom, PROGRESS_BAR_FILL_COLOR);
        }
    }

    private static void renderTips(
            GuiGraphics guiGraphics,
            Font font,
            int width,
            int height,
            int barBottomY,
            WorldLoadingState state
    ) {
        Component tip = state.getCurrentTip();
        if (tip == null || tip.getString().isBlank()) {
            return;
        }

        float alphaF = state.getTipAlpha();
        int alpha = Mth.clamp(Math.round(alphaF * 255.0f), 8, 255);
        int color = (alpha << 24) | 0xF2F2F2;

        int maxTipWidth = Mth.clamp(width - 48, 160, 380);
        List<FormattedCharSequence> lines = font.split(tip, maxTipWidth);
        int lineSpacing = font.lineHeight + 3;
        int totalHeight = lines.size() * lineSpacing;

        int desiredY = Math.round(height * 0.80f);
        int minY = barBottomY + 24;
        int maxY = Math.max(minY, height - totalHeight - 16);
        int startY = Mth.clamp(desiredY, minY, maxY);

        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lineWidth = font.width(line);
            guiGraphics.drawString(font, line, (width - lineWidth) / 2, startY + i * lineSpacing, color, true);
        }
    }

    private static void drawScaledCenteredString(
            GuiGraphics guiGraphics,
            Font font,
            Component text,
            int centerX,
            int y,
            float scale,
            int color
    ) {
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(centerX, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        int textWidth = font.width(text);
        guiGraphics.drawString(font, text, -textWidth / 2, 0, color, true);
        pose.popPose();
    }
}
