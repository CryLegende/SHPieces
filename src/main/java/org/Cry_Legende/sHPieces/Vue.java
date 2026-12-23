package org.Cry_Legende.sHPieces;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.BitSet;
import java.util.UUID;

/** Ce qu'un joueur connecté voit en ce moment. Lu et modifié sur le fil principal seulement. */
final class Vue {

    /** Une pièce d'or, une pièce émeraude (les mêmes displays, un autre objet), une pièce habillée par le thème en cours. */
    static final byte OR = 0, EMERAUDE = 1, HABIT = 2;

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
    /** L'allure sous laquelle chacune lui est montrée : {@link #OR}, {@link #EMERAUDE} ou {@link #HABIT}. */
    byte[] allure = new byte[32];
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

    /** Au prochain passage, les pièces qui arrivent à sa vue apparaissent en grossissant : début de ruée, thème qui change. */
    boolean eclosion;
    /** Ce qui est écrit dans sa barre d'action et doit y rester : à renvoyer à ce tick, jusqu'à celui-là. */
    Component barre;
    long barreProchaine, barreFin;
    /** La barre de sa ruée en haut de l'écran, null quand il n'en voit pas ; la dernière seconde qu'on y a écrite, et le tick où
     * le total s'en va. */
    BossBar ruee;
    int rueeSeconde;
    long rueeCache;
    /** Le texte de son dernier gain, et le tick où il s'efface. */
    Flottants.Entree dernierGain;
    long dernierGainFin;

    void ajouter(Piece p, long tick, boolean grossit, byte commeCa) {
        if (nombre == liste.length) {
            int t = nombre * 2;
            liste = Arrays.copyOf(liste, t);
            apparu = Arrays.copyOf(apparu, t);
            grandit = Arrays.copyOf(grandit, t);
            allure = Arrays.copyOf(allure, t);
        }
        liste[nombre] = p;
        apparu[nombre] = tick;
        grandit[nombre] = grossit;
        allure[nombre] = commeCa;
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
        allure[i] = allure[nombre];
        liste[nombre] = null;
    }

    /** Les displays sous lesquels il voit la pièce de rang « i ». */
    Partie[] montrees(int i) {
        return allure[i] == HABIT ? liste[i].habit : liste[i].parties;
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
