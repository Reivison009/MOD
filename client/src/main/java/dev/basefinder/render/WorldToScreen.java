package dev.basefinder.render;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Projects world positions to screen space and draws entity labels.
 * Uses the camera + projection matrices from the WorldRenderContext.
 */
public final class WorldToScreen {

    /** Returns screen coords (scaled GUI pixels) or null if behind camera/off-screen. */
    public static Vec3d project(WorldRenderContext ctx, Vec3d worldPos) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = ctx.camera();
        Vec3d camPos = cam.getPos();
        MatrixStack ms = ctx.matrixStack();
        Matrix4f model = ms.peek().getPositionMatrix();
        Matrix4f proj = ctx.projectionMatrix();

        float tick = mc.getRenderTickCounter().getTickDelta(true);
        Vec3d rel = worldPos.subtract(camPos);

        // model matrix is a pure translation by -camPos in world render stacks;
        // applying it keeps this correct even if that changes.
        org.joml.Vector4f v = new org.joml.Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1f);
        model.transform(v);
        proj.transform(v);
        if (v.w <= 0) return null;

        float ndcX = v.x / v.w;
        float ndcY = v.y / v.w;
        if (ndcX < -1 || ndcX > 1 || ndcY < -1 || ndcY > 1) return null;

        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        double sx = (ndcX * 0.5 + 0.5) * sw;
        double sy = (1.0 - (ndcY * 0.5 + 0.5)) * sh;
        return new Vec3d(sx, sy, 0);
    }

    /** Draw a shadowed centered label at screen coords with background. */
    public static void drawLabel(DrawContext ctx, TextRenderer tr, String text,
                                 double cx, double cy, int textColor, int bgColor) {
        int w = tr.getWidth(text);
        int x = (int) (cx - w / 2.0);
        int y = (int) cy;
        if (bgColor != 0) ctx.fill(x - 2, y - 1, x + w + 2, y + tr.fontHeight + 1, bgColor);
        ctx.drawTextWithShadow(tr, text, x, y, textColor);
    }

    /** Screen-space tracer line from an anchor to a projected point. */
    public static void drawLine(DrawContext ctx, double x1, double y1, double x2, double y2, int color) {
        // simple Bresenham-ish thin line via fill segments
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.sqrt(dx * dx + dy * dy);
        if (len < 1) return;
        int steps = (int) Math.min(len, 512);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int px = (int) (x1 + dx * t);
            int py = (int) (y1 + dy * t);
            ctx.fill(px, py, px + 1, py + 1, color);
        }
    }
}
