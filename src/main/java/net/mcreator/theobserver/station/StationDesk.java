package net.mcreator.theobserver.station;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Window manager and pixels for the fictional Nacre workstation. No OS windows or filesystem browser. */
public final class StationDesk {
    public interface Host {
        String value(String key);
        void action(String action,String text);
        List<String> mail();
        BufferedImage mirrorImage();
        BufferedImage photograph();
    }
    private static final Map<String,String> TITLES=Map.ofEntries(
            Map.entry("files","Archives"),Map.entry("reader","Lecteur"),Map.entry("mail","Courrier"),
            Map.entry("console","Terminal"),Map.entry("mirror","Miroir"),Map.entry("settings","Préférences"),
            Map.entry("devices","Périphériques"),Map.entry("api","Service vocal et texte"),Map.entry("test","Diagnostic"),
            Map.entry("warning","Avant de commencer"),Map.entry("glitch","Défaut de synchronisation"),
            Map.entry("gesture","Reconnaissance"),Map.entry("question","Ligne ouverte"),Map.entry("transform","Dernière archive"));
    private static final List<String> LAUNCHERS=List.of("files","mail","console","mirror");
    private static final List<String> FILES=List.of("journal.txt","replay.log","signal.dat","veille.img","registre.txt","contrechamp.img");
    private static final String[] TYPES={"Document","Journal","Données","Photographie","Feuillet scellé","Photographie"};
    private static final DateTimeFormatter CLOCK=DateTimeFormatter.ofPattern("HH:mm");
    private static final Color INK=new Color(217,226,205), PAPER=new Color(34,45,46), SIDE=new Color(43,56,56),
            RULE=new Color(64,81,77), MUTED=new Color(161,182,167), ORANGE=new Color(223,120,67),
            DARK=new Color(24,41,43), LIGHT=new Color(231,239,223), GREEN=new Color(151,207,164);
    private static final Font SANS=new Font(Font.SANS_SERIF,Font.PLAIN,14), BOLD=SANS.deriveFont(Font.BOLD),
            MONO=new Font(Font.MONOSPACED,Font.PLAIN,12), TITLE=new Font(Font.MONOSPACED,Font.BOLD,24);
    private static final BufferedImage WALLPAPER=readWallpaper();

    private static BufferedImage readWallpaper(){
        try(var stream=StationDesk.class.getResourceAsStream("/assets/the_observer/station/estran.jpg")){
            return stream==null?null:ImageIO.read(new javax.imageio.stream.MemoryCacheImageInputStream(stream));
        }catch(IOException ex){return null;}
    }
    private static final class Window {
        final String app;
        Rectangle box,restore;
        boolean minimized;
        Window(String app,Rectangle box){this.app=app;this.box=box;}
    }
    private record Hit(Window window,String id,Rectangle rect){}
    private final Host host;
    private final List<Window> windows=new ArrayList<>();
    private final List<Hit> hits=new ArrayList<>();
    private final List<String> console=new ArrayList<>(List.of("Canal local ouvert. Tape « aide » pour les commandes."));
    private final Map<String,String> inputs=new HashMap<>();
    private final BufferedImage image;
    private Graphics2D g;
    private StationTypeface face;
    public void setTypeface(StationTypeface face){this.face=face;dirty();}
    private Window drawing,drag;
    private int dragX,dragY,mailIndex=-1,mouseX=-1,mouseY=-1,revision;
    private String keyFocus="",file=FILES.getFirst(),notice="",inputOwner="";
    private boolean boot;
    private final long born=System.nanoTime();
    private long noticeUntil;
    private Rectangle portrait;
    public final int width,height;

    public StationDesk(int width,int height,String app,Host host){
        this.width=width;this.height=height;this.host=host;
        image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        boot=app.equals("boot");
        open(boot||app.equals("desktop")?"files":app);
    }

