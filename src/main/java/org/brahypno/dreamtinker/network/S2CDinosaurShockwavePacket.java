package org.brahypno.dreamtinker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.NetworkEvent;
import org.brahypno.dreamtinker.library.client.DinosaurShockwaveVisuals;

import java.util.function.Supplier;

/**
 * Sends one compact shockwave description and lets each client build the particle rings locally.
 */
public record S2CDinosaurShockwavePacket(
        double x, double y, double z, BlockState state, int rings, float radius) {
    public static void encode(S2CDinosaurShockwavePacket message, FriendlyByteBuf buffer) {
        buffer.writeDouble(message.x);
        buffer.writeDouble(message.y);
        buffer.writeDouble(message.z);
        buffer.writeVarInt(Block.getId(message.state));
        buffer.writeVarInt(message.rings);
        buffer.writeFloat(message.radius);
    }

    public static S2CDinosaurShockwavePacket decode(FriendlyByteBuf buffer) {
        return new S2CDinosaurShockwavePacket(
                buffer.readDouble(),
                buffer.readDouble(),
                buffer.readDouble(),
                Block.stateById(buffer.readVarInt()),
                buffer.readVarInt(),
                buffer.readFloat());
    }

    public static void handle(S2CDinosaurShockwavePacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DinosaurShockwaveVisuals.play(message));
        context.setPacketHandled(true);
    }
}
