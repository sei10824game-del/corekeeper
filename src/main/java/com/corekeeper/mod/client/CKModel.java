package com.corekeeper.mod.client;

import com.corekeeper.mod.data.Defs.*;
import com.corekeeper.mod.entity.CKMob;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

import java.util.*;

public class CKModel extends EntityModel<CKMob> {
    final ModelPart root; final MobDef def; final Map<String, ModelPart> parts = new HashMap<>();

    public CKModel(ModelPart root, MobDef def) {
        this.root = root; this.def = def;
        for (PartDef p : def.model.parts) parts.put(p.name, find(root, p));
    }
    ModelPart find(ModelPart r, PartDef p) {
        List<String> chain = new ArrayList<>(); PartDef c = p;
        while (c != null) { chain.add(0, c.name); final String par = c.parent; c = par == null ? null : def.model.parts.stream().filter(x -> x.name.equals(par)).findFirst().orElse(null); }
        ModelPart m = r; for (String n : chain) m = m.getChild(n); return m;
    }

    public static LayerDefinition createLayer(MobDef d) {
        Layout lay = new Layout(d);
        MeshDefinition mesh = new MeshDefinition(); PartDefinition rootDef = mesh.getRoot();
        Map<String, PartDefinition> built = new HashMap<>();
        List<PartDef> todo = new ArrayList<>(d.model.parts);
        while (!todo.isEmpty()) {
            boolean prog = false;
            for (Iterator<PartDef> it = todo.iterator(); it.hasNext(); ) {
                PartDef p = it.next();
                if (p.parent != null && !built.containsKey(p.parent)) continue;
                PartDef par = p.parent == null ? null : d.model.parts.stream().filter(x -> x.name.equals(p.parent)).findFirst().get();
                float ox = p.pivot[0] - (par == null ? 0 : par.pivot[0]), oy = par == null ? 24 - p.pivot[1] : par.pivot[1] - p.pivot[1], oz = p.pivot[2] - (par == null ? 0 : par.pivot[2]);
                CubeListBuilder cb = CubeListBuilder.create();
                for (CubeDef c : p.cubes) {
                    int[] uv = lay.uv.get(c);
                    cb.texOffs(uv[0], uv[1]).addBox(c.from[0] - p.pivot[0], p.pivot[1] - (c.from[1] + c.size[1]), c.from[2] - p.pivot[2], c.size[0], c.size[1], c.size[2], new CubeDeformation(c.inflate));
                }
                PartDefinition pd = (p.parent == null ? rootDef : built.get(p.parent)).addOrReplaceChild(p.name, cb, PartPose.offsetAndRotation(ox, oy, oz, (float) Math.toRadians(p.rot[0]), (float) Math.toRadians(p.rot[1]), (float) Math.toRadians(p.rot[2])));
                built.put(p.name, pd); it.remove(); prog = true;
            }
            if (!prog) throw new IllegalStateException("Bad part parent in " + d.id);
        }
        return LayerDefinition.create(mesh, lay.size, lay.size);
    }

    // ---------- animation ----------
    @Override public void setupAnim(CKMob e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        for (ModelPart p : parts.values()) { p.resetPose(); p.xScale = p.yScale = p.zScale = 1; }
        ModelPart head = parts.get(def.model.head);
        if (head != null && e.deathTime == 0 && !e.burrowed()) { head.yRot += (float) Math.toRadians(Mth.clamp(headYaw, -50, 50)); head.xRot += (float) Math.toRadians(Mth.clamp(headPitch, -35, 35)); }
        AnimDef idle = def.anims.get("idle");
        if (idle != null) apply(idle, age % Math.max(1, idle.length), 1, false);
        AnimDef walk = def.anims.get("walk");
        if (walk != null && limbSwingAmount > 0.01f) apply(walk, (limbSwing / 9.4248f * walk.length) % walk.length, Math.min(1, limbSwingAmount * 2.5f), false);
        AnimDef spawn = def.anims.get("spawn");
        if (spawn != null && e.tickCount < spawn.length) apply(spawn, age, 1, true);
        int ai = e.attackIndex();
        if (ai >= 0 && ai < def.attacks.size()) {
            AttackDef a = def.attacks.get(ai); AnimDef an = a.anim == null ? null : def.anims.get(a.anim);
            if (an != null) {
                float t = age - e.clientAtkStart, w = Math.min(1, t / Math.max(1, an.blend));
                float left = a.duration - t; if (left < an.blend) w = Math.min(w, Math.max(0, left / Math.max(1, an.blend)));
                apply(an, Math.min(t, an.length), Math.max(0, w), true);
            }
        }
        AnimDef death = def.anims.get("death");
        if (death != null && e.deathTime > 0) apply(death, Math.min(e.deathTime + (age - e.tickCount), death.length), 1, true);
    }

