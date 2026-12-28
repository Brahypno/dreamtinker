package org.brahypno.dreamtinker.mixin.compat.curios;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.brahypno.dreamtinker.common.capabilities.compat.curio.SilenceGloveCurioEvents;
import org.brahypno.dreamtinker.common.capabilities.compat.curio.SilenceGloveCurioEvents.Glove;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.tconstruct.library.tools.context.EquipmentContext;
import slimeknights.tconstruct.tools.logic.ToolEvents;

@Mixin(value = ToolEvents.class, remap = false)
public abstract class GloveProtectionMixin {
    // Scope shared levels to TConstruct's combat callbacks, never to actual equipment changes.
    @ModifyExpressionValue(method = {"livingAttack", "livingHurt", "livingDamage"}, at = @At(value = "NEW",
            target = "slimeknights/tconstruct/library/tools/context/EquipmentContext"), require = 1)
    private static EquipmentContext dreamtinker$includeGloveLevels(EquipmentContext context) {
        return SilenceGloveCurioEvents.withGloveLevels(context);
    }

    // Enter the protection calculation even if the glove is the only modifiable equipment.
    @ModifyExpressionValue(method = "livingHurt", at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/context/EquipmentContext;hasModifiableArmor()Z"), require = 1)
    private static boolean dreamtinker$checkGlove(boolean hasArmor, LivingHurtEvent event,
                                                  @Share("glove") LocalRef<Glove> glove) {
        glove.set(SilenceGloveCurioEvents.equipped(event.getEntity()));
        return hasArmor || glove.get() != null;
    }

    // The first float here is modifierValue, initialized from vanilla enchantments. TConstruct
    // adds the other equipment's protection and applies its cap and armor wear exactly once.
    @ModifyVariable(method = "livingHurt", ordinal = 0, at = @At(value = "INVOKE",
            target = "Lslimeknights/tconstruct/library/tools/context/EquipmentContext;iterateTools()Ljava/lang/Iterable;"), require = 1)
    private static float dreamtinker$addProtection(float protection, LivingHurtEvent event,
                                                   @Share("glove") LocalRef<Glove> glove) {
        Glove equipped = glove.get();
        return equipped == null ? protection : equipped.addProtection(event.getSource(), protection);
    }
}
