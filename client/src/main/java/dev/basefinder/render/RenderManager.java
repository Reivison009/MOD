package dev.basefinder.render;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Central world-space drawing helpers (ESP boxes, outlines, fills, tracers).
 * All coordinates are camera-relative like vanilla WorldRender consumers.
 */
public final class RenderManager {
    private static RenderManager instance;
    public static RenderManager get() { return instance; }

    private RenderManager() {}

    public static void init() { instance = new RenderManager(); }

    // ------------------------------------------------------------------ box fill

    /** Filled translucent box using the entity outline layer (depth-safe quads). */
    public void drawBoxFilled(VertexConsumer v, Matrix4f mat, Box box, int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        quad(v, mat, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, r, g, b, a);
    }

    private void quad(VertexConsumer vc, Matrix4f m,
                      double x1, double y1, double z1, double x2, double y2, double z2,
                      float r, float g, float b, float a) {
        // bottom
        face(vc, m, x1, y1, z1, x2, y1, z2, r, g, b, a, true);
        // top
        face(vc, m, x1, y2, z1, x2, y2, z2, r, g, b, a, false);
        // north/south
        side(vc, m, x1, y1, z1, x2, y2, z1, r, g, b, a);
        side(vc, m, x1, y1, z2, x2, y2, z2, r, g, b, a);
        // east/west
        side(vc, m, x1, y1, z1, x1, y2, z2, r, g, b, a);
        side(vc, m, x2, y1, z1, x2, y2, z2, r, g, b, a);
    }

    private void face(VertexConsumer vc, Matrix4f m, double x1, double y, double z1,
                      double x2, double z2, float r, float g, float b, float a, boolean bottom) {
        vc.vertex(m, (float) x1, (float) y, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x1, (float) y, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x2, (float) y, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x2, (float) y, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f).next();
    }

    private void side(VertexConsumer vc, Matrix4f m, double x1, double y1, double z1,
                      double x2, double y2, double z2, float r, float g, float b, float a) {
        vc.vertex(m, (float) x1, (float) y1, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x1, (float) y2, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x2, (float) y2, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f).next();
        vc.vertex(m, (float) x2, (float) y1, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f).next();
    }

    // ------------------------------------------------------------------ outline

    /** 12-edge wireframe box. */
    public void drawBoxOutline(VertexConsumer lines, Matrix4f m, Box b, int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float bl = (argb & 0xFF) / 255f;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
        line(lines, m, x0, y0, z0, x1, y0, z0, r, g, bl, a);
        line(lines, m, x0, y0, z1, x1, y0, z1, r, g, bl, a);
        line(lines, m, x1, y0, z1, x1, y0, z0, r, g, bl, a);
        line(lines, m, x1, y0, z0, x0, y0, z0, r, g, bl, a);
        line(lines, m, x0, y1, z0, x1, y1, z0, r, g, bl, a);
        line(lines, m, x0, y1, z1, x1, y1, z1, r, g, bl, a);
        line(lines, m, x1, y1, z1, x1, y1, z0, r, g, bl, a);
        line(lines, m, x1, y1, z0, x0, y1, z0, r, g, bl, a);
        line(lines, m, x0, y0, z0, x0, y1, z0, r, g, bl, a);
        line(lines, m, x1, y0, z0, x1, y1, z0, r, g, bl, a);
        line(lines, m, x1, y0, z1, x1, y1, z1, r, g, bl, a);
        line(lines, m, x0, y0, z1, x0, y1, z1, r, g, bl, a);
    }

    public void line(VertexConsumer v, Matrix4f m,
                     double x1, double y1, double z1, double x2, double y2, double z2,
                     float r, float g, float b, float a) {
        v.vertex(m, (float) x1, (float) y1, (float) z1).color(r, g, b, a).normal(0f, 1f, 0f).next();
        v.vertex(m, (float) x2, (float) y2, (float) z2).color(r, g, b, a).normal(0f, 1f, 0f).next();
    }

    /** Convenience: full ESP for a block position (outline + optional fill). */
    public void blockEsp(WorldRenderContext ctx, BlockPos pos, Vec3d cam,
                         int outlineArgb, int fillArgb, boolean fill, boolean outline) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        Box b = new Box(pos).offset(-cam.x, -cam.y, -cam.z);
        if (fill && (fillArgb >>> 24) > 0) {
            VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentCull(b));
            drawBoxFilled(vc, m, b, fillArgb);
        }
        if (outline) {
            VertexConsumer lines = ctx.consumers().getBuffer(RenderLayer.getLines());
            drawBoxOutline(lines, m, b, outlineArgb);
        }
    }

    /** Tracer line from screen center (camera) to a world point. */
    public void tracerToCamera(WorldRenderContext ctx, Vec3d targetWorld, Vec3d cam, int argb) {
        Matrix4f m = ctx.matrixStack().peek().getPositionMatrix();
        VertexConsumer lines = ctx.consumers().getBuffer(RenderLayer.getLines());
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        // start slightly in front of camera
        Camera c = ctx.camera();
        Vec3d fwd = c.getRotationVec(1.0f).multiply(0.4);
        Vec3d s = fwd;
        line(lines, m, s.x, s.y, s.z,
                targetWorld.x - cam.x, targetWorld.y - cam.y, targetWorld.z - cam.z, r, g, b, a);
    }

    /** Distance check helper squared. */
    public static boolean within(Vec3d cam, BlockPos pos, double maxDist) {
        double dx = pos.getX() + 0.5 - cam.x;
        double dy = pos.getY() + 0.5 - cam.y;
        double dz = pos.getZ() + 0.5 - cam.z;
        return dx * dx + dy * dy + dz * dz <= maxDist * maxDist;
    }
}
