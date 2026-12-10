package com.corekeeper.mod;

import com.corekeeper.mod.data.Defs;
import com.corekeeper.mod.entity.*;
import com.corekeeper.mod.item.CKWeapon;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.*;

@Mod(CoreKeeperMod.ID)
public class CoreKeeperMod {
    public static final String ID = "corekeeper";
    public static final Logger LOGGER = LogManager.getLogger(ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final Map<String, RegistryObject<EntityType<CKMob>>> MOB_TYPES = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Item>> WEAPON_ITEMS = new LinkedHashMap<>(), EGG_ITEMS = new LinkedHashMap<>();
    public static RegistryObject<EntityType<CKProjectile>> PROJECTILE;
    public static RegistryObject<EntityType<CKZone>> ZONE;

    public CoreKeeperMod() {
        Defs.load();
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        PROJECTILE = ENTITIES.register("projectile", () -> EntityType.Builder.<CKProjectile>of(CKProjectile::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(1).noSave().build("projectile"));
        ZONE = ENTITIES.register("zone", () -> EntityType.Builder.<CKZone>of(CKZone::new, MobCategory.MISC).sized(0.5f, 0.2f).clientTrackingRange(10).updateInterval(5).noSave().fireImmune().build("zone"));
        for (Defs.MobDef d : Defs.MOBS.values()) {
            var ro = ENTITIES.register(d.id, () -> {
                var b = EntityType.Builder.<CKMob>of(CKMob::new, MobCategory.MONSTER).sized((float) (d.width * d.scale), (float) (d.height * d.scale)).clientTrackingRange(d.boss ? 16 : 10);
                if (d.fire_immune) b.fireImmune();
                return b.build(d.id);
            });
            MOB_TYPES.put(d.id, ro);
            int bg = d.egg_bg != null ? com.corekeeper.mod.entity.Actions.parseColor(d.egg_bg) : eggColor(d, true), fg = d.egg_fg != null ? com.corekeeper.mod.entity.Actions.parseColor(d.egg_fg) : eggColor(d, false);
            EGG_ITEMS.put(d.id, ITEMS.register(d.id + "_spawn_egg", () -> new ForgeSpawnEggItem(ro, bg, fg, new Item.Properties())));
        }
        for (Defs.WeaponDef w : Defs.WEAPONS.values()) WEAPON_ITEMS.put(w.id, ITEMS.register(w.id, () -> CKWeapon.create(w)));
        TABS.register("main", () -> CreativeModeTab.builder().title(Component.literal("Core Keeper"))
                .icon(() -> WEAPON_ITEMS.isEmpty() ? new ItemStack(Items.IRON_SWORD) : new ItemStack(WEAPON_ITEMS.values().iterator().next().get()))
                .displayItems((p, o) -> { WEAPON_ITEMS.values().forEach(r -> o.accept(r.get())); EGG_ITEMS.values().forEach(r -> o.accept(r.get())); }).build());
        ENTITIES.register(bus); ITEMS.register(bus); TABS.register(bus);
        bus.addListener(this::attributes); bus.addListener(this::spawns);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new com.corekeeper.mod.event.Hostility()); net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Scheduler()); net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new SelfTest());
        bus.addListener(com.corekeeper.mod.event.Hostility::addAttackAttribute);
    }

    static int eggColor(Defs.MobDef d, boolean first) {
        List<Integer> cs = new ArrayList<>();
        for (Defs.PartDef p : d.model.parts) for (Defs.CubeDef c : p.cubes) cs.add(com.corekeeper.mod.entity.Actions.parseColor(c.color));
        if (cs.isEmpty()) return first ? 0x553322 : 0xaa8844;
        return first ? cs.get(0) : cs.get(cs.size() / 2);
    }

    void attributes(EntityAttributeCreationEvent e) { for (var en : MOB_TYPES.entrySet()) e.put(en.getValue().get(), CKMob.attrs(Defs.MOBS.get(en.getKey())).build()); }

    void spawns(SpawnPlacementRegisterEvent e) {
        for (var en : MOB_TYPES.entrySet()) {
            Defs.MobDef d = Defs.MOBS.get(en.getKey());
            SpawnPlacements.Type pt = switch (d.spawn != null ? d.spawn.place : "ground") { case "fly" -> SpawnPlacements.Type.NO_RESTRICTIONS; case "water" -> SpawnPlacements.Type.IN_WATER; default -> SpawnPlacements.Type.ON_GROUND; };
            e.register(en.getValue().get(), pt, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (type, lvl, reason, pos, rnd) -> {
                if (d.spawn == null && reason == MobSpawnType.NATURAL) return false;
                if (pos.getY() < (d.spawn != null ? d.spawn.min_y : -64) || pos.getY() > (d.spawn != null ? d.spawn.max_y : 320)) return false;
                if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND || reason == MobSpawnType.MOB_SUMMONED) return true;
                if (d.spawn != null && d.spawn.any_light) return lvl.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL;
                return net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules(type, lvl, reason, pos, rnd);
            }, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
