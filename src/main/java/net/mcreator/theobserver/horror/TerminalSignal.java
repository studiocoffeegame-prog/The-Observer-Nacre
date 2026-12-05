package net.mcreator.theobserver.horror;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public record TerminalSignal(String action, String value) implements CustomPacketPayload {
    public static final Type<TerminalSignal> TYPE = new Type<>(Identifier.fromNamespaceAndPath("the_observer","terminal"));
    public static final StreamCodec<RegistryFriendlyByteBuf,TerminalSignal> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(24),TerminalSignal::action,
            ByteBufCodecs.stringUtf8(256),TerminalSignal::value,TerminalSignal::new);
    @Override public Type<TerminalSignal> type() { return TYPE; }
    public static void register(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(TYPE,CODEC);
    }
    public static void send(ServerPlayer player,String action,String value) {
        PacketDistributor.sendToPlayer(player,new TerminalSignal(action,value));
    }
}
