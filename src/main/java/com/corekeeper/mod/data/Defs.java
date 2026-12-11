package com.corekeeper.mod.data;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Data definitions loaded from /ck/mobs/*.json and /ck/weapons/*.json (see SCHEMA.md). MC-independent (validator uses it too). */
public final class Defs {
    public static final Gson GSON = new GsonBuilder().setLenient().create();
    public static final Map<String, MobDef> MOBS = new LinkedHashMap<>();
    public static final Map<String, WeaponDef> WEAPONS = new LinkedHashMap<>();

    public static class Rect { public int x, y, w = 1, h = 1; public String c = "#ffffff"; public boolean glow = false; }
    public static class CubeDef {
        public float[] from = {0, 0, 0}, size = {1, 1, 1};
        public String color = "#808080", color2 = null, pattern = "none"; // none|stripe|spots|gradient|checker|scales
        public float inflate = 0; public boolean glow = false, mirror = false;
        public Map<String, List<Rect>> faces = new HashMap<>(); // front back left right top bottom
    }
    public static class PartDef {
        public String name, parent = null;
        public float[] pivot = {0, 0, 0}, rot = {0, 0, 0};
        public List<CubeDef> cubes = new ArrayList<>();
    }
    public static class ModelDef { public String head = "head"; public List<PartDef> parts = new ArrayList<>(); }

    public static class Key { public float t; public float[] v; public String ease = "linear"; }
    public static class Track { public JsonArray rot, pos, scale; public transient Key[] kRot, kPos, kScale; }
    public static class AnimDef {
        public int length = 20; public boolean loop = false; public float blend = 3;
        public Map<String, Track> tracks = new LinkedHashMap<>();
        public void compile() {
            for (Track tr : tracks.values()) { tr.kRot = keys(tr.rot); tr.kPos = keys(tr.pos); tr.kScale = keys(tr.scale); }
        }
        static Key[] keys(JsonArray a) {
            if (a == null) return null;
            Key[] k = new Key[a.size()];
            for (int i = 0; i < k.length; i++) {
                JsonArray e = a.get(i).getAsJsonArray(); Key x = new Key();
                x.t = e.get(0).getAsFloat(); JsonArray v = e.get(1).getAsJsonArray();
                x.v = new float[]{v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat()};
                if (e.size() > 2) x.ease = e.get(2).getAsString();
                k[i] = x;
            }
            Arrays.sort(k, Comparator.comparingDouble(q -> q.t));
            return k;
        }
    }

    public static class AttackDef {
        public String id, anim; public int duration = 20, cooldown = 60, weight = 1, phase_min = 0, phase_max = 99, on_phase = -1;
        public double min_range = 0, max_range = 3, hp_below = 1.01, hp_above = -1;
        public boolean need_los = false, stop_move = true; public int face_until = -1;
        public List<JsonObject> events = new ArrayList<>();
    }
    public static class DropDef { public String item; public int min = 1, max = 1; public float chance = 1f; }
    public static class SpawnDef { public JsonElement biomes = null; public int weight = 10, min = 1, max = 2; public String place = "ground"; public boolean any_light = false; public int min_y = -64, max_y = 320; }

    public static class MobDef {
        public String id, name_en, name_ja, category = "normal", movement = "ground", wiki = "";
        public double health = 20, armor = 0, damage = 3, speed = 0.25, knockback_resist = 0, follow_range = 32, scale = 1, hover_height = 0;
        public float width = 0.8f, height = 1f;
        public boolean boss = false, fire_immune = false, no_knockback = false, water_breathing = false;
        public boolean neutral = false; // only fights back after being hurt
        public boolean docile = false;  // never picks a target (wanders only)
        public int xp = 5, global_cooldown = 10;
        public double[] keep_distance = null; // [min,max] preferred range, kiting
        public double[] phase_hp = {};
        public ModelDef model = new ModelDef();
        public Map<String, AnimDef> anims = new LinkedHashMap<>();
        public List<AttackDef> attacks = new ArrayList<>();
        public List<JsonObject> passive = new ArrayList<>(), on_death = new ArrayList<>(), on_spawn = new ArrayList<>();
        public List<DropDef> drops = new ArrayList<>();
        public SpawnDef spawn = null; // null = no natural spawn (bosses, summon-only)
        public Map<String, String> sounds = new HashMap<>();
        public String egg_bg = null, egg_fg = null;
    }

    public static class WeaponDef {
        public String id, name_en, name_ja, kind = "sword", look = "straight", rarity = "common", desc_en = "", desc_ja = "", wiki = "";
        public double damage = 5, speed = 1.6, reach = 0; public int durability = 500, use_cooldown = 20, swing_cooldown = 0, enchantability = 10;
        public String[] palette = {"#c8ccd4", "#ffffff", "#6b4a2b", "#d4a017", "#44aaff"}; // blade, highlight, grip, guard, gem
        public List<JsonObject> swing_events = new ArrayList<>(), use_events = new ArrayList<>(), hit_events = new ArrayList<>();
        public boolean fire_resistant = false;
    }

    public static void load() {
        try {
            String idx = read("/ck/index.txt");
            for (String line : idx.split("\\R")) {
                line = line.trim(); if (line.isEmpty()) continue;
                String json = read("/ck/" + line);
                if (line.startsWith("mobs/")) {
                    MobDef d = GSON.fromJson(json, MobDef.class);
                    d.id = line.substring(5, line.length() - 5);
                    d.anims.values().forEach(AnimDef::compile);
                    MOBS.put(d.id, d);
                } else if (line.startsWith("weapons/")) {
                    WeaponDef d = GSON.fromJson(json, WeaponDef.class);
                    d.id = line.substring(8, line.length() - 5);
                    WEAPONS.put(d.id, d);
                }
            }
        } catch (IOException | JsonParseException e) { throw new RuntimeException("Failed loading Core Keeper data: " + e, e); }
    }

    private static String read(String path) throws IOException {
        try (InputStream in = Defs.class.getResourceAsStream(path)) {
            if (in == null) throw new FileNotFoundException(path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
