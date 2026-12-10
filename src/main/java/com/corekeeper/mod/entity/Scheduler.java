package com.corekeeper.mod.entity;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.*;

/** Runs multi-tick event timelines for weapons (mobs run their own). */
public class Scheduler {
    record Run(ServerLevel level, UUID caster, List<JsonObject> events, double base, int end, int[] t, UUID target) {}
    static final List<Run> RUNS = new ArrayList<>();

    public static void start(ServerLevel level, LivingEntity caster, double base, List<JsonObject> events) {
        if (events.isEmpty()) return;
        int end = 0;
        for (JsonObject e : events) end = Math.max(end, e.has("to") ? e.get("to").getAsInt() : e.has("t") ? e.get("t").getAsInt() : e.has("from") ? e.get("from").getAsInt() : 0);
        LivingEntity tgt = pickTarget(level, caster);
        Run r = new Run(level, caster.getUUID(), events, base, end, new int[]{0}, tgt != null ? tgt.getUUID() : null);
        step(r); if (r.t[0] <= end) RUNS.add(r);
    }

    static LivingEntity pickTarget(ServerLevel level, LivingEntity c) {
        Vec3 look = c.getLookAngle(), eye = c.getEyePosition(); LivingEntity best = null; double bd = 1e9;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(24), x -> Actions.isFoe(c, x))) {
            Vec3 to = e.getEyePosition().subtract(eye); double d = to.length();
            if (d > 24 || to.normalize().dot(look) < 0.94) continue;
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    static void step(Run r) {
        if (!(r.level.getEntity(r.caster) instanceof LivingEntity c) || !c.isAlive()) { r.t[0] = r.end + 1; return; }
        LivingEntity tgt = r.target != null && r.level.getEntity(r.target) instanceof LivingEntity x ? x : null;
        Actions.tickEvents(new Actions.Ctx(r.level, c, tgt, r.base), r.events, r.t[0]++);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || RUNS.isEmpty()) return;
        for (Iterator<Run> it = RUNS.iterator(); it.hasNext(); ) { Run r = it.next(); step(r); if (r.t[0] > r.end) it.remove(); }
    }
}
