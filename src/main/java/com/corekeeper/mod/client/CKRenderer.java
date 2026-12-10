package com.corekeeper.mod.client;

import com.corekeeper.mod.CoreKeeperMod;
import com.corekeeper.mod.data.Defs.MobDef;
import com.corekeeper.mod.entity.CKMob;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public class CKRenderer extends MobRenderer<CKMob, CKModel> {
    final MobDef def; final ResourceLocation tex; final ResourceLocation glowTex;

    public static ModelLayerLocation layer(String id) { return new ModelLayerLocation(new ResourceLocation(CoreKeeperMod.ID, id), "main"); }

    public CKRenderer(EntityRendererProvider.Context ctx, MobDef def) {
        super(ctx, new CKModel(ctx.bakeLayer(layer(def.id)), def), (float) Math.min(2.5, def.width * def.scale * 0.5));
        this.def = def;
        TexturePainter tp = new TexturePainter(def, new Layout(def));
        tex = new ResourceLocation(CoreKeeperMod.ID, "dyn/" + def.id);
        Minecraft.getInstance().getTextureManager().register(tex, new DynamicTexture(tp.main));
        if (tp.hasGlow()) {
            glowTex = new ResourceLocation(CoreKeeperMod.ID, "dyn/" + def.id + "_glow");
            Minecraft.getInstance().getTextureManager().register(glowTex, new DynamicTexture(tp.glow));
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return RenderType.eyes(glowTex); } });
        } else glowTex = null;
    }

    @Override public ResourceLocation getTextureLocation(CKMob e) { return tex; }
    @Override protected void scale(CKMob e, PoseStack ps, float pt) { float s = (float) def.scale; ps.scale(s, s, s); }
    @Override protected float getFlipDegrees(CKMob e) { return def.anims.containsKey("death") ? 0 : 90; }
    @Override public void render(CKMob e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) { if (e.burrowed()) return; super.render(e, yaw, pt, ps, buf, light); }
}
