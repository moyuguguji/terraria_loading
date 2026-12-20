package com.terrarialoading.loading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ChunkProgressAnalyzerTest {
    @Test
    void emptyGridReportsInitializingStageOrderZero() {
        int[] stages = new int[25];
        Arrays.fill(stages, -1);

        ChunkProgressAnalyzer.ProgressSnapshot snap = ChunkProgressAnalyzer.analyzeStageIndices(stages, 0, true);
        assertEquals("terraria_loading.stage.initializing", snap.stageTranslationKey());
        assertEquals(0, snap.stageOrder());
        assertTrue(snap.estimatedSubProgress());
        assertTrue(snap.mainProgress() >= 0.0f && snap.mainProgress() <= 0.05f);
    }

    @Test
    void newWorldTracksActiveFrontierStageAndMonotonicOrder() {
        int[] stages = new int[100];
        // 60 chunks reached CARVERS (6), 40 chunks still at SURFACE (5)
        for (int i = 0; i < 60; i++) {
            stages[i] = 6;
        }
        for (int i = 60; i < 100; i++) {
            stages[i] = 5;
        }

        ChunkProgressAnalyzer.ProgressSnapshot snap = ChunkProgressAnalyzer.analyzeStageIndices(stages, 0, true);
        assertEquals("terraria_loading.stage.carvers", snap.stageTranslationKey());
        assertEquals(6, snap.stageOrder());
        assertFalse(snap.estimatedSubProgress());
        assertEquals(0.60f, snap.subProgress(), 0.001f);
        assertTrue(snap.mainProgress() > 0.50f && snap.mainProgress() < 0.65f);
    }

    @Test
    void existingWorldDiskLoadShowsLoadingChunksStage() {
        int[] stages = new int[100];
        Arrays.fill(stages, -1);
        for (int i = 0; i < 42; i++) {
            stages[i] = ChunkProgressAnalyzer.FULL_INDEX;
        }

        ChunkProgressAnalyzer.ProgressSnapshot snap = ChunkProgressAnalyzer.analyzeStageIndices(stages, 42, false);
        assertEquals("terraria_loading.stage.loading_chunks", snap.stageTranslationKey());
        assertEquals(ChunkProgressAnalyzer.FULL_INDEX, snap.stageOrder());
        assertFalse(snap.estimatedSubProgress());
        assertEquals(0.42f, snap.mainProgress(), 0.01f);
        assertEquals(0.42f, snap.subProgress(), 0.01f);
    }

    @Test
    void allFullChunksReaches100Percent() {
        int[] stages = new int[49];
        Arrays.fill(stages, ChunkProgressAnalyzer.FULL_INDEX);

        ChunkProgressAnalyzer.ProgressSnapshot snap = ChunkProgressAnalyzer.analyzeStageIndices(stages, 100, true);
        assertEquals("terraria_loading.stage.full", snap.stageTranslationKey());
        assertEquals(ChunkProgressAnalyzer.FULL_INDEX, snap.stageOrder());
        assertEquals(1.0f, snap.mainProgress(), 0.001f);
        assertEquals(1.0f, snap.subProgress(), 0.001f);
        assertFalse(snap.estimatedSubProgress());
    }
}
