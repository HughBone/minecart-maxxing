package dev.clumper.fixedminecarts.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;

/**
 * Renders:
 * 1) A subtle translucent Time Warp vignette + prompt while slowed down at a Time Warp Rail.
 * 2) A compact speedometer when riding a fast minecart (> 10 b/s).
 */
public final class TimeWarpHud {
    private static boolean timeWarpActive = false;
    private static float lastSpeedBps = 0.0f;
    private static int warpTicks = 0;

    public static void updateState(boolean active, float speedBlocksPerSec) {
        if (active && !timeWarpActive) {
            warpTicks = 0;
        }
        timeWarpActive = active;
        lastSpeedBps = speedBlocksPerSec;
    }

    public static boolean isTimeWarpActive() {
        return timeWarpActive;
    }

    public static void tick() {
        if (timeWarpActive) {
            warpTicks++;
        } else {
            warpTicks = 0;
        }
    }

    public static void reset() {
        timeWarpActive = false;
        lastSpeedBps = 0.0f;
        warpTicks = 0;
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        if (!(client.player.getVehicle() instanceof AbstractMinecart)) {
            return;
        }

        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Font font = client.font;

        if (timeWarpActive) {
            // Subtle cool cyan/amethyst time-warp screen border tint
            int pulseAlpha = 26 + (int) (Math.sin(warpTicks * 0.25) * 10);
            int tintColor = (pulseAlpha << 24) | 0x3BD6F5;
            int border = 14;
            graphics.fill(0, 0, width, border, tintColor);
            graphics.fill(0, height - border, width, height, tintColor);
            graphics.fill(0, border, border, height - border, tintColor);
            graphics.fill(width - border, border, width, height - border, tintColor);

            String title = "TIME WARP";
            String hint = "Right-click a button to switch tracks, or right-click anywhere to resume";
            int centerX = width / 2;
            int baseY = height / 2 - 44;

            graphics.centeredText(font, title, centerX, baseY, 0xFF74F0FF);
            graphics.centeredText(font, hint, centerX, baseY + 12, 0xFFE5F9FF);
        } else if (lastSpeedBps > 9.5f) {
            String speedText = String.format("%.1f b/s", lastSpeedBps);
            int color = lastSpeedBps >= 36.0f ? 0xFFFF9E5E : (lastSpeedBps >= 16.0f ? 0xFF66F0FF : 0xFFE0E0E0);
            graphics.centeredText(font, speedText, width / 2, height - 56, color);
        }
    }

    private TimeWarpHud() {
    }
}
