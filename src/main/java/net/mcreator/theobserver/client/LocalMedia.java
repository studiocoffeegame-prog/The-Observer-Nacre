package net.mcreator.theobserver.client;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.sound.sampled.*;
import net.minecraft.client.Minecraft;

/** A panel owns at most one capture or speech job. Closing it invalidates every callback. */
final class LocalMedia {
    private static int generation;
    private static Process process;
    private static Clip clip;
    private static TargetDataLine microphone;
    static {Runtime.getRuntime().addShutdownHook(new Thread(LocalMedia::cancel,"Observer media shutdown"));}
    private static synchronized int begin(){cancel();return generation;}
    static synchronized void cancel(){
        generation++;
        if(process!=null){process.descendants().forEach(ProcessHandle::destroyForcibly);process.destroyForcibly();process=null;}
        if(microphone!=null){microphone.close();microphone=null;}
        if(clip!=null){clip.stop();clip.close();clip=null;}
    }
    static synchronized boolean current(int token){return token==generation;}
    private static synchronized boolean attach(int token,Process p){
        if(!current(token)){p.destroyForcibly();return false;}process=p;return true;
    }
    static List<String> devices(boolean input){
        var result=new ArrayList<String>();result.add("Système");
        for(var info:AudioSystem.getMixerInfo())
            if((input?AudioSystem.getMixer(info).getTargetLineInfo():AudioSystem.getMixer(info).getSourceLineInfo()).length>0) result.add(info.getName());
        return result;
    }
    static void run(String task,int camera,String input,int volume,String output,Consumer<String> done){
        int token=begin();
        CompletableFuture.runAsync(()->{
            String result="";
            Process p=null;
            try{
                String file=switch(task){case "gesture"->"gesture.py";case "listen"->"listen.ps1";case "speak"->"speak.ps1";default->throw new IOException();};
                String source;
                try(var resource=LocalMedia.class.getResourceAsStream("/observer_tools/"+file)){
                    if(resource==null) throw new IOException();
                    source=new String(resource.readAllBytes(),StandardCharsets.UTF_8);
                }
                List<String> args=task.equals("gesture") ? List.of("python","-c",source,Integer.toString(camera))
                        : List.of("powershell.exe","-NoProfile","-NonInteractive","-EncodedCommand",
                                Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_16LE)));
                if(!current(token))return;
                p=new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if(!attach(token,p))return;
                Process running=p;
                var watchdog=CompletableFuture.delayedExecutor(18,TimeUnit.SECONDS);
                watchdog.execute(()->{if(running.isAlive())running.destroyForcibly();});
                try(var stdin=p.getOutputStream()){
                    if(task.equals("listen"))record(token,output,stdin);
                    else stdin.write(input.getBytes(StandardCharsets.UTF_8));
                }
                byte[] data;
                try(var stdout=p.getInputStream()){data=stdout.readNBytes(4_000_001);}
                if(data.length>4_000_000 || !p.waitFor(1,TimeUnit.SECONDS) || p.exitValue()!=0)throw new IOException();
                if(task.equals("speak")) play(token,data,volume,output);
                else result=new String(data,StandardCharsets.UTF_8).strip();
            }catch(Exception ex){ result=""; }
            finally{if(p!=null && p.isAlive())p.destroyForcibly();}
            String reply=result;
            Minecraft.getInstance().execute(()->{if(current(token))done.accept(reply);});
        });
    }
    private static void record(int token,String name,OutputStream out) throws Exception{
        var format=new AudioFormat(16000,16,1,true,false);
        TargetDataLine line=null;
        for(var info:AudioSystem.getMixerInfo()) if(info.getName().equals(name)){line=AudioSystem.getTargetDataLine(format,info);break;}
        if(line==null)line=AudioSystem.getTargetDataLine(format);
        try{
            synchronized(LocalMedia.class){
                if(!current(token))return;
                microphone=line;
                line.open(format);line.start();
            }
            // Bounded in-memory dictation, sent only through the child process's local stdin.
            byte[] block=new byte[2048];
            for(int left=16000*2*5;left>0 && current(token);){
                int read=line.read(block,0,Math.min(block.length,left));
                if(read<=0)break;
                out.write(block,0,read);left-=read;
            }
        }finally{
            line.close();
            synchronized(LocalMedia.class){if(microphone==line)microphone=null;}
        }
    }
    private static void play(int token,byte[] wav,int volume,String output) throws Exception{
        try(var source=AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav))){
            var format=new AudioFormat(22050,16,1,true,false);
            try(var converted=AudioSystem.getAudioInputStream(format,source)){
                byte[] dry=converted.readAllBytes();int count=dry.length/2;
                byte[] wet=new byte[dry.length+14000];
                for(int i=0;i<wet.length/2;i++){
                    double sample=0;
                    for(int j=0;j<3;j++){
                        int index=i-j*3308;
                        if(index>=0 && index<count){
                            int s=(short)((dry[index*2]&255)|(dry[index*2+1]<<8));
                            sample+=s*(j==0?.72:j==1?.20:.08);
                        }
                    }
                    int s=(int)(Math.tanh(sample/22000)*18000*volume/100);
                    wet[i*2]=(byte)s;wet[i*2+1]=(byte)(s>>8);
                }
                Clip sound=null;
                for(var info:AudioSystem.getMixerInfo()) if(info.getName().equals(output)){sound=AudioSystem.getClip(info);break;}
                if(sound==null)sound=AudioSystem.getClip();
                synchronized(LocalMedia.class){
                    if(!current(token)){sound.close();return;}
                    clip=sound;clip.open(format,wet,0,wet.length);clip.start();
                }
            }
        }
    }
}
