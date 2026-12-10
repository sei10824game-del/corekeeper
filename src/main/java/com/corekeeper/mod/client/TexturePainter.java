package com.corekeeper.mod.client;

import com.corekeeper.mod.data.Defs.*;
import com.mojang.blaze3d.platform.NativeImage;

import java.util.List;

/** Paints box-UV nets procedurally: base colour + shading + pattern + noise + explicit face rects. */
public final class TexturePainter {
    public final NativeImage main, glow; final Layout lay;
    boolean anyGlow;

    public TexturePainter(MobDef d, Layout lay) {
        this.lay = lay; main = new NativeImage(lay.size, lay.size, true); glow = new NativeImage(lay.size, lay.size, true);
        int ci = 0;
        for (PartDef p : d.model.parts) for (CubeDef c : p.cubes) paint(c, lay.uv.get(c), ci++);
    }
    public boolean hasGlow() { return anyGlow; }

    static int rgb(String s) { try { return (int) Long.parseLong(s.replace("#", ""), 16) & 0xffffff; } catch (Exception e) { return 0x808080; } }
    static int abgr(int rgb, float k) {
        int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * k))), g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * k))), b = Math.min(255, Math.max(0, Math.round((rgb & 255) * k)));
        return 0xFF000000 | b << 16 | g << 8 | r;
    }
    static int hash(int x, int y, int s) { int h = x * 374761393 + y * 668265263 + s * 1274126177; h = (h ^ (h >>> 13)) * 1274126177; return h ^ (h >>> 16); }
    static int lerp(int a, int b, float f) { int r = Math.round(((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f), g = Math.round(((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f), bl = Math.round((a & 255) * (1 - f) + (b & 255) * f); return r << 16 | g << 8 | bl; }

    void paint(CubeDef c, int[] uv, int seed) {
        int w = Layout.dx(c), h = Layout.dy(c), d = Layout.dz(c), u = uv[0], v = uv[1];
        int base = rgb(c.color), c2 = c.color2 != null ? rgb(c.color2) : base;
        // face: name, x0, y0, width, height, brightness
        Object[][] faces = {
            {"top", u + d, v, w, d, 1.12f}, {"bottom", u + d + w, v, w, d, 0.62f},
            {"right", u, v + d, d, h, 0.88f}, {"front", u + d, v + d, w, h, 1.0f},
            {"left", u + d + w, v + d, d, h, 0.88f}, {"back", u + 2 * d + w, v + d, w, h, 0.8f}};
        for (Object[] f : faces) {
            String name = (String) f[0]; int x0 = (Integer) f[1], y0 = (Integer) f[2], fw = (Integer) f[3], fh = (Integer) f[4]; float br = (Float) f[5];
            for (int y = 0; y < fh; y++) for (int x = 0; x < fw; x++) {
                int col = base;
                switch (c.pattern) {
                    case "stripe" -> { if ((y / 2) % 2 == 1) col = c2; }
                    case "checker" -> { if (((x / 2) + (y / 2)) % 2 == 1) col = c2; }
                    case "gradient" -> col = lerp(base, c2, fh <= 1 ? 0 : (float) y / (fh - 1));
                    case "spots" -> { if ((hash(x / 2, y / 2, seed) & 7) == 0) col = c2; }
                    case "scales" -> { int xx = x + ((y / 2) % 2) * 1; if (xx % 3 == 0 || y % 2 == 0) col = lerp(base, c2, 0.5f); else col = base; }
                    default -> { }
                }
                float k = br * (1f + ((hash(x + x0, y + y0, seed) & 15) - 7.5f) / 7.5f * 0.07f);
                if ((x == 0 || y == 0 || x == fw - 1 || y == fh - 1) && fw > 2 && fh > 2) k *= 0.88f;
                main.setPixelRGBA(x0 + x, y0 + y, abgr(col, k));
                if (c.glow) { glow.setPixelRGBA(x0 + x, y0 + y, abgr(col, 1.0f)); anyGlow = true; }
            }
            List<Rect> rects = c.faces.get(name);
            if (rects != null) for (Rect r : rects) for (int y = r.y; y < r.y + r.h; y++) for (int x = r.x; x < r.x + r.w; x++) {
                if (x < 0 || y < 0 || x >= fw || y >= fh) continue;
                main.setPixelRGBA(x0 + x, y0 + y, abgr(rgb(r.c), 1f));
                if (r.glow) { glow.setPixelRGBA(x0 + x, y0 + y, abgr(rgb(r.c), 1f)); anyGlow = true; }
            }
        }
    }
}
