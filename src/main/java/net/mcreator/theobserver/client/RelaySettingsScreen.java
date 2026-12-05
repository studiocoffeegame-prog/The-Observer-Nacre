package net.mcreator.theobserver.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Native widgets inherit the player's selected font, GUI scale, narration and keyboard navigation. */
final class RelaySettingsScreen extends Screen {
    private record Option(String key,String label,String tip){}
    private static final Option[] ROWS={
        new Option("cinema","Cinématiques","Échap passe aussi le plan en cours. Le miroir reste accessible."),
        new Option("photos","Contrechamps","Photographies du personnage dans le monde. Consultation dans Archives."),
        new Option("api","Direction OpenAI","Envoie le lieu et le geste sous forme de catégories fictives. Une clé est requise."),
        new Option("key","Coller la clé de session","Lit le presse-papiers sur ce clic. La clé reste en mémoire."),
        new Option("forget","Effacer la clé","Efface la clé collée et coupe l’accès au relais."),
        new Option("network","Liaison","État de la dernière requête. Le scénario local continue si le relais est indisponible."),
        new Option("budget","Provision quotidienne","Provision en dollars US. Texte 1 cent, image 4 cents, voix 2 cents. Maximum 24 appels par jour UTC."),
        new Option("images","Masques générés","Images OpenAI créées à partir d’un motif fictif. Les images de la webcam restent locales."),
        new Option("speech","Voix de synthèse IA","Voix générée par OpenAI, spatialisée et réglée dans la catégorie Créatures hostiles."),
        new Option("BULLETIN","Notification Windows","Bulle identifiée The Observer dans la zone de notification."),
        new Option("TERMINAL","Fenêtre de veille","Terminal fictif Windows. Échap ferme la fenêtre."),
        new Option("DOCUMENT","Documents fictifs","Écrit dans the_observer/preuves. Couper cette autorisation retire les exports de la session."),
        new Option("WALLPAPER","Images de fond d’écran","Produit un PNG dans preuves. Tu peux le copier et l’appliquer toi-même."),
        new Option("CHIME","Son Windows","Bref carillon externe, réglé par les volumes du jeu."),
        new Option("devices","Poste et périphériques","Ouvre les réglages audio, visuels, le miroir et le diagnostic du poste.")};
    private int page;
    private String notice="";
    RelaySettingsScreen(){super(Component.literal("Nacre · Régie"));}
    @Override protected void init(){
        int rows=Math.clamp((height-84)/23,1,7),pages=(ROWS.length+rows-1)/rows;
        page=Math.min(page,pages-1);
        int w=Math.min(292,width-12),x=(width-w)/2;
        for(int i=0;i<rows && page*rows+i<ROWS.length;i++){
            var r=ROWS[page*rows+i];String value=SettingsScreen.value(r.key);
            addRenderableWidget(Button.builder(Component.literal(r.label+(value.isEmpty()?"":" · "+value)),button->{
                notice=SettingsScreen.relayOption(r.key);if(Minecraft.getInstance().screen==this)rebuildWidgets();
            }).bounds(x,26+i*23,w,20).tooltip(Tooltip.create(Component.literal(r.tip))).build());
        }
        int y=height-25;
        var prev=addRenderableWidget(Button.builder(Component.literal("‹"),b->{page--;rebuildWidgets();}).bounds(x,y,32,20).build());prev.active=page>0;
        addRenderableWidget(Button.builder(Component.literal("Fermer"),b->onClose()).bounds(x+36,y,w-72,20).build());
        var next=addRenderableWidget(Button.builder(Component.literal("›"),b->{page++;rebuildWidgets();}).bounds(x+w-32,y,32,20).build());next.active=page+1<pages;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float t){
        g.fillGradient(0,0,width,height,0xec142024,0xf32b3837);
        g.centeredText(font,title,width/2,9,0xffdfdfc3);
        if(!notice.isEmpty())g.centeredText(font,font.plainSubstrByWidth(notice,width-12),width/2,height-40,0xffadd0bb);
        super.extractRenderState(g,mx,my,t);
    }
    @Override public boolean isPauseScreen(){return false;}
}
