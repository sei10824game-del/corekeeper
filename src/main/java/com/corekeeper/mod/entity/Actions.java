package com.corekeeper.mod.entity;

import com.corekeeper.mod.CoreKeeperMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/** Executes data-driven "do" events (see SCHEMA.md). Used by mob attacks, weapons, projectiles and zones. */
public final class Actions {
    /** Execution context. origin/yaw may be overridden (projectile impact, zone). caster may be null. */
    public static final class Ctx {
        public final ServerLevel level; public LivingEntity caster, target; public Vec3 origin, locked; public float yaw, pitch;
        public double base = 3; public int t; public Entity source;
        public Ctx(ServerLevel l, LivingEntity caster, LivingEntity target, double base) {
            this.level = l; this.caster = caster; this.target = target; this.base = base;
            if (caster != null) { origin = caster.position(); yaw = caster.yBodyRot; pitch = caster.getXRot(); if (caster instanceof Player) yaw = caster.getYRot(); }
            else origin = Vec3.ZERO;
            locked = target != null ? target.position() : origin;
        }
        public Ctx at(Vec3 o, float yaw) { origin = o; this.yaw = yaw; return this; }
        public Vec3 fwd() { return Vec3.directionFromRotation(0, yaw); }
        public Vec3 right() { Vec3 f = fwd(); return new Vec3(-f.z, 0, f.x); }
    }

    public static double d(JsonObject e, String k, double def) { return e.has(k) ? e.get(k).getAsDouble() : def; }
    public static int i(JsonObject e, String k, int def) { return e.has(k) ? e.get(k).getAsInt() : def; }
    public static boolean b(JsonObject e, String k, boolean def) { return e.has(k) ? e.get(k).getAsBoolean() : def; }
    public static String s(JsonObject e, String k, String def) { return e.has(k) ? e.get(k).getAsString() : def; }
    static ResourceLocation rl(String s) { return s.contains(":") ? new ResourceLocation(s) : new ResourceLocation("minecraft", s); }

    /** Run all events of a timeline for tick t. */
    public static void tickEvents(Ctx c, List<JsonObject> events, int t) {
        c.t = t;
        for (JsonObject e : events) {
            if (e.has("t")) { if (e.get("t").getAsInt() == t) run(c, e); }
            else if (e.has("from")) {
                int f = e.get("from").getAsInt(), to = i(e, "to", f), ev = Math.max(1, i(e, "every", 1));
                if (t >= f && t <= to && (t - f) % ev == 0) run(c, e);
            }
        }
    }

    public static void run(Ctx c, JsonObject e) {
        String kind = s(e, "do", "");
        if (e.has("chance") && Math.random() > e.get("chance").getAsDouble()) return;
        try {
            switch (kind) {
                case "melee" -> melee(c, e);
                case "aoe" -> aoe(c, e);
                case "line" -> line(c, e);
                case "projectile" -> projectile(c, e);
                case "move" -> move(c, e);
                case "teleport" -> teleport(c, e);
                case "summon" -> summon(c, e);
                case "zone" -> zone(c, e);
                case "effect_self" -> effect(c.caster, e);
                case "heal" -> { if (c.caster != null) c.caster.heal((float) d(e, "amount", 5)); }
                case "invuln" -> { if (c.caster instanceof CKMob m) m.invulTicks = i(e, "ticks", 20); }
                case "burrow" -> { if (c.caster instanceof CKMob m) m.setBurrowed(b(e, "on", true)); }
                case "particles" -> particles(c, e, base(c, e));
                case "telegraph" -> telegraph(c, e);
                case "sound" -> sound(c, e);
                case "explode" -> { Vec3 p = base(c, e); c.level.explode(c.caster, p.x, p.y, p.z, (float) d(e, "power", 2), b(e, "fire", false), Level_NONE()); }
                case "lightning" -> lightning(c, e);
                case "pull" -> pull(c, e);
                case "launch" -> launch(c, e);
                case "face" -> { if (c.caster instanceof CKMob m && c.target != null) m.faceToward(c.target); }
                case "set_target_here" -> { if (c.target != null) c.locked = c.target.position(); }
                default -> CoreKeeperMod.LOGGER.warn("Unknown event do={}", kind);
            }
        } catch (Exception ex) { CoreKeeperMod.LOGGER.error("Event failed {}: {}", e, ex.toString()); }
    }

