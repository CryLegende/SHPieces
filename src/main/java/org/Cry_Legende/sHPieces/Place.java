package org.Cry_Legende.sHPieces;

import org.bukkit.util.BoundingBox;

import java.util.Collection;

/**
 * Où se tiendrait un joueur venu sur le bloc visé : la place d'une pièce posée avec l'outil. Rien ici ne lit le monde, il
 * est donné par {@link Formes}.
 * <p>
 * La case de départ est le bloc visé s'il se traverse (herbe, fleurs), sinon la case contre la face visée. De là on
 * descend jusqu'au premier bloc dont la forme passe sous les pieds d'un joueur centré sur le bloc : il se tient sur le
 * haut de cette forme (une dalle, un chemin, un tapis, une barrière). Puis le corps d'un joueur debout doit tenir là sans
 * rien toucher.
 */
final class Place {

    /** Largeur et taille d'un joueur debout. */
    static final double LARGEUR = 0.6, TAILLE = 1.8;
    private static final double BORD = 0.5 - LARGEUR / 2, BORD_OPPOSE = 0.5 + LARGEUR / 2;

    /** Les boîtes de collision d'un bloc, en coordonnées du bloc (de 0 à 1, une barrière monte à 1,5). */
    interface Formes {
        Collection<BoundingBox> boites(int x, int y, int z);
    }

    /** Pourquoi rien ne se pose : pas de sol assez près sous la case, ou pas la place pour un joueur. */
    enum Refus { SOL, PLACE }

    /** Les pieds d'un joueur au centre de la case ; « refus » vaut null quand il tient là. */
    record Resultat(double x, double y, double z, Refus refus) {
    }

    private Place() {
    }

    /**
     * @param fx fy fz la face visée, en direction (0, 1, 0 pour le dessus)
     * @param chute    cases au plus sous la case de départ où chercher le sol
     */
    static Resultat calculer(Formes formes, int bx, int by, int bz, int fx, int fy, int fz, int chute) {
        int cx = bx, cy = by, cz = bz;
        if (!formes.boites(bx, by, bz).isEmpty()) {
            cx += fx;
            cy += fy;
            cz += fz;
        }
        double x = cx + 0.5, z = cz + 0.5;
        double pieds = Double.NaN;
        for (int y = cy; y >= cy - chute; y--) {
            double haut = dessus(formes.boites(cx, y, cz));
            if (!Double.isNaN(haut)) {
                pieds = y + haut;
                break;
            }
        }
        if (Double.isNaN(pieds)) {
            return new Resultat(x, cy, z, Refus.SOL);
        }
        return new Resultat(x, pieds, z, libre(formes, cx, cz, pieds) ? null : Refus.PLACE);
    }

    /** Le haut des boîtes qui passent sous les pieds d'un joueur centré sur le bloc ; NaN s'il n'y en a aucune. */
    static double dessus(Collection<BoundingBox> boites) {
        double haut = Double.NaN;
        for (BoundingBox b : boites) {
            if (sousLesPieds(b) && (Double.isNaN(haut) || b.getMaxY() > haut)) {
                haut = b.getMaxY();
            }
        }
        return haut;
    }

    /** Un joueur debout, centré sur la colonne, les pieds à cette hauteur, ne touche aucune boîte. */
    static boolean libre(Formes formes, int cx, int cz, double pieds) {
        double tete = pieds + TAILLE;
        for (int y = (int) Math.floor(pieds); y < tete; y++) {
            for (BoundingBox b : formes.boites(cx, y, cz)) {
                if (sousLesPieds(b) && b.getMaxY() + y > pieds && b.getMinY() + y < tete) {
                    return false;
                }
            }
        }
        return true;
    }

    /** La boîte coupe-t-elle, à plat, le carré qu'occupe un joueur centré sur le bloc ? */
    private static boolean sousLesPieds(BoundingBox b) {
        return b.getMaxX() > BORD && b.getMinX() < BORD_OPPOSE && b.getMaxZ() > BORD && b.getMinZ() < BORD_OPPOSE;
    }
}
