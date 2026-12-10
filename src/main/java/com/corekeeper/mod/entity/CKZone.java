package com.corekeeper.mod.entity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.*;

/** Ground zone: arms after delay, then runs its events every interval for duration ticks. Purely server-logic + client particles. */
public class CKZone extends Entity {
    static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CKZone.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(CKZone.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Boolean> ARMED = SynchedEntityData.defineId(CKZone.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<String> VISUAL = SynchedEntityData.defineId(CKZone.class, EntityDataSerializers.STRING);

    UUID ownerId; double base; int dur = 100, delay = 0, every = 10; List<JsonObject> events = new ArrayList<>(); float yaw0;

    public CKZone(EntityType<?> t, Level l) { super(t, l); noPhysics = true; }

    public void init(LivingEntity owner, double base, JsonObject e, float yaw) {
        ownerId = owner != null ? owner.getUUID() : null; this.base = base; yaw0 = yaw;
        dur = Actions.i(e, "dur", 100); delay = Actions.i(e, "delay", 0); every = Math.max(1, Actions.i(e, "every", 10));
        entityData.set(RADIUS, (float) Actions.d(e, "radius", 3)); entityData.set(COLOR, Actions.parseColor(Actions.s(e, "color", "#ff3300")));
        entityData.set(VISUAL, Actions.s(e, "visual", "ring"));
        if (e.has("events")) for (JsonElement x : e.getAsJsonArray("events")) events.add(x.getAsJsonObject());
    }

    @Override protected void defineSynchedData() { entityData.define(COLOR, 0xff3300); entityData.define(RADIUS, 3f); entityData.define(ARMED, false); entityData.define(VISUAL, "ring"); }

    @Override public void tick() {
        super.tick();
        float r = entityData.get(RADIUS); int col = entityData.get(COLOR); boolean armed = entityData.get(ARMED);
        if (level().isClientSide) {
            var po = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f), armed ? 1.1f : 0.7f);
            String vis = entityData.get(VISUAL);
            if (!vis.equals("none")) {
                for (int k = 0; k < Math.max(8, r * 4); k++) { double a = random.nextDouble() * 6.283, rr = vis.equals("fill") || armed ? Math.sqrt(random.nextDouble()) * r : r; if (vis.equals("ring") && !armed) rr = r; level().addParticle(po, getX() + Math.cos(a) * rr, getY() + 0.1, getZ() + Math.sin(a) * rr, 0, armed ? 0.03 : 0, 0); }
            }
            return;
        }
        if (tickCount == delay) entityData.set(ARMED, true);
        if (tickCount > delay && (tickCount - delay) % every == 0) {
            ServerLevel sl = (ServerLevel) level();
            LivingEntity owner = ownerId != null && sl.getEntity(ownerId) instanceof LivingEntity o ? o : null;
            Actions.Ctx c = new Actions.Ctx(sl, owner, null, base).at(position(), yaw0);
            for (JsonObject e : events) { if (!e.has("radius") && e.get("do").getAsString().equals("aoe")) e.addProperty("radius", r); Actions.run(c, e); }
        }
        if (tickCount >= delay + dur) discard();
    }

    @Override protected void readAdditionalSaveData(CompoundTag t) { discard(); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isPickable() { return false; }
}
