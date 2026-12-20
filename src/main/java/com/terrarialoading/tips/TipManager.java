package com.terrarialoading.tips;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.terrarialoading.config.TerrariaLoadingConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/**
 * Manages built-in localized tips and user-editable custom tips from
 * {@code config/terraria_loading_tips.json} and {@code terraria_loading-client.toml}.
 */
public final class TipManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int BUILT_IN_TIP_COUNT = 24;
    private static final String TIPS_FILE_NAME = "terraria_loading_tips.json";

    private static final Random RANDOM = new Random();
    private static final List<String> ACTIVE_POOL = new ArrayList<>();
    private static final List<String> SHUFFLE_BAG = new ArrayList<>();
    private static String lastTip = "";

    private TipManager() {
    }

    public static Path getTipsFilePath() {
        return FMLPaths.CONFIGDIR.get().resolve(TIPS_FILE_NAME);
    }

    public static void ensureDefaultTipsFileExists() {
        ensureDefaultTipsFileExists(getTipsFilePath());
    }

    static void ensureDefaultTipsFileExists(Path filePath) {
        if (Files.exists(filePath)) {
            return;
        }
        try {
            if (filePath.getParent() != null) {
                Files.createDirectories(filePath.getParent());
            }
            JsonObject root = new JsonObject();
            root.addProperty(
                    "_comment",
                    "在这里自由添加或编辑自定义加载提示！支持中文、英文以及 Minecraft § 颜色代码。将 replaceBuiltInTips 改为 true 可仅显示你的自定义提示。"
            );
            root.addProperty("replaceBuiltInTips", false);
            JsonArray tips = new JsonArray();
            tips.add("§e小提示：§f你可以在 config/terraria_loading_tips.json 中自由添加属于自己的加载提示！");
            root.add("tips", tips);
            Files.writeString(filePath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Failed to create default custom tips file at {}", filePath, e);
        }
    }

    public static void reloadTips() {
        Path filePath = getTipsFilePath();
        ensureDefaultTipsFileExists(filePath);

        List<String> configTips = new ArrayList<>();
        for (String tip : TerrariaLoadingConfig.CUSTOM_TIPS.get()) {
            if (tip != null && !tip.isBlank()) {
                configTips.add(tip.trim());
            }
        }

        List<String> builtInTips = collectBuiltInTips();
        reloadFromSources(filePath, configTips, builtInTips, TerrariaLoadingConfig.USE_CUSTOM_TIPS_ONLY.get());
    }

    static void reloadFromSources(
            Path jsonPath,
            List<String> configTips,
            List<String> builtInTips,
            boolean configCustomOnly
    ) {
        JsonTipsData jsonData = readTipsJson(jsonPath);

        List<String> customTips = new ArrayList<>();
        customTips.addAll(jsonData.tips);
        customTips.addAll(configTips);

        boolean customOnly = configCustomOnly || jsonData.replaceBuiltInTips;

        ACTIVE_POOL.clear();
        if (customOnly && !customTips.isEmpty()) {
            ACTIVE_POOL.addAll(customTips);
        } else {
            ACTIVE_POOL.addAll(customTips);
            ACTIVE_POOL.addAll(builtInTips);
        }

        if (ACTIVE_POOL.isEmpty()) {
            ACTIVE_POOL.add("Minecraft");
        }

        SHUFFLE_BAG.clear();
        refillShuffleBag();
    }

    private static List<String> collectBuiltInTips() {
        List<String> result = new ArrayList<>(BUILT_IN_TIP_COUNT);
        for (int i = 1; i <= BUILT_IN_TIP_COUNT; i++) {
            String key = "terraria_loading.tip." + i;
            if (I18n.exists(key)) {
                String value = I18n.get(key);
                if (!value.isBlank()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    static JsonTipsData readTipsJson(Path filePath) {
        List<String> tips = new ArrayList<>();
        boolean replaceBuiltIn = false;

        if (!Files.exists(filePath)) {
            return new JsonTipsData(false, tips);
        }

        try {
            String raw = Files.readString(filePath, StandardCharsets.UTF_8);
            JsonElement parsed = JsonParser.parseString(raw);
            if (parsed.isJsonObject()) {
                JsonObject obj = parsed.getAsJsonObject();
                if (obj.has("replaceBuiltInTips") && obj.get("replaceBuiltInTips").isJsonPrimitive()) {
                    replaceBuiltIn = obj.get("replaceBuiltInTips").getAsBoolean();
                }
                if (obj.has("tips") && obj.get("tips").isJsonArray()) {
                    for (JsonElement el : obj.getAsJsonArray("tips")) {
                        if (el.isJsonPrimitive()) {
                            String s = el.getAsString().trim();
                            if (!s.isEmpty()) {
                                tips.add(s);
                            }
                        }
                    }
                }
            } else if (parsed.isJsonArray()) {
                for (JsonElement el : parsed.getAsJsonArray()) {
                    if (el.isJsonPrimitive()) {
                        String s = el.getAsString().trim();
                        if (!s.isEmpty()) {
                            tips.add(s);
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Failed to parse custom tips file {}: {}", filePath, e.getMessage());
        }

        return new JsonTipsData(replaceBuiltIn, tips);
    }

    public static Component nextTipComponent() {
        return Component.literal(nextTipString());
    }

    public static String nextTipString() {
        if (ACTIVE_POOL.isEmpty()) {
            return "";
        }
        if (SHUFFLE_BAG.isEmpty()) {
            refillShuffleBag();
        }
        String chosen = SHUFFLE_BAG.remove(SHUFFLE_BAG.size() - 1);
        if (chosen.equals(lastTip) && !SHUFFLE_BAG.isEmpty()) {
            String swap = SHUFFLE_BAG.remove(SHUFFLE_BAG.size() - 1);
            SHUFFLE_BAG.add(0, chosen);
            chosen = swap;
        }
        lastTip = chosen;
        return chosen;
    }

    public static int getActiveTipCount() {
        return ACTIVE_POOL.size();
    }

    private static void refillShuffleBag() {
        SHUFFLE_BAG.addAll(ACTIVE_POOL);
        Collections.shuffle(SHUFFLE_BAG, RANDOM);
    }

    record JsonTipsData(boolean replaceBuiltInTips, List<String> tips) {
    }
}
