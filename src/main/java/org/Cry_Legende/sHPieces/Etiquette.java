package org.Cry_Legende.sHPieces;

/** Le numéro écrit au-dessus d'une pièce pour un admin en mode « show » : ses paquets, faits une fois. */
final class Etiquette {

    final int id;
    final Object ajout;
    final Object donnees;

    Etiquette(Affichage affichage, Object ajout, Object donnees) {
        this.id = affichage.id;
        this.ajout = ajout;
        this.donnees = donnees;
    }
}
