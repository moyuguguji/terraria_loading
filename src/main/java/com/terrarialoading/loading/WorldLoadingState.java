package com.terrarialoading.loading;

import com.terrarialoading.config.TerrariaLoadingConfig;
import com.terrarialoading.tips.TipManager;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;

/**
 * Holds smooth, strictly monotonic progress animation state, last chunk progress listener
 * reference (for flicker-free handoff into {@code ReceivingLevelScreen}), and rotating tip state
 * across the entire world creation & loading pipeline.
 */
public final class WorldLoadingState {
    private static final WorldLoadingState INSTANCE = new WorldLoadingState();

    private boolean sessionActive;
    private boolean newWorld;

    private float displayMainProgress;
    private float highestMainProgress;
    private int currentStageOrder = Integer.MIN_VALUE;
    private String activeStageKey = "terraria_loading.stage.initializing";

    @Nullable
    private StoringChunkProgressListener lastChunkListener;

    private long lastFrameTimeMs;

    private Component currentTip = Component.empty();
    private long tipShownAtMs;

    private WorldLoadingState() {
    }

    public static WorldLoadingState get() {
        return INSTANCE;
    }

    public void beginSessionIfNeeded(boolean creatingNewWorld) {
        long now = Util.getMillis();
        if (!this.sessionActive) {
            this.sessionActive = true;
            this.newWorld = creatingNewWorld;
            this.displayMainProgress = 0.0f;
            this.highestMainProgress = 0.0f;
            this.currentStageOrder = Integer.MIN_VALUE;
            this.activeStageKey = "terraria_loading.stage.initializing";
            this.lastChunkListener = null;
            this.lastFrameTimeMs = now;
            TipManager.reloadTips();
            this.currentTip = TipManager.nextTipComponent();
            this.tipShownAtMs = now;
        } else if (creatingNewWorld) {
            this.newWorld = true;
        }
    }

    public void markWorldLoadStarted(boolean creatingNewWorld) {
        beginSessionIfNeeded(creatingNewWorld);
        this.newWorld = creatingNewWorld;
    }

    public void endSession() {
        this.sessionActive = false;
        this.newWorld = false;
        this.displayMainProgress = 0.0f;
        this.highestMainProgress = 0.0f;
        this.currentStageOrder = Integer.MIN_VALUE;
        this.activeStageKey = "terraria_loading.stage.initializing";
        this.lastChunkListener = null;
    }

    public boolean isNewWorld() {
        return this.newWorld;
    }

    public boolean isSessionActive() {
        return this.sessionActive;
    }

    public String getActiveStageKey() {
        return this.activeStageKey;
    }

    public void updateLastChunkListener(@Nullable StoringChunkProgressListener listener) {
        if (listener != null) {
            this.lastChunkListener = listener;
        }
    }

    @Nullable
    public StoringChunkProgressListener getLastChunkListener() {
        return this.lastChunkListener;
    }

    public void updateProgress(ChunkProgressAnalyzer.ProgressSnapshot snapshot) {
        long now = Util.getMillis();
        float dt = this.lastFrameTimeMs == 0L ? 0.016f : Mth.clamp((now - this.lastFrameTimeMs) / 1000.0f, 0.001f, 0.1f);
        this.lastFrameTimeMs = now;

        // Main progress bar: strictly monotonic left-to-right across the entire load (like Java 26.3 smoothedProgress)
        float targetMain = Mth.clamp(Math.max(snapshot.mainProgress(), this.highestMainProgress), 0.0f, 1.0f);
        this.highestMainProgress = targetMain;

        float speed = TerrariaLoadingConfig.SMOOTH_SPEED.get().floatValue();
        float alpha = 1.0f - (float) Math.exp(-speed * dt);

        this.displayMainProgress = Mth.lerp(alpha, this.displayMainProgress, targetMain);
        if (Math.abs(this.displayMainProgress - targetMain) < 0.001f) {
            this.displayMainProgress = targetMain;
        }

        // Advance displayed stage monotonically so the title never flickers backward
        int incomingOrder = snapshot.stageOrder();
        if (incomingOrder >= this.currentStageOrder) {
            this.currentStageOrder = incomingOrder;
            this.activeStageKey = snapshot.stageTranslationKey();
        }

        // Handle tip rotation
        double rotationSeconds = TerrariaLoadingConfig.TIP_ROTATION_SECONDS.get();
        if (rotationSeconds > 0.0 && now - this.tipShownAtMs >= (long) (rotationSeconds * 1000.0)) {
            this.currentTip = TipManager.nextTipComponent();
            this.tipShownAtMs = now;
        }
    }

    public float getDisplayMainProgress() {
        return this.displayMainProgress;
    }

    public Component getCurrentTip() {
        return this.currentTip;
    }

    /**
     * Smooth alpha fade (0.0 .. 1.0) for tip transitions.
     */
    public float getTipAlpha() {
        long now = Util.getMillis();
        long elapsed = now - this.tipShownAtMs;
        float fadeIn = Mth.clamp(elapsed / 350.0f, 0.0f, 1.0f);

        double rotationSeconds = TerrariaLoadingConfig.TIP_ROTATION_SECONDS.get();
        if (rotationSeconds <= 0.0) {
            return fadeIn;
        }
        long rotationMs = (long) (rotationSeconds * 1000.0);
        long remaining = rotationMs - elapsed;
        if (remaining < 350L) {
            return Mth.clamp(remaining / 350.0f, 0.0f, 1.0f);
        }
        return fadeIn;
    }
}