    void apply(AnimDef an, float t, float w, boolean blend) {
        for (Map.Entry<String, Track> en : an.tracks.entrySet()) {
            ModelPart p = parts.get(en.getKey()); if (p == null) continue; Track tr = en.getValue();
            float[] r = sample(tr.kRot, t, an.loop), q = sample(tr.kPos, t, an.loop), s = sample(tr.kScale, t, an.loop);
            if (r != null) { p.xRot = mix(p.xRot, ini(p).xRot + rad(r[0]), p.xRot + rad(r[0]), w, blend); p.yRot = mix(p.yRot, ini(p).yRot + rad(r[1]), p.yRot + rad(r[1]), w, blend); p.zRot = mix(p.zRot, ini(p).zRot + rad(r[2]), p.zRot + rad(r[2]), w, blend); }
            if (q != null) { p.x = mix(p.x, ini(p).x + q[0], p.x + q[0], w, blend); p.y = mix(p.y, ini(p).y - q[1], p.y - q[1], w, blend); p.z = mix(p.z, ini(p).z + q[2], p.z + q[2], w, blend); }
            if (s != null) { p.xScale = mix(p.xScale, s[0], p.xScale * (1 + (s[0] - 1) * w), w, blend); p.yScale = mix(p.yScale, s[1], p.yScale * (1 + (s[1] - 1) * w), w, blend); p.zScale = mix(p.zScale, s[2], p.zScale * (1 + (s[2] - 1) * w), w, blend); }
        }
    }
    static float rad(float d) { return d * Mth.DEG_TO_RAD; }
    /** blend=true: override toward absolute pose by weight; blend=false: additive layer. */
    static float mix(float cur, float absTarget, float additive, float w, boolean blend) { return blend ? Mth.lerp(w, cur, absTarget) : additive; }
    PartPose ini(ModelPart p) { return p.getInitialPose(); }

    static float[] sample(Key[] k, float t, boolean loop) {
        if (k == null || k.length == 0) return null;
        if (t <= k[0].t) return k[0].v;
        for (int i = 0; i < k.length - 1; i++) {
            Key a = k[i], b = k[i + 1];
            if (t < b.t) { float f = ease(b.ease, (t - a.t) / Math.max(1e-4f, b.t - a.t)); return new float[]{Mth.lerp(f, a.v[0], b.v[0]), Mth.lerp(f, a.v[1], b.v[1]), Mth.lerp(f, a.v[2], b.v[2])}; }
        }
        return k[k.length - 1].v;
    }

    static float ease(String n, float x) {
        x = Mth.clamp(x, 0, 1);
        switch (n) {
            case "in": return x * x * x;
            case "out": return 1 - (float) Math.pow(1 - x, 3);
            case "inout": return x < .5f ? 4 * x * x * x : 1 - (float) Math.pow(-2 * x + 2, 3) / 2;
            case "sine": return -(Mth.cos((float) Math.PI * x) - 1) / 2;
            case "quint_out": return 1 - (float) Math.pow(1 - x, 5);
            case "expo_out": return x >= 1 ? 1 : 1 - (float) Math.pow(2, -10 * x);
            case "back": { float c1 = 1.70158f, c3 = c1 + 1; return 1 + c3 * (float) Math.pow(x - 1, 3) + c1 * (float) Math.pow(x - 1, 2); }
            case "bounce": { float n1 = 7.5625f, d1 = 2.75f; if (x < 1 / d1) return n1 * x * x; if (x < 2 / d1) { x -= 1.5f / d1; return n1 * x * x + .75f; } if (x < 2.5 / d1) { x -= 2.25f / d1; return n1 * x * x + .9375f; } x -= 2.625f / d1; return n1 * x * x + .984375f; }
            case "elastic": { if (x == 0 || x == 1) return x; return (float) (Math.pow(2, -10 * x) * Math.sin((x * 10 - .75) * (2 * Math.PI / 3)) + 1); }
            case "step": return x < 1 ? 0 : 1;
            default: return x;
        }
    }

    @Override public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) { root.render(ps, vc, light, overlay, r, g, b, a); }
}
