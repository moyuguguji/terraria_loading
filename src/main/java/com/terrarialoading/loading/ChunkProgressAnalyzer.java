package com.terrarialoading.loading;

import javax.annotation.Nullable;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Computes Terraria-style dual progress (overall main progress + monotonic sub-stage progress)
 * directly from Minecraft's {@link StoringChunkProgressListener} chunk status grid.
 */
public final class ChunkProgressAnalyzer {
    public static final int TOTAL_STAGES = 12; // EMPTY (0) .. FULL (11)
    public static final int FULL_INDEX = 11;

    private ChunkProgressAnalyzer() {
    }

    public static ProgressSnapshot analyze(@Nullable StoringChunkProgressListener listener, boolean isNewWorld) {
        if (listener == null) {
            return new ProgressSnapshot(0.0f, 0.0f, "terraria_loading.stage.initializing", 0, true);
        }

        int fullDiameter = listener.getFullDiameter();
        int totalDiameter = listener.getDiameter();
        if (fullDiameter <= 0 || totalDiameter <= 0) {
            return new ProgressSnapshot(1.0f, 1.0f, "terraria_loading.stage.full", FULL_INDEX, false);
        }

        int offset = Math.max(0, (totalDiameter - fullDiameter) / 2);
        int totalInnerChunks = fullDiameter * fullDiameter;
        int[] stageIndices = new int[totalInnerChunks];
        int idx = 0;

        for (int x = 0; x < fullDiameter; x++) {
            for (int z = 0; z < fullDiameter; z++) {
                ChunkStatus status = listener.getStatus(offset + x, offset + z);
                stageIndices[idx++] = status == null ? -1 : Mth.clamp(status.getIndex(), 0, FULL_INDEX);
            }
        }

        int vanillaPercent = Mth.clamp(listener.getProgress(), 0, 100);
        return analyzeStageIndices(stageIndices, vanillaPercent, isNewWorld);
    }

    /**
     * Pure calculation over chunk status indices (-1 = not yet queued, 0 = EMPTY .. 11 = FULL).
     * Public/static for deterministic unit testing.
     */
    public static ProgressSnapshot analyzeStageIndices(int[] stageIndices, int vanillaPercent, boolean isNewWorld) {
        int total = stageIndices.length;
        if (total == 0) {
            return new ProgressSnapshot(1.0f, 1.0f, "terraria_loading.stage.full", FULL_INDEX, false);
        }

        int[] exactCounts = new int[TOTAL_STAGES];
        int[] reachedCounts = new int[TOTAL_STAGES];
        int startedCount = 0;
        double weightedSum = 0.0;

        for (int stage : stageIndices) {
            if (stage < 0) {
                continue;
            }
            startedCount++;
            int clamped = Math.min(stage, FULL_INDEX);
            exactCounts[clamped]++;
            for (int s = 0; s <= clamped; s++) {
                reachedCounts[s]++;
            }
            if (clamped == 0) {
                weightedSum += 0.04;
            } else {
                weightedSum += (clamped + 1.0) / (double) TOTAL_STAGES;
            }
        }

        float weightedProgress = (float) (weightedSum / total);
        float vanillaFraction = Mth.clamp(vanillaPercent / 100.0f, 0.0f, 1.0f);
        float mainProgress = Mth.clamp(Math.max(weightedProgress, vanillaFraction), 0.0f, 1.0f);

        if (startedCount == 0) {
            return new ProgressSnapshot(
                    Math.max(0.02f, mainProgress),
                    0.0f,
                    isNewWorld ? "terraria_loading.stage.initializing" : "terraria_loading.stage.loading_chunks",
                    0,
                    true
            );
        }

        int fullCount = exactCounts[FULL_INDEX];
        if (fullCount >= total || vanillaPercent >= 100) {
            return new ProgressSnapshot(1.0f, 1.0f, "terraria_loading.stage.full", FULL_INDEX, false);
        }

        // Detect existing world loading from disk: chunks jump straight to FULL with almost no intermediate proto-chunks.
        int intermediateCount = 0;
        for (int s = 1; s < FULL_INDEX; s++) {
            intermediateCount += exactCounts[s];
        }
        if (!isNewWorld && fullCount > 0 && intermediateCount <= Math.max(2, total / 20)) {
            float sub = Mth.clamp((float) fullCount / (float) total, 0.0f, 1.0f);
            return new ProgressSnapshot(mainProgress, sub, "terraria_loading.stage.loading_chunks", FULL_INDEX, false);
        }

        // Find the active frontier world-generation stage: earliest stage 1..11 not yet completed by 97% of spawn chunks.
        int activeStage = FULL_INDEX;
        int completionThreshold = Math.max(1, (int) Math.ceil(total * 0.97));
        for (int s = 1; s <= FULL_INDEX; s++) {
            if (reachedCounts[s] < completionThreshold) {
                activeStage = s;
                break;
            }
        }

        float subProgress = Mth.clamp((float) reachedCounts[activeStage] / (float) total, 0.0f, 1.0f);
        return new ProgressSnapshot(mainProgress, subProgress, translationKeyForStage(activeStage), activeStage, false);
    }

    public static String translationKeyForStage(int stageIndex) {
        return switch (stageIndex) {
            case 0 -> "terraria_loading.stage.initializing";
            case 1 -> "terraria_loading.stage.structure_starts";
            case 2 -> "terraria_loading.stage.structure_references";
            case 3 -> "terraria_loading.stage.biomes";
            case 4 -> "terraria_loading.stage.noise";
            case 5 -> "terraria_loading.stage.surface";
            case 6 -> "terraria_loading.stage.carvers";
            case 7 -> "terraria_loading.stage.features";
            case 8 -> "terraria_loading.stage.initialize_light";
            case 9 -> "terraria_loading.stage.light";
            case 10 -> "terraria_loading.stage.spawn";
            default -> "terraria_loading.stage.full";
        };
    }

    public record ProgressSnapshot(
            float mainProgress,
            float subProgress,
            String stageTranslationKey,
            int stageOrder,
            boolean estimatedSubProgress
    ) {
    }
}
