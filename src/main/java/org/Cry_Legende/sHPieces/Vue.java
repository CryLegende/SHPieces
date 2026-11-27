package org.Cry_Legende.sHPieces;

import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.BitSet;
import java.util.UUID;

/** Ce qu'un joueur connecté voit en ce moment. Lu et modifié sur le fil principal seulement. */
final class Vue {

    final Player joueur;
    final UUID uuid;
    final Etat etat;
    /** Joueur Bedrock (identifiant Floodgate) : son jeu ne dessine pas tout comme Java. */
    final boolean bedrock;
    /** Sa connexion, cherchée une fois : chaque envoi y va tout droit. */
    Object connexion;
    /** Décale les passages des joueurs les uns par rapport aux autres. */
    final int tour;

    /** Un admin en mode édition : il voit toutes les pièces avec leur numéro et ne ramasse rien ; null sinon. */
    Editeur editeur;
    /** Peut ramasser (permission) et voir (Bedrock autorisé) : sinon il ne voit rien. */
    boolean droit = true;

    /** Monde du dernier passage, et ses pièces. */
    UUID monde;
    Carte.CarteMonde carte;
    /** Où il était à son dernier passage : rien n'est recalculé tant qu'il n'a pas bougé d'un bloc. */
    double px, py, pz;
    /** À repasser sans attendre : arrivée, réglage changé, pièces modifiées. */
    boolean aRevoir = true;
    /** Prochain passage même sans mouvement : un chunk qui arrive, une permission qui change. */
    long prochain;
    /** Rien ne lui est envoyé avant ce tick : son jeu finit de charger (arrivée, mort, changement de monde). */
    long pret;
    /**
     * Dernier tick où ce qu'il a reçu a pu se perdre (mort, téléportation, changement de monde, fin de chargement). Toute
     * pièce qu'on croit montrée et qui lui est apparue avant ce tick lui est renvoyée au prochain passage. 0 : aucun doute.
     */
    long doute;

    /** Les pièces qu'il voit, par numéro et dans l'ordre où il les a reçues. */
    final BitSet vus = new BitSet();
    /** Éditeur : les pièces qu'il voit sans leur numéro encore, faute de temps au tick où elles sont arrivées. */
    final BitSet sansNumero = new BitSet();
    Piece[] liste = new Piece[32];
    /** Tick où chacune lui est apparue. */
    long[] apparu = new long[32];
    /** Chacune est-elle apparue en grossissant (réapparition) ? */
    boolean[] grandit = new boolean[32];
    int nombre;

    /** Où il était au dernier contrôle de ramassage ; le trajet depuis est contrôlé aussi. */
    double dx, dy, dz;
    boolean dValide;

    Vue(Player joueur, Etat etat, int tour) {
        this.joueur = joueur;
        this.uuid = joueur.getUniqueId();
        this.etat = etat;
        this.bedrock = uuid.getMostSignificantBits() == 0L;
        this.tour = tour;
    }

    void ajouter(Piece p, long tick, boolean grossit) {
        if (nombre == liste.length) {
            int t = nombre * 2;
            liste = Arrays.copyOf(liste, t);
            apparu = Arrays.copyOf(apparu, t);
            grandit = Arrays.copyOf(grandit, t);
        }
        liste[nombre] = p;
        apparu[nombre] = tick;
        grandit[nombre] = grossit;
        nombre++;
        vus.set(p.id);
    }

    /** Sort la pièce de la liste, en remplaçant sa place par la dernière. */
    void retirer(int i) {
        vus.clear(liste[i].id);
        nombre--;
        liste[i] = liste[nombre];
        apparu[i] = apparu[nombre];
        grandit[i] = grandit[nombre];
        liste[nombre] = null;
    }

    int index(Piece p) {
        for (int i = 0; i < nombre; i++) {
            if (liste[i] == p) {
                return i;
            }
        }
        return -1;
    }

    void vider() {
        Arrays.fill(liste, 0, nombre, null);
        nombre = 0;
        vus.clear();
        sansNumero.clear();
    }
}
