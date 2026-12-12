package org.brahypno.dreamtinker.tools.modifiers.traits.Compat.legendary_monsters;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.dreamtinker.network.DNetwork;
import org.brahypno.dreamtinker.network.S2CEntityLink;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.interaction.GeneralInteractionModifierHook;
import slimeknights.tconstruct.library.modifiers.hook.interaction.InteractionSource;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

import java.util.List;

public class SoulRage extends NoLevelsModifier implements GeneralInteractionModifierHook {
    private static final ResourceLocation SOUL_RAGE = new ResourceLocation("legendary_monsters", "soul_rage");
    private static final int DURATION = 20;

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, ModifierHooks.GENERAL_INTERACT);
        super.registerHooks(hookBuilder);
    }

    @Override
    public @NotNull InteractionResult onToolUse(IToolStackView tool, ModifierEntry modifier, Player player, InteractionHand hand, InteractionSource source) {
        MobEffect soulRage = ForgeRegistries.MOB_EFFECTS.getValue(SOUL_RAGE);
        if (source != InteractionSource.RIGHT_CLICK || tool.isBroken() || soulRage == null){
            return InteractionResult.PASS;
        }
        if (player.level() instanceof ServerLevel level){
            boolean alreadyEnraged = player.hasEffect(soulRage);
            if (player.addEffect(new MobEffectInstance(soulRage, DURATION)) && !alreadyEnraged && player.hasEffect(soulRage)){
                var anchor = S2CEntityLink.Endpoint.of(player);
                var point = anchor.position();
                var effect = new S2CEntityLink(S2CEntityLink.Style.SOUL_RAGE, List.of(anchor), anchor);
                DNetwork.CHANNEL.send(PacketDistributor.NEAR.with(
                        () -> new PacketDistributor.TargetPoint(point.x, point.y, point.z, 40, level.dimension())), effect);
            }
            player.getCooldowns().addCooldown(player.getItemInHand(hand).getItem(), DURATION);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
