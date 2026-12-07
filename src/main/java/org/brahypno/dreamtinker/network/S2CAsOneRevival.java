package org.brahypno.dreamtinker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.brahypno.dreamtinker.library.client.sigil.AsOneRevivalClient;

import java.util.function.Supplier;

public record S2CAsOneRevival(Vec3 origin, float width, float height, int upperOffset) {
    public static void encode(S2CAsOneRevival message, FriendlyByteBuf buffer) {
        buffer.writeDouble(message.origin.x);
        buffer.writeDouble(message.origin.y);
        buffer.writeDouble(message.origin.z);
        buffer.writeFloat(message.width);
        buffer.writeFloat(message.height);
        buffer.writeByte(message.upperOffset);
    }

    public static S2CAsOneRevival decode(FriendlyByteBuf buffer) {
        Vec3 origin = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
        return new S2CAsOneRevival(origin, buffer.readFloat(), buffer.readFloat(), buffer.readUnsignedByte());
    }

    public static void handle(S2CAsOneRevival message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> AsOneRevivalClient.play(message));
        context.setPacketHandled(true);
    }
}
