package org.Cry_Legende.sHPieces;

import org.bukkit.World;

/**
 * Une pièce posée dans le spawn. Son numéro ne change jamais et n'est jamais redonné : c'est lui que les joueurs gardent
 * en mémoire, pas sa place dans la liste. Sa position est celle des pieds d'un joueur qui la ramasse, au centre du bloc ;
 * le display flotte au-dessus.
 */
final class Piece {

    final int id;
    /** Le nom du monde, tel que pieces.yml l'écrit. */
    final String nomMonde;
    final double x, y, z;
    /** Fausse une fois la pièce retirée : les joueurs qui la voient encore la perdent à leur prochain passage. */
    boolean vivante = true;
    /** Le monde, tant qu'il est chargé ; null sinon et la pièce est alors inerte. */
    World monde;
    /** Ses displays, faits quand le monde est là : la pièce d'or, qui sert aussi de pièce émeraude. */
    Partie[] parties;
    /** Ses displays dans l'habit du thème en cours ; null sans thème. */
    Partie[] habit;
    /** Le numéro écrit au-dessus de la pièce pour un admin en mode édition ; fait à la première demande. */
    Etiquette etiquette;

    Piece(int id, String nomMonde, double x, double y, double z) {
        this.id = id;
        this.nomMonde = nomMonde;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /** Distance au carré entre les pieds de deux places. */
    double distance2(double ax, double ay, double az) {
        double dx = x - ax, dy = y - ay, dz = z - az;
        return dx * dx + dy * dy + dz * dz;
    }
}
