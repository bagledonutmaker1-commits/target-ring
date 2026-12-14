package dev.targetring;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class TargetRingClient implements ClientModInitializer {
    // Tweak these to change how the ring looks.
    private static final double RANGE = 64.0;        // blocks
    private static final int COLOR = 0xFF00E5FF;     // ARGB
    private static final float LINE_WIDTH = 3.0f;
    private static final int SEGMENTS = 48;
    private static final double PERIOD_MS = 2000.0;  // one full up-and-down
    private static final double EXTRA_RADIUS = 0.25; // gap around the body

    @Override
    public void onInitializeClient() {
        WorldRenderEvents.END_EXTRACTION.register(context -> drawRing());
    }

    private static void drawRing() {
        Minecraft client = Minecraft.getInstance();
        Entity camera = client.getCameraEntity();
        if (client.level == null || camera == null) return;

        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Entity target = findTarget(camera, partial);
        if (target == null) return;

        Vec3 base = target.getPosition(partial);
        double phase = (System.currentTimeMillis() % (long) PERIOD_MS) / PERIOD_MS;
        double wave = (1.0 - Math.cos(phase * Math.PI * 2.0)) / 2.0; // 0 -> 1 -> 0
        double y = base.y + wave * target.getBbHeight();
        double radius = target.getBbWidth() / 2.0 + EXTRA_RADIUS;

        try (var ignored = client.levelRenderer.collectPerFrameGizmos()) {
            Vec3 previous = new Vec3(base.x + radius, y, base.z);
            for (int i = 1; i <= SEGMENTS; i++) {
                double angle = Math.PI * 2.0 * i / SEGMENTS;
                Vec3 next = new Vec3(base.x + Math.cos(angle) * radius, y, base.z + Math.sin(angle) * radius);
                Gizmos.line(previous, next, COLOR, LINE_WIDTH);
                previous = next;
            }
        }
    }

    /** The visible player under the crosshair, or null. Walls block the view. */
    private static Entity findTarget(Entity camera, float partial) {
        Vec3 eye = camera.getEyePosition(partial);
        Vec3 direction = camera.getViewVector(partial);
        Vec3 end = eye.add(direction.scale(RANGE));

        HitResult wall = camera.pick(RANGE, partial, false);
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();

        AABB search = camera.getBoundingBox().expandTowards(direction.scale(RANGE)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                camera, eye, end, search,
                e -> e instanceof Player && !e.isSpectator() && !e.isInvisible(),
                eye.distanceToSqr(end));
        return hit == null ? null : hit.getEntity();
    }
}
