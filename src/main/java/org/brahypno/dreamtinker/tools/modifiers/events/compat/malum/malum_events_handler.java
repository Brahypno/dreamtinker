package org.brahypno.dreamtinker.tools.modifiers.events.compat.malum;

import com.sammy.malum.common.capability.MalumLivingEntityDataCapability;
import com.sammy.malum.common.entity.activator.SpiritCollectionActivatorEntity;
import com.sammy.malum.common.item.curiosities.weapons.TyrvingItem;
import com.sammy.malum.common.item.curiosities.weapons.WeightOfWorldsItem;
import com.sammy.malum.common.item.curiosities.weapons.scythe.EdgeOfDeliveranceItem;
import com.sammy.malum.common.item.curiosities.weapons.scythe.MalumScytheItem;
import com.sammy.malum.common.item.curiosities.weapons.staff.ErosionScepterItem;
import com.sammy.malum.core.handlers.SoulDataHandler;
import com.sammy.malum.registry.common.item.ItemRegistry;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.brahypno.dreamtinker.common.DreamtinkerTagKeys;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import org.brahypno.esotericismtinker.utils.ETModifierCheck;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import team.lodestar.lodestone.helpers.RandomHelper;

public class malum_events_handler {

    private static final ThreadLocal<Integer> reEnter = ThreadLocal.withInitial(() -> 0);

    public static void MalumLivingHurtEvent(LivingHurtEvent event) {
        if (event.isCanceled())
            return;
        DamageSource dmg = event.getSource();

        int depth = reEnter.get();

        if (null != dmg.getEntity() && dmg.getEntity() instanceof LivingEntity attacker && depth < 1){
            ItemStack stack = attacker.getMainHandItem();
            if (!(stack.getItem() instanceof IModifiable))
                return;
            try {
                reEnter.set(depth + 1);
                ToolStack tool = ToolStack.from(stack);
                if (0 < ETModifierCheck.getItemModifierNum(stack, DreamtinkerTagKeys.Modifiers.MALUM_EXPOSE_SOUL))
                    SoulDataHandler.exposeSoul(event.getEntity());
                if (0 < tool.getModifierLevel(DreamtinkerModifiers.malum_base.getId()))
                    ((MalumScytheItem) ItemRegistry.CRUDE_SCYTHE.get()).hurtEvent(event, attacker, event.getEntity(), stack);
                for (int i = 0; i < tool.getModifierLevel(DreamtinkerModifiers.Ids.malum_tyrving); i++)
                    ((TyrvingItem) ItemRegistry.TYRVING.get()).hurtEvent(event, attacker, event.getEntity(), stack);
                if (0 < tool.getModifierLevel(DreamtinkerModifiers.Ids.malum_world_of_weight))
                    ((WeightOfWorldsItem) ItemRegistry.WEIGHT_OF_WORLDS.get()).hurtEvent(event, attacker, event.getEntity(), stack);
                if (0 < tool.getModifierLevel(DreamtinkerModifiers.Ids.malum_edge_of_deliverance))
                    ((EdgeOfDeliveranceItem) ItemRegistry.EDGE_OF_DELIVERANCE.get()).hurtEvent(event, attacker, event.getEntity(), stack);
                if (0 < tool.getModifierLevel(DreamtinkerModifiers.malum_erosion.getId()))
                    ((ErosionScepterItem) ItemRegistry.EROSION_SCEPTER.get()).hurtEvent(event, attacker, event.getEntity(), stack);
            }
            finally {
                reEnter.set(depth);
            }

        }
    }

    public static void onSolTiferetDamage(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (event.isCanceled() || event.getAmount() <= 0 || target.level().isClientSide || reEnter.get() > 0 ||
            !(event.getSource().getEntity() instanceof LivingEntity attacker) || !(attacker.getMainHandItem().getItem() instanceof IModifiable))
            return;

        int levels = ETModifierCheck.getMainhandModifierLevel(attacker, DreamtinkerModifiers.Ids.malum_sol_tiferet);
        // LivingDamageEvent already accounts for absorption, but health has not been reduced yet.
        if (levels <= 0 || !crossedWhichN(target, event.getAmount(), levels + 1))
            return;

        MalumLivingEntityDataCapability.getCapabilityOptional(target).ifPresent(c -> {
            if (c.watcherNecklaceCooldown == 0){
                float speed = 0.4f;
                final Level level = attacker.level();
                var random = level.getRandom();
                Vec3 position = target.position().add(0, target.getBbHeight() / 2f, 0);
                int amount = target instanceof Player ? 5 : 2;
                for (int i = 0; i < amount; i++) {
                    SpiritCollectionActivatorEntity entity = new SpiritCollectionActivatorEntity(level, attacker.getUUID(),
                                                                                                 position.x,
                                                                                                 position.y,
                                                                                                 position.z,
                                                                                                 RandomHelper.randomBetween(random, -speed, speed),
                                                                                                 RandomHelper.randomBetween(random, 0.05f, 0.06f),
                                                                                                 RandomHelper.randomBetween(random, -speed, speed));
                    level.addFreshEntity(entity);
                }
                c.watcherNecklaceCooldown = 100;
            }
        });
    }

    public static void MalumLivingDeathEvent(LivingDeathEvent event) {
        DamageSource dmg = event.getSource();
        if (null != dmg.getEntity() && dmg.getEntity() instanceof Player player){
            ItemStack stack = player.getMainHandItem();
            if (0 < ETModifierCheck.getEntityHandsModifierNum(player, DreamtinkerModifiers.Ids.malum_world_of_weight))
                ((WeightOfWorldsItem) ItemRegistry.WEIGHT_OF_WORLDS.get()).killEvent(event, player, event.getEntity(), stack);
        }
    }

    public static boolean crossedAfterHit(LivingEntity e, float dealtToHealth, int n, int x) {
        if (n <= 0 || n >= x || dealtToHealth <= 0f)
            return false;
        float threshold = e.getMaxHealth() * ((float) n / x);
        float before = e.getHealth();
        return before > threshold && before - dealtToHealth <= threshold;
    }

    private static boolean crossedWhichN(LivingEntity e, float damage, int x) {
        for (int n = 1; n < x; n++) {
            if (crossedAfterHit(e, damage, n, x))
                return true;
        }
        return false; // 没有跨过
    }
}
