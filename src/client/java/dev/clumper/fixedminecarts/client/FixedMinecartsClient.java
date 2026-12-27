package dev.clumper.fixedminecarts.client;

import dev.clumper.fixedminecarts.FixedMinecartsMod;
import dev.clumper.fixedminecarts.network.TimeWarpResumePayload;
import dev.clumper.fixedminecarts.network.TimeWarpStatePayload;
import dev.clumper.fixedminecarts.network.TrackJumpPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.HitResult;

public class FixedMinecartsClient implements ClientModInitializer {
    private static boolean wasUpDown = false;
    private static boolean wasDownDown = false;
    private static boolean wasLeftDown = false;
    private static boolean wasRightDown = false;
    private static boolean wasUseDown = false;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(TimeWarpStatePayload.TYPE, (payload, context) -> {
            context.client().execute(() -> TimeWarpHud.updateState(payload.active(), payload.speedBlocksPerSec()));
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> TimeWarpHud.reset());

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.MISC_OVERLAYS,
                FixedMinecartsMod.id("time_warp_hud"),
                TimeWarpHud::render
        );

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
    }

    private void onClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.gui.screen() != null) {
            resetKeyStates();
            if (player == null) {
                TimeWarpHud.reset();
            }
            return;
        }

        if (!(player.getVehicle() instanceof AbstractMinecart)) {
            if (TimeWarpHud.isTimeWarpActive()) {
                TimeWarpHud.reset();
            }
            resetKeyStates();
            return;
        }

        TimeWarpHud.tick();

        // 1. Time Warp right-click resume (catches empty-hand air right-clicks as well as block/button clicks!)
        boolean useDown = client.options.keyUse.isDown();
        if (useDown && !wasUseDown && TimeWarpHud.isTimeWarpActive()) {
            // If aiming at a block (like a button or lever), delay 3 ticks so vanilla button click flips the junction first!
            boolean lookingAtBlock = client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK;
            ClientPlayNetworking.send(new TimeWarpResumePayload(lookingAtBlock ? 3 : 0));
        }
        wasUseDown = useDown;

        // 2. Mario Kart World WASD parallel track jumping (rising-edge detection so each press is one clean hop)
        boolean upDown = client.options.keyUp.isDown();
        boolean downDown = client.options.keyDown.isDown();
        boolean leftDown = client.options.keyLeft.isDown();
        boolean rightDown = client.options.keyRight.isDown();

        boolean newlyPressed = (upDown && !wasUpDown)
                || (downDown && !wasDownDown)
                || (leftDown && !wasLeftDown)
                || (rightDown && !wasRightDown);

        wasUpDown = upDown;
        wasDownDown = downDown;
        wasLeftDown = leftDown;
        wasRightDown = rightDown;

        if (newlyPressed) {
            float forward = (upDown ? 1.0f : 0.0f) - (downDown ? 1.0f : 0.0f);
            float strafe = (leftDown ? 1.0f : 0.0f) - (rightDown ? 1.0f : 0.0f);
            if (forward != 0.0f || strafe != 0.0f) {
                double yawRad = Math.toRadians(player.getYRot());
                double fwdX = -Math.sin(yawRad);
                double fwdZ = Math.cos(yawRad);
                double leftX = Math.cos(yawRad);
                double leftZ = Math.sin(yawRad);

                float worldDirX = (float) (fwdX * forward + leftX * strafe);
                float worldDirZ = (float) (fwdZ * forward + leftZ * strafe);
                ClientPlayNetworking.send(new TrackJumpPayload(worldDirX, worldDirZ));
            }
        }
    }

    private static void resetKeyStates() {
        wasUpDown = false;
        wasDownDown = false;
        wasLeftDown = false;
        wasRightDown = false;
        wasUseDown = false;
    }
}