    public void open(String app){
        if(!TITLES.containsKey(app))return;
        Window old=front(),w=find(app);
        if(w==null){
            int ww=Math.min(width-34,switch(app){case "files","devices","mirror","settings","test"->615;case "warning"->548;default->546;});
            int hh=switch(app){case "devices"->394;case "warning"->310;case "mirror"->376;case "files"->396;case "test"->324;default->340;};
            hh=Math.min(hh,height-94);
            int x=Math.clamp((width-ww)/2-18+(windows.size()%3)*24,12,width-ww-12);
            int y=Math.clamp((height-hh)/2-5+(windows.size()%3)*16,46,height-hh-48);
            w=new Window(app,new Rectangle(x,y,ww,hh));
        }
        windows.remove(w);windows.add(w);w.minimized=false;
        if(old!=null && old!=w)leave(old);
        keyFocus="";inputOwner="";
        if(app.equals("question") || app.equals("console"))inputOwner=app;
        revision++;
    }
    private Window front(){for(int i=windows.size()-1;i>=0;i--)if(!windows.get(i).minimized)return windows.get(i);return null;}
    private Window find(String app){for(var w:windows)if(w.app.equals(app))return w;return null;}
    private boolean modal(){var w=front();return w!=null&&w.app.equals("warning");}
    public String active(){var w=front();return w==null?"desktop":w.app;}
    private void leave(Window w){host.action("leave",w.app);}
    public int revision(){return revision;}
    public Rectangle portrait(){return portrait==null?null:new Rectangle(portrait);}
    public void setInput(String app,String value){inputs.put(app,value);revision++;}
    public void message(String text){notice=text;noticeUntil=System.nanoTime()+5_000_000_000L;revision++;}
    public void appendLog(String text){console.add(text);while(console.size()>30)console.removeFirst();revision++;}
    public void dirty(){revision++;}
    public void tick(){
        if(boot && System.nanoTime()-born>800_000_000L){boot=false;revision++;}
        if(!notice.isEmpty() && System.nanoTime()>noticeUntil){notice="";revision++;}
    }
    public BufferedImage render(int mx,int my){
        mouseX=mx;mouseY=my;hits.clear();portrait=null;drawing=null;
        g=image.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            back();
            if(boot){bootPanel();return image;}
            for(var w:windows)if(!w.minimized)window(w);
            drawing=null;
            if(!modal())taskbar();
            if(!notice.isEmpty()&&!modal()){
                int n=Math.min(width-44,Math.max(200,measure(SANS,notice)+32));
                rr(width-n-16,height-90,n,34,8,DARK);
                text(clip(notice,n-26,SANS),width-n-3,height-68,SANS,LIGHT);
            }
        }finally{g.dispose();g=null;}
        return image;
    }
    private void back(){
        if(WALLPAPER!=null){
            int iw=WALLPAPER.getWidth(),ih=WALLPAPER.getHeight();
            double zoom=Math.max(width/(double)iw,height/(double)ih);
            int w=(int)Math.ceil(iw*zoom),h=(int)Math.ceil(ih*zoom);
            g.drawImage(WALLPAPER,(width-w)/2,(height-h)/2,w,h,null);
        }else fill(0,0,width,height,new Color(58,94,93));
        g.setPaint(new GradientPaint(0,0,new Color(7,33,38,62),width*.86f,height,new Color(11,35,40,3)));
        g.fillRect(0,0,width,height);
        fill(0,0,width,34,new Color(15,34,37,242));
        beacon(20,10,16,LIGHT);
        text("NACRE",47,23,BOLD.deriveFont(16f),LIGHT);
        line(119,8,119,26,new Color(76,101,99));
        text("Poste de veille",134,22,SANS,new Color(191,211,201));
        String external=host.value("external");
        int statusX=width-100-measure(MONO,external.isEmpty()?"Local":external);
        dot(statusX-13,16,4,external.isEmpty()?GREEN:ORANGE);
        text(external.isEmpty()?"Local":external,statusX,21,MONO,LIGHT);
        text(LocalTime.now().format(CLOCK),width-65,22,MONO.deriveFont(14f),LIGHT);
        if(boot || modal())return;
        for(int i=0;i<LAUNCHERS.size();i++){
            String app=LAUNCHERS.get(i);
            int y=56+80*i;
            Rectangle box=new Rectangle(12,y-6,76,73);
            if(box.contains(mouseX,mouseY))rr(box.x,box.y,box.width,box.height,9,new Color(10,37,39,144));
            icon(app,35,y+2,32);
            String label=TITLES.get(app);int tx=50-measure(SANS,label)/2;
            text(label,tx+1,y+50,SANS,new Color(7,25,25));text(label,tx,y+49,SANS,Color.WHITE);
            hit("app/"+app,box);
        }
    }
    private void taskbar(){
        int y=height-40;fill(0,y,width,40,new Color(15,34,37,246));
        hit("block",new Rectangle(0,y,width,40));
        tool("app/settings","Réglages",12,y+6,95,28,false,true);
        int x=120;
        int available=width-116-x;
        int tab=Math.min(110,Math.max(34,available/Math.max(1,windows.size())));
        for(var w:windows){
            Rectangle b=new Rectangle(x,y+5,tab-4,30);
            if(w==front())rr(b.x,b.y,b.width,b.height,5,new Color(64,88,85));
            else if(b.contains(mouseX,mouseY))rr(b.x,b.y,b.width,b.height,5,new Color(48,69,67));
            text(clip(TITLES.get(w.app),b.width-12,SANS),x+6,y+24,SANS,w.minimized?new Color(157,177,166):LIGHT);
            hit("task/"+w.app,b);x+=tab;
        }
        tool("exit","Quitter",width-92,y+6,79,28,false,true);
    }
    private void bootPanel(){
        int x=width/2-150,y=height/2-57;
        rr(x,y,300,114,12,DARK);beacon(x+22,y+24,26,LIGHT);
        text("Connexion au poste",x+64,y+42,BOLD.deriveFont(18f),LIGHT);
        text("Montage des archives",x+24,y+74,MONO,new Color(177,193,181));
        fill(x+24,y+89,252,3,MUTED);
        fill(x+24,y+89,(int)(252*Math.min(1,(System.nanoTime()-born)/8e8)),3,ORANGE);
    }
    private void window(Window w){
        drawing=w;Rectangle b=w.box;
        if(w.app.equals("warning"))fill(0,34,width,height-34,new Color(4,23,26,132));
        rr(b.x+4,b.y+8,b.width,b.height,13,new Color(7,24,24,67));
        rr(b.x,b.y,b.width,b.height,12,PAPER);
        hit("block",b);
        rr(b.x,b.y,b.width,37,12,w==front()?DARK:new Color(61,79,77));
        fill(b.x,b.y+22,b.width,15,w==front()?DARK:new Color(61,79,77));
        icon(w.app,b.x+13,b.y+9,19);
        text(TITLES.get(w.app),b.x+42,b.y+24,BOLD,LIGHT);
        hit("drag",new Rectangle(b.x,b.y,b.width,36));
        if(!w.app.equals("warning")){
            chrome("min",b.x+b.width-86,b.y+5);
            chrome("max",b.x+b.width-59,b.y+5);
            chrome("close",b.x+b.width-32,b.y+5);
        }
        int x=b.x+23,y=b.y+58,ww=b.width-46;
        switch(w.app){
            case "files" -> files(b);
            case "reader" -> reader(x,y,ww,b);
            case "mail" -> inbox(x,y,ww);
            case "console" -> terminal(x,y,ww,b);
            case "mirror" -> mirror(x,y,ww,b);
            case "settings","devices","api","test" -> settings(w.app,x,y,ww);
            case "warning" -> warning(x,y,ww,b);
            case "question","gesture","transform","glitch" -> sequence(w.app,x,y,ww,b);
        }
    }
    private void chrome(String id,int x,int y){
        Rectangle r=new Rectangle(x,y,25,26);
        if(r.contains(mouseX,mouseY))rr(x,y,25,26,5,id.equals("close")?new Color(152,68,47):MUTED);
        g.setStroke(new BasicStroke(1.4f));g.setColor(LIGHT);
        if(id.equals("min"))g.drawLine(x+8,y+15,x+16,y+15);
        else if(id.equals("max"))g.drawRect(x+8,y+8,9,9);
        else{g.drawLine(x+8,y+8,x+17,y+17);g.drawLine(x+17,y+8,x+8,y+17);}
        hit(id,r);
    }
    private void files(Rectangle b){
        int side=143,x=b.x+side+19,y=b.y+67,w=b.width-side-37;
        fill(b.x,b.y+37,side,b.height-61,SIDE);
        text("VOLUMES",b.x+16,b.y+61,MONO,MUTED);
        rr(b.x+8,b.y+73,side-16,33,5,new Color(52,70,66));
        icon("files",b.x+17,b.y+80,18);text("Archives",b.x+42,b.y+95,BOLD,INK);
        text("RACCOURCIS",b.x+16,b.y+139,MONO,MUTED);
        for(int i=0;i<2;i++){
            String app=i==0?"mail":"mirror";int yy=b.y+153+i*33;
            icon(app,b.x+17,yy+4,17);text(TITLES.get(app),b.x+42,yy+19,SANS,INK);
            hit("app/"+app,new Rectangle(b.x+7,yy,side-14,29));
        }
        text("Poste local   /   Volume A",x,y,MONO,MUTED);
        text("Archives",x,y+39,TITLE,INK);
        line(x,y+57,x+w,y+57,RULE);
        text("NOM",x+28,y+75,MONO,MUTED);text("TYPE",x+w-102,y+75,MONO,MUTED);
        for(int i=0;i<FILES.size()-(host.photograph()==null?1:0);i++){
            int yy=y+84+i*32;
            Rectangle r=new Rectangle(x-4,yy-2,w+8,31);
            if(r.contains(mouseX,mouseY))rr(r.x,r.y,r.width,r.height,4,new Color(57,73,69));
            icon(i==3||i==5?"photo":"doc",x,yy+5,17);text(FILES.get(i),x+28,yy+19,BOLD,INK);
            text(TYPES[i],x+w-102,yy+19,SANS.deriveFont(13f),MUTED);
            line(x,yy+28,x+w,yy+28,new Color(60,72,70));hit("read/"+i,r);
        }
        fill(b.x+1,b.y+b.height-24,b.width-2,18,new Color(39,51,50));
        text((host.photograph()==null?5:6)+" fichiers",b.x+14,b.y+b.height-9,MONO,MUTED);
    }
    private void reader(int x,int y,int w,Rectangle b){
        text("Volume A  /  Archives",x,y,MONO,MUTED);text(file,x,y+41,TITLE,INK);
        if(file.equals("contrechamp.img") && host.photograph()!=null){
            int h=Math.min(b.height-147,w*3/4),ww=h*4/3;
            g.drawImage(host.photograph(),x+(w-ww)/2,y+57,ww,h,null);
        }else if(file.equals("veille.img") && WALLPAPER!=null){
            int h=b.height-154;g.setClip(x,y+62,w,h);
            g.drawImage(WALLPAPER,x,y+56,w,(int)(w*.565),null);g.setClip(null);
        }else{
            String line=switch(file){
                case "registre.txt"->host.value("ledger");
                case "contrechamp.img"->"La plaque est encore vierge.";
                case "journal.txt"->"À marée basse, le voyant du relais s’éteint. Ce soir, il a cligné une deuxième fois, après que j’ai débranché le poste.";
                case "replay.log"->"02:14   Passage enregistré.\n02:14   Une seconde trace suit la première.\n02:15   L’une des deux s’est arrêtée pour regarder.";
                default->"7F  4E  41  43  52  45\nLa bande s’arrête au même endroit à chaque lecture. Sous le souffle, une charnière tourne.";
            };
            wrapped(line,x,y+81,w-16,SANS.deriveFont(17f),INK,25);
        }
    }
    private void inbox(int x,int y,int w){
        text("Boîte de réception",x,y+23,TITLE,INK);
        var messages=host.mail();
        if(messages.isEmpty()){wrapped("Aucun courrier. Les messages du relais arrivent après la rencontre avec le double.",x,y+68,w-14,SANS,MUTED,22);return;}
        for(int i=0;i<messages.size();i++){
            int yy=y+47+i*43;
            Rectangle r=new Rectangle(x,yy,w,37);
            if(mailIndex==i||r.contains(mouseX,mouseY))rr(r.x,r.y,r.width,r.height,5,SIDE);
            icon("mail",x+9,yy+9,20);text("Relais côtier",x+38,yy+16,BOLD,INK);
            text(clip(messages.get(i),w-50,SANS),x+38,yy+31,SANS.deriveFont(13f),MUTED);
            hit("letter/"+i,r);
        }
        if(mailIndex>=0 && mailIndex<messages.size())wrapped(messages.get(mailIndex),x,y+209,w,TITLE.deriveFont(21f),INK,25);
    }
    private void terminal(int x,int y,int w,Rectangle b){
        int h=b.height-130;
        rr(x,y-5,w,h,6,new Color(24,41,40));
        int count=Math.min(console.size(),(h-18)/19);
        for(int i=0;i<count;i++)text(clip(console.get(console.size()-count+i),w-24,MONO),x+12,y+16+i*19,MONO,GREEN);
        input("console",x,y+h+8,w-92);
        tool("enter","Exécuter",x+w-84,y+h+8,84,30,true,false);
    }
    private void mirror(int x,int y,int w,Rectangle b){
        text("Retour optique",x,y+23,TITLE,INK);
        int px=x,py=y+43,pw=Math.min(289,w-198),ph=190;
        rr(px,py,pw,ph,6,new Color(29,48,49));
        BufferedImage live=host.mirrorImage();
        int imgW=Math.min(pw-8,(ph-8)*4/3),imgH=imgW*3/4;
        Rectangle frame=new Rectangle(px+(pw-imgW)/2,py+(ph-imgH)/2,imgW,imgH);
        if(live!=null)g.drawImage(live,frame.x,frame.y,frame.width,frame.height,null);
        else{
            for(int i=0;i<ph-6;i+=6)line(px+4,py+3+i,px+pw-5,py+3+i,new Color(41,61,60));
            if(drawing==front())portrait=frame;
        }
        int rx=x+pw+18,rw=w-pw-18;
        text(host.value("cameraRunning").equals("on")?"WEBCAM ACTIVE":"AVATAR LOCAL",rx,py+16,MONO,INK);
        wrapped(host.value("mirrorStatus"),rx,py+42,rw,SANS,MUTED,19);
        tool("camera",""+(host.value("cameraRunning").equals("on")?"Couper la webcam":"Activer la webcam"),rx,py+108,rw,34,true,false);
        wrapped("30 s · affichage local. Fermer le miroir coupe le flux.",rx,py+161,rw,SANS.deriveFont(12f),MUTED,16);
        tool("app/devices","Périphériques",x,b.y+b.height-47,134,29,false,false);
    }
    private void warning(int x,int y,int w,Rectangle b){
        text("Ouvrir une session de veille",x,y+30,TITLE,INK);
        wrapped("Le jeu simule la prise de contrôle de ce poste. Les archives s’ouvrent en jeu. Les effets Windows demandent une autorisation dans la régie.",x,y+69,w,SANS.deriveFont(16f),INK,23);
        wrapped("La webcam et le micro demandent une action séparée. Échap quitte la vue. F8 arrête le scénario.",x,y+151,w,SANS,MUTED,20);
        tool("decline","Quitter",x,b.y+b.height-49,108,32,false,false);
        tool("accept","Entrer dans la station",x+w-214,b.y+b.height-49,214,32,true,false);
    }
    private void settings(String app,int x,int y,int w){
        if(app.equals("test")){
            text("Essais de scène",x,y+22,TITLE,INK);
            String[] ids={"start","replay","messages","spawn","glitch","gesture","final","transform","jumpscare","stop"};
            String[] names={"Observation","Double","Courrier","Apparition","Corruption","Geste","Entretien","Transformation","Sursaut","Arrêter"};
            int split=(w-12)/2;
            for(int i=0;i<ids.length;i++)tool("test/"+ids[i],names[i],x+(i%2)*(split+12),y+43+(i/2)*35,split,29,false,false);
            return;
        }
        if(app.equals("api")){
            text("Réponse distante",x,y+23,TITLE,INK);
            wrapped("Le relais reçoit des catégories de jeu. Les textes saisis, le micro et les images du miroir restent hors de la requête OpenAI.",x,y+61,w,SANS,MUTED,21);
            row("api","Accès OpenAI",x,y+105,w);row("key","Clé de session",x,y+140,w);
            tool("forget","Effacer la clé",x,y+190,140,31,false,false);tool("regie","Régie et budget",x+148,y+190,165,31,false,false);return;
        }
        if(app.equals("devices")){
            text("Entrées et sorties",x,y+23,TITLE,INK);
            String[] ids={"source","cameraIndex","allowCamera","allowMic","mic","speaker","voice"};
            String[] names={"Pilote du miroir","Caméra","Geste par webcam","Dictée au micro","Microphone","Sortie des voix","Volume des voix"};
            for(int i=0;i<ids.length;i++)row(ids[i],names[i],x,y+43+i*32,w);
            tool("app/api","Service OpenAI",x,y+277,160,30,false,false);return;
        }
        text("Réglages du poste",x,y+23,TITLE,INK);
        String[] ids={"volume","shock","visuals","captions","notices"};
        String[] labels={"Ambiance sonore","Intensité des sursauts","Effets visuels","Sous-titres d’ambiance","Notifications"};
        for(int i=0;i<ids.length;i++)row(ids[i],labels[i],x,y+40+i*28,w);
        tool("regie","Régie / autorisations",x,y+235,210,30,false,false);
        tool("app/devices","Périphériques",x,y+196,143,30,false,false);
        tool("app/test","Tester les scènes",x+150,y+196,158,30,false,false);
        tool("stop","Couper le signal",x+w-149,y+196,149,30,true,false);
    }
    private void row(String id,String label,int x,int y,int w){
        Rectangle r=new Rectangle(x,y,w,27);
        if(r.contains(mouseX,mouseY)||focused("option/"+id))rr(x,y,w,27,4,SIDE);
        text(label,x+4,y+18,SANS,INK);
        String v=host.value(id);
        text(clip(v,w/2-20,MONO),x+w/2,y+18,MONO,MUTED);
        text("›",x+w-15,y+19,BOLD,INK);
        hit("option/"+id,r);line(x,y+27,x+w,y+27,RULE);
    }
    private void sequence(String app,int x,int y,int w,Rectangle b){
        switch(app){
            case "glitch" -> {
                text("Synchronisation perdue",x,y+25,TITLE,INK);
                rr(x,y+53,w,108,5,DARK);
                int shift=(int)(4*Math.sin(System.nanoTime()/7e8));
                text("IL T’A VU",x+19+shift,y+117,new Font(Font.MONOSPACED,Font.BOLD,32),GREEN);
                tool("close","Fermer le diagnostic",x,y+186,196,32,false,false);
            }
            case "gesture" -> {
                text("Le Veilleur attend",x,y+26,TITLE,INK);
                wrapped("Les deux mains au-dessus des épaules, ou un signal au clavier. Choisis comment lui répondre.",x,y+63,w,SANS,INK,23);
                tool("hands","Lever les mains au clavier",x,y+125,230,34,true,false);
                if(host.value("allowCamera").equals("Autorisée"))
                    tool("gestureCamera","Activer la caméra pour ce geste",x,y+173,274,31,false,false);
                else tool("app/devices","Régler les autorisations",x,y+173,224,31,false,false);
            }
            case "question" -> {
                text("Entretien",x,y+24,TITLE,INK);
                wrapped(host.value("question"),x,y+62,w,BOLD.deriveFont(16f),INK,20);
                input(app,x,y+102,w);tool("answer","Répondre",x,y+145,104,32,true,false);
                tool("speak","Écouter",x+116,y+145,97,32,false,false);
                if(host.value("allowMic").equals("Autorisée"))tool("dictate","Dicter",x+224,y+145,92,32,false,false);
                if(host.value("api").equals("Autorisé"))tool("sendAI","Interroger le relais IA",x,y+189,228,30,false,false);
            }
            case "transform" -> {
                text("Le dernier visage",x,y+25,TITLE,INK);
                wrapped("Garde le masque du Veilleur ou indique le chemin d’une image locale PNG ou JPEG.",x,y+61,w,SANS,MUTED,22);
                input(app,x,y+112,w);tool("import","Importer le visage",x,y+154,176,31,false,false);
                tool("seal","Sceller le masque",x+w-177,y+198,177,32,true,false);
            }
        }
    }
    private void input(String id,int x,int y,int w){
        rr(x,y,w,30,4,DARK);g.setColor(inputOwner.equals(id)?MUTED:RULE);g.drawRoundRect(x,y,w,30,5,5);
        String value=inputs.getOrDefault(id,"");
        String prompt=id.equals("console")?"> ":"";
        String shown=prompt+value+(inputOwner.equals(id)?"│":"");
        while(shown.length()>1 && measure(MONO,shown)>w-16)shown=shown.substring(shown.offsetByCodePoints(0,1));
        text(shown,x+8,y+20,MONO,INK);hit("input",new Rectangle(x,y,w,30));
    }
    private void tool(String id,String label,int x,int y,int w,int h,boolean primary,boolean dark){
        Rectangle r=new Rectangle(x,y,w,h);boolean hot=r.contains(mouseX,mouseY)||focused(id);
        Color bg=primary?(hot?new Color(234,147,93):ORANGE):dark?(hot?new Color(69,90,84):new Color(46,67,65)):(hot?new Color(73,92,83):new Color(53,69,65));
        rr(x,y,w,h,5,bg);String caption=clip(label,w-14,BOLD);
        text(caption,x+(w-measure(BOLD,caption))/2,y+(h+10)/2,BOLD,primary?DARK:LIGHT);hit(id,r);
    }
    private boolean focused(String id){return drawing==front() && keyFocus.equals(id);}
    private void hit(String id,Rectangle r){hits.add(new Hit(drawing,id,new Rectangle(r)));}
    private void fill(int x,int y,int w,int h,Color c){g.setColor(c);g.fillRect(x,y,w,h);}
    private void rr(int x,int y,int w,int h,int rad,Color c){g.setColor(c);g.fillRect(x,y,w,h);if(w>9 && h>9){g.setColor(c.brighter());g.drawLine(x,y,x+w-1,y);g.setColor(c.darker());g.drawLine(x,y+h-1,x+w-1,y+h-1);}}
    private void line(int x,int y,int xx,int yy,Color c){g.setColor(c);g.setStroke(new BasicStroke(1f));g.drawLine(x,y,xx,yy);}
    private void dot(int x,int y,int r,Color c){g.setColor(c);g.fillOval(x-r,y-r,2*r,2*r);}
    private void text(String s,int x,int y,Font f,Color c){if(face!=null){face.paint(g,s,x,y,f,c);return;}g.setFont(f);g.setColor(c);g.drawString(s,x,y);}
    private int measure(Font f,String s){return face==null?g.getFontMetrics(f).stringWidth(s):face.paint(g,s,0,0,f,null);}
    private String clip(String s,int max,Font f){
        if(measure(f,s)<=max)return s;
        int n=s.length();while(n>0 && measure(f,s.substring(0,n)+"…")>max)n--;
        return s.substring(0,n)+"…";
    }
    private void wrapped(String src,int x,int y,int max,Font font,Color col,int lineHeight){
        for(String para:src.split("\n",-1)){
            String row="";
            for(String word:para.split(" ")){
                String trial=row.isEmpty()?word:row+" "+word;
                if(!row.isEmpty() && measure(font,trial)>max){text(row,x,y,font,col);y+=lineHeight;row=word;}else row=trial;
            }
            text(clip(row,max,font),x,y,font,col);y+=lineHeight;
        }
    }
    private void beacon(int x,int y,int s,Color color){
        g.setColor(color);g.setStroke(new BasicStroke(2));
        g.drawArc(x,y,s,s,15,145);g.drawArc(x+3,y+3,s-6,s-6,15,145);
        g.fillPolygon(new int[]{x+s/2,x+3,x+s-3},new int[]{y+5,y+s,y+s},3);
    }
    private void icon(String id,int x,int y,int size){
        var transform=g.getTransform();g.translate(x,y);g.scale(size/32.,size/32.);
        g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(id){
            case "files" -> {rr(1,6,14,11,4,new Color(204,142,76));rr(1,10,30,19,4,new Color(249,196,111));line(4,14,27,14,new Color(255,225,165));}
            case "mail" -> {rr(1,5,30,22,4,new Color(198,218,210));line(3,8,16,18,MUTED);line(16,18,29,8,MUTED);}
            case "console" -> {rr(1,3,30,26,5,new Color(63,81,77));line(6,11,12,16,GREEN);line(12,16,6,21,GREEN);line(16,21,23,21,GREEN);}
            case "mirror" -> {rr(4,1,24,29,6,new Color(156,182,178));rr(7,4,18,23,4,new Color(81,132,136));line(9,17,18,8,LIGHT);line(11,21,17,15,LIGHT);}
            case "photo","reader" -> {rr(2,3,28,26,3,new Color(205,215,193));g.setColor(new Color(77,106,93));g.fillPolygon(new int[]{4,12,17,22,29},new int[]{25,11,19,14,25},5);dot(22,9,3,ORANGE);}
            case "doc" -> {rr(6,1,21,29,3,new Color(184,200,182));for(int yy=10;yy<23;yy+=5)line(10,yy,22,yy,MUTED);}
            case "settings","devices","test","api" -> {for(int i=0;i<3;i++){int yy=7+i*8;line(2,yy,30,yy,new Color(161,193,178));dot(8+(i*7)%15,yy,3,ORANGE);}}
            default -> beacon(2,2,28,new Color(237,177,112));
        }
        g.setTransform(transform);
    }

    public void click(int x,int y){
        for(int i=hits.size()-1;i>=0;i--){
            Hit h=hits.get(i);if(!h.rect.contains(x,y))continue;
            if(modal() && h.window!=front())return;
            if(h.window!=null && h.window!=front()){
                Window previous=front();windows.remove(h.window);windows.add(h.window);if(previous!=null)leave(previous);
            }
            if(h.id.equals("drag")){drag=h.window;dragX=x-drag.box.x;dragY=y-drag.box.y;}
            else if(!h.id.equals("block"))activate(h);
            revision++;return;
        }
    }
    public void drag(int x,int y){
        if(drag==null || drag.restore!=null)return;
        drag.box.x=Math.clamp(x-dragX,0,width-drag.box.width);
        drag.box.y=Math.clamp(y-dragY,35,height-drag.box.height-40);revision++;
    }
    public void release(){drag=null;}
    private void activate(Hit h){
        String id=h.id;Window w=h.window;
        if(!id.equals("input"))host.action("keySound","");
        if(id.startsWith("app/")){open(id.substring(4));return;}
        if(id.startsWith("task/")){
            var t=find(id.substring(5));if(t!=null && t==front()){leave(t);t.minimized=true;}else if(t!=null)open(t.app);
            return;
        }
        if(id.startsWith("read/")){file=FILES.get(Integer.parseInt(id.substring(5)));open("reader");return;}
        if(id.startsWith("letter/")){mailIndex=Integer.parseInt(id.substring(7));return;}
        if(id.startsWith("test/")){host.action("test",id.substring(5));return;}
        if(id.startsWith("option/")){host.action("option",id.substring(7));return;}
        switch(id){
            case "min" -> {leave(w);w.minimized=true;keyFocus="";inputOwner="";}
            case "max" -> {
                if(w.restore==null){w.restore=new Rectangle(w.box);w.box=new Rectangle(4,37,width-8,height-82);}
                else{w.box=w.restore;w.restore=null;}
            }
            case "close" -> {leave(w);windows.remove(w);keyFocus="";inputOwner="";}
            case "input" -> {inputOwner=w.app;keyFocus="input";}
            case "enter" -> terminalCommand();
            default -> host.action(id,w==null?"":inputs.getOrDefault(w.app,""));
        }
    }
    private void terminalCommand(){
        String cmd=inputs.getOrDefault("console","").strip();setInput("console","");
        if(cmd.isBlank())return;
        appendLog("> "+cmd);
        switch(cmd.toLowerCase(Locale.ROOT)){
            case "aide","help" -> appendLog("aide · ls · lire <nom> · sceau <matériau> · statut · effacer");
            case "ls" -> appendLog(String.join("    ",FILES.subList(0,host.photograph()==null?5:6)));
            case "statut" -> host.action("status","");
            case "effacer" -> console.clear();
            default -> {
                if(cmd.toLowerCase(Locale.ROOT).startsWith("sceau ")){host.action("solve",cmd.substring(6).strip());return;}
                String name=cmd.startsWith("lire ")?cmd.substring(5).strip():"";
                if(FILES.contains(name)){file=name;open("reader");}else appendLog("Commande inconnue. Tape « aide ».");
            }
        }
    }
    public boolean typing(){return !inputOwner.isEmpty() && inputOwner.equals(active());}
    public void type(String raw){
        if(!typing())return;
        String clean=raw.codePoints().limit(1024).filter(c->!Character.isISOControl(c)).collect(StringBuilder::new,StringBuilder::appendCodePoint,StringBuilder::append).toString();
        String value=inputs.getOrDefault(inputOwner,"")+clean;
        int limit=inputOwner.equals("transform")?1024:140;
        setInput(inputOwner,value.substring(0,Math.min(limit,value.length())));
    }
    public void backspace(){
        if(!typing())return;
        String v=inputs.getOrDefault(inputOwner,"");if(!v.isEmpty())setInput(inputOwner,v.substring(0,v.offsetByCodePoints(v.length(),-1)));
    }
    public void tab(boolean backwards){
        Window w=front();
        var choices=hits.stream().filter(h->h.window==w && !List.of("block","drag","min","max").contains(h.id)).toList();
        if(choices.isEmpty())return;
        int i=0;while(i<choices.size()&&!choices.get(i).id.equals(keyFocus))i++;
        int next=i==choices.size()?(backwards?choices.size()-1:0):Math.floorMod(i+(backwards?-1:1),choices.size());
        keyFocus=choices.get(next).id;inputOwner=keyFocus.equals("input")?active():"";revision++;
    }
    public void enter(){
        if(typing()){
            if(active().equals("console"))terminalCommand();
            else if(active().equals("question"))host.action("answer",inputs.getOrDefault("question",""));
            return;
        }
        for(Hit h:List.copyOf(hits))if(h.window==front() && h.id.equals(keyFocus)){activate(h);revision++;return;}
    }
    public void escape(){
        Window w=front();if(w==null){host.action("exit","");return;}
        if(w.app.equals("warning")){host.action("decline","");return;}
        if(w.app.equals("boot")||windows.size()==1){host.action("exit","");return;}
        leave(w);windows.remove(w);keyFocus="";inputOwner="";revision++;
    }
}
