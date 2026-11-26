package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Tous les parcours et leurs pièces, tels que parcours.yml les décrit. */
final class Registre {

    /** Lettres minuscules, chiffres, tirets et soulignés : l'identifiant sert aussi de clé dans les données du joueur. */
    static final Pattern IDENTIFIANT = Pattern.compile("[a-z0-9_-]{1,32}");
    /** Le numéro d'une pièce sert d'indice dans des tableaux de bits : on le borne. */
    static final int NUMERO_MAX = 1_000_000;

    final Map<String, Parcours> parcours = new LinkedHashMap<>();
    /** Numéro de la prochaine pièce ajoutée. */
    int prochain = 1;

    int pieces() {
        int n = 0;
        for (Parcours p : parcours.values()) {
            n += p.pieces.size();
        }
        return n;
    }

    Piece piece(int numero) {
        for (Parcours p : parcours.values()) {
            Piece piece = p.piece(numero);
            if (piece != null) {
                return piece;
            }
        }
        return null;
    }

    /** Lit parcours.yml ; une valeur fausse arrête la lecture avec son chemin. */
    static Registre lire(YamlConfiguration fichier) {
        Registre r = new Registre();
        int prochain = 1;
        if (fichier.get("prochain-id") != null) {
            if (!(fichier.get("prochain-id") instanceof Number n) || n.intValue() < 1 || n.intValue() > NUMERO_MAX) {
                throw new IllegalArgumentException("« prochain-id » : un nombre entier de 1 à " + NUMERO_MAX);
            }
            prochain = n.intValue();
        }
        ConfigurationSection section = fichier.getConfigurationSection("parcours");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String chemin = "parcours." + id;
                if (!IDENTIFIANT.matcher(id).matches()) {
                    throw new IllegalArgumentException("« " + chemin + " » : un identifiant de lettres minuscules, chiffres, - et _ (32 au plus)");
                }
                ConfigurationSection c = section.getConfigurationSection(id);
                if (c == null) {
                    throw new IllegalArgumentException("« " + chemin + " » : un parcours avec son nom, son monde et ses pièces");
                }
                String monde = c.getString("monde", "").trim();
                if (monde.isEmpty()) {
                    throw new IllegalArgumentException("« " + chemin + ".monde » manque");
                }
                Parcours p = new Parcours(id, c.getString("nom", id), monde);
                List<Map<?, ?>> pieces = c.getMapList("pieces");
                for (int i = 0; i < pieces.size(); i++) {
                    Map<?, ?> m = pieces.get(i);
                    String cp = chemin + ".pieces[" + (i + 1) + "]";
                    int numero = entier(m.get("id"), cp + ".id");
                    if (r.piece(numero) != null || p.piece(numero) != null) {
                        throw new IllegalArgumentException("« " + cp + ".id » : le numéro " + numero + " est déjà pris");
                    }
                    p.pieces.add(new Piece(numero, p, reel(m.get("x"), cp + ".x"), reel(m.get("y"), cp + ".y"), reel(m.get("z"), cp + ".z")));
                    prochain = Math.max(prochain, numero + 1);
                }
                r.parcours.put(id, p);
            }
        }
        r.prochain = prochain;
        return r;
    }

    private static int entier(Object o, String chemin) {
        if (o instanceof Number n && n.doubleValue() == n.intValue() && n.intValue() >= 1 && n.intValue() <= NUMERO_MAX) {
            return n.intValue();
        }
        throw new IllegalArgumentException("« " + chemin + " » : un nombre entier de 1 à " + NUMERO_MAX);
    }

    private static double reel(Object o, String chemin) {
        if (o instanceof Number n && Double.isFinite(n.doubleValue())) {
            return n.doubleValue();
        }
        throw new IllegalArgumentException("« " + chemin + " » : un nombre");
    }

    /** Le contenu de parcours.yml : lisible, en blocs, que l'on peut modifier à la main. */
    String ecrire() {
        StringBuilder s = new StringBuilder(256 + pieces() * 64);
        s.append("# Parcours et pièces de SHPieces. Écrit par /shpieces trail et /shpieces add, modifiable à la main puis /shpieces reload.\n");
        s.append("# Un parcours a un nom affiché, un monde et ses pièces. Une pièce a un numéro, qui ne change jamais et n'est jamais redonné,\n");
        s.append("# et la position des pieds d'un joueur qui la ramasse (au centre du bloc) : le display flotte au-dessus, voir affichage.hauteur.\n");
        s.append("# prochain-id est le numéro de la prochaine pièce ajoutée.\n");
        s.append("prochain-id: ").append(prochain).append('\n');
        if (parcours.isEmpty()) {
            return s.toString();
        }
        s.append("parcours:\n");
        for (Parcours p : parcours.values()) {
            s.append("  ").append(p.id).append(":\n");
            s.append("    nom: ").append(texte(p.nom)).append('\n');
            s.append("    monde: ").append(texte(p.monde)).append('\n');
            s.append("    pieces:\n");
            for (Piece piece : p.pieces) {
                s.append("      - id: ").append(piece.id).append('\n');
                s.append("        x: ").append(nombre(piece.x)).append('\n');
                s.append("        y: ").append(nombre(piece.y)).append('\n');
                s.append("        z: ").append(nombre(piece.z)).append('\n');
            }
        }
        return s.toString();
    }

    private static String texte(String v) {
        return "'" + v.replace("'", "''").replace("\n", " ") + "'";
    }

    private static String nombre(double v) {
        String s = new BigDecimal(v).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return s.indexOf('.') < 0 ? s + ".0" : s;
    }
}
