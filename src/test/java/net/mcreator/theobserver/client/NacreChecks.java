package net.mcreator.theobserver.client;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.mcreator.theobserver.station.*;

/** Headless regressions for the production pipe, codec, quota ledger and workstation. */
public final class NacreChecks {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void rejects(IOAction call)throws Exception{
        try{call.run();}catch(IOException expected){return;}
        throw new AssertionError("Malformed input was accepted");
    }
    interface IOAction{void run()throws Exception;}
    public static void main(String[] args)throws Exception{
        mirror();media();ledger();desktop();
        System.out.println("PASS: mirror protocol, UV atlas, PCM filter, concurrent budget and workstation");
    }
    static void mirror()throws Exception{
        int w=MirrorStream.WIDTH,h=MirrorStream.HEIGHT;
        var data=new ByteArrayOutputStream();var out=new DataOutputStream(data);out.writeInt(0x4e534d31);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){out.write(x);out.write(y);out.write(219);out.write(17);}
        var in=new MirrorStream(new DataInputStream(new ByteArrayInputStream(data.toByteArray())));
        int[] frame=in.read();check(frame.length==256*192,"Frame size");
        check(frame[0]==0xffdb00ff && frame[w*h-1]==0xffdbbf00,"Colour and horizontal reflection");
        rejects(in::read);
        rejects(()->new MirrorStream(new DataInputStream(new ByteArrayInputStream(new byte[4]))));
    }
    static void media()throws Exception{
        var im=new BufferedImage(1024,1024,BufferedImage.TYPE_INT_RGB);var g=im.createGraphics();
        try{g.setColor(Color.RED);g.fillRect(0,0,512,1024);g.setColor(Color.BLUE);g.fillRect(512,0,512,1024);}finally{g.dispose();}
        var png=new ByteArrayOutputStream();ImageIO.write(im,"png",png);
        for(String form:List.of("observer_receiver","observer_estran","observer_abysses")){
            int[] pair=SignalCodec.atlas(png.toByteArray(),form);check(pair.length==8192,"Atlas transition");
            int face=4096+8*64+8;
            check(pair[face]==0xfff80000 && pair[face+7]==0xff0000f8,"Face UV orientation");
            check(pair[4096+40*64+27]==pair[40*64+27],"Untouched mantle");
        }
        rejects(()->SignalCodec.atlas(new byte[8],"observer_receiver"));
        byte[] dry=new byte[2000];dry[1]=64;byte[] wet=SignalCodec.filter(dry);
        check(wet.length==6800 && (wet[0]!=0 || wet[1]!=0) && (wet[4224]!=0 || wet[4225]!=0),"PCM echo");
        rejects(()->SignalCodec.filter(new byte[1]));
    }
    static void ledger()throws Exception{
        Path dir=Files.createTempDirectory("nacre-test-");
        try{
            try(var exec=Executors.newFixedThreadPool(6)){
                var results=new ArrayList<Future<Boolean>>();
                for(int i=0;i<16;i++)results.add(exec.submit(()->RelayBudget.reserve(dir,2,10)));
                int accepted=0;for(var f:results)if(f.get())accepted++;
                check(accepted==5,"Concurrent allowance");
            }
            check(!RelayBudget.reserve(dir,1,10),"Persistent cap");
            Files.writeString(dir.resolve("allowance.tsv"),LocalDate.now(ZoneOffset.UTC).minusDays(1)+"\t24\t50");
            check(RelayBudget.reserve(dir,1,10),"UTC rollover");
            Files.writeString(dir.resolve("allowance.tsv"),"broken");check(!RelayBudget.reserve(dir,1,10),"Damaged ledger");
        }finally{
            try(var paths=Files.walk(dir)){for(var file:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(file);}
        }
    }
    static void desktop()throws Exception{
        var actions=new ArrayList<String>();
        var host=new StationDesk.Host(){
            public String value(String k){return switch(k){case "ledger","clue"->"Le registre de verre.";default->"";};}
            public void action(String k,String text){actions.add(k+":"+text);}
            public List<String> mail(){return List.of("Une page de sel.");}
            public BufferedImage mirrorImage(){return null;}
            public BufferedImage photograph(){return new BufferedImage(256,192,BufferedImage.TYPE_INT_RGB);}
        };
        for(int w:new int[]{760,992,1280}){
            var desk=new StationDesk(w,560,"warning",host);
            desk.render(-1,-1);desk.escape();check(actions.contains("decline:"),"Warning escape");
            for(String name:List.of("files","mirror","settings","devices","api","glitch","gesture","question","transform","mail","console")){
                desk.open(name);check(desk.render(0,0).getWidth()==w,"Render "+name);
            }
            desk.type("lire contrechamp.img");desk.enter();check(desk.active().equals("reader"),"Photo available");
            desk.render(0,0);desk.open("console");desk.type("sceau CUIVRE");desk.enter();
            check(actions.contains("solve:CUIVRE"),"Puzzle keyboard");
        }
    }
}
