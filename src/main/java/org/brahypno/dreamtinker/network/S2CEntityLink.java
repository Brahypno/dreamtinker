package org.brahypno.dreamtinker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.brahypno.dreamtinker.library.client.sigil.EntityLinkClient;

import java.util.List;
import java.util.function.Supplier;

public record S2CEntityLink(Style style, List<Endpoint> sources, Endpoint recipient) {
    public enum Style {
        PALE_OATH,
        GLACIAL_RIVER,
        SOUL_BLESSING,
        DOOM_RAY,
        SUNLESS,
        MOON_READY,
        MOON_RELEASE,
        MOON_FADE,
        OMEN_SCALE,
        OMEN_WING,
        OMEN_SCALE_MOLT,
        OMEN_WING_MOLT,
        CROSSING_GATHER,
        CROSSING_BURST,
        DUSK,
        ETERNAL_RETURN,
        SIGNET_FROST,
        SIGNET_SOLAR,
        COLLAPSE_ENTER,
        COLLAPSE_EXIT,
        COLLAPSE_FROST,
        COLLAPSE_FIRE,
        OBOL_EXECUTION,
        RAINBOW_BLOCK,
        RAINBOW_SETTLE,
        SOUL_RAGE,
        FOUNDATION_HARVEST,
        SAW_CUT,
        SAW_OVERHEAT,
        ANNIHILATOR_SUPERNOVA,
        ANNIHILATION_BURST,
        MONSTROUS_SHOCK;

        public boolean isRainbow() {
            return this == RAINBOW_BLOCK || this == RAINBOW_SETTLE;
        }

        public boolean isCollapseTransition() {
            return this == COLLAPSE_ENTER || this == COLLAPSE_EXIT;
        }

        public boolean isMoonPhase() {
            return switch (this) {
                case MOON_READY, MOON_RELEASE, MOON_FADE -> true;
                default -> false;
            };
        }

        public boolean isPupalOmen() {
            return switch (this) {
                case OMEN_SCALE, OMEN_WING, OMEN_SCALE_MOLT, OMEN_WING_MOLT -> true;
                default -> false;
            };
        }
    }

    public record Endpoint(int entityId, Vec3 position) {
        public static Endpoint fixed(Vec3 position) {
            return new Endpoint(-1, position);
        }

        public static Endpoint of(LivingEntity entity) {
            return new Endpoint(entity.getId(), entity.position().add(0, entity.getBbHeight() * 0.65, 0));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(entityId);
            buffer.writeDouble(position.x);
            buffer.writeDouble(position.y);
            buffer.writeDouble(position.z);
        }

        private static Endpoint read(FriendlyByteBuf buffer) {
            return new Endpoint(buffer.readVarInt(), new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));
        }
    }

    public static void encode(S2CEntityLink message, FriendlyByteBuf buffer) {
        buffer.writeEnum(message.style);
        buffer.writeCollection(message.sources, (output, source) -> source.write(output));
        message.recipient.write(buffer);
    }

    public static S2CEntityLink decode(FriendlyByteBuf buffer) {
        return new S2CEntityLink(buffer.readEnum(Style.class), buffer.readList(Endpoint::read), Endpoint.read(buffer));
    }

    public static void handle(S2CEntityLink message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> EntityLinkClient.play(message));
        context.setPacketHandled(true);
    }
}
