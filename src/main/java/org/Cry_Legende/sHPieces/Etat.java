package org.Cry_Legende.sHPieces;

import java.util.Arrays;
import java.util.BitSet;
import java.util.UUID;
import java.util.random.RandomGenerator;

/**
 * Ce que le plugin retient d'un joueur : les pièces qu'il a ramassées et quand elles lui reviennent, l'allure de chaque
 * pièce pour lui (émeraude ou non), sa série en cours et ce qu'elle a rapporté, sa ruée en cours, et un reflet de ce qui est
 * gardé dans ses données. Il est gardé après sa déconnexion, pour que se déconnecter ne fasse pas revenir les pièces, et
 * oublié quand il ne sert plus.
 * <p>
 * Le total, les émeraudes, le jour de sa dernière étoile et la monnaie d'évènement reçue dans la journée sont écrits dans
 * les données du joueur ; le reste vit en mémoire. Après un redémarrage, ou une fois oublié l'état d'un joueur parti, toutes
 * ses pièces sont là et l'allure de chacune est tirée de nouveau.
 * <p>
 * Modifié sur le fil principal seulement. Les champs lus par PlaceholderAPI, qui peut venir d'un autre fil, sont volatils.
 */
final class Etat {

    final UUID uuid;
    /** Les pièces qu'il a ramassées et qui ne sont pas revenues, par numéro de pièce. */
    final BitSet collectees = new BitSet();
    /**
     * Les pièces dont l'allure est tirée pour lui, par numéro, et parmi elles celles qui sont sorties en émeraude. Un
     * tirage tient jusqu'à ce qu'il ramasse la pièce. Il n'est pas écrit sur le disque : un redémarrage le refait.
     */
    final BitSet tirees = new BitSet();
    final BitSet enEmeraude = new BitSet();

    private int[] ids = new int[16];
    private long[] retoursMs = new long[16];
    private int n;
    private long prochainRetourMs = Long.MAX_VALUE;
    private long finMs = Long.MIN_VALUE;
    /** Les pièces revenues au dernier appel de {@link #retours}. */
    int[] revenues = new int[16];

    /** Rang de la dernière pièce ramassée dans la série en cours, et quand. */
    volatile int rang;
    volatile long dernierMs = Serie.AUCUN;

    /** Ce que la série en cours a rapporté, pour en dire le total quand elle s'arrête : ses pièces et leur argent. */
    int seriePieces;
    double serieArgent;

    /** Fin de sa ruée (l'horloge du plugin, en millisecondes) ; 0 : pas de ruée. */
    volatile long rueeFinMs;
    /** Les pièces prises pendant la ruée : toutes les autres sont là, même celles qu'il avait ramassées avant. */
    final BitSet prises = new BitSet();
    int rueePieces;
    double rueeArgent;

    /** Reflet des données du joueur : le total ramassé depuis le début, et combien de ces pièces étaient en émeraude. */
    volatile int total;
    volatile int emeraudes;
    /** Le jour où il a pris l'étoile pour la dernière fois ({@link Etoile#jour}) ; Long.MIN_VALUE : jamais. */
    volatile long etoileJour = Long.MIN_VALUE;
    /** La monnaie d'évènement reçue de ses pièces, et le jour que ce compte concerne. */
    int monnaie;
    long monnaieJour = Long.MIN_VALUE;
    boolean charge;
    /** Quand le joueur est parti, pour oublier son état une fois tout revenu ; 0 tant qu'il est là. */
    long departMs;

    Etat(UUID uuid) {
        this.uuid = uuid;
    }

    long prochainRetour() {
        return prochainRetourMs;
    }

    int ramassees() {
        return n;
    }

    /** Dernier moment où une pièce de ce joueur revient. */
    long fin() {
        return finMs;
    }

    /** La pièce ramassée lui revient à « retourMs » ; son allure sera tirée de nouveau quand elle lui sera remontrée. */
    void ajouter(int id, long retourMs) {
        tirees.clear(id);
        enEmeraude.clear(id);
        if (collectees.get(id)) {
            return;
        }
        if (n == ids.length) {
            ids = Arrays.copyOf(ids, n * 2);
            retoursMs = Arrays.copyOf(retoursMs, n * 2);
        }
        ids[n] = id;
        retoursMs[n] = retourMs;
        n++;
        collectees.set(id);
        prochainRetourMs = Math.min(prochainRetourMs, retourMs);
        finMs = Math.max(finMs, retourMs);
    }

    /** La pièce est-elle là pour lui ? Pendant une ruée, toutes celles qu'il n'y a pas encore prises. */
    boolean presente(int id) {
        return rueeFinMs != 0 ? !prises.get(id) : !collectees.get(id);
    }

    boolean enRuee() {
        return rueeFinMs != 0;
    }

