package org.Cry_Legende.sHPieces;

import java.util.ArrayList;
import java.util.List;

/** Un chemin : un nom, un monde et les pièces qu'on y ramasse. */
final class Parcours {

    final String id;
    String nom;
    final String monde;
    final List<Piece> pieces = new ArrayList<>();

    Parcours(String id, String nom, String monde) {
        this.id = id;
        this.nom = nom;
        this.monde = monde;
    }

    Piece piece(int numero) {
        for (Piece p : pieces) {
            if (p.id == numero) {
                return p;
            }
        }
        return null;
    }
}
