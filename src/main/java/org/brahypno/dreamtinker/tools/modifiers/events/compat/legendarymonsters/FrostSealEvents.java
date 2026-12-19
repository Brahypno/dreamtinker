package org.brahypno.dreamtinker.tools.modifiers.events.compat.legendarymonsters;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.brahypno.dreamtinker.Dreamtinker;
import org.brahypno.dreamtinker.tools.DreamtinkerModifiers;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID)
public final class FrostSealEvents {
    private static final ResourceLocation FREEZE = new ResourceLocation("legendary_monsters", "freeze");

    private FrostSealEvents() {}

    private static boolean hasFrostSeal(ItemStack stack) {
        return stack.is(TinkerTags.Items.SHIELDS) && ModifierUtil.getModifierLevel(stack, DreamtinkerModifiers.Ids.frost_seal) > 0;
    }

    @SubscribeEvent
    public static void onFreeze(MobEffectEvent.Added event) {
        LivingEntity attacker = event.getEntity();
        if (!(attacker.level() instanceof ServerLevel level) || event.getOldEffectInstance() != null ||
            !(event.getEffectSource() instanceof LivingEntity holder) || holder == attacker)
            return;

        var effect = event.getEffectInstance();
        if (effect.getDuration() != 60 || effect.getAmplifier() != 0 || !FREEZE.equals(ForgeRegistries.MOB_EFFECTS.getKey(effect.getEffect())) ||
            !(hasFrostSeal(holder.getOffhandItem()) || hasFrostSeal(holder.getMainHandItem())))
            return;

        double radius = attacker.getBbWidth() * 0.55;
        double height = attacker.getBbHeight() * 0.25;
        double y = attacker.getY(0.55);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                            attacker.getX(), y, attacker.getZ(), 18, radius, height, radius, 0.08);
        level.sendParticles(ParticleTypes.SNOWFLAKE, attacker.getX(), y, attacker.getZ(), 9, radius, height, radius, 0.04);
    }
}
