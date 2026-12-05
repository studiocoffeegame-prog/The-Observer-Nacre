package net.mcreator.theobserver.horror;

import java.util.Locale;

final class Interview {
    private static final String[] questions = {
        "Le voyant du terminal était-il rouge ou blanc ?", "Quelle porte du terminal ouvrirais-tu ?",
        "Dans le couloir, suivrais-tu les pas ou leur écho ?", "Ton double portait-il quelque chose ?",
        "Quel fichier du terminal garderais-tu ?", "Le signal venait-il du sol ou du plafond ?",
        "Le double avançait-il vers la lumière ?", "Quelle couleur donnerais-tu au signal ?",
        "Fermerais-tu le dossier de l’archive ?", "Quel nom fictif donnerais-tu au dernier fichier ?"
    };

    private int index;
    private String firstClue="";
    void save(net.minecraft.nbt.CompoundTag tag){tag.putInt("interview",index);tag.putString("firstClue",firstClue);}
    void restore(net.minecraft.nbt.CompoundTag tag){index=Math.clamp(tag.getIntOr("interview",0),0,questions.length-1);firstClue=tag.getStringOr("firstClue","");}
    String question() { return questions[index]; }
    boolean complete() { return index == questions.length; }
    String answer(String text) {
        if(complete() || text.isBlank()) throw new IllegalStateException("Aucune réponse attendue");
        String reaction=react(text);
        if(index==0)firstClue=reaction;
        if(index==8 && !firstClue.isEmpty())reaction += " L’archive relit sa première trace. "+firstClue;
        index++;
        return reaction;
    }
    private static String react(String text) {
        String answer = text.trim().toLowerCase(Locale.ROOT);
        return answer.contains("rouge") ? "Le voyant rouge s’allume."
                : answer.contains("écho") ? "Ton écho arrive avant tes pas."
                : answer.startsWith("non") ? "L’archive garde la porte fermée."
                : answer.startsWith("oui") ? "Le verrou du dossier cède."
                : "Le terminal grave un nouveau signe sur le masque.";
    }
}
