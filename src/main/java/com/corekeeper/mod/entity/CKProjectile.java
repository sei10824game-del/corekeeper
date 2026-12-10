package com.corekeeper.mod.entity;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

import java.util.*;

/** Generic data-driven projectile. Params come from a "projectile" event (see SCHEMA.md). */
public class CKProjectile extends Entity {
    static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CKProjectile.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(CKProjectile.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<String> STYLE = SynchedEntityData.defineId(CKProjectile.class, EntityDataSerializers.STRING);

    UUID ownerId, targetId; double base; JsonObject cfg = new JsonObject();
    int life = 60, pierce = 0, bounces = 0; double gravity = 0, drag = 0.0, homing = 0; boolean hitBlocks = true;
    List<JsonObject> onHit = new ArrayList<>(), onTick = new ArrayList<>(); Set<Integer> hitIds = new HashSet<>();
    String particle = null; int pcolor = 0xffffff; int age2;

    public CKProjectile(EntityType<?> t, Level l) { super(t, l); noPhysics = true; }

    public int color() { return entityData.get(COLOR); }
    public float size() { return entityData.get(SIZE); }
    public String style() { return entityData.get(STYLE); }

    public void init(LivingEntity owner, LivingEntity target, double base, JsonObject e, Vec3 vel) {
        this.ownerId = owner != null ? owner.getUUID() : null; this.targetId = target != null ? target.getUUID() : null;
        this.base = base; this.cfg = e; setDeltaMovement(vel);
        life = Actions.i(e, "life", 60); pierce = Actions.i(e, "pierce", 0); bounces = Actions.i(e, "bounce", 0);
        gravity = Actions.d(e, "gravity", 0); drag = Actions.d(e, "drag", 0); homing = Actions.d(e, "homing", 0);
        hitBlocks = Actions.b(e, "hit_blocks", true);
        entityData.set(COLOR, Actions.parseColor(Actions.s(e, "color", "#ffffff")));
        entityData.set(SIZE, (float) Actions.d(e, "size", 0.4));
        entityData.set(STYLE, Actions.s(e, "style", "orb"));
        particle = e.has("trail") ? e.get("trail").getAsString() : "dust";
        for (JsonElement x : e.has("on_hit") ? e.getAsJsonArray("on_hit") : new com.google.gson.JsonArray()) onHit.add(x.getAsJsonObject());
        for (JsonElement x : e.has("on_tick") ? e.getAsJsonArray("on_tick") : new com.google.gson.JsonArray()) onTick.add(x.getAsJsonObject());
        Vec3 v = vel; setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z))); setXRot((float) Math.toDegrees(Math.atan2(-v.y, Math.sqrt(v.x * v.x + v.z * v.z))));
    }

    @Override protected void defineSynchedData() { entityData.define(COLOR, 0xffffff); entityData.define(SIZE, 0.4f); entityData.define(STYLE, "orb"); }

    @Override public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        if (level().isClientSide) {
            int c = color(); float s = size();
            if (!style().equals("none")) level().addParticle(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f), Math.max(0.6f, s * 2)), getX(), getY(), getZ(), 0, 0, 0);
            setPos(getX() + v.x, getY() + v.y, getZ() + v.z); return;
        }
        ServerLevel sl = (ServerLevel) level();
        LivingEntity owner = ownerId != null && sl.getEntity(ownerId) instanceof LivingEntity o ? o : null;
        if (homing > 0 && targetId != null && sl.getEntity(targetId) instanceof LivingEntity t && t.isAlive()) {
            Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(position()).normalize();
            double sp = v.length(); v = v.scale(1 - homing).add(to.scale(sp * homing)); v = v.normalize().scale(sp);
        }
        v = v.add(0, -gravity, 0).scale(1 - drag); setDeltaMovement(v);
        Vec3 from = position(), to = from.add(v);
        if (hitBlocks) {
            BlockHitResult br = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (br.getType() != HitResult.Type.MISS) {
                if (bounces-- > 0) { Direction.Axis ax = br.getDirection().getAxis(); setDeltaMovement(ax == Direction.Axis.X ? -v.x : v.x, ax == Direction.Axis.Y ? -v.y * 0.8 : v.y, ax == Direction.Axis.Z ? -v.z : v.z); }
                else { impact(owner, br.getLocation(), null); return; }
            }
        }
        Actions.Ctx c0 = new Actions.Ctx(sl, owner, null, base);
        for (LivingEntity le : sl.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(size() * 0.6 + 0.15), e -> Actions.isFoe(owner, e) && !hitIds.contains(e.getId()))) {
            hitIds.add(le.getId());
            if (owner == null || Actions.isFoe(owner, le)) {
                Actions.Ctx c = new Actions.Ctx(sl, owner, le, base); c.source = this; c.origin = position(); c.yaw = getYRot();
                if (cfg.has("dmg") || cfg.has("dmg_abs") || !cfg.has("no_dmg")) Actions.hit(c, cfg, le, position().subtract(v));
            }
            if (pierce-- <= 0) { impact(owner, position(), le); return; }
        }
        setPos(to.x, to.y, to.z);
        setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z))); setXRot((float) Math.toDegrees(Math.atan2(-v.y, Math.sqrt(v.x * v.x + v.z * v.z))));
        if (!onTick.isEmpty()) { Actions.Ctx c = new Actions.Ctx(sl, owner, null, base).at(position(), getYRot()); c.source = this; Actions.tickEvents(c, onTick, ++age2); }
        if (--life <= 0) impact(owner, position(), null);
    }

    void impact(LivingEntity owner, Vec3 at, LivingEntity direct) {
        ServerLevel sl = (ServerLevel) level();
        if (!onHit.isEmpty()) {
            Actions.Ctx c = new Actions.Ctx(sl, owner, direct, base).at(at, getYRot()); c.source = this;
            for (JsonObject e : onHit) Actions.run(c, e);
        }
        discard();
    }

    @Override protected void readAdditionalSaveData(CompoundTag t) { discard(); }
    @Override protected void addAdditionalSaveData(CompoundTag t) { }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isPickable() { return false; }
}
