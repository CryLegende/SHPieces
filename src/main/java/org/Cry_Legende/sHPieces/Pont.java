package org.Cry_Legende.sHPieces;

import org.Cry_Legende.socle.PontServeur;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** Des entités montrées à des joueurs sans qu'elles existent dans le monde : leurs paquets, fabriqués par le serveur (voir {@link PontServeur}). */
final class Pont {

    private final PontServeur serveur;

    private Pont(PontServeur serveur) {
        this.serveur = serveur;
    }

    /** @throws ReflectiveOperationException quand ce serveur n'expose pas ce qu'il faut */
    static Pont creer() throws ReflectiveOperationException {
        PontServeur serveur = PontServeur.creer();
        if (!serveur.sait(PontServeur.Savoir.GLISSER)) {
            throw new NoSuchMethodException("rotation d'une entité");
        }
        return new Pont(serveur);
    }

    /** L'objet serveur d'une entité. */
    Object handle(Entity entite) {
        return serveur.handle(entite);
    }

    /** Paquet d'apparition d'une entité à un endroit, tournée de « yaw » degrés. */
    Object apparition(Object handle, int id, UUID uuid, double x, double y, double z, float yaw) {
        return serveur.apparition(serveur.type(handle), id, uuid, x, y, z, 0f, yaw, 0, 0.0d);
    }

    /** Tout ce qui distingue l'entité d'une entité neuve de son type : ce que reçoit un joueur qui la découvre. */
    List<?> valeurs(Object handle) {
        return serveur.valeurs(handle);
    }

    /** [Tout sauf l'objet que l'entité montre, cet objet] : un display reçoit son objet après son apparition, jamais avec. */
    List<?>[] separer(List<?> valeurs) {
        return serveur.separer(valeurs);
    }

    /** Ce qui a changé depuis le dernier appel : ce que reçoivent les joueurs qui voient déjà l'entité. */
    List<?> changements(Object handle) {
        return serveur.changements(handle);
    }

    /** Un paquet de données, null s'il n'y a rien dedans. */
    Object donnees(int id, List<?> valeurs) {
        return serveur.donnees(id, valeurs);
    }

    Object retrait(int... ids) {
        return serveur.retrait(ids);
    }

    /** Plusieurs paquets que le client applique dans la même image. La liste est gardée telle quelle : ne plus y toucher. */
    Object lot(List<Object> paquets) {
        return serveur.lot(paquets);
    }

    /** Paquet qui tourne une entité vers « yaw » (en octets, 256 pour un tour), sans la déplacer. */
    Object rotation(int id, byte yaw) {
        return serveur.rotation(id, yaw);
    }

    /** Ce serveur sait-il monter et tourner une entité dans le même paquet ? */
    boolean montePuisTourne() {
        return serveur.sait(PontServeur.Savoir.GLISSER);
    }

    /** Ce serveur sait-il faire porter des entités par une autre ? Une pièce flotte ainsi : la première porte les autres. */
    boolean porte() {
        return serveur.sait(PontServeur.Savoir.PORTER);
    }

    /** Paquet qui fait porter ces entités par une autre, à envoyer après leur apparition. */
    Object passagers(int porteur, int... portees) {
        return serveur.passagers(porteur, portees);
    }

    /** Paquet qui tourne une entité vers « yaw » en la déplaçant de « dy » 4096e de blocs vers le haut. */
    Object rotationHauteur(int id, int dy, byte yaw) {
        return serveur.deplacement(id, 0, dy, 0, yaw);
    }

    /** Paquet qui déplace une entité de (dx, dy, dz) 4096e de blocs (un peu moins de 8 blocs par axe) et la tourne vers « yaw ». */
    Object deplacement(int id, int dx, int dy, int dz, byte yaw) {
        return serveur.deplacement(id, dx, dy, dz, yaw);
    }

    /** La connexion d'un joueur, à garder le temps de sa session ; null s'il n'en a pas encore. */
    Object connexion(Player joueur) {
        return serveur.connexion(joueur);
    }

    void envoyer(Object connexion, Object paquet) {
        serveur.envoyer(connexion, paquet);
    }
}
