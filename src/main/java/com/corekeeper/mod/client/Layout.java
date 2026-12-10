package com.corekeeper.mod.client;

import com.corekeeper.mod.data.Defs.*;
import java.util.*;

/** Packs every cube's box-UV net into one texture. Shared by model builder and painter. */
public final class Layout {
    public final Map<CubeDef, int[]> uv = new IdentityHashMap<>();
    public int size = 64;
    public Layout(MobDef d) {
        List<CubeDef> cubes = new ArrayList<>();
        for (PartDef p : d.model.parts) cubes.addAll(p.cubes);
        for (int s = 32; ; s *= 2) {
            uv.clear(); int x = 0, y = 0, rowH = 0; boolean ok = true;
            for (CubeDef c : cubes) {
                int w = 2 * (dz(c) + dx(c)), h = dz(c) + dy(c);
                if (x + w > s) { x = 0; y += rowH; rowH = 0; }
                if (y + h > s || w > s) { ok = false; break; }
                uv.put(c, new int[]{x, y}); x += w; rowH = Math.max(rowH, h);
            }
            if (ok) { size = s; break; }
        }
    }
    public static int dx(CubeDef c) { return (int) Math.ceil(c.size[0]); }
    public static int dy(CubeDef c) { return (int) Math.ceil(c.size[1]); }
    public static int dz(CubeDef c) { return (int) Math.ceil(c.size[2]); }
}
