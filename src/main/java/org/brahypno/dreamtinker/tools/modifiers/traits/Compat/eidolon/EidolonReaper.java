package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.eidolon;

import elucent.eidolon.network.CrystallizeEffectPacket;
import elucent.eidolon.network.Networking;
import elucent.eidolon.registries.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.behavior.ProcessLootModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

public class EidolonReaper extends NoLevelsModifier implements ProcessLootModifierHook {
    private static final ResourceLocation soul_shard =
            new ResourceLocation("eidolon", "soul_shard");
    private static MobEffect SoulShard;
    private final Set<LivingEntity> pending = Collections.newSetFromMap(new WeakHashMap<>());

    public EidolonReaper() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, this::onDrops);
    }

    private void onDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !pending.remove(victim) || event.isCanceled())
            return;
        // Other loot modifiers can remove the shard after the original roll.
        if (event.getDrops().stream().anyMatch(drop -> drop.getItem().is(Registry.SOUL_SHARD.get()) && !drop.getItem().isEmpty()))
            Networking.sendToTracking(victim.level(), victim.blockPosition(), new CrystallizeEffectPacket(victim.blockPosition()));
    }

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.PROCESS_LOOT);
    }

    public static MobEffect soul_shard() {
        if (!ModList.get().isLoaded("eidolon"))
            return null;
        if (null == SoulShard)
            SoulShard = ForgeRegistries.MOB_EFFECTS.getValue(soul_shard);
        return SoulShard;
    }

    @Override
    public void processLoot(IToolStackView tool, ModifierEntry modifier, List<ItemStack> generatedLoot, LootContext context) {
        if (context.hasParam(LootContextParams.DAMAGE_SOURCE)){
            Entity entity = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            DamageSource dmg = context.getParam(LootContextParams.DAMAGE_SOURCE);
            if (dmg.getEntity() != null && dmg.getEntity() instanceof LivingEntity source && entity instanceof LivingEntity lv && lv.isInvertedHealAndHarm()){
                if (!(entity instanceof Player))
                    generatedLoot.removeIf(i -> !(i.getItem() instanceof ArmorItem));
                int looting = context.getLootingModifier();
                if (null != SoulShard && source.hasEffect(SoulShard))
                    looting += 2;
                ItemStack drop = new ItemStack(Registry.SOUL_SHARD.get(), source.level().random.nextInt(2 + looting));
                if (!drop.isEmpty()){
                    generatedLoot.add(drop);
                    if (lv.isDeadOrDying())
                        pending.add(lv);
                }
            }

        }
    }
}
