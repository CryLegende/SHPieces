package org.Cry_Legende.sHPieces;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Une condition de config.yml : « %placeholder% = valeur » ou « %placeholder% != valeur », avec au besoin plusieurs valeurs
 * séparées par |. Majuscules et minuscules ne comptent pas. Rien ici ne touche au serveur.
 */
record Condition(String texte, boolean egal, List<String> valeurs) {

    static Condition lire(String ligne) {
        int i = ligne.indexOf('=');
        if (i <= 0) {
            throw new IllegalArgumentException("« " + ligne + " » : « %placeholder% = valeur » ou « %placeholder% != valeur »");
        }
        boolean egal = ligne.charAt(i - 1) != '!';
        String gauche = ligne.substring(0, egal ? i : i - 1).trim();
        List<String> valeurs = Arrays.stream(ligne.substring(i + 1).split("\\|", -1)).map(String::trim).toList();
        if (gauche.isEmpty()) {
            throw new IllegalArgumentException("« " + ligne + " » : rien avant le signe");
        }
        return new Condition(gauche, egal, valeurs);
    }

    /**
     * Vraie pour un joueur dont « placeholders » remplace les %...% dans un texte. Un placeholder auquel personne ne répond (son
     * plugin est absent) rend la condition fausse, avec = comme avec !=.
     */
    boolean vraie(UnaryOperator<String> placeholders) {
        String valeur = placeholders.apply(texte).trim();
        if (texte.indexOf('%') >= 0 && valeur.equals(texte)) {
            return false;
        }
        boolean trouvee = valeurs.stream().anyMatch(v -> placeholders.apply(v).trim().equalsIgnoreCase(valeur));
        return trouvee == egal;
    }
}
