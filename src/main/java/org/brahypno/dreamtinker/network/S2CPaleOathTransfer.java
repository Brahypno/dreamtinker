package org.brahypno.dreamtinker.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import org.brahypno.dreamtinker.library.client.sigil.PaleOathTransferClient;

import java.util.function.Supplier;

public record S2CPaleOathTransfer(Endpoint from, Endpoint to) {
    public record Endpoint(int entityId, Vec3 position) {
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

    public static void encode(S2CPaleOathTransfer message, FriendlyByteBuf buffer) {
        message.from.write(buffer);
        message.to.write(buffer);
    }

    public static S2CPaleOathTransfer decode(FriendlyByteBuf buffer) {
        return new S2CPaleOathTransfer(Endpoint.read(buffer), Endpoint.read(buffer));
    }

    public static void handle(S2CPaleOathTransfer message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> PaleOathTransferClient.play(message));
        context.setPacketHandled(true);
    }
}
