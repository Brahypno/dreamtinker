package org.brahypno.dreamtinker.tools.modifiers.events.compat.legendarymonsters;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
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
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID)
public final class ShieldCounterEvents {
    private static final ResourceLocation FREEZE = new ResourceLocation("legendary_monsters", "freeze");

    private ShieldCounterEvents() {}

    private static boolean hasCounter(ItemStack stack, ModifierId modifier) {
        return stack.is(TinkerTags.Items.SHIELDS) && ModifierUtil.getModifierLevel(stack, modifier) > 0;
    }

    @SubscribeEvent
    public static void onCounterEffect(MobEffectEvent.Added event) {
        LivingEntity attacker = event.getEntity();
        if (!(attacker.level() instanceof ServerLevel level) || event.getOldEffectInstance() != null ||
            !(event.getEffectSource() instanceof LivingEntity holder) || holder == attacker)
            return;

        var effect = event.getEffectInstance();
        // Both shield counters apply a three-second level I effect. Ignore duration refreshes.
        if (effect.getDuration() != 60 || effect.getAmplifier() != 0)
            return;

        ModifierId modifier;
        if (effect.getEffect() == MobEffects.LEVITATION)
            modifier = DreamtinkerModifiers.Ids.shulker_counter;
        else if (FREEZE.equals(ForgeRegistries.MOB_EFFECTS.getKey(effect.getEffect())))
            modifier = DreamtinkerModifiers.Ids.frost_seal;
        else
            return;

        if (!hasCounter(holder.getOffhandItem(), modifier) && !hasCounter(holder.getMainHandItem(), modifier))
            return;

        double radius = attacker.getBbWidth() * 0.55;
        if (effect.getEffect() == MobEffects.LEVITATION){
            level.sendParticles(ParticleTypes.END_ROD, attacker.getX(), attacker.getY(0.25), attacker.getZ(),
                                16, radius, attacker.getBbHeight() * 0.16, radius, 0.035);
            return;
        }

        double height = attacker.getBbHeight() * 0.25;
        double y = attacker.getY(0.55);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                            attacker.getX(), y, attacker.getZ(), 18, radius, height, radius, 0.08);
        level.sendParticles(ParticleTypes.SNOWFLAKE, attacker.getX(), y, attacker.getZ(), 9, radius, height, radius, 0.04);
    }
}
