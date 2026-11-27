package org.Cry_Legende.sHPieces;

/**
 * Un admin en mode édition : il voit toutes les pièces avec leur numéro, ne les ramasse pas, et pose ou retire des pièces
 * avec l'outil. Lu et modifié sur le fil principal seulement.
 */
final class Editeur {

    /** Valeur de {@link #cible} quand rien ne peut se poser là où il regarde. */
    static final long AUCUNE = Long.MIN_VALUE;

    /** Sa pièce fantôme, refaite quand le modèle de pièce change. */
    Fantome fantome;
    /** La place visée au dernier regard (en 4096e de bloc, mêlés), et la version des pièces à ce moment. */
    long cible = AUCUNE;
    long version = -1;
    /** Ce qu'il a reçu a pu se perdre (téléportation, fin de chargement) : la pièce fantôme repart en entier. */
    boolean douteux;
    /** Son œil et son regard au dernier regard : sans changement, rien n'est recalculé. */
    double ox = Double.NaN, oy, oz, rx, ry, rz;
    /** Prochain tick où la barre d'action rappelle les gestes. */
    long prochaineBarre;
    /** Quand sont arrivés ses derniers clics droit et gauche (nanosecondes) : un bouton tenu ne compte qu'une fois. */
    long dernierDroit, dernierGauche;

    Editeur(Fantome fantome) {
        this.fantome = fantome;
    }
}
