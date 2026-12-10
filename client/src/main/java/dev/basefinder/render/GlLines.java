package dev.basefinder.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL30;

/**
 * OpenGL line rendering with configurable width (used for ESP outlines).
 * Falls back silently to width 1 if core-profile lineWidth > 1 is unsupported.
 */
public final class GlLines {
    private static boolean shaderReady = false;
    private static float maxWidth = 1f;

    public static void begin(float width) {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            if (!shaderReady) {
                var prog = mc.getShaderProgram().getProgramManager().getOrCreate(
                        ShaderProgramKeys.POSITION_COLOR, VertexFormats.POSITION_COLOR);
                // probe max supported line width once
                java.nio.FloatBuffer buf = org.lwjgl.system.MemoryStack.stackPush().mallocFloat(1).asFloatBuffer();
                GL30.glGetFloat(GL30.GL_LINE_WIDTH_RANGE, buf);
                maxWidth = Math.max(1f, buf.get(1));
                shaderReady = true;
            }
            var prog = mc.getShaderProgram().getProgramManager().getOrCreate(
                    ShaderProgramKeys.POSITION_COLOR, VertexFormats.POSITION_COLOR);
            prog.startDrawing();
            GL30.glLineWidth(Math.min(width, maxWidth));
        } catch (Throwable t) {
            shaderReady = false;
        }
    }

    public static void end() {
        try {
            MinecraftClient.getInstance().getShaderProgram()
                    .getProgramManager().endCurrent();
            GL30.glLineWidth(1f);
        } catch (Throwable ignored) {}
    }

    /** Immediate-mode fallback drawing of a box outline (no batching, small counts only). */
    public static void drawBoxImmediate(org.joml.Matrix4f m, net.minecraft.util.math.Box b, int argb) {
        var buf = GL30.glGenBuffers();
        var vao = GL30.glGenVertexArrays();
        try {
            float r = ((argb >> 16) & 0xFF) / 255f, g = ((argb >> 8) & 0xFF) / 255f,
                  bl = (argb & 0xFF) / 255f, a = ((argb >>> 24) & 0xFF) / 255f;
            float[] v = edges(m, b, r, g, bl, a);
            GL30.glBindVertexArray(vao);
            int vbo = GL30.glGenBuffers();
            GL30.glBindBuffer(GL30.GL_ARRAY_BUFFER, vbo);
            GL30.glBufferData(GL30.GL_ARRAY_BUFFER, v, GL30.GL_STREAM_DRAW);
            GL30.glEnableVertexAttribArray(0);
            GL30.glVertexAttribPointer(0, 3, GL30.GL_FLOAT, false, 28, 0);
            GL30.glEnableVertexAttribArray(2);
            GL30.glVertexAttribPointer(2, 4, GL30.GL_FLOAT, false, 28, 12);
            GL30.glDrawArrays(GL30.GL_LINES, 0, v.length / 7);
            GL30.glDisableVertexAttribArray(0);
            GL30.glDisableVertexAttribArray(2);
            GL30.glDeleteBuffers(vbo);
        } finally {
            GL30.glBindVertexArray(0);
            GL30.glDeleteBuffers(buf);
            GL30.glDeleteVertexArrays(vao);
        }
    }

    private static float[] edges(org.joml.Matrix4f mat, net.minecraft.util.math.Box b,
                                 float r, float g, float bl, float a) {
        float[][] pts = {
                {(float) b.minX, (float) b.minY, (float) b.minZ},
                {(float) b.maxX, (float) b.minY, (float) b.minZ},
                {(float) b.maxX, (float) b.minY, (float) b.maxZ},
                {(float) b.minX, (float) b.minY, (float) b.maxZ},
                {(float) b.minX, (float) b.maxY, (float) b.minZ},
                {(float) b.maxX, (float) b.maxY, (float) b.minZ},
                {(float) b.maxX, (float) b.maxY, (float) b.maxZ},
                {(float) b.minX, (float) b.maxY, (float) b.maxZ},
        };
        int[][] e = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
        float[] out = new float[e.length * 2 * 7];
        int i = 0;
        org.joml.Vector4f tmp = new org.joml.Vector4f();
        for (int[] pair : e) {
            for (int idx : pair) {
                tmp.set(pts[idx][0], pts[idx][1], pts[idx][2], 1f);
                mat.transform(tmp);
                out[i++] = tmp.x; out[i++] = tmp.y; out[i++] = tmp.z;
                out[i++] = r; out[i++] = g; out[i++] = bl; out[i++] = a;
            }
        }
        return out;
    }
}
