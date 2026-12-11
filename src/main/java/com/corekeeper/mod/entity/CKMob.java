package com.corekeeper.mod.entity;

import com.corekeeper.mod.CoreKeeperMod;
import com.corekeeper.mod.data.Defs.*;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

public class CKMob extends Monster {
    static final EntityDataAccessor<Integer> ATK = SynchedEntityData.defineId(CKMob.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CKMob.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Boolean> BURROW = SynchedEntityData.defineId(CKMob.class, EntityDataSerializers.BOOLEAN);

    public final MobDef def;
    public UUID ownerUUID, summonerUUID; public boolean summoned; public int ticksToLive = -1, invulTicks;
    int atkT, globalCd; int[] cd; Vec3 lockedPos; int lastPhase = 0;
    public boolean moveStopped; // set by a stop_on_hit move; cleared when the attack ends
    final ServerBossEvent bar;
    // client animation
    public int clientAtkStart; int clientLastAtk = -1;

    public CKMob(EntityType<? extends CKMob> type, Level level) {
        super(type, level);
        this.def = com.corekeeper.mod.data.Defs.MOBS.get(ForgeRegistries.ENTITY_TYPES.getKey(type).getPath());
        this.cd = new int[def.attacks.size()];
        this.xpReward = def.xp;
        this.bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        if (def.movement.equals("fly") || def.movement.equals("hover")) { this.moveControl = new FlyingMoveControl(this, 20, true); this.setNoGravity(true); }
        if (def.fire_immune) { /* handled in fireImmune() */ }
        if (def.boss) this.setPersistenceRequired();
        if (!level.isClientSide) registerTargetGoals();
    }

    public static AttributeSupplier.Builder attrs(MobDef d) {
        var b = Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, d.health).add(Attributes.ATTACK_DAMAGE, d.damage).add(Attributes.MOVEMENT_SPEED, d.speed)
                .add(Attributes.ARMOR, d.armor).add(Attributes.KNOCKBACK_RESISTANCE, d.no_knockback ? 1 : d.knockback_resist)
                .add(Attributes.FOLLOW_RANGE, d.follow_range).add(Attributes.FLYING_SPEED, d.speed * 1.4).add(Attributes.ATTACK_KNOCKBACK, 0.3);
        return b;
    }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(ATK, -1); entityData.define(PHASE, 0); entityData.define(BURROW, false); }
    public int attackIndex() { return entityData.get(ATK); }
    public int phase() { return entityData.get(PHASE); }
    public boolean burrowed() { return entityData.get(BURROW); }
    public void setBurrowed(boolean b) { entityData.set(BURROW, b); setInvulnerable(b); }

    @Override protected PathNavigation createNavigation(Level l) {
        if (def == null) return super.createNavigation(l);
        return switch (def.movement) {
            case "fly", "hover" -> { var n = new FlyingPathNavigation(this, l); n.setCanOpenDoors(false); n.setCanFloat(true); n.setCanPassDoors(true); yield n; }
            case "swim" -> new WaterBoundPathNavigation(this, l);
            default -> super.createNavigation(l);
        };
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // target goals are added in the constructor: def is still null while Mob's constructor runs this
    }

    void registerTargetGoals() {
        if (def.docile) return;
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CKMob.class));
        if (!def.neutral) targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, e -> Actions.isFoe(this, e)));
    }

    @Override public boolean fireImmune() { return def != null && def.fire_immune || super.fireImmune(); }
    @Override public boolean canBreatheUnderwater() { return def.water_breathing || def.movement.equals("swim"); }
    @Override public boolean isPushedByFluid() { return !def.movement.equals("swim") && super.isPushedByFluid(); }
    @Override public boolean causeFallDamage(float f, float m, DamageSource s) { return false; }
    @Override protected float getStandingEyeHeight(net.minecraft.world.entity.Pose p, net.minecraft.world.entity.EntityDimensions d) { return d.height * 0.8f; }
    @Override public boolean removeWhenFarAway(double d) { return !def.boss && !isPersistenceRequired() && !summoned && super.removeWhenFarAway(d); }
    @Override public Component getTypeName() { return Component.translatable("entity.corekeeper." + def.id); }
    @Override public boolean canChangeDimensions() { return !def.boss; }

    @Override public boolean hurt(DamageSource s, float a) {
        if (invulTicks > 0 || burrowed()) return false;
        Entity src = s.getEntity();
        if (src instanceof CKMob m && Actions.ownerOf2(m) == Actions.ownerOf2(this)) return false;
        if (s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING)) return false;
        return super.hurt(s, a);
    }
    @Override public boolean doHurtTarget(Entity t) { return false; } // all damage goes through attack timelines
    @Override public void setTarget(LivingEntity t) { if (t instanceof CKMob m && !Actions.isFoe(this, m)) return; super.setTarget(t); }

    // ---------------- combat state machine ----------------
    public void faceToward(Entity t) {
        double dx = t.getX() - getX(), dz = t.getZ() - getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
        if (def.movement.equals("fly") || def.movement.equals("hover")) { /* pitch ignored */ }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { clientTick(); return; }
        if (ticksToLive > 0 && --ticksToLive == 0) { discard(); return; }
        if (invulTicks > 0) invulTicks--;
        bar.setProgress(getHealth() / getMaxHealth());
        if (def.boss && tickCount % 20 == 0) bar.setName(getDisplayName());
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i]--;
        if (globalCd > 0) globalCd--;
        updatePhase();
        LivingEntity target = getTarget();
        if (def.hover_height > 0 && def.movement.equals("hover")) { /* gentle bob handled by anim */ }
        // passive events
        if (!def.passive.isEmpty()) {
            Actions.Ctx c = ctx(target);
            for (JsonObject e : def.passive) { int ev = Math.max(1, Actions.i(e, "every", 20)); if (tickCount % ev == 0) Actions.run(c, e); }
        }
        int ai = attackIndex();
        if (ai >= 0) { tickAttack(ai, target); return; }
        if (target != null && !target.isAlive()) { setTarget(null); return; }
        if (target != null && globalCd <= 0 && !burrowed()) chooseAttack(target);
    }

    Actions.Ctx ctx(LivingEntity target) {
        Actions.Ctx c = new Actions.Ctx((ServerLevel) level(), this, target, getAttributeValue(Attributes.ATTACK_DAMAGE));
        if (lockedPos != null) c.locked = lockedPos;
        return c;
    }

    void updatePhase() {
        double f = getHealth() / getMaxHealth(); int p = 0;
        for (double th : def.phase_hp) if (f <= th) p++;
        if (p != lastPhase) {
            lastPhase = p; entityData.set(PHASE, p);
            for (int i = 0; i < def.attacks.size(); i++) if (def.attacks.get(i).on_phase == p) { forceAttack(i); break; }
        }
    }

    void forceAttack(int i) { startAttack(i, getTarget()); }

    void chooseAttack(LivingEntity target) {
        double dist = Math.sqrt(distanceToSqr(target)) - target.getBbWidth() / 2 - getBbWidth() / 2;
        double hp = getHealth() / getMaxHealth(); int phase = phase();
        List<Integer> ok = new ArrayList<>(); int total = 0;
        for (int i = 0; i < def.attacks.size(); i++) {
            AttackDef a = def.attacks.get(i);
            if (cd[i] > 0 || a.on_phase >= 0 && a.weight <= 0) continue;
            if (dist < a.min_range || dist > a.max_range || phase < a.phase_min || phase > a.phase_max || hp > a.hp_below || hp <= a.hp_above) continue;
            if (a.need_los && !hasLineOfSight(target)) continue;
            if (a.weight <= 0) continue;
            ok.add(i); total += a.weight;
        }
        if (ok.isEmpty()) return;
        int r = random.nextInt(total);
        for (int i : ok) { r -= def.attacks.get(i).weight; if (r < 0) { startAttack(i, target); return; } }
    }

    public void startAttack(int i, LivingEntity target) {
        entityData.set(ATK, i); atkT = 0; moveStopped = false; lockedPos = target != null ? target.position() : position();
        getNavigation().stop();
        if (target != null) faceToward(target);
    }

    public void tickAttack(int i, LivingEntity target) {
        AttackDef a = def.attacks.get(i);
        int faceUntil = a.face_until >= 0 ? a.face_until : firstEventTick(a);
        if (target != null && atkT <= faceUntil && !burrowed()) faceToward(target);
        if (a.stop_move) { getNavigation().stop(); Vec3 dm = getDeltaMovement(); setDeltaMovement(dm.x * 0.2, dm.y, dm.z * 0.2); }
        Actions.tickEvents(ctx(target), a.events, atkT);
        if (++atkT >= a.duration) { moveStopped = false; cd[i] = a.cooldown; globalCd = def.global_cooldown; entityData.set(ATK, -1); atkT = 0; }
    }
    static int firstEventTick(AttackDef a) { int m = a.duration; for (JsonObject e : a.events) m = Math.min(m, e.has("t") ? e.get("t").getAsInt() : e.has("from") ? e.get("from").getAsInt() : m); return m; }

    @Override public void die(DamageSource s) {
        super.die(s);
        if (!level().isClientSide && !def.on_death.isEmpty()) { Actions.Ctx c = ctx(getTarget()); for (JsonObject e : def.on_death) Actions.run(c, e); }
    }
    @Override protected void dropCustomDeathLoot(DamageSource s, int looting, boolean recent) {
        super.dropCustomDeathLoot(s, looting, recent);
        if (summoned) return;
        for (DropDef d : def.drops) {
            if (random.nextFloat() > d.chance) continue;
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(d.item.contains(":") ? d.item : "corekeeper:" + d.item));
            if (it != null && it != net.minecraft.world.item.Items.AIR) spawnAtLocation(new ItemStack(it, d.min + random.nextInt(d.max - d.min + 1)));
        }
    }

    // ---------------- boss bar / persistence ----------------
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if (def.boss) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); if (ownerUUID != null) t.putUUID("Owner", ownerUUID); if (summonerUUID != null) t.putUUID("Summoner", summonerUUID); t.putBoolean("Summoned", summoned); t.putInt("TTL", ticksToLive); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); if (t.hasUUID("Owner")) ownerUUID = t.getUUID("Owner"); if (t.hasUUID("Summoner")) summonerUUID = t.getUUID("Summoner"); summoned = t.getBoolean("Summoned"); ticksToLive = t.contains("TTL") ? t.getInt("TTL") : -1; if (def.boss) bar.setName(getDisplayName()); }

    // ---------------- sounds ----------------
    SoundEvent snd(String k, SoundEvent dflt) {
        String id = def.sounds.get(k); if (id == null) return dflt;
        SoundEvent se = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id)); return se != null ? se : dflt;
    }
    @Override protected SoundEvent getAmbientSound() { return snd("ambient", null); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return snd("hurt", net.minecraft.sounds.SoundEvents.GENERIC_HURT); }
    @Override protected SoundEvent getDeathSound() { return snd("death", net.minecraft.sounds.SoundEvents.GENERIC_DEATH); }

    // ---------------- client ----------------
    void clientTick() {
        int a = attackIndex(); if (a != clientLastAtk) { clientLastAtk = a; clientAtkStart = tickCount; }
        if (burrowed() && tickCount % 3 == 0) level().addParticle(net.minecraft.core.particles.ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 0, 0.05, 0);
    }

    // ---------------- AI goal ----------------
    class ChaseGoal extends Goal {
        ChaseGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { LivingEntity t = getTarget(); return t != null && t.isAlive() && attackIndex() < 0; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void tick() {
            LivingEntity t = getTarget(); if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            double dist = Math.sqrt(distanceToSqr(t));
            boolean fly = def.movement.equals("fly") || def.movement.equals("hover") || def.movement.equals("swim");
            double want = approach();
            double sp = fly ? 1.0 : 1.0;
            if (def.keep_distance != null && dist < def.keep_distance[0]) {
                Vec3 away = position().subtract(t.position()).normalize().scale(4).add(position());
                if (fly) getMoveControl().setWantedPosition(away.x, getY(), away.z, sp); else getNavigation().moveTo(away.x, away.y, away.z, sp);
            } else if (dist > want) {
                if (fly) getMoveControl().setWantedPosition(t.getX(), t.getY() + def.hover_height, t.getZ(), sp);
                else getNavigation().moveTo(t, sp);
            } else getNavigation().stop();
        }
        double approach() {
            if (def.keep_distance != null) return def.keep_distance[1];
            double m = 2.0; for (AttackDef a : def.attacks) if (a.max_range < 12) m = Math.max(m, a.max_range * 0.8);
            return m;
        }
    }
}
