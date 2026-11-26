package org.Cry_Legende.sHPieces;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ce que le plugin retient d'un joueur : les pièces qu'il a ramassées et quand elles lui reviennent, sa série en
 * cours, et un reflet de ses statistiques gardées dans ses données. Il est gardé après sa déconnexion, pour que
 * se déconnecter ne fasse pas revenir les pièces, et oublié quand il ne sert plus.
 * <p>
 * Modifié sur le fil principal seulement. Les champs lus par PlaceholderAPI, qui peut venir d'un autre fil, sont
 * volatils ou concurrents.
 */
final class Etat {

    final UUID uuid;
    /** Les pièces qu'il a ramassées et qui ne sont pas revenues, par numéro de pièce. */
    final BitSet collectees = new BitSet();

    private int[] ids = new int[16];
    private String[] parcours = new String[16];
    private long[] ramasseesMs = new long[16];
    private long[] retoursMs = new long[16];
    private int n;
    private long prochainRetourMs = Long.MAX_VALUE;
    private long finMs = Long.MIN_VALUE;
    /** Les pièces revenues au dernier appel de {@link #retours}. */
    int[] revenues = new int[16];

    /** Pièces ramassées en ce moment, par parcours (lu par PlaceholderAPI). */
    final Map<String, Integer> comptes = new ConcurrentHashMap<>();

    /** Rang de la dernière pièce ramassée dans la série en cours, et quand. */
    volatile int rang;
    volatile long dernierMs = Serie.AUCUN;

    /** Reflet des données du joueur : total ramassé et meilleurs temps (en ms) par parcours. */
    volatile int total;
    final Map<String, Long> records = new ConcurrentHashMap<>();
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

    void ajouter(int id, String parcoursId, long maintenantMs, long retourMs) {
        if (collectees.get(id)) {
            return;
        }
        if (n == ids.length) {
            int t = n * 2;
            ids = Arrays.copyOf(ids, t);
            parcours = Arrays.copyOf(parcours, t);
            ramasseesMs = Arrays.copyOf(ramasseesMs, t);
            retoursMs = Arrays.copyOf(retoursMs, t);
        }
        ids[n] = id;
        parcours[n] = parcoursId;
        ramasseesMs[n] = maintenantMs;
        retoursMs[n] = retourMs;
        n++;
        collectees.set(id);
        comptes.merge(parcoursId, 1, Integer::sum);
        prochainRetourMs = Math.min(prochainRetourMs, retourMs);
        finMs = Math.max(finMs, retourMs);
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
                decompter(parcours[i]);
            } else {
                if (reste != i) {
                    ids[reste] = ids[i];
                    parcours[reste] = parcours[i];
                    ramasseesMs[reste] = ramasseesMs[i];
                    retoursMs[reste] = retoursMs[i];
                }
                prochain = Math.min(prochain, retoursMs[reste]);
                reste++;
            }
        }
        for (int i = reste; i < n; i++) {
            parcours[i] = null;
        }
        n = reste;
        prochainRetourMs = prochain;
        return revenu;
    }

    /** Pièces de ce parcours ramassées en ce moment. */
    int compte(String parcoursId) {
        Integer c = comptes.get(parcoursId);
        return c == null ? 0 : c;
    }

    /** Quand la plus ancienne des pièces ramassées de ce parcours l'a été : le début du tour qu'il vient de finir. */
    long debut(String parcoursId) {
        long d = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (parcours[i].equals(parcoursId) && ramasseesMs[i] < d) {
                d = ramasseesMs[i];
            }
        }
        return d;
    }

    /** Toutes les pièces lui reviennent et sa série repart. */
    void oublier() {
        Arrays.fill(parcours, 0, n, null);
        n = 0;
        collectees.clear();
        comptes.clear();
        prochainRetourMs = Long.MAX_VALUE;
        finMs = Long.MIN_VALUE;
        rang = 0;
        dernierMs = Serie.AUCUN;
    }

    /** Laisse de côté les pièces qui n'existent plus : retirées par un admin, ou parcours supprimé. */
    void reconcilier(Carte carte) {
        int reste = 0;
        long prochain = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            Piece p = carte.parNumero.get(ids[i]);
            if (p != null && p.parcours.id.equals(parcours[i])) {
                if (reste != i) {
                    ids[reste] = ids[i];
                    parcours[reste] = parcours[i];
                    ramasseesMs[reste] = ramasseesMs[i];
                    retoursMs[reste] = retoursMs[i];
                }
                prochain = Math.min(prochain, retoursMs[reste]);
                reste++;
            } else {
                collectees.clear(ids[i]);
                decompter(parcours[i]);
            }
        }
        for (int i = reste; i < n; i++) {
            parcours[i] = null;
        }
        n = reste;
        prochainRetourMs = prochain;
    }

    /** Une série en cours à ce moment ? Ce que montre %shpieces_serie% : le nombre de pièces de la série. */
    int serie(long maintenantMs, long delaiMs) {
        long dernier = dernierMs;
        return Serie.enCours(dernier, maintenantMs, delaiMs) ? rang + 1 : 0;
    }

    private void decompter(String parcoursId) {
        comptes.compute(parcoursId, (k, v) -> v == null || v <= 1 ? null : v - 1);
    }
}
