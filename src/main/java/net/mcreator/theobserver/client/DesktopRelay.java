package net.mcreator.theobserver.client;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import javax.sound.sampled.*;

/** Separate permissions for each export and OS surface. The remote model only selects an enum. */
final class DesktopRelay {
    private static final String LABEL="The Observer — Nacre";
    private static Process window;
    private static Clip chime;
    private static int revision;
    private static final EnumSet<OpenAIService.Outside> allowed=EnumSet.noneOf(OpenAIService.Outside.class);
    private static final Map<Path,OpenAIService.Outside> exports=new HashMap<>();
    static synchronized boolean allowed(OpenAIService.Outside k){return allowed.contains(k);}
    static synchronized void toggle(OpenAIService.Outside k){
        if(!allowed.remove(k)){allowed.add(k);return;}
        stop();purge(k);
    }
    private static void purge(OpenAIService.Outside k){
        exports.entrySet().removeIf(e->{
            if(k!=null && e.getValue()!=k)return false;
            try{Files.deleteIfExists(e.getKey());return true;}catch(IOException ex){return false;}
        });
    }
    static synchronized void reset(){stop();allowed.clear();purge(null);}
    static synchronized void stop(){
        revision++;if(window!=null){window.destroyForcibly();window=null;}
        if(chime!=null){chime.stop();chime.close();chime=null;}
    }
    static synchronized void dispatch(OpenAIService.Outside kind,String text,int volume){
        if(!allowed.contains(kind)||!System.getProperty("os.name","").startsWith("Windows"))return;
        int token=revision;
        Thread.startVirtualThread(()->{
            try{
                switch(kind){
                    case BULLETIN,TERMINAL -> window(kind,text,token);
                    case DOCUMENT,WALLPAPER -> export(kind,text,token);
                    case CHIME -> chime(volume,token);
                    default -> { }
                }
            }catch(Exception ignored){}
        });
    }
    private static void window(OpenAIService.Outside kind,String text,int token)throws Exception{
        try(var in=DesktopRelay.class.getResourceAsStream("/observer_tools/relay.ps1")){
            if(in==null)return;
            String script=new String(in.readAllBytes(),StandardCharsets.UTF_8);
            Process p;
            synchronized(DesktopRelay.class){
                if(token!=revision || window!=null && window.isAlive())return;
                window=p=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-STA","-EncodedCommand",
                        Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE)))
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            }
            try{
                try(var stdin=p.getOutputStream()){stdin.write((kind.name()+"\n"+Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8))+"\n").getBytes(StandardCharsets.US_ASCII));}
                p.waitFor(15,TimeUnit.SECONDS);
            }finally{p.destroyForcibly();synchronized(DesktopRelay.class){if(window==p)window=null;}}
        }
    }
    private static void export(OpenAIService.Outside kind,String text,int token)throws IOException{
        Path dir=OpenAIService.directory().resolve("preuves");
        Files.createDirectories(dir);if(Files.isSymbolicLink(dir))return;
        boolean paper=kind==OpenAIService.Outside.DOCUMENT;
        byte[] bytes;
        if(paper)bytes=(LABEL+"\n\n"+text+"\n").getBytes(StandardCharsets.UTF_8);
        else{
            var im=new BufferedImage(1280,720,BufferedImage.TYPE_INT_RGB);var g=im.createGraphics();
            try{
                var rnd=new Random(text.hashCode());
                g.setPaint(new GradientPaint(0,0,new Color(8,16,24),0,720,new Color(35,62,64)));g.fillRect(0,0,1280,720);
                for(int i=0;i<1400;i++){int y=rnd.nextInt(720);g.setColor(new Color(92,130,121,10+y/28));g.fillRect(rnd.nextInt(1280),y,2+rnd.nextInt(60),2);}
                g.setColor(new Color(8,17,21));g.fillRect(856,288,42,43);g.fillRect(851,331,52,133);
                g.setColor(new Color(210,200,160));g.fillRect(862,304,20,3);
                g.setFont(new Font(Font.MONOSPACED,Font.PLAIN,19));g.drawString(LABEL,44,648);
                g.drawString(text.substring(0,Math.min(88,text.length())),44,684);
            }finally{g.dispose();}
            var out=new ByteArrayOutputStream();ImageIO.write(im,"png",out);bytes=out.toByteArray();
        }
        synchronized(DesktopRelay.class){
            if(token!=revision || exports.size()>=16)return;
            Path file=Files.createTempFile(dir,paper?"journal-":"estran-",paper?".txt":".png");
            exports.put(file,kind);Files.write(file,bytes,LinkOption.NOFOLLOW_LINKS);
        }
    }
    private static void chime(int gain,int token)throws Exception{
        if(gain<=0)return;
        int rate=22050;byte[] pcm=new byte[rate];
        for(int i=0;i<pcm.length/2;i++){
            double t=i/(double)rate;int s=(int)(gain*22*Math.sin(t*1850)*Math.min(1,t*45)*Math.exp(-t*9));
            pcm[2*i]=(byte)s;pcm[2*i+1]=(byte)(s>>8);
        }
        synchronized(DesktopRelay.class){
            if(token!=revision)return;
            if(chime!=null)chime.close();
            chime=AudioSystem.getClip();chime.open(new AudioFormat(rate,16,1,true,false),pcm,0,pcm.length);chime.start();
        }
    }
}
