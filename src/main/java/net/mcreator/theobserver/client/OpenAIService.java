package net.mcreator.theobserver.client;

import com.google.gson.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import net.minecraft.client.Minecraft;
import net.mcreator.theobserver.horror.VeilleEvent;
import net.neoforged.fml.loading.FMLPaths;

final class OpenAIService {
    enum Motif { SEL, AMBRE, SCHISTE }
    enum Framing { RIVE, PROFIL, PLONGEE }
    enum Outside { NONE, BULLETIN, TERMINAL, DOCUMENT, WALLPAPER, CHIME }
    record Scene(VeilleEvent event,Motif motif,Framing camera,Outside outside,String line,String journal,String clue,String seal){}
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private static final ExecutorService IO=Executors.newVirtualThreadPerTaskExecutor();
    private static final Map<String,Future<?>> active=new HashMap<>();
    private static int generation;
    private static volatile long retryAt;
    private static volatile String status="Hors ligne";
    static String status(){return status;}
    static void refreshCredentials(){retryAt=0;status="Prêt";}
    static Path directory() throws IOException{
        Path dir=FMLPaths.GAMEDIR.get().resolve("the_observer");
        Files.createDirectories(dir);
        if(Files.isSymbolicLink(dir))throw new IOException("Répertoire redirigé");
        return dir;
    }
    static synchronized void cancel(){generation++;for(var task:active.values())task.cancel(true);active.clear();}
    interface Job<T>{T run() throws Exception;}
    static synchronized <T> void job(String kind,Job<T> work,Consumer<T> done){
        if(active.containsKey(kind)){done.accept(null);return;}
        int token=generation;
        active.put(kind,IO.submit(()->{
            T value=null;
            try{value=work.run();}catch(Exception failure){if(status.equals("Requête en cours"))status="Délai dépassé ou liaison interrompue";else if(status.equals("Relais connecté"))status="Réponse inutilisable";}
            T result=value;
            Minecraft.getInstance().execute(()->{
                synchronized(OpenAIService.class){
                    if(token!=generation)return;
                    active.remove(kind);
                }
                done.accept(result);
            });
        }));
    }
    private static JsonObject obj(String... kv){
        var o=new JsonObject();for(int i=0;i<kv.length;i+=2)o.addProperty(kv[i],kv[i+1]);return o;
    }
    private static byte[] request(String key,int cap,int cost,String route,JsonObject body,int max,int seconds) throws Exception{
        if(Thread.currentThread().isInterrupted() || System.nanoTime()<retryAt)throw new IOException("Relais en pause");
        if(!RelayBudget.reserve(directory(),cost,cap)){status="Quota quotidien atteint";throw new IOException("Quota");}
        status="Requête en cours";
        var req=HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/"+route)).timeout(Duration.ofSeconds(seconds))
                .header("Authorization","Bearer "+key).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        var response=HTTP.send(req,HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(),max));
        if(response.statusCode()!=200){
            int code=response.statusCode();
            retryAt=System.nanoTime()+TimeUnit.SECONDS.toNanos(code==401||code==403?600:code==429?120:30);
            status=switch(code){case 401,403->"Clé ou accès au modèle refusé";case 429->"Quota du service atteint";default->"Relais indisponible (HTTP "+code+")";};
            throw new IOException("Relais indisponible");
        }
        status="Relais connecté";
        return response.body();
    }
    private static JsonObject values(String... options){
        var o=obj("type","string");
        if(options.length>0){var e=new JsonArray();for(String x:options)e.add(x);o.add("enum",e);}
        return o;
    }
    private static final String[] SEALS={"SEL","VERRE","CUIVRE"};
    private static JsonObject schema(){
        var props=new JsonObject();
        props.add("event",values(Arrays.stream(VeilleEvent.values()).map(Enum::name).toArray(String[]::new)));
        props.add("motif",values("SEL","SCHISTE","AMBRE"));props.add("camera",values("RIVE","PROFIL","PLONGEE"));
        props.add("outside",values("NONE","BULLETIN","TERMINAL","DOCUMENT","WALLPAPER","CHIME"));
        for(String field:List.of("line","journal","clue"))props.add(field,values());
        props.add("seal",values(SEALS));
        var required=new JsonArray();props.keySet().forEach(required::add);
        var schema=obj("type","object");schema.add("properties",props);schema.add("required",required);schema.addProperty("additionalProperties",false);
        var spec=obj("name","veille");spec.add("schema",schema);spec.addProperty("strict",true);
        var format=obj("type","json_schema");format.add("json_schema",spec);return format;
    }
    private static String prose(JsonObject obj,String key,int length){
        String v=obj.get(key).getAsString().strip();
        if(v.isEmpty()||v.length()>length||v.codePoints().anyMatch(Character::isISOControl)||v.contains("://")||v.contains("§"))throw new IllegalArgumentException();
        return v;
    }
    static void direct(String key,int cap,String context,Consumer<Scene> done){
        job("text",()->{
            // No packet strings, user text, names, paths, coordinates or sensor data are accepted here.
            if(!context.matches("(SURFACE|SHELTER|NIGHT) (RUN|CROUCH|BUILD|WALK) (SILENCE|FOOTSTEPS|CREAK|WATCH|PORTRAIT|WHISPER) [0-3]"))throw new IOException();
            var messages=new JsonArray();
            messages.add(obj("role","system","Tu es le gardien taciturne du relais Nacre dans Minecraft. Horreur douce, étrange et marine. Le contexte décrit lieu, geste, dernier événement et chapitre. Varie le prochain événement, privilégie le silence. Ne demande jamais une action hors jeu. Écris en français une réplique de moins de 65 caractères, une note d’archive de moins de 155 caractères et une devinette de moins de 90 caractères dont la réponse est le matériau seal. Choisis motif, caméra et interaction selon la scène. Tout reste fictif."));
            messages.add(obj("role","user",context));
            var body=obj("model","gpt-4.1-mini");body.add("messages",messages);body.add("response_format",schema());
            body.addProperty("store",false);body.addProperty("max_completion_tokens",260);
            var root=JsonParser.parseString(new String(request(key,cap,1,"chat/completions",body,65536,8),StandardCharsets.UTF_8)).getAsJsonObject();
            var choice=root.getAsJsonArray("choices").get(0).getAsJsonObject();
            if(!"stop".equals(choice.get("finish_reason").getAsString()))throw new IOException();
            var data=JsonParser.parseString(choice.getAsJsonObject("message").get("content").getAsString()).getAsJsonObject();
            var seal=prose(data,"seal",8);
            if(!List.of(SEALS).contains(seal)||data.size()!=8)throw new IOException();
            return new Scene(VeilleEvent.valueOf(prose(data,"event",12)),Motif.valueOf(prose(data,"motif",8)),Framing.valueOf(prose(data,"camera",8)),
                    Outside.valueOf(prose(data,"outside",12)),prose(data,"line",90),prose(data,"journal",180),prose(data,"clue",110),seal);
        },done);
    }
    private static String digest(String key)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
    }
    private static byte[] cached(String id,int max,Job<byte[]> fetch)throws Exception{
        Path dir=directory().resolve("cache");
        Files.createDirectories(dir);if(Files.isSymbolicLink(dir))throw new IOException();
        Path file=dir.resolve(digest(id)+".bin");
        if(Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&Files.size(file)>0 && Files.size(file)<=max)return Files.readAllBytes(file);
        byte[] raw=fetch.run();
        if(raw.length==0||raw.length>max||Thread.currentThread().isInterrupted())throw new IOException();
        Path temp=Files.createTempFile(dir,"pending-",".part");
        try{
            Files.write(temp,raw);
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
        try(var files=Files.list(dir)){
            var stale=files.filter(p->p.getFileName().toString().matches("[0-9a-f]{64}\\.bin"))
                    .sorted(Comparator.comparingLong((Path p)->p.toFile().lastModified()).reversed()).skip(32).toList();
            for(Path p:stale)Files.deleteIfExists(p);
        }
        return raw;
    }
    static void image(String key,int cap,Motif motif,int variant,Consumer<int[]> done){
        job("image",()->{
            String prompt="Square frontal abstract mask of a fictional Minecraft deep-sea receiver. A single off-centre luminous slit, dark slate, sculpted nacre scales, large readable shapes. No letters, people, gore or scenery. Mineral "+motif+". Engraving number "+variant+".";
            byte[] raw=cached("gpt-image-2-low/"+prompt,4_000_000,()->{
                var body=obj("model","gpt-image-2","prompt",prompt,"size","1024x1024","quality","low","output_format","png");
                String json=new String(request(key,cap,4,"images/generations",body,6_000_000,100),StandardCharsets.UTF_8);
                return Base64.getDecoder().decode(JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("data").get(0).getAsJsonObject().get("b64_json").getAsString());
            });
            return SignalCodec.atlas(raw,switch(motif){case SEL->"observer_receiver";case SCHISTE->"observer_abysses";case AMBRE->"observer_estran";});
        },done);
    }
    static void voice(String key,int cap,String generated,Motif tone,Consumer<byte[]> done){
        job("voice",()->cached("nacre-pcm-v1/"+tone+"/"+generated,1_200_000,()->{
            var body=obj("model","gpt-4o-mini-tts","voice","onyx","input",generated,"response_format","pcm","instructions",
                    "French fictional radio archivist, quiet, intelligible. "+switch(tone){case SEL->"Slow, measured pauses.";case AMBRE->"Soft, curious inflection.";case SCHISTE->"Dry, distant, slightly quicker.";});
            return SignalCodec.filter(request(key,cap,2,"audio/speech",body,1_150_000,25));
        }),done);
    }
}
