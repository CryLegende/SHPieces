package org.Cry_Legende.sHPieces;

/**
 * Un display d'une pièce et tous ses paquets, faits une fois : ce sont les mêmes pour chaque joueur qui la voit, et les
 * paquets sont en lecture seule, donc envoyés tels quels à des dizaines de connexions. Les poses de la rotation sont
 * faites à la demande, la première fois qu'un joueur en a besoin.
 */
final class Partie {

    final Affichage affichage;
    final int id;
    private final Pont pont;
    private final Pas pas;
    private final double x, y, z, amplitude;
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
    /** La taille pleine, avec la durée d'interpolation : la pièce grossit jusque-là. Null quand l'effet est coupé. */
    final Object croissance;
    final Object retrait;
    private final Object[] ajouts;
    private final Object[] mouvements;

    Partie(Affichage affichage, Pont pont, Pas pas, double x, double y, double z, double amplitude, Object donnees,
           Object donneesPetites, Object objet, Object objetEmeraude, Object croissance) {
        this.affichage = affichage;
        this.id = affichage.id;
        this.pont = pont;
        this.pas = pas;
        this.x = x;
        this.y = y;
        this.z = z;
        this.amplitude = amplitude;
        this.donnees = donnees;
        this.donneesPetites = donneesPetites;
        this.objet = objet;
        this.objetEmeraude = objetEmeraude;
        this.croissance = croissance;
        this.retrait = affichage.retrait();
        this.ajouts = new Object[Math.max(1, pas.nombre)];
        this.mouvements = new Object[Math.max(1, pas.nombre)];
    }

    /** Le paquet de l'objet que montre ce display, d'or ou d'émeraude (d'or si l'autre manque) ; null s'il n'y en a pas à envoyer. */
    Object objet(boolean emeraude) {
        return emeraude && objetEmeraude != null ? objetEmeraude : objet;
    }

    /** Le paquet d'apparition dans la pose numéro « pose » de la rotation. */
    Object ajout(int pose) {
        Object a = ajouts[pose];
        if (a == null) {
            a = affichage.ajout(x, hauteur(pose), z, pas.actif() ? pas.degres(pose) : 0f);
            ajouts[pose] = a;
        }
        return a;
    }

    /** Le paquet qui mène la pièce de la pose « depart » à la suivante : un angle, et la hauteur si elle flotte. */
    Object mouvement(int depart) {
        Object m = mouvements[depart];
        if (m == null) {
            int suivante = pas.suivant(depart);
            if (amplitude > 0) {
                long ecart = pas.hauteur(y, amplitude, suivante) - pas.hauteur(y, amplitude, depart);
                m = pont.rotationHauteur(id, (int) ecart, pas.octet(suivante));
            } else {
                m = pont.rotation(id, pas.octet(suivante));
            }
            mouvements[depart] = m;
        }
        return m;
    }

    private double hauteur(int pose) {
        return amplitude > 0 && pas.actif() ? Pas.blocs(pas.hauteur(y, amplitude, pose)) : y;
    }
}
