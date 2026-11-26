package org.Cry_Legende.sHPieces;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;

import java.util.UUID;

/**
 * Une entité que seuls des joueurs voient : elle est fabriquée par le serveur mais jamais posée dans le monde, donc ni
 * tick, ni suivi, ni sauvegarde. On la règle comme n'importe quelle entité, puis on en tire les paquets à envoyer.
 * Elle garde le même numéro toute sa vie : remontrée à un joueur, elle remplace l'ancienne chez lui.
 */
final class Affichage {

    private final Pont pont;
    private final Entity entite;
    final Object handle;
    final int id;
    private final UUID uuid;

    private Affichage(Pont pont, Entity entite) {
        this.pont = pont;
        this.entite = entite;
        this.handle = pont.handle(entite);
        this.id = entite.getEntityId();
        this.uuid = entite.getUniqueId();
    }

    static Affichage objet(Pont pont, World monde, double x, double y, double z) {
        return new Affichage(pont, monde.createEntity(new Location(monde, x, y, z), ItemDisplay.class));
    }

    static Affichage texte(Pont pont, World monde, double x, double y, double z) {
        return new Affichage(pont, monde.createEntity(new Location(monde, x, y, z), TextDisplay.class));
    }

    ItemDisplay objet() {
        return (ItemDisplay) entite;
    }

    TextDisplay texte() {
        return (TextDisplay) entite;
    }

    Display display() {
        return (Display) entite;
    }

    /** Le paquet d'apparition à cet endroit, tournée de « yaw » degrés. */
    Object ajout(double x, double y, double z, float yaw) {
        return pont.apparition(handle, id, uuid, x, y, z, yaw);
    }

    /** Tout ce qui distingue l'entité d'une entité neuve, en un paquet de données. */
    Object donnees() {
        return pont.donnees(id, pont.valeurs(handle));
    }

    Object retrait() {
        return pont.retrait(id);
    }

    /**
     * Fait repartir le glissement au prochain envoi : le client ne relance une interpolation que s'il reçoit son
     * délai, même inchangé. À appeler après avoir réglé la durée et la nouvelle pose.
     */
    void relancer(int duree) {
        Display d = display();
        d.setInterpolationDuration(duree);
        d.setInterpolationDelay(1);
        d.setInterpolationDelay(0);
    }
}
