package org.brahypno.dreamtinker.library.client.sigil;

import com.sammy.malum.common.item.spirit.SpiritShardItem;
import com.sammy.malum.visual_effects.SpiritLightSpecs;
import net.minecraft.world.item.Item;

final class MalumTrail {
    private MalumTrail() {}

    static TrackingTrailVfx.Spirit create(int itemId) {
        if (!(Item.byId(itemId) instanceof SpiritShardItem shard))
            return new TrackingTrailVfx.Spirit(0xFF65BDBA, 0xFF295A72, (level, point) -> {});
        var type = shard.type;
        return new TrackingTrailVfx.Spirit(type.getPrimaryColor().darker().getRGB(), type.getSecondaryColor().darker().darker().getRGB(),
                (level, point) -> SpiritLightSpecs.spiritBloom(level, type, 9).setRandomMotion(0.035).spawn(level, point.x, point.y, point.z));
    }
}
