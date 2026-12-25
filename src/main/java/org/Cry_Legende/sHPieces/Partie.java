package org.Cry_Legende.sHPieces;

/**
 * Un display d'une pièce et tous ses paquets, faits une fois : ce sont les mêmes pour chaque joueur qui la voit, et les
 * paquets sont en lecture seule, donc envoyés tels quels à des dizaines de connexions. Ceux du mouvement sont faits à la
 * demande, la première fois qu'un joueur en a besoin.
 */
final class Partie {

    final Affichage affichage;
    final int id;
    private final Pont pont;
    /** Son mouvement dans la pièce : elle flotte si c'est elle qui porte les autres, sinon elle ne fait que tourner. */
    private final Chemin dansLaPiece;
    /** Son mouvement chez un joueur où rien ne la porte : elle flotte elle-même. Le même pour celle qui porte les autres. */
    private final Chemin seule;
    private final double x, z;
    /** Hauteur de la pièce en 4096e de bloc, l'unité des déplacements du protocole : les écarts sont exacts de part et d'autre. */
    private final long y;
    /** Les données de l'entité à sa taille, sans son objet ; l'objet suit à part, voir {@link #objet}. */
    final Object donnees;
    /** Les mêmes données avec la pièce presque à rien : le début de l'effet de réapparition. */
    final Object donneesPetites;
    /** L'objet du display, envoyé deux ticks après l'apparition ; null quand l'entité n'en montre pas. */
    final Object objet;
    /**
     * L'objet du même display pour une pièce émeraude, envoyé à la place du premier au joueur pour qui elle l'est ; null
     * quand les pièces émeraude sont coupées ou que cet objet ne montre rien.
     */
    final Object objetEmeraude;
    /** Pour l'entité qui porte les autres de sa pièce : le paquet qui les lui confie, à envoyer après leur apparition ; null sinon. */
    Object portage;
    /** La taille pleine, avec la durée d'interpolation : la pièce grossit jusque-là. Null quand l'effet est coupé. */
    final Object croissance;

    /** Un mouvement de l'entité et ses paquets. */
    private static final class Chemin {
        /** Null si elle ne bouge pas. */
        final Pas.Cadence cadence;
        final boolean flotte;
        final Object[] ajouts, mouvements;
        /** Les mêmes mouvements pour un joueur qui n'en a encore reçu aucun : ils partent de là où l'entité est apparue. */
        final Object[] premiers;

        Chemin(Pas.Cadence cadence, boolean flotte) {
            this.cadence = cadence;
            this.flotte = flotte;
            int n = cadence == null ? 1 : cadence.nombre();
            this.ajouts = new Object[n];
            this.mouvements = new Object[n];
            this.premiers = flotte ? new Object[n] : mouvements;
        }
    }

    Partie(Affichage affichage, Pont pont, Pas pas, int rang, double x, double y, double z, Object donnees,
           Object donneesPetites, Object objet, Object objetEmeraude, Object croissance) {
        this.affichage = affichage;
        this.id = affichage.id;
        this.pont = pont;
        this.dansLaPiece = new Chemin(pas.actif() ? pas.cadence(rang) : null, rang == 0 && pas.porte());
        this.seule = rang > 0 && pas.porte() ? new Chemin(pas.porteuse, true) : dansLaPiece;
        this.x = x;
        this.y = Math.round(y * 4096);
        this.z = z;
        this.donnees = donnees;
        this.donneesPetites = donneesPetites;
        this.objet = objet;
        this.objetEmeraude = objetEmeraude;
        this.croissance = croissance;
    }

    /** Le paquet de l'objet que montre ce display, d'or ou d'émeraude (d'or si l'autre manque) ; null s'il n'y en a pas à envoyer. */
    Object objet(boolean emeraude) {
        return emeraude && objetEmeraude != null ? objetEmeraude : objet;
    }

    /**
     * Le paquet d'apparition, là où en est le mouvement au premier message que l'entité pourra recevoir : elle est alors en
     * phase avec toutes les autres sans se recaler.
     *
     * @param bougeable tick à partir duquel on pourra la bouger
     * @param libre     ce joueur n'a pas le paquet {@link #portage}
     */
    Object ajout(long bougeable, boolean libre) {
        Chemin c = libre ? seule : dansLaPiece;
        int m = c.cadence == null ? 0 : c.cadence.prochain(bougeable);
        Object a = c.ajouts[m];
        if (a == null) {
            a = affichage.ajout(x, Pas.blocs(y + (c.flotte ? c.cadence.hauteur(m) : 0)), z, c.cadence == null ? 0f : c.cadence.angle(m));
            c.ajouts[m] = a;
        }
        return a;
    }

    /**
     * Le message qui part à ce tick : un angle, et la hauteur si elle flotte ; null s'il n'y en a pas.
     *
     * @param bougeable tick à partir duquel ce joueur pouvait la voir bouger
     * @param libre     ce joueur n'a pas le paquet {@link #portage}
     */
    Object mouvement(long tick, long bougeable, boolean libre) {
        Chemin c = libre ? seule : dansLaPiece;
        int m = c.cadence == null ? -1 : c.cadence.partant(tick);
        if (m < 0) {
            return null;
        }
        boolean premier = c.flotte && c.cadence.premier(m, tick, bougeable);
        Object[] paquets = premier ? c.premiers : c.mouvements;
        Object p = paquets[m];
        if (p == null) {
            p = c.flotte ? pont.rotationHauteur(id, c.cadence.montee(m, premier), c.cadence.vise(m)) : pont.rotation(id, c.cadence.vise(m));
            paquets[m] = p;
        }
        return p;
    }
}
