package com.corekeeper.mod.entity;

import com.corekeeper.mod.CoreKeeperMod;
import com.corekeeper.mod.data.Defs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** -Dck.selftest=true : spawn each mob, run every attack timeline against a dummy, log failures, stop server. */
public class SelfTest {
    @SubscribeEvent public void started(ServerStartedEvent ev) {
        if (!Boolean.getBoolean("ck.selftest")) return;
        ServerLevel lvl = ev.getServer().overworld(); int bad = 0, atk = 0;
        for (var en : CoreKeeperMod.MOB_TYPES.entrySet()) {
            try {
                CKMob m = en.getValue().get().create(lvl); m.moveTo(0.5, 80, 0.5, 0, 0); lvl.addFreshEntity(m);
                LivingEntity dummy = EntityType.ZOMBIE.create(lvl); dummy.moveTo(0.5, 80, 3.5, 0, 0); lvl.addFreshEntity(dummy);
                m.setTarget(dummy);
                for (int i = 0; i < m.def.attacks.size(); i++) {
                    m.startAttack(i, dummy);
                    for (int t = 0; t < m.def.attacks.get(i).duration + 2; t++) { m.tickAttack(i, dummy); if (m.attackIndex() < 0) break; }
                    atk++; m.setHealth(m.getMaxHealth()); dummy.setHealth(dummy.getMaxHealth()); dummy.moveTo(0.5, 80, 3.5);
                }
                for (int t = 0; t < 40; t++) m.tick();
                m.discard(); dummy.discard();
            } catch (Throwable t) { bad++; CoreKeeperMod.LOGGER.error("SELFTEST FAIL {}", en.getKey(), t); }
        }
        CoreKeeperMod.LOGGER.info("SELFTEST DONE mobs={} attacks={} failures={}", CoreKeeperMod.MOB_TYPES.size(), atk, bad);
        ev.getServer().halt(false);
    }
}
