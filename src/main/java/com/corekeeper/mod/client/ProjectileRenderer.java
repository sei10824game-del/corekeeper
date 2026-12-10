package com.corekeeper.mod.client;

import com.corekeeper.mod.entity.CKProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Emissive tinted cuboid; shape per "style": orb | shard | bolt | arrow | blob | none. */
public class ProjectileRenderer extends EntityRenderer<CKProjectile> {
    static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
    public ProjectileRenderer(EntityRendererProvider.Context c) { super(c); }
    @Override public ResourceLocation getTextureLocation(CKProjectile e) { return WHITE; }

    @Override public void render(CKProjectile e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        String st = e.style(); if (st.equals("none")) return;
        float s = e.size(), lx = s, ly = s, lz = s; int col = e.color();
        switch (st) { case "shard", "bolt", "arrow" -> { lx = s * 0.35f; ly = s * 0.35f; lz = s * 2.6f; } case "blob" -> { ly = s * 0.8f; } default -> { } }
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(e.getYRot()));
        ps.mulPose(Axis.XP.rotationDegrees(e.getXRot()));
        if (st.equals("orb") || st.equals("blob")) { ps.mulPose(Axis.YP.rotationDegrees((e.tickCount + pt) * 23)); ps.mulPose(Axis.XP.rotationDegrees((e.tickCount + pt) * 17)); }
        else if (st.equals("shard")) ps.mulPose(Axis.ZP.rotationDegrees((e.tickCount + pt) * 40));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        float r = ((col >> 16) & 255) / 255f, g = ((col >> 8) & 255) / 255f, b = (col & 255) / 255f;
        box(vc, ps, lx / 2, ly / 2, lz / 2, r, g, b, 1f);
        box(vc, ps, lx / 4, ly / 4, lz / 2 + 0.01f, Math.min(1, r + .5f), Math.min(1, g + .5f), Math.min(1, b + .5f), 1f); // hot core
        ps.popPose();
    }

    static void box(VertexConsumer vc, PoseStack ps, float x, float y, float z, float r, float g, float b, float a) {
        Matrix4f m = ps.last().pose(); Matrix3f n = ps.last().normal();
        float[][] f = {{0, 0, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, -1, 1}, {0, 0, -1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1}, {1, 0, 0, 1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1}, {-1, 0, 0, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1}, {0, 1, 0, -1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1}, {0, -1, 0, -1, -1, 1, -1, -1, -1, 1, -1, -1, 1, -1, 1}};
        for (float[] q : f) for (int i = 0; i < 4; i++)
            vc.vertex(m, q[3 + i * 3] * x, q[4 + i * 3] * y, q[5 + i * 3] * z).color(r, g, b, a).uv(i == 1 || i == 2 ? 1 : 0, i >= 2 ? 1 : 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, q[0], q[1], q[2]).endVertex();
    }
}
