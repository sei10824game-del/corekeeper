package com.corekeeper.mod.event;

import com.corekeeper.mod.entity.CKMob;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Every non-mod mob (and player) is hostile to this mod's mobs and vice versa. */
public class Hostility {
    /** Give every living type an ATTACK_DAMAGE attribute so vanilla melee goals work (cows, villagers...). */
    public static void addAttackAttribute(EntityAttributeModificationEvent e) {
        for (EntityType<? extends LivingEntity> t : e.getTypes()) if (!e.has(t, Attributes.ATTACK_DAMAGE)) e.add(t, Attributes.ATTACK_DAMAGE, 2.0);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent ev) {
        if (ev.getLevel().isClientSide() || !(ev.getEntity() instanceof Mob m) || m instanceof CKMob) return;
        if (m.getTags().contains("ck_hostile")) return; m.addTag("ck_hostile");
        m.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(m, CKMob.class, 10, true, false, e -> !(((CKMob) e).ownerUUID != null && false)));
        if (m instanceof PathfinderMob pm && m.goalSelector.getAvailableGoals().stream().noneMatch(w -> w.getGoal() instanceof MeleeAttackGoal || w.getGoal() instanceof RangedAttackGoal || w.getGoal() instanceof RangedBowAttackGoal || w.getGoal() instanceof RangedCrossbowAttackGoal))
            m.goalSelector.addGoal(3, new MeleeAttackGoal(pm, 1.2, true));
    }
}
