package com.terrarialoading.tips;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TipManagerTest {
    @TempDir
    Path tempDir;

    @Test
    void createsDefaultTipsJsonAndMergesWithBuiltIn() {
        Path jsonFile = tempDir.resolve("terraria_loading_tips.json");
        TipManager.ensureDefaultTipsFileExists(jsonFile);
        assertTrue(Files.exists(jsonFile));

        TipManager.reloadFromSources(
                jsonFile,
                List.of("Custom TOML tip"),
                List.of("Built-in 1", "Built-in 2"),
                false
        );

        assertEquals(4, TipManager.getActiveTipCount());
        String first = TipManager.nextTipString();
        assertFalse(first.isBlank());
    }

    @Test
    void customOnlyFlagReplacesBuiltInTips() throws Exception {
        Path jsonFile = tempDir.resolve("terraria_loading_tips.json");
        Files.writeString(
                jsonFile,
                """
                {
                  "replaceBuiltInTips": true,
                  "tips": [
                    "小心苦力怕！",
                    "记得带水桶！"
                  ]
                }
                """,
                StandardCharsets.UTF_8
        );

        TipManager.reloadFromSources(
                jsonFile,
                List.of(),
                List.of("Built-in ignored"),
                false
        );

        assertEquals(2, TipManager.getActiveTipCount());
        String t1 = TipManager.nextTipString();
        String t2 = TipManager.nextTipString();
        assertTrue(t1.equals("小心苦力怕！") || t1.equals("记得带水桶！"));
        assertTrue(t2.equals("小心苦力怕！") || t2.equals("记得带水桶！"));
        assertFalse(t1.equals(t2));
    }
}
