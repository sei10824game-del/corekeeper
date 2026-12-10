package com.corekeeper.mod.client;

import com.corekeeper.mod.CoreKeeperMod;
import com.corekeeper.mod.data.Defs;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CoreKeeperMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        for (Defs.MobDef d : Defs.MOBS.values()) e.registerLayerDefinition(CKRenderer.layer(d.id), () -> CKModel.createLayer(d));
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        for (var en : CoreKeeperMod.MOB_TYPES.entrySet()) { Defs.MobDef d = Defs.MOBS.get(en.getKey()); e.registerEntityRenderer(en.getValue().get(), c -> new CKRenderer(c, d)); }
        e.registerEntityRenderer(CoreKeeperMod.PROJECTILE.get(), ProjectileRenderer::new);
        e.registerEntityRenderer(CoreKeeperMod.ZONE.get(), NoopRenderer::new);
    }
}
