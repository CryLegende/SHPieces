package org.Cry_Legende.sHPieces;

import org.bukkit.World;

/**
 * Une pièce posée sur un chemin. Son numéro ne change jamais et n'est jamais redonné : c'est lui que les joueurs
 * gardent en mémoire, pas sa place dans la liste. Sa position est celle des pieds d'un joueur qui la ramasse, au centre
 * du bloc ; le display flotte au-dessus.
 */
final class Piece {

    final int id;
    final Parcours parcours;
    final double x, y, z;
    /** Fausse une fois la pièce retirée : les joueurs qui la voient encore la perdent à leur prochain passage. */
    boolean vivante = true;
    /** Le monde, tant qu'il est chargé ; null sinon et la pièce est alors inerte. */
    World monde;
    /** Ses displays, faits quand le monde est là. */
    Partie[] parties;
    /** Le numéro écrit au-dessus de la pièce pour un admin en mode « show » ; fait à la première demande. */
    Etiquette etiquette;

    Piece(int id, Parcours parcours, double x, double y, double z) {
        this.id = id;
        this.parcours = parcours;
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
