package net.mcreator.theobserver.horror;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class InteractionHistory {
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if(event.getEntity() instanceof ServerPlayer player)ScenarioManager.interact(player);
    }
    public static void hit(PlayerInteractEvent.LeftClickBlock event) {
        if(event.getEntity() instanceof ServerPlayer player)ScenarioManager.interact(player);
    }
}
