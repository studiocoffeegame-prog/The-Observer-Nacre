package net.mcreator.theobserver.horror;

import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One sample per five ticks, owned exclusively by the active session. */
final class PlayerHistoryManager {
    record Frame(long tick, Vec3 position, float yaw, float pitch, float head,
                 ItemStack mainHand, ItemStack offHand, boolean crouching, boolean swinging, boolean interacted) {}
    private final ArrayDeque<Frame> frames = new ArrayDeque<>();
    private ItemStack mainHand = ItemStack.EMPTY;
    private ItemStack offHand = ItemStack.EMPTY;

    private boolean interaction;
    void interaction(){interaction=true;}
    void sample(ServerPlayer player, long time) {
        mainHand = snapshot(mainHand, player.getMainHandItem());
        offHand = snapshot(offHand, player.getOffhandItem());
        frames.addLast(new Frame(time, player.position(), player.getYRot(), player.getXRot(),
                player.getYHeadRot(), mainHand, offHand, player.isShiftKeyDown(), player.swinging, interaction));
        interaction=false;
        while (frames.size() > 3601) frames.removeFirst();
    }

    private static ItemStack snapshot(ItemStack previous, ItemStack current) {
        return ItemStack.matches(previous, current) ? previous : current.copy();
    }

    List<Frame> playback(long now, boolean preview) {
        return frames.stream().filter(f -> preview || now - f.tick() >= 12000 && now - f.tick() <= 18000)
                .limit(120).toList();
    }
    int size() { return frames.size(); }
}
