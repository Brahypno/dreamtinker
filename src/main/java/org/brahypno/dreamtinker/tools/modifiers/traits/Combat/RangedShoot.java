package org.brahypno.dreamtinker.tools.modifiers.traits.Combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import org.brahypno.esotericismtinker.library.modifiers.EsotericismTinkerHook;
import org.brahypno.esotericismtinker.library.modifiers.hook.ProjectileHurtHook;
import org.jetbrains.annotations.NotNull;
import slimeknights.tconstruct.library.modifiers.ModifierEntry;
import slimeknights.tconstruct.library.modifiers.ModifierHooks;
import slimeknights.tconstruct.library.modifiers.hook.ranged.ProjectileLaunchModifierHook;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.module.ModuleHookMap;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ModDataNBT;
import slimeknights.tconstruct.library.tools.nbt.ModifierNBT;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;

import static org.brahypno.dreamtinker.config.DreamtinkerConfig.rangedHit;

public class RangedShoot extends NoLevelsModifier implements ProjectileHurtHook, ProjectileLaunchModifierHook {

    @Override
    protected void registerHooks(ModuleHookMap.@NotNull Builder hookBuilder) {
        hookBuilder.addHook(this, EsotericismTinkerHook.PROJECTILE_HURT, ModifierHooks.PROJECTILE_LAUNCH);
        super.registerHooks(hookBuilder);
    }

    @Override
    public float modifyProjectileHurt(ModifierNBT modifiers, ModDataNBT persistentData, ModifierEntry modifier, Projectile projectile,
                                      DamageSource source, @Nullable LivingEntity attacker, LivingEntity target, float amount) {
        if (attacker == null || attacker.level() != target.level())
            return amount;

        // Each piercing hit uses its own distance without changing the next hit's velocity or base damage.
        return amount * Math.max(0.25f, attacker.distanceTo(target) / rangedHit.get());
    }

    @Override
    public void onProjectileLaunch(IToolStackView tool, ModifierEntry modifier, LivingEntity shooter, Projectile projectile, @Nullable AbstractArrow arrow, ModDataNBT persistentData, boolean primary) {
        if (null != arrow)
            arrow.setPierceLevel((byte) ((arrow.getPierceLevel() + 1) * 2));
    }

    @Override
    public @NotNull List<Component> getDescriptionList(int level) {
        return Arrays.asList(Component.translatable(this.getTranslationKey() + ".flavor").withStyle(ChatFormatting.ITALIC),
                             Component.translatable(this.getTranslationKey() + ".description",
                                                    String.format("%s", rangedHit.get()))
                                      .withStyle(ChatFormatting.GRAY));
    }
}
