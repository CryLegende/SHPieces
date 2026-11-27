package org.Cry_Legende.sHPieces;

import java.util.ArrayList;
import java.util.List;

/**
 * La pièce fantôme d'un éditeur : les displays du modèle de pièce, immobiles, avec un contour lumineux, que lui seul voit
 * là où son clic droit poserait une pièce. Elle garde ses numéros toute sa vie : remontrée, elle remplace l'ancienne chez
 * lui ; déplacée de quelques blocs, un petit paquet par display suffit.
 */
final class Fantome {

    /** Au-delà de tant de paquets de déplacement par display, la pièce est remontrée à sa nouvelle place. */
    private static final int PAS_MAX = 4;
    /** Un paquet déplace d'un peu moins de 8 blocs par axe ; on reste en dessous, arrondis compris. */
    private static final long UNITES = 4096, ECART_MAX = 32_000;

    private final Pont pont;
    private final Affichage[] affichages;
    private final Object[] donnees, objets;
    final int[] ids;
    /** Montrée chez l'éditeur en ce moment, et où (en 4096e de bloc, le centre de la pièce). */
    boolean montre;
    long qx, qy, qz;
    /** Tick où partent les objets des displays après une apparition ; 0 : rien n'attend. */
    long objetsA;

    Fantome(Pont pont, Affichage[] affichages, Object[] donnees, Object[] objets) {
        this.pont = pont;
        this.affichages = affichages;
        this.donnees = donnees;
        this.objets = objets;
        this.ids = new int[affichages.length];
        for (int i = 0; i < affichages.length; i++) {
            ids[i] = affichages[i].id;
        }
    }

    /**
     * Les paquets qui la mettent au centre (x, y, z), dans « lot ». Vrai si c'est une apparition : ses objets partent alors
     * à part, deux ticks plus tard ({@link #objets}).
     */
    boolean placer(double x, double y, double z, List<Object> lot) {
        long nx = Math.round(x * UNITES), ny = Math.round(y * UNITES), nz = Math.round(z * UNITES);
        if (montre && nx == qx && ny == qy && nz == qz) {
            return false;
        }
        long dx = nx - qx, dy = ny - qy, dz = nz - qz;
        long pas = Math.max(Math.max(etapes(dx), etapes(dy)), etapes(dz));
        boolean apparition = !montre || !pont.montePuisTourne() || pas > PAS_MAX;
        if (apparition) {
            for (int i = 0; i < affichages.length; i++) {
                lot.add(affichages[i].ajout(nx / (double) UNITES, ny / (double) UNITES, nz / (double) UNITES, 0f));
                if (donnees[i] != null) {
                    lot.add(donnees[i]);
                }
            }
        } else {
            // le jeu du joueur garde la position reçue au 4096e près : les écarts s'ajoutent sans dériver
            for (long k = 0; k < pas; k++) {
                int ex = part(dx, pas, k), ey = part(dy, pas, k), ez = part(dz, pas, k);
                for (int id : ids) {
                    lot.add(pont.deplacement(id, ex, ey, ez, (byte) 0));
                }
            }
        }
        qx = nx;
        qy = ny;
        qz = nz;
        montre = true;
        return apparition;
    }

    /** Les objets des displays, à envoyer deux ticks après une apparition. */
    List<Object> objets() {
        List<Object> lot = new ArrayList<>(objets.length);
        for (Object o : objets) {
            if (o != null) {
                lot.add(o);
            }
        }
        return lot;
    }

    private static long etapes(long d) {
        return Math.max(1, (Math.abs(d) + ECART_MAX - 1) / ECART_MAX);
    }

    /** La k-ième des « pas » parts égales de « d » (la dernière prend le reste). */
    private static int part(long d, long pas, long k) {
        long avant = d * k / pas, apres = d * (k + 1) / pas;
        return (int) (apres - avant);
    }
}
