package org.Cry_Legende.sHPieces;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Toutes les pièces, telles que pieces.yml les décrit, rangées par numéro. */
final class Registre {

    /** Le numéro d'une pièce sert d'indice dans des tableaux de bits : on le borne. */
    static final int NUMERO_MAX = 1_000_000;

    final TreeMap<Integer, Piece> pieces = new TreeMap<>();
    /** Numéro de la prochaine pièce posée. Il ne fait que monter : un numéro n'est jamais redonné. */
    int prochain = 1;

    int nombre() {
        return pieces.size();
    }

    Piece piece(int numero) {
        return pieces.get(numero);
    }

    /** Une pièce de plus, sous le prochain numéro. */
    Piece poser(String monde, double x, double y, double z) {
        if (prochain > NUMERO_MAX) {
            throw new IllegalStateException("plus aucun numéro libre (" + NUMERO_MAX + ")");
        }
        Piece p = new Piece(prochain++, monde, x, y, z);
        pieces.put(p.id, p);
        return p;
    }

    /** Remet une pièce retirée sous son propre numéro : c'est la même pièce qui revient, aucun numéro n'est redonné. */
    Piece remettre(int id, String monde, double x, double y, double z) {
        Piece p = new Piece(id, monde, x, y, z);
        pieces.put(id, p);
        prochain = Math.max(prochain, id + 1);
        return p;
    }

    /** Lit pieces.yml ; une valeur fausse arrête la lecture avec son chemin. */
    static Registre lire(YamlConfiguration fichier) {
        Registre r = new Registre();
        int prochain = prochainId(fichier);
        Object brut = fichier.get("pieces");
        if (brut != null && !(brut instanceof List<?>)) {
            throw new IllegalArgumentException("« pieces » : une liste de pièces, chacune avec id, monde, x, y et z");
        }
        List<?> liste = brut == null ? List.of() : (List<?>) brut;
        for (int i = 0; i < liste.size(); i++) {
            String chemin = "pieces[" + (i + 1) + "]";
            if (!(liste.get(i) instanceof Map<?, ?> m)) {
                throw new IllegalArgumentException("« " + chemin + " » : une pièce avec id, monde, x, y et z");
            }
            int numero = entier(m.get("id"), chemin + ".id");
            if (r.pieces.containsKey(numero)) {
                throw new IllegalArgumentException("« " + chemin + ".id » : le numéro " + numero + " est déjà pris");
            }
            String monde = m.get("monde") == null ? "" : String.valueOf(m.get("monde")).trim();
            if (monde.isEmpty()) {
                throw new IllegalArgumentException("« " + chemin + ".monde » manque");
            }
            r.pieces.put(numero, new Piece(numero, monde, reel(m.get("x"), chemin + ".x"), reel(m.get("y"), chemin + ".y"),
                    reel(m.get("z"), chemin + ".z")));
            prochain = Math.max(prochain, numero + 1);
        }
        r.prochain = prochain;
        return r;
    }

    /**
     * Reprend le parcours.yml de SHPieces 1 : son prochain-id et ses pièces, chacune dans le monde de son parcours. Les
     * parcours eux-mêmes ne servent plus.
     */
    static Registre depuisParcours(YamlConfiguration fichier) {
        Registre r = new Registre();
        int prochain = prochainId(fichier);
        ConfigurationSection section = fichier.getConfigurationSection("parcours");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String chemin = "parcours." + id;
                ConfigurationSection c = section.getConfigurationSection(id);
                if (c == null) {
                    throw new IllegalArgumentException("« " + chemin + " » : un parcours avec son monde et ses pièces");
                }
                String monde = c.getString("monde", "").trim();
                List<Map<?, ?>> pieces = c.getMapList("pieces");
                if (monde.isEmpty() && !pieces.isEmpty()) {
                    throw new IllegalArgumentException("« " + chemin + ".monde » manque");
                }
                for (int i = 0; i < pieces.size(); i++) {
                    Map<?, ?> m = pieces.get(i);
                    String cp = chemin + ".pieces[" + (i + 1) + "]";
                    int numero = entier(m.get("id"), cp + ".id");
                    if (r.pieces.containsKey(numero)) {
                        throw new IllegalArgumentException("« " + cp + ".id » : le numéro " + numero + " est déjà pris");
                    }
                    r.pieces.put(numero, new Piece(numero, monde, reel(m.get("x"), cp + ".x"), reel(m.get("y"), cp + ".y"),
                            reel(m.get("z"), cp + ".z")));
                    prochain = Math.max(prochain, numero + 1);
                }
            }
        }
        r.prochain = prochain;
        return r;
    }

    private static int prochainId(YamlConfiguration fichier) {
        Object v = fichier.get("prochain-id");
        return v == null ? 1 : entier(v, "prochain-id");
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

    /** Le contenu de pieces.yml : lisible, en blocs, que l'on peut modifier à la main. */
    String ecrire() {
        StringBuilder s = new StringBuilder(512 + pieces.size() * 80);
        s.append("# Pièces de SHPieces, posées avec l'éditeur (/shpieces editor). Modifiable à la main, puis /shpieces reload.\n");
        s.append("# Une pièce a un numéro (id), qui ne change jamais et n'est jamais redonné, un monde, et x, y, z : la place des pieds\n");
        s.append("# d'un joueur qui la ramasse, au centre du bloc. Le display flotte au-dessus, voir affichage.hauteur dans config.yml.\n");
        s.append("# prochain-id est le numéro de la prochaine pièce posée.\n");
        s.append("prochain-id: ").append(prochain).append('\n');
        if (pieces.isEmpty()) {
            return s.toString();
        }
        s.append("pieces:\n");
        for (Piece p : pieces.values()) {
            s.append("  - id: ").append(p.id).append('\n');
            s.append("    monde: ").append(texte(p.nomMonde)).append('\n');
            s.append("    x: ").append(nombre(p.x)).append('\n');
            s.append("    y: ").append(nombre(p.y)).append('\n');
            s.append("    z: ").append(nombre(p.z)).append('\n');
        }
        return s.toString();
    }

    private static String texte(String v) {
        return "'" + v.replace("'", "''").replace("\n", " ") + "'";
    }

    static String nombre(double v) {
        String s = new BigDecimal(v).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return s.indexOf('.') < 0 ? s + ".0" : s;
    }
}
