package net.mcreator.theobserver.horror;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
public final class TerminalDialogue {
    private TerminalDialogue() {}
    public static void send(ServerPlayer player,String line) {
        player.sendSystemMessage(Component.literal("[TERMINAL] ").withStyle(ChatFormatting.DARK_RED)
            .append(Component.literal(line).withStyle(ChatFormatting.GRAY)));
    }
    public static void actionBar(ServerPlayer player,String line) {
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(line).withStyle(ChatFormatting.DARK_RED)));
    }
}
