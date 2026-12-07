package org.brahypno.dreamtinker.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.brahypno.dreamtinker.Dreamtinker;

import java.util.Optional;

@Mod.EventBusSubscriber(modid = Dreamtinker.MODID)
public class DNetwork {
    // Unique channel name (use your mod id)
    public static final String PROTOCOL_VERSION = "3";
    public static final SimpleChannel CHANNEL =
            NetworkRegistry.newSimpleChannel(new ResourceLocation(Dreamtinker.MODID, "msg"), () -> PROTOCOL_VERSION, PROTOCOL_VERSION::equals,
                                             PROTOCOL_VERSION::equals);

    // Packet id counter
    private static int packetId = 0;

    public static void registerPackets() {
        CHANNEL.registerMessage(packetId++, PerfectOverlayMsg.class, PerfectOverlayMsg::encode, PerfectOverlayMsg::decode, PerfectOverlayMsg::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, KeyStateMsg.class, KeyStateMsg::encode, KeyStateMsg::decode, KeyStateMsg::handle,
                                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(packetId++, S2CUseRemainPacket.class, S2CUseRemainPacket::encode, S2CUseRemainPacket::decode, S2CUseRemainPacket::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, WallVisionSyncPacket.class, WallVisionSyncPacket::toBytes, WallVisionSyncPacket::new, WallVisionSyncPacket::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, S2CVibeBarFx.class, S2CVibeBarFx::encode, S2CVibeBarFx::decode, S2CVibeBarFx::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, ShellHeartSyncPacket.class, ShellHeartSyncPacket::encode, ShellHeartSyncPacket::decode,
                                ShellHeartSyncPacket::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, S2CDinosaurShockwavePacket.class, S2CDinosaurShockwavePacket::encode,
                                S2CDinosaurShockwavePacket::decode, S2CDinosaurShockwavePacket::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, S2CNarcissusSigilShot.class, S2CNarcissusSigilShot::encode,
                                S2CNarcissusSigilShot::decode, S2CNarcissusSigilShot::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, S2CAsOneRevival.class, S2CAsOneRevival::encode,
                                S2CAsOneRevival::decode, S2CAsOneRevival::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(packetId++, S2CPaleOathTransfer.class, S2CPaleOathTransfer::encode,
                                S2CPaleOathTransfer::decode, S2CPaleOathTransfer::handle,
                                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
