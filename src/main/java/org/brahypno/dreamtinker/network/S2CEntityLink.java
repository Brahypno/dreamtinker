package org.brahypno.dreamtinker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.brahypno.dreamtinker.library.client.sigil.EntityLinkClient;

import java.util.List;
import java.util.function.Supplier;

public record S2CEntityLink(Style style, List<Endpoint> sources, Endpoint recipient, int extraData) {
    public static final int EXILES_CUT = 1;
    public static final int EXILES_RETURN = 2;

    public S2CEntityLink(Style style, List<Endpoint> sources, Endpoint recipient) {
        this(style, sources, recipient, -1);
    }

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
        MONSTROUS_SHOCK,
        WOLF_MATERIAL_CHANGE,
        ARROW_HARVEST,
        DOOM_TRACK,
        OPHELIA,
        DESPAIR_RAIN,
        OATH_MARK,
        OATH_FRACTURE,
        DEW_FORM,
        DEW_BURST,
        BURDEN_BEARER,
        HOURGLASS_AMPLIFY,
        HOURGLASS_REDUCE,
        HOURGLASS_LOG,
        OPEN_SOUL_REPAIR,
        OPEN_SOUL_RESCUE,
        ECHO_DEFENCE,
        RAINBOW_LIGHTS,
        CINDER_CASCADE,
        VOID_WAVE,
        VIEW_TRACING,
        LOVE_SHOOTING,
        COUNTER_BLAST,
        FOX_BLESSING,
        DEEP_SLEEP,
        SWEET_DEATH,
        LAST_KISS,
        MONSTROUS_ANCHOR,
        WITHERING_CHARGE,
        MOSSY_SYMBIOSIS,
        ANCIENT_COUNTERSPIKE,
        VOID_REENACTMENT,
        SPIRIT_ACCELERATOR,
        MANA_SHIELD,
        HELLFORGED_EDGE,
        HELLFORGED_WARD,
        HELLFORGED_MINING,
        ABSORPTION_BREAK,
        SOLAR_AWAY,
        SILKY_CRYSTAL,
        EXILES_FAULTY,
        WILDEN_CHARGE,
        REQUIEM,
        STONE_HEART_BLOCK,
        STONE_HEART_FEED,
        LIVING_ARMOR_UPGRADE,
        ARMOR_SHATTER,
        HEALTH_SHATTER,
        DESOLATION_RING,
        WOLF_WONDER,
        AS_SAND,
        KNOCK_ARTS,
        ACHERON,
        ARCANE_HIT;

        private boolean hasExtraData() {
            return this == WOLF_MATERIAL_CHANGE || this == WITHERING_CHARGE || this == SPIRIT_ACCELERATOR
                    || this == MANA_SHIELD || this == EXILES_FAULTY || this == ACHERON;
        }

        public boolean isOpenSoul() {
            return this == OPEN_SOUL_REPAIR || this == OPEN_SOUL_RESCUE;
        }

        public boolean isHourglass() {
            return this == HOURGLASS_AMPLIFY || this == HOURGLASS_REDUCE || this == HOURGLASS_LOG;
        }

        public boolean isDew() {
            return this == DEW_FORM || this == DEW_BURST;
        }

        public boolean isOathMark() {
            return this == OATH_MARK || this == OATH_FRACTURE;
        }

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
        if (message.style.hasExtraData())
            buffer.writeVarInt(message.extraData);
    }

    public static S2CEntityLink decode(FriendlyByteBuf buffer) {
        Style style = buffer.readEnum(Style.class);
        List<Endpoint> sources = buffer.readList(Endpoint::read);
        Endpoint recipient = Endpoint.read(buffer);
        int extraData = style.hasExtraData() ? buffer.readVarInt() : -1;
        return new S2CEntityLink(style, sources, recipient, extraData);
    }

    public static void handle(S2CEntityLink message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> EntityLinkClient.play(message));
        context.setPacketHandled(true);
    }
}
