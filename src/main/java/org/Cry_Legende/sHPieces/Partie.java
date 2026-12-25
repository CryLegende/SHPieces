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
    /** Le mouvement de cette entité, null si elle ne bouge pas ; elle flotte si c'est elle qui porte les autres. */
    private final Pas.Cadence cadence;
    private final boolean flotte;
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
    private final Object[] ajouts;
    private final Object[] mouvements;
    /** Les mêmes mouvements pour un joueur qui n'en a encore reçu aucun : ils partent de là où l'entité est apparue. */
    private final Object[] premiers;

    Partie(Affichage affichage, Pont pont, Pas pas, int rang, double x, double y, double z, Object donnees,
           Object donneesPetites, Object objet, Object objetEmeraude, Object croissance) {
        this.affichage = affichage;
        this.id = affichage.id;
        this.pont = pont;
        this.cadence = pas.actif() ? pas.cadence(rang) : null;
        this.flotte = rang == 0 && pas.porte();
        this.x = x;
        this.y = Math.round(y * 4096);
        this.z = z;
        this.donnees = donnees;
        this.donneesPetites = donneesPetites;
        this.objet = objet;
        this.objetEmeraude = objetEmeraude;
        this.croissance = croissance;
        int n = cadence == null ? 1 : cadence.nombre();
        this.ajouts = new Object[n];
        this.mouvements = new Object[n];
        this.premiers = flotte ? new Object[n] : mouvements;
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
     */
    Object ajout(long bougeable) {
        int m = cadence == null ? 0 : cadence.prochain(bougeable);
        Object a = ajouts[m];
        if (a == null) {
            a = affichage.ajout(x, Pas.blocs(y + (flotte ? cadence.hauteur(m) : 0)), z, cadence == null ? 0f : cadence.angle(m));
            ajouts[m] = a;
        }
        return a;
    }

    /**
     * Le message qui part à ce tick : un angle, et la hauteur si elle flotte ; null s'il n'y en a pas.
     *
     * @param bougeable tick à partir duquel ce joueur pouvait la voir bouger
     */
    Object mouvement(long tick, long bougeable) {
        int m = cadence == null ? -1 : cadence.partant(tick);
        if (m < 0) {
            return null;
        }
        boolean premier = flotte && cadence.premier(m, tick, bougeable);
        Object[] paquets = premier ? premiers : mouvements;
        Object p = paquets[m];
        if (p == null) {
            p = flotte ? pont.rotationHauteur(id, cadence.montee(m, premier), cadence.vise(m)) : pont.rotation(id, cadence.vise(m));
            paquets[m] = p;
        }
        return p;
    }
}