    static net.minecraft.world.level.Level.ExplosionInteraction Level_NONE() { return net.minecraft.world.level.Level.ExplosionInteraction.NONE; }

    // ---------- positions ----------
    /** Base position: at = self | target | locked | origin; plus ahead (forward), side, dy offsets. */
    public static Vec3 base(Ctx c, JsonObject e) {
        Vec3 p = switch (s(e, "at", "self")) {
            case "target" -> c.target != null ? c.target.position() : c.origin;
            case "locked" -> c.locked;
            default -> c.origin;
        };
        double a = d(e, "ahead", 0), sd = d(e, "side", 0), dy = d(e, "dy", 0);
        return p.add(c.fwd().scale(a)).add(c.right().scale(sd)).add(0, dy, 0);
    }

    // ---------- target filtering ----------
    public static boolean isFoe(LivingEntity caster, Entity e) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || e == caster || e instanceof ArmorStand) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        UUID owner = ownerOf(caster);
        if (caster instanceof Player cp) {
            if (e instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(cp)) return false;
            if (e instanceof Player) return false;
            if (e instanceof CKMob m && cp.getUUID().equals(m.ownerUUID)) return false;
            return true;
        }
        if (e instanceof CKMob m) return (m.ownerUUID == null) != (owner == null);
        if (owner != null && (e.getUUID().equals(owner) || e instanceof Player)) return false;
        return true;
    }
    public static UUID ownerOf(LivingEntity c) { return c instanceof CKMob m ? m.ownerUUID : null; }
    public static UUID ownerOf2(LivingEntity c) { return ownerOf(c); }

    public static List<LivingEntity> foesIn(Ctx c, AABB box) {
        return c.level.getEntitiesOfClass(LivingEntity.class, box, e -> isFoe(c.caster, e));
    }

    public static DamageSource src(Ctx c) {
        if (c.source != null && c.caster != null) return c.level.damageSources().indirectMagic(c.source, c.caster);
        if (c.caster instanceof Player p) return c.level.damageSources().playerAttack(p);
        if (c.caster != null) return c.level.damageSources().mobAttack(c.caster);
        return c.level.damageSources().magic();
    }

    /** Damage a target; applies dmg (multiplier of base) or dmg_abs, kb, effect, fire. */
    public static boolean hit(Ctx c, JsonObject e, LivingEntity v, Vec3 from) {
        float amt = e.has("dmg_abs") ? (float) d(e, "dmg_abs", 1) : (float) (c.base * d(e, "dmg", 1.0));
        if (b(e, "rehit", false)) v.invulnerableTime = 0;
        boolean ok = amt <= 0 || v.hurt(src(c), amt);
        if (!ok) return false;
        double kb = d(e, "kb", 0.4), up = d(e, "kb_up", 0.2);
        if (kb != 0 || up != 0) {
            Vec3 dir = v.position().subtract(from).multiply(1, 0, 1);
            dir = dir.lengthSqr() < 1e-4 ? c.fwd() : dir.normalize();
            v.setDeltaMovement(v.getDeltaMovement().add(dir.x * kb, up, dir.z * kb)); v.hurtMarked = true;
        }
        effect(v, e);
        if (e.has("fire")) v.setSecondsOnFire(e.get("fire").getAsInt());
        if (e.has("heal_pct") && c.caster != null) c.caster.heal(amt * (float) d(e, "heal_pct", 0.5));
        return true;
    }

    public static void effect(LivingEntity v, JsonObject e) {
        if (v == null) return;
        List<JsonObject> list = new java.util.ArrayList<>();
        if (e.has("effect") && e.get("effect").isJsonPrimitive()) list.add(e);
        if (e.has("effects")) for (JsonElement x : e.getAsJsonArray("effects")) list.add(x.getAsJsonObject());
        for (JsonObject x : list) {
            String id = x.has("effect") ? x.get("effect").getAsString() : s(x, "id", null);
            if (id == null) continue;
            MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(rl(id));
            if (me != null) v.addEffect(new MobEffectInstance(me, i(x, "dur", 100), i(x, "amp", 0)));
        }
    }

    // ---------- events ----------
    static void melee(Ctx c, JsonObject e) {
        double range = d(e, "range", 3), arc = d(e, "arc", 120), h = d(e, "height", 2.5);
        Vec3 o = base(c, e), f = c.fwd();
        AABB box = new AABB(o, o).inflate(range, 0, range).expandTowards(0, h, 0).move(0, -0.5, 0);
        int n = 0, max = i(e, "max_targets", 99);
        for (LivingEntity v : foesIn(c, box)) {
            Vec3 to = v.position().subtract(o).multiply(1, 0, 1);
            double dist = to.length() - v.getBbWidth() * 0.5;
            if (dist > range) continue;
            if (arc < 359 && to.lengthSqr() > 1e-3 && Math.toDegrees(Math.acos(Mth.clamp(f.dot(to.normalize()), -1, 1))) > arc / 2) continue;
            if (hit(c, e, v, o) && ++n >= max) break;
        }
        if (n > 0 && e.has("hit_sound")) sound(c, e, "hit_sound", o);
        if (e.has("particle")) particles(c, e, o.add(f.scale(range * 0.6)).add(0, 1, 0));
    }

    static void aoe(Ctx c, JsonObject e) {
        double r = d(e, "radius", 3), inner = d(e, "inner", 0), h = d(e, "height", 3);
        Vec3 o = base(c, e);
        for (LivingEntity v : foesIn(c, new AABB(o, o).inflate(r, 0, r).expandTowards(0, h, 0).move(0, -0.5, 0))) {
            double dist = v.position().subtract(o).multiply(1, 0, 1).length() - v.getBbWidth() * 0.4;
            if (dist > r || dist < inner) continue;
            hit(c, e, v, o);
        }
        if (e.has("particle")) {
            int n = i(e, "n", 24);
            for (int k = 0; k < n; k++) { double a = Math.PI * 2 * k / n; double rr = inner > 0 ? (inner + r) / 2 : r; particles(c, e, o.add(Math.cos(a) * rr, 0.15, Math.sin(a) * rr), 1); }
        }
        if (e.has("hit_sound") || e.has("sound")) sound(c, e, e.has("sound") ? "sound" : "hit_sound", o);
    }

    static void line(Ctx c, JsonObject e) {
        double len = d(e, "length", 8), w = d(e, "width", 1.2), h = d(e, "height", 2);
        Vec3 o = base(c, e); Vec3 dir = e.has("aim") && c.target != null ? c.target.position().subtract(o).multiply(1, 0, 1).normalize() : c.fwd();
        for (LivingEntity v : foesIn(c, new AABB(o, o.add(dir.scale(len))).inflate(w, 0, w).expandTowards(0, h, 0))) {
            Vec3 to = v.position().subtract(o); double along = to.dot(dir);
            if (along < -0.5 || along > len) continue;
            double perp = to.subtract(dir.scale(along)).multiply(1, 0, 1).length();
            if (perp <= w / 2 + v.getBbWidth() / 2) hit(c, e, v, o);
        }
        if (e.has("particle")) for (double k = 0; k < len; k += d(e, "step", 0.6)) particles(c, e, o.add(dir.scale(k)).add(0, d(e, "py", 1.0), 0), 1);
    }

    static void move(Ctx c, JsonObject e) {
        LivingEntity m = c.caster; if (m == null) return;
        if (m instanceof CKMob cm && cm.moveStopped) return; // lunge already ended on hit
        double sp = d(e, "speed", 0.8), vy = d(e, "vy", Double.NaN);
        Vec3 dir = switch (s(e, "dir", "facing")) {
            case "target" -> c.target != null ? c.target.position().subtract(m.position()).multiply(1, 0, 1).normalize() : c.fwd();
            case "away" -> c.target != null ? m.position().subtract(c.target.position()).multiply(1, 0, 1).normalize() : c.fwd().reverse();
            case "left" -> c.right().reverse(); case "right" -> c.right();
            case "up" -> Vec3.ZERO; default -> c.fwd();
        };
        if (s(e, "dir", "").equals("target_exact") && c.target != null) { /* leap landing on target */ }
        Vec3 cur = m.getDeltaMovement();
        if (b(e, "leap_to_target", false) && c.target != null) {
            Vec3 to = c.target.position().subtract(m.position()); double T = d(e, "flight", 18), g = 0.08;
            m.setDeltaMovement(to.x / T, to.y / T + 0.5 * g * T, to.z / T);
        } else {
            m.setDeltaMovement(dir.x * sp, Double.isNaN(vy) ? (b(e, "keep_y", true) ? cur.y : 0) : vy, dir.z * sp);
        }
        m.hasImpulse = true; m.hurtMarked = true;
        if (b(e, "hit", false)) { // damaging dash: hit foes touched this tick
            boolean any = false;
            for (LivingEntity v : foesIn(c, m.getBoundingBox().inflate(d(e, "hit_r", 0.6)))) any |= hit(c, e, v, m.position());
            if (any && b(e, "stop_on_hit", false) && m instanceof CKMob cm) { // end the lunge early (CK slime leap)
                cm.moveStopped = true; Vec3 v = m.getDeltaMovement(); m.setDeltaMovement(v.x * 0.1, v.y, v.z * 0.1);
            }
        }
    }

    static void teleport(Ctx c, JsonObject e) {
        LivingEntity m = c.caster; if (m == null) return;
        Vec3 p;
        switch (s(e, "to", "behind_target")) {
            case "behind_target" -> { if (c.target == null) return; p = c.target.position().subtract(Vec3.directionFromRotation(0, c.target.getYRot()).scale(d(e, "dist", 2.5))); }
            case "near_target" -> { if (c.target == null) return; double a = m.getRandom().nextDouble() * 6.283, r = d(e, "dist", 5); p = c.target.position().add(Math.cos(a) * r, 0, Math.sin(a) * r); }
            case "random" -> { double a = m.getRandom().nextDouble() * 6.283, r = d(e, "dist", 8); p = m.position().add(Math.cos(a) * r, 0, Math.sin(a) * r); }
            case "target" -> { if (c.target == null) return; p = c.target.position(); }
            default -> { p = base(c, e); }
        }
        if (e.has("particle")) particles(c, e, m.position().add(0, 1, 0));
        BlockPos bp = BlockPos.containing(p);
        for (int dy = 4; dy >= -6; dy--) { // find floor
            BlockPos q = bp.above(dy);
            if (!c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty() && c.level.noCollision(m, m.getBoundingBox().move(p.x - m.getX(), q.getY() + 1 - m.getY(), p.z - m.getZ()))) { p = new Vec3(p.x, q.getY() + 1, p.z); break; }
        }
        m.teleportTo(p.x, p.y, p.z);
        if (e.has("particle")) particles(c, e, m.position().add(0, 1, 0));
    }

    static void summon(Ctx c, JsonObject e) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(rl(s(e, "mob", "corekeeper:grub")));
        if (type == null || c.caster == null) return;
        int n = i(e, "count", 1), max = i(e, "max_alive", 99); double r = d(e, "radius", 3);
        long alive = c.level.getEntitiesOfClass(Mob.class, c.caster.getBoundingBox().inflate(48), m -> m.getType() == type && m instanceof CKMob k && c.caster.getUUID().equals(k.summonerUUID)).size();
        Vec3 o = base(c, e);
        for (int k = 0; k < n && alive < max; k++, alive++) {
            Entity en = type.create(c.level); if (!(en instanceof Mob mob)) continue;
            double a = c.caster.getRandom().nextDouble() * 6.283, rr = r * (0.4 + 0.6 * c.caster.getRandom().nextDouble());
            Vec3 p = o.add(Math.cos(a) * rr, 0, Math.sin(a) * rr);
            mob.moveTo(p.x, p.y, p.z, c.caster.getRandom().nextFloat() * 360, 0);
            if (mob instanceof CKMob ck) { ck.summonerUUID = c.caster.getUUID(); ck.ownerUUID = c.caster instanceof Player pl ? pl.getUUID() : ownerOf(c.caster); ck.ticksToLive = i(e, "lifetime", -1); ck.summoned = true; }
            mob.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
            if (c.target != null) mob.setTarget(c.target);
            c.level.addFreshEntity(mob);
            c.level.sendParticles(ParticleTypes.POOF, p.x, p.y + 0.3, p.z, 6, 0.2, 0.2, 0.2, 0.02);
        }
    }

    static void zone(Ctx c, JsonObject e) {
        CKZone z = CoreKeeperMod.ZONE.get().create(c.level); if (z == null) return;
        Vec3 p = base(c, e); z.moveTo(p.x, p.y, p.z, c.yaw, 0);
        z.init(c.caster, c.base, e, c.yaw);
        c.level.addFreshEntity(z);
    }

    static void projectile(Ctx c, JsonObject e) {
        int n = i(e, "count", 1); double spread = d(e, "spread", 0), speed = d(e, "speed", 1.0);
        String aim = s(e, "aim", c.target != null ? "target" : "facing");
        Vec3 o = base(c, e).add(0, d(e, "py", c.caster != null ? c.caster.getBbHeight() * 0.6 : 1), 0);
        boolean player = c.caster instanceof Player;
        Vec3 dir;
        switch (aim) {
            case "target" -> dir = c.target != null ? c.target.getEyePosition().subtract(o).normalize() : c.fwd();
            case "up" -> dir = new Vec3(0, 1, 0);
            case "down" -> dir = new Vec3(0, -1, 0);
            case "look" -> dir = c.caster != null ? c.caster.getLookAngle() : c.fwd();
            default -> dir = player && c.caster != null ? c.caster.getLookAngle() : c.fwd();
        }
        if (aim.equals("sky_target") && c.target != null) { o = c.target.position().add((Math.random() - .5) * d(e, "area", 4), d(e, "height", 12), (Math.random() - .5) * d(e, "area", 4)); dir = new Vec3(0, -1, 0); }
        for (int k = 0; k < n; k++) {
            Vec3 dd = dir; Vec3 start = o;
            if (aim.equals("ring")) { double a = Math.PI * 2 * k / n + Math.toRadians(d(e, "rot", 0)) + Math.toRadians(d(e, "spin", 0)) * c.t; dd = new Vec3(Math.cos(a), d(e, "vy", 0), Math.sin(a)).normalize(); }
            else if (aim.equals("random")) { double a = Math.random() * 6.283; dd = new Vec3(Math.cos(a), d(e, "vy", 0.2), Math.sin(a)).normalize(); }
            else if (n > 1 || spread > 0) {
                double ang = n > 1 ? (k - (n - 1) / 2.0) * Math.toRadians(spread) : 0;
                double cs = Math.cos(ang), sn = Math.sin(ang);
                dd = new Vec3(dir.x * cs - dir.z * sn, dir.y, dir.x * sn + dir.z * cs);
                double inacc = d(e, "inaccuracy", 0);
                if (inacc > 0) dd = dd.add((Math.random() - .5) * inacc, (Math.random() - .5) * inacc, (Math.random() - .5) * inacc);
                dd = dd.normalize();
            }
            if (b(e, "lob", false) && c.target != null) { double T = d(e, "flight", 24), g = d(e, "gravity", 0.04); Vec3 to = c.target.position().subtract(start); dd = new Vec3(to.x / T, to.y / T + 0.5 * g * T, to.z / T); speed = 1; }
            CKProjectile p = CoreKeeperMod.PROJECTILE.get().create(c.level); if (p == null) continue;
            p.moveTo(start.x, start.y, start.z);
            p.init(c.caster, c.target, c.base, e, dd.scale(speed));
            c.level.addFreshEntity(p);
        }
        if (e.has("sound")) sound(c, e, "sound", o);
    }

    static void particles(Ctx c, JsonObject e, Vec3 p) { particles(c, e, p, i(e, "n", 8)); }
    static void particles(Ctx c, JsonObject e, Vec3 p, int n) {
        ParticleOptions po = particle(s(e, "particle", "minecraft:crit"), s(e, "color", "#ffffff"), (float) d(e, "psize", 1.0));
        if (po == null) return;
        double sp = d(e, "spread", 0.3);
        c.level.sendParticles(po, p.x, p.y, p.z, n, sp, d(e, "spread_y", sp), sp, d(e, "pspeed", 0.02));
    }

    public static ParticleOptions particle(String id, String color, float size) {
        if (id.equals("dust")) { int col = parseColor(color); return new DustParticleOptions(new Vector3f(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f), size); }
        ParticleType<?> t = ForgeRegistries.PARTICLE_TYPES.getValue(rl(id));
        return t instanceof SimpleParticleType sp ? sp : null;
    }
    public static int parseColor(String s) { try { return (int) Long.parseLong(s.replace("#", ""), 16); } catch (Exception ex) { return 0xffffff; } }

    static void telegraph(Ctx c, JsonObject e) {
        Vec3 o = base(c, e); String shape = s(e, "shape", "circle"); String col = s(e, "color", "#ff2222");
        ParticleOptions po = particle("dust", col, 0.8f);
        double r = d(e, "radius", 3);
        switch (shape) {
            case "circle" -> { int n = (int) Math.max(12, r * 8); for (int k = 0; k < n; k++) { double a = Math.PI * 2 * k / n; c.level.sendParticles(po, o.x + Math.cos(a) * r, o.y + 0.1, o.z + Math.sin(a) * r, 1, 0, 0, 0, 0); } }
            case "cone" -> { double arc = Math.toRadians(d(e, "arc", 90)); Vec3 f = c.fwd(); double base = Math.atan2(f.z, f.x); int n = 14; for (int k = 0; k <= n; k++) { double a = base - arc / 2 + arc * k / n; c.level.sendParticles(po, o.x + Math.cos(a) * r, o.y + 0.1, o.z + Math.sin(a) * r, 1, 0, 0, 0, 0); } for (double q = 0.5; q < r; q += 0.7) { for (int s = -1; s <= 1; s += 2) { double a = base + s * arc / 2; c.level.sendParticles(po, o.x + Math.cos(a) * q, o.y + 0.1, o.z + Math.sin(a) * q, 1, 0, 0, 0, 0); } } }
            case "line" -> { double len = d(e, "length", 8), w = d(e, "width", 1.5); Vec3 f = c.fwd(), rt = c.right(); for (double q = 0; q <= len; q += 0.7) for (int s = -1; s <= 1; s += 2) { Vec3 p = o.add(f.scale(q)).add(rt.scale(s * w / 2)); c.level.sendParticles(po, p.x, p.y + 0.1, p.z, 1, 0, 0, 0, 0); } }
            default -> { }
        }
    }

    static void sound(Ctx c, JsonObject e) { sound(c, e, "id", base(c, e)); }
    static void sound(Ctx c, JsonObject e, String key, Vec3 p) {
        SoundEvent se = ForgeRegistries.SOUND_EVENTS.getValue(rl(s(e, key, "minecraft:entity.generic.explode")));
        if (se != null) c.level.playSound(null, p.x, p.y, p.z, se, SoundSource.HOSTILE, (float) d(e, "vol", 1), (float) d(e, "pitch", 1));
    }

    static void lightning(Ctx c, JsonObject e) {
        Vec3 p = base(c, e);
        net.minecraft.world.entity.LightningBolt lb = EntityType.LIGHTNING_BOLT.create(c.level);
        if (lb != null) { lb.moveTo(p); lb.setVisualOnly(true); c.level.addFreshEntity(lb); }
        aoe(c, e);
    }

    static void pull(Ctx c, JsonObject e) {
        Vec3 o = base(c, e); double r = d(e, "radius", 8), st = d(e, "strength", 0.3);
        for (LivingEntity v : foesIn(c, new AABB(o, o).inflate(r))) {
            Vec3 to = o.subtract(v.position()); if (to.length() < 1) continue;
            v.setDeltaMovement(v.getDeltaMovement().add(to.normalize().scale(st))); v.hurtMarked = true;
            if (e.has("dmg")) hit(c, e, v, o);
        }
    }

    static void launch(Ctx c, JsonObject e) {
        Vec3 o = base(c, e); double r = d(e, "radius", 3);
        for (LivingEntity v : foesIn(c, new AABB(o, o).inflate(r, 1, r))) { v.setDeltaMovement(v.getDeltaMovement().add(0, d(e, "vy", 0.8), 0)); v.hurtMarked = true; if (e.has("dmg")) hit(c, e, v, o); }
    }
}
