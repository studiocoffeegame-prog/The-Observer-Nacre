package net.mcreator.theobserver.horror;

import java.util.List;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class ObserverCommands {
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("observer");
        for (String name : List.of("start","accept","stop","next","reset","status","replay","spawn","glitch",
                "gesture","messages","transform","hands","final","jumpscare","debug","mask","files")) {
            root.then(Commands.literal(name).executes(c -> ScenarioManager.command(c.getSource().getPlayerOrException(), name)));
        }
        root.then(Commands.literal("signal").then(Commands.argument("ticket",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                .then(Commands.argument("scene",StringArgumentType.word()).then(Commands.argument("form",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,2)).executes(c->ScenarioManager.choose(c.getSource().getPlayerOrException(),
                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ticket"),StringArgumentType.getString(c,"scene"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"form")))))));
        root.then(Commands.literal("answer").then(Commands.argument("text", StringArgumentType.greedyString())
                .executes(c -> ScenarioManager.reply(c.getSource().getPlayerOrException(), StringArgumentType.getString(c,"text")))));
        var node = event.getDispatcher().register(root);
        event.getDispatcher().register(Commands.literal("horror").redirect(node));
    }
}
