package net.mcreator.theobserver.horror;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.mcreator.theobserver.TheObserverMod;

public final class ObserverConfig {
    private static final Properties settings=new Properties();
    public static void load(ServerStartingEvent event){
        var path=FMLPaths.CONFIGDIR.get().resolve("the_observer_scenario.properties");
        settings.clear();
        settings.setProperty("gestureSeconds","30");
        settings.setProperty("apparitionSeconds","18");
        settings.setProperty("reappearanceSeconds","8");
        try {
            if(Files.isRegularFile(path))try(var in=Files.newInputStream(path)){settings.load(in);}
            else try(var out=Files.newOutputStream(path)){settings.store(out,"The Observer - durations in seconds (1-600)");}
        }catch(IOException | IllegalArgumentException ex){TheObserverMod.LOGGER.warn("Configuration du scénario indisponible");}
    }
    static long ticks(String key,int fallback){
        try{return 20L*Math.clamp(Integer.parseInt(settings.getProperty(key,""+fallback)),1,600);}
        catch(NumberFormatException ex){return 20L*fallback;}
    }
}
