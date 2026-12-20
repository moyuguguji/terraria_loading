package com.terrarialoading.config;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class TerrariaLoadingConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLED;
    public static final ModConfigSpec.BooleanValue SHOW_STAGE_TITLE;
    public static final ModConfigSpec.BooleanValue SHOW_PERCENTAGE;
    public static final ModConfigSpec.BooleanValue SHOW_TIPS;
    public static final ModConfigSpec.BooleanValue USE_CUSTOM_TIPS_ONLY;
    public static final ModConfigSpec.DoubleValue TIP_ROTATION_SECONDS;
    public static final ModConfigSpec.DoubleValue BAR_SCALE;
    public static final ModConfigSpec.DoubleValue TITLE_SCALE;
    public static final ModConfigSpec.DoubleValue SMOOTH_SPEED;
    public static final ModConfigSpec.BooleanValue ENABLE_ON_PREPARING_SCREENS;
    public static final ModConfigSpec.BooleanValue DARKEN_BACKGROUND;
    public static final ModConfigSpec.IntValue CHUNK_PIXEL_SIZE;
    public static final ModConfigSpec.IntValue PROGRESS_BAR_WIDTH;
    public static final ModConfigSpec.IntValue PROGRESS_BAR_HEIGHT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CUSTOM_TIPS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("World Loading Screen Settings (Minecraft 26.3 / 25w31a+ Style)").push("general");

        ENABLED = builder
                .comment("Enable the enhanced world loading screen when creating or loading a world.")
                .define("enabled", true);

        ENABLE_ON_PREPARING_SCREENS = builder
                .comment("Also apply the loading screen UI to world preparation and terrain-receiving screens for a seamless experience.")
                .define("enableOnPreparingScreens", true);

        DARKEN_BACKGROUND = builder
                .comment("Add a subtle dark atmospheric vignette over the panorama so the chunk map, progress bar, and text stand out clearly.")
                .define("darkenBackground", true);

        builder.pop();

        builder.comment("Java 26.3 Chunk Map & Slim Progress Bar Appearance").push("progressBar");

        SHOW_STAGE_TITLE = builder
                .comment("Show the current world generation / loading stage title above the chunk map.")
                .define("showStageTitle", true);

        SHOW_PERCENTAGE = builder
                .comment("Show the numeric loading progress percentage above the chunk map.")
                .define("showPercentage", true);

        CHUNK_PIXEL_SIZE = builder
                .comment("Pixel size of each chunk tile in the central chunk loading map (vanilla default is 2).")
                .defineInRange("chunkPixelSize", 2, 1, 4);

        PROGRESS_BAR_WIDTH = builder
                .comment("Width of the Java 26.3 style slim progress bar in GUI pixels (vanilla default is 200).")
                .defineInRange("progressBarWidth", 200, 100, 400);

        PROGRESS_BAR_HEIGHT = builder
                .comment("Height of the Java 26.3 style slim progress bar in GUI pixels (vanilla default is 2).")
                .defineInRange("progressBarHeight", 2, 1, 8);

        BAR_SCALE = builder
                .comment("Scale multiplier for the progress bar (default 1.0).")
                .defineInRange("barScale", 1.0, 0.5, 2.5);

        TITLE_SCALE = builder
                .comment("Scale multiplier for the large stage title text above the loading area (default 1.5).")
                .defineInRange("titleScale", 1.5, 1.0, 2.5);

        SMOOTH_SPEED = builder
                .comment("Interpolation speed for smooth progress bar movement.")
                .defineInRange("smoothSpeed", 8.0, 1.0, 30.0);

        builder.pop();

        builder.comment("Custom Loading Tips (shown below the progress bar)").push("tips");

        SHOW_TIPS = builder
                .comment("Show loading tips below the progress bar.")
                .define("showTips", true);

        USE_CUSTOM_TIPS_ONLY = builder
                .comment("If true, built-in tips are hidden and only tips from config/terraria_loading_tips.json or customTips below are displayed.")
                .define("useCustomTipsOnly", false);

        TIP_ROTATION_SECONDS = builder
                .comment("Seconds between automatically rotating tips during long loads. Set to 0 to keep one tip per load.")
                .defineInRange("tipRotationSeconds", 6.0, 0.0, 120.0);

        CUSTOM_TIPS = builder
                .comment(
                        "Additional custom tips shown below the progress bar (supports Minecraft § color codes).",
                        "You can also edit config/terraria_loading_tips.json for easier UTF-8 editing!"
                )
                .defineListAllowEmpty("customTips", List.of(), () -> "", obj -> obj instanceof String);

        builder.pop();

        SPEC = builder.build();
    }

    private TerrariaLoadingConfig() {
    }
}