    /**
     * La ruée commence : toutes les pièces sont là, sauf celle dont l'étoile avait pris la place. Ce qu'il avait ramassé avant
     * n'est pas oublié et reprendra son cours à la fin.
     */
    void commencerRuee(long finMs, int sauf) {
        prises.clear();
        prises.set(sauf);
        rueePieces = 0;
        rueeArgent = 0;
        rueeFinMs = finMs;
        repartir();
    }

    /** La ruée est finie : la série repart de zéro, son total ne redira pas celui de la ruée. */
    void finirRuee() {
        rueeFinMs = 0;
        prises.clear();
        repartir();
    }

    /** La prochaine pièce ramassée commencera une série. */
    private void repartir() {
        rang = 0;
        dernierMs = Serie.AUCUN;
        fermerSerie();
    }

    /** Ajoute une pièce ramassée à la série en cours (« suite ») ou à celle qui commence. */
    void compter(boolean suite, double argent) {
        if (!suite) {
            fermerSerie();
        }
        seriePieces++;
        serieArgent += argent;
        if (enRuee()) {
            rueePieces++;
            rueeArgent += argent;
        }
    }

    /** La série qui était en cours vient-elle de s'arrêter, faute de pièce ramassée à temps ? */
    boolean serieFinie(long maintenantMs, long delaiMs) {
        return seriePieces > 0 && !Serie.enCours(dernierMs, maintenantMs, delaiMs);
    }

    void fermerSerie() {
        seriePieces = 0;
        serieArgent = 0;
    }

    /** Combien de monnaie d'évènement il peut encore recevoir de ses pièces ce jour-là. */
    int monnaieRestante(long jour, int plafond) {
        return Math.max(0, plafond - (jour == monnaieJour ? monnaie : 0));
    }

    void recevoirMonnaie(long jour, int montant) {
        monnaie = montant + (jour == monnaieJour ? monnaie : 0);
        monnaieJour = jour;
    }

    /**
     * Rend les pièces dont le moment est venu : elles sont retirées de {@link #collectees} et leurs numéros mis dans
     * {@link #revenues}.
     *
     * @return combien sont revenues
     */
    int retours(long maintenantMs) {
        int revenu = 0, reste = 0;
        long prochain = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (retoursMs[i] <= maintenantMs) {
                if (revenu == revenues.length) {
                    revenues = Arrays.copyOf(revenues, revenu * 2);
                }
                revenues[revenu++] = ids[i];
                collectees.clear(ids[i]);
            } else {
                ids[reste] = ids[i];
                retoursMs[reste] = retoursMs[i];
                prochain = Math.min(prochain, retoursMs[reste]);
                reste++;
            }
        }
        n = reste;
        prochainRetourMs = prochain;
        return revenu;
    }

    /**
     * La pièce est-elle en émeraude pour lui ? Tirée la première fois qu'on le demande, avec « chance » de 0 à 1, puis
     * gardée jusqu'à ce qu'il la ramasse : la revoir, quoi qu'il ait fait entre-temps, ne la tire pas de nouveau. Une
     * chance nulle ne tire rien et la montre en or.
     */
    boolean emeraude(int id, double chance, RandomGenerator hasard) {
        if (chance <= 0) {
            return false;
        }
        if (!tirees.get(id)) {
            tirees.set(id);
            if (hasard.nextDouble() < chance) {
                enEmeraude.set(id);
            }
        }
        return enEmeraude.get(id);
    }

    /**
     * Toutes les pièces lui reviennent, l'allure de chacune sera tirée de nouveau, sa série repart, l'étoile du jour aussi et
     * une ruée en cours s'arrête. Son total et ses émeraudes ne bougent pas.
     */
    void oublier() {
        n = 0;
        collectees.clear();
        tirees.clear();
        enEmeraude.clear();
        prochainRetourMs = Long.MAX_VALUE;
        finMs = Long.MIN_VALUE;
        finirRuee();
        etoileJour = Long.MIN_VALUE;
    }

    /** Laisse de côté les pièces qui n'existent plus : retirées par un admin ou du fichier. */
    void reconcilier(Carte carte) {
        int reste = 0;
        long prochain = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (carte.parNumero.containsKey(ids[i])) {
                ids[reste] = ids[i];
                retoursMs[reste] = retoursMs[i];
                prochain = Math.min(prochain, retoursMs[reste]);
                reste++;
            } else {
                collectees.clear(ids[i]);
            }
        }
        n = reste;
        prochainRetourMs = prochain;
        for (int id = tirees.nextSetBit(0); id >= 0; id = tirees.nextSetBit(id + 1)) {
            if (!carte.parNumero.containsKey(id)) {
                tirees.clear(id);
                enEmeraude.clear(id);
            }
        }
    }

    /** Une série en cours à ce moment ? Ce que montre %shpieces_serie% : le nombre de pièces de la série. */
    int serie(long maintenantMs, long delaiMs) {
        long dernier = dernierMs;
        return Serie.enCours(dernier, maintenantMs, delaiMs) ? rang + 1 : 0;
    }
}
