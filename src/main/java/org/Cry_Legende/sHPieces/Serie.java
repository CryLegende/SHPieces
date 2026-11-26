package org.Cry_Legende.sHPieces;

/** La série de pièces ramassées à la suite, et la hauteur du son qui en découle. Rien ici ne touche au serveur. */
final class Serie {

    /** Valeur de « dernier ramassage » avant la première pièce. */
    static final long AUCUN = Long.MIN_VALUE;

    /** Le jeu accepte une hauteur de son de 0,5 à 2. */
    static final float HAUTEUR_MIN = 0.5f, HAUTEUR_MAX = 2f;

    private Serie() {
    }

    /**
     * Rang de la pièce qu'on ramasse maintenant : 0 pour la première d'une série, un de plus que la précédente si elle
     * a été ramassée au plus « delaiMs » avant, sinon 0 (la série repart).
     */
    static int rang(int precedent, long dernierMs, long maintenantMs, long delaiMs) {
        if (dernierMs != AUCUN && maintenantMs - dernierMs <= delaiMs) {
            return precedent + 1;
        }
        return 0;
    }

    /** La série est-elle encore en cours ? Une pièce ramassée maintenant en serait la suite. */
    static boolean enCours(long dernierMs, long maintenantMs, long delaiMs) {
        return dernierMs != AUCUN && maintenantMs - dernierMs <= delaiMs;
    }

    /** Hauteur du son au rang donné : base × 2^(demi-tons/12), le dernier demi-ton de la liste tenant jusqu'à la fin. */
    static float hauteur(float base, int[] demiTons, int rang) {
        double p = base;
        if (demiTons.length > 0) {
            int d = demiTons[Math.min(Math.max(rang, 0), demiTons.length - 1)];
            p = base * Math.pow(2, d / 12.0);
        }
        return (float) Math.min(HAUTEUR_MAX, Math.max(HAUTEUR_MIN, p));
    }
}
