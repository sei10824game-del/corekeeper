package com.corekeeper.mod.item;

import com.corekeeper.mod.data.Defs.WeaponDef;
import com.corekeeper.mod.entity.Actions;
import com.corekeeper.mod.entity.Scheduler;
import com.google.common.collect.*;
import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;
import net.minecraft.ChatFormatting;

import java.util.List;
import java.util.UUID;

/** One class for every weapon kind; behaviour comes from WeaponDef events (see SCHEMA.md). */
public class CKWeapon extends SwordItem {
    static final UUID REACH = UUID.fromString("5b1d1f10-aaaa-4c10-9a11-c0ffee000001");
    public final WeaponDef def;

    public static CKWeapon create(WeaponDef d) {
        Tier tier = new Tier() {
            public int getUses() { return d.durability; }
            public float getSpeed() { return 1; }
            public float getAttackDamageBonus() { return (float) (d.damage - 1); }
            public int getLevel() { return 0; }
            public int getEnchantmentValue() { return d.enchantability; }
            public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
        };
        Item.Properties p = new Item.Properties().rarity(switch (d.rarity) { case "uncommon" -> Rarity.UNCOMMON; case "rare" -> Rarity.RARE; case "epic", "legendary" -> Rarity.EPIC; default -> Rarity.COMMON; });
        if (d.fire_resistant) p.fireResistant();
        return new CKWeapon(tier, (float) (d.speed - 4), p, d);
    }
    CKWeapon(Tier t, float spd, Properties p, WeaponDef d) { super(t, 0, spd, p); this.def = d; }

    @Override public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack st) {
        Multimap<Attribute, AttributeModifier> base = super.getAttributeModifiers(slot, st);
        if (slot != EquipmentSlot.MAINHAND || def.reach == 0) return base;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> b = ImmutableMultimap.builder(); b.putAll(base);
        b.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(REACH, "reach", def.reach, AttributeModifier.Operation.ADDITION));
        return b.build();
    }

    void fire(Level level, LivingEntity who, List<JsonObject> ev) { if (!level.isClientSide && !ev.isEmpty() && level instanceof ServerLevel sl) Scheduler.start(sl, who, def.damage, ev); }

    @Override public boolean onEntitySwing(ItemStack stack, LivingEntity e) {
        if (!e.level().isClientSide && !def.swing_events.isEmpty() && (!(e instanceof Player p) || p.getAttackStrengthScale(0.5f) >= 0.8f)) fire(e.level(), e, def.swing_events);
        return false;
    }
    @Override public boolean hurtEnemy(ItemStack st, LivingEntity target, LivingEntity atk) {
        if (!atk.level().isClientSide && !def.hit_events.isEmpty() && atk.level() instanceof ServerLevel sl) {
            Actions.Ctx c = new Actions.Ctx(sl, atk, target, def.damage); int t = 0;
            for (JsonObject e : def.hit_events) { if (!e.has("t") || e.get("t").getAsInt() == 0) Actions.run(c, e); }
            Scheduler.start(sl, atk, def.damage, def.hit_events.stream().filter(e -> e.has("t") && e.get("t").getAsInt() > 0 || e.has("from")).toList());
        }
        st.hurtAndBreak(1, atk, x -> x.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player pl, InteractionHand hand) {
        ItemStack st = pl.getItemInHand(hand);
        if (def.use_events.isEmpty()) return InteractionResultHolder.pass(st);
        if (pl.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(st);
        pl.getCooldowns().addCooldown(this, def.use_cooldown);
        pl.swing(hand);
        fire(level, pl, def.use_events);
        if (!level.isClientSide) st.hurtAndBreak(1, pl, x -> x.broadcastBreakEvent(hand));
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack st, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("item.corekeeper." + def.id + ".desc").withStyle(ChatFormatting.GRAY));
        if (!def.use_events.isEmpty()) tip.add(Component.literal("Right-click: special").withStyle(ChatFormatting.DARK_AQUA));
    }
}
