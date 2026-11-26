package org.Cry_Legende.sHPieces;

/**
 * Un tour de pièce découpé en pas égaux. Le serveur n'envoie qu'un angle au début de chaque pas : le jeu du joueur
 * tourne la pièce jusque-là pendant la durée du pas, sans rien recevoir entre deux.
 * <p>
 * Un pas fait moins de 180 degrés, sinon le jeu ne saurait pas dans quel sens tourner, et dure au plus 59 ticks, la
 * plus longue interpolation que le jeu accepte. Le nombre de pas est une puissance de deux : l'angle d'un pas tombe
 * alors juste en octets (256 octets pour 360 degrés).
 */
final class Pas {

    /** Plus longue durée d'interpolation d'un déplacement dans le jeu (teleport_duration). */
    static final int DUREE_MAX = 59;
    /** Moins de quatre pas par tour, un pas atteindrait 180 degrés. */
    static final int NOMBRE_MIN = 4;
    static final int NOMBRE_MAX = 256;

    /** Pas par tour ; 0 : la pièce ne tourne pas. */
    final int nombre;
    /** Ticks par pas. */
    final int duree;

    private Pas(int nombre, int duree) {
        this.nombre = nombre;
        this.duree = duree;
    }

    /**
     * @param tour durée voulue d'un tour en ticks, 0 pour une pièce qui ne tourne pas. La durée réelle est
     *             {@link #periode()} : un tour compte un nombre entier de pas, d'un nombre entier de ticks.
     */
    static Pas pour(int tour) {
        if (tour <= 0) {
            return new Pas(0, 1);
        }
        int n = NOMBRE_MIN;
        while (n < NOMBRE_MAX && (tour + n - 1) / n > DUREE_MAX) {
            n <<= 1;
        }
        int d = Math.max(1, Math.min(DUREE_MAX, Math.round(tour / (float) n)));
        return new Pas(n, d);
    }

    boolean actif() {
        return nombre > 0;
    }

    /** Durée réelle d'un tour, en ticks. */
    int periode() {
        return nombre * duree;
    }

    /** Un pas commence-t-il à ce tick ? */
    boolean frontiere(long tick) {
        return nombre > 0 && tick % duree == 0;
    }

    /** Numéro du pas qui commence à ce tick (à n'appeler que sur une frontière) : la pose de la pièce à cet instant. */
    int depart(long tick) {
        return (int) ((tick / duree) % nombre);
    }

    int suivant(int pas) {
        return (pas + 1) % nombre;
    }

    /**
     * La pose où montrer une pièce qui apparaît à ce tick. Une pièce qui vient d'apparaître saute à sa pose si on la
     * bouge dans les premiers ticks : son premier mouvement est donc la première frontière au moins « delai » ticks
     * plus tard, et elle apparaît déjà dans la pose qu'ont alors toutes les autres, pour être en phase avec elles sans
     * se recaler.
     */
    int apparition(long tick, int delai) {
        return (int) (Math.floorDiv(tick + delai + duree - 1, (long) duree) % nombre);
    }

    /** Le premier tick où une pièce apparue à ce tick peut recevoir un pas (celui qui suit {@link #apparition}). */
    long premierMouvement(long tick, int delai) {
        return Math.floorDiv(tick + delai + duree - 1, (long) duree) * duree;
    }

    /** Angle d'une pose, en octets du protocole (256 pour un tour). */
    byte octet(int pas) {
        return (byte) ((pas * 256) / nombre);
    }

    /** Angle d'une pose, en degrés. */
    float degres(int pas) {
        return pas * 360f / nombre;
    }

    /**
     * Hauteur d'une pose pour le flottement, en 4096e de bloc (l'unité des déplacements du protocole) : un aller-retour
     * par tour. Arrondie une fois ici, les écarts entre deux poses sont donc exacts de part et d'autre.
     */
    long hauteur(double base, double amplitude, int pas) {
        return Math.round((base + amplitude * Math.sin(2 * Math.PI * pas / nombre)) * 4096.0);
    }

    static double blocs(long quantifie) {
        return quantifie / 4096.0;
    }
}
