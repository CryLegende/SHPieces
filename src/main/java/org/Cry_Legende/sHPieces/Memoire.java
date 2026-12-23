package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Ce que le plugin garde d'un démarrage à l'autre, dans etat.yml : le thème en cours, et l'étoile du jour (sa pièce, celle de
 * la veille, combien de joueurs l'ont prise). Lu et modifié sur le fil principal.
 */
final class Memoire {

    /** Identifiant du thème en cours, vide sans thème. */
    String theme = "";
    /** Le jour de l'étoile ({@link Etoile#jour}), Long.MIN_VALUE avant la première. Lisible depuis n'importe quel fil. */
    volatile long jour = Long.MIN_VALUE;
    /** Le numéro de la pièce dont elle a pris la place, et celui de la veille ; 0 : aucune. */
    int piece, veille;
    /** Joueurs qui l'ont prise ce jour-là. */
    int prises;

    /** Lit etat.yml ; une valeur illisible est oubliée, le plugin écrit ce fichier et sait le refaire. */
    static Memoire lire(YamlConfiguration f) {
        Memoire m = new Memoire();
        m.theme = f.getString("theme", "").trim();
        try {
            m.jour = LocalDate.parse(f.getString("etoile.jour", "")).toEpochDay();
        } catch (DateTimeParseException e) {
            // pas encore d'étoile
        }
        m.piece = f.getInt("etoile.piece");
        m.veille = f.getInt("etoile.veille");
        m.prises = f.getInt("etoile.prises");
        return m;
    }

    String ecrire() {
        return "# Écrit par SHPieces. Le thème se change avec /shpieces theme, l'étoile du jour avec /shpieces star.\n"
                + "theme: '" + theme.replace("'", "''") + "'\n"
                + "etoile:\n"
                + "  jour: '" + (jour == Long.MIN_VALUE ? "" : LocalDate.ofEpochDay(jour)) + "'\n"
                + "  piece: " + piece + "\n"
                + "  veille: " + veille + "\n"
                + "  prises: " + prises + "\n";
    }
}
