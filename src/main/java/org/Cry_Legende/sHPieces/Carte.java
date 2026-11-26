package org.Cry_Legende.sHPieces;

import org.bukkit.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les pièces en jeu, rangées pour les retrouver vite : par monde, avec deux grilles (une fine pour le ramassage, une
 * large pour savoir ce que voit un joueur). Refaite en entier à chaque changement des parcours, puis lue sans être
 * modifiée, depuis n'importe quel fil.
 */
final class Carte {

    static final Carte VIDE = new Carte(Map.of(), Map.of(), Map.of());

    /** Ce que PlaceholderAPI et les commandes lisent d'un parcours. */
    record Info(String nom, int pieces) {
    }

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
    }

    final Map<UUID, CarteMonde> mondes;
    final Map<Integer, Piece> parNumero;
    final Map<String, Info> parcours;

    private Carte(Map<UUID, CarteMonde> mondes, Map<Integer, Piece> parNumero, Map<String, Info> parcours) {
        this.mondes = mondes;
        this.parNumero = parNumero;
        this.parcours = parcours;
    }

    /** Une case de 4 blocs pour le ramassage, de 16 pour la vue. */
    static Carte construire(Registre registre) {
        Map<UUID, List<Piece>> parMonde = new HashMap<>();
        Map<UUID, World> mondes = new HashMap<>();
        Map<Integer, Piece> parNumero = new HashMap<>();
        Map<String, Info> infos = new HashMap<>();
        for (Parcours p : registre.parcours.values()) {
            infos.put(p.id, new Info(p.nom, p.pieces.size()));
            for (Piece piece : p.pieces) {
                parNumero.put(piece.id, piece);
                if (piece.monde != null && piece.parties != null) {
                    parMonde.computeIfAbsent(piece.monde.getUID(), k -> new ArrayList<>()).add(piece);
                    mondes.put(piece.monde.getUID(), piece.monde);
                }
            }
        }
        Map<UUID, CarteMonde> cartes = new HashMap<>();
        for (Map.Entry<UUID, List<Piece>> e : parMonde.entrySet()) {
            cartes.put(e.getKey(), new CarteMonde(mondes.get(e.getKey()), e.getValue(), 2, 4));
        }
        return new Carte(cartes, parNumero, infos);
    }
}
