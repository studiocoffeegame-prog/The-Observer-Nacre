package net.mcreator.theobserver.client;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** One anonymous shelf per player per world. Serialized disk access preserves save order. */
final class WatchArchive {
    record Page(String note,String clue,String seal,boolean open,String previous){}
    private static final ExecutorService DISK=Executors.newSingleThreadExecutor(r->Thread.ofPlatform().daemon().name("Nacre archives").unstarted(r));
    private static UUID shelf;
    private static int revision;
    static void close(){shelf=null;revision++;}
    private static Path file(UUID id)throws IOException{
        Path dir=OpenAIService.directory().resolve("archives");Files.createDirectories(dir);
        if(Files.isSymbolicLink(dir))throw new IOException();
        return dir.resolve(id+".properties");
    }
    static void open(String id,Consumer<Page> restore){
        if(!id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))return;
        var key=UUID.fromString(id);shelf=key;int token=++revision;
        DISK.execute(()->{
            try{
                Path path=file(key);
                if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>4096)return;
                var p=new Properties();try(var in=Files.newInputStream(path,LinkOption.NOFOLLOW_LINKS)){p.load(in);}
                var page=new Page(p.getProperty("note",""),p.getProperty("clue",""),p.getProperty("seal",""),Boolean.parseBoolean(p.getProperty("open")),p.getProperty("previous",""));
                if(page.note.length()>180||page.previous.length()>180||page.clue.length()>110||!Set.of("SEL","VERRE","CUIVRE").contains(page.seal))return;
                Minecraft.getInstance().execute(()->{if(revision==token)restore.accept(page);});
            }catch(IOException|IllegalArgumentException ignored){}
        });
    }
    static void save(Page page){
        UUID key=shelf;if(key==null)return;revision++;
        DISK.execute(()->{
            try{
                Path target=file(key),temp=Files.createTempFile(target.getParent(),"releve-",".tmp");
                try{
                    var p=new Properties();p.setProperty("note",page.note);p.setProperty("clue",page.clue);p.setProperty("seal",page.seal);
                    p.setProperty("previous",page.previous);p.setProperty("open",Boolean.toString(page.open));
                    try(var out=Files.newOutputStream(temp)){p.store(out,"Nacre");}
                    Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                }finally{Files.deleteIfExists(temp);}
            }catch(IOException ignored){}
        });
    }
}
