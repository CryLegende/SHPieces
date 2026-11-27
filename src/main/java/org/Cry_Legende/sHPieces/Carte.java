package org.Cry_Legende.sHPieces;

import org.bukkit.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les pièces en jeu, rangées pour les retrouver vite : par monde, avec deux grilles (une fine pour le ramassage et
 * l'éditeur, une large pour savoir ce que voit un joueur). Refaite en entier à chaque pièce posée ou retirée, puis lue
 * sans être modifiée.
 */
final class Carte {

    static final Carte VIDE = new Carte(Map.of(), Map.of());

    /** Les pièces d'un monde. Les tableaux sont indexés par rang dans {@link #pieces}. */
    static final class CarteMonde {
        final World monde;
        final Piece[] pieces;
        final Grille fine, large;

        CarteMonde(World monde, List<Piece> liste, int bitsFine, int bitsLarge) {
            this.monde = monde;
            this.pieces = liste.toArray(new Piece[0]);
            double[] x = new double[pieces.length], z = new double[pieces.length];
            for (int i = 0; i < pieces.length; i++) {
                x[i] = pieces[i].x;
                z[i] = pieces[i].z;
            }
            fine = new Grille(bitsFine, x, z, pieces.length);
            large = new Grille(bitsLarge, x, z, pieces.length);
        }

        /** La pièce la plus proche de cette place à moins de « ecart » blocs (aux pieds), ou null. */
        Piece proche(double x, double y, double z, double ecart) {
            Piece meilleure = null;
            double d = ecart * ecart;
            for (int cx = fine.cellule(x - ecart); cx <= fine.cellule(x + ecart); cx++) {
                for (int cz = fine.cellule(z - ecart); cz <= fine.cellule(z + ecart); cz++) {
                    for (int i = fine.premier(cx, cz); i >= 0; i = fine.suivant(i)) {
                        double di = pieces[i].distance2(x, y, z);
                        if (di < d) {
                            d = di;
                            meilleure = pieces[i];
                        }
                    }
                }
            }
            return meilleure;
        }
    }

    final Map<UUID, CarteMonde> mondes;
    /** Toutes les pièces, même celles d'un monde qui n'est pas chargé. */
    final Map<Integer, Piece> parNumero;

    private Carte(Map<UUID, CarteMonde> mondes, Map<Integer, Piece> parNumero) {
        this.mondes = mondes;
        this.parNumero = parNumero;
    }

    /** Une case de 4 blocs pour le ramassage, de 16 pour la vue. */
    static Carte construire(Registre registre) {
        Map<UUID, List<Piece>> parMonde = new HashMap<>();
        Map<UUID, World> mondes = new HashMap<>();
        Map<Integer, Piece> parNumero = new HashMap<>();
        for (Piece piece : registre.pieces.values()) {
            parNumero.put(piece.id, piece);
            if (piece.monde != null && piece.parties != null) {
                parMonde.computeIfAbsent(piece.monde.getUID(), k -> new ArrayList<>()).add(piece);
                mondes.put(piece.monde.getUID(), piece.monde);
            }
        }
        Map<UUID, CarteMonde> cartes = new HashMap<>();
        for (Map.Entry<UUID, List<Piece>> e : parMonde.entrySet()) {
            cartes.put(e.getKey(), new CarteMonde(mondes.get(e.getKey()), e.getValue(), 2, 4));
        }
        return new Carte(cartes, parNumero);
    }
}
