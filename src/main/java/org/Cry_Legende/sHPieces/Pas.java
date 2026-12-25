package org.Cry_Legende.sHPieces;

import org.Cry_Legende.socle.Courbes;

import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/**
 * Le mouvement commun à toutes les pièces : un tour à vitesse constante, et un flottement qui ralentit en haut et en bas avant
 * de repartir. Il se répète au bout d'un cycle, d'un nombre entier de tours et d'allers-retours.
 * <p>
 * Le serveur n'envoie qu'un but au début de chaque pas : le jeu du joueur y mène l'entité tout seul, en ligne droite, sans
 * rien recevoir entre deux. Une droite suffit à la rotation. Le flottement en demande plus, courtes là où il tourne et longues
 * ailleurs (classe {@link Courbes} du socle) : la première entité d'une pièce porte les autres et le reçoit seule, les
 * autres ne reçoivent que leur angle.
 * <p>
 * Chaque but est plus loin que la fin du pas ({@link #AVANCE} ticks au moins) : un message en retard trouve la pièce encore en
 * mouvement, à la même vitesse, au lieu de la trouver arrêtée.
 */
final class Pas {

    /** Plus longue durée d'interpolation d'un déplacement dans le jeu (teleport_duration). */
    static final int DUREE_MAX = 59;
    /** Tour le plus rapide que le jeu sache montrer : un quart de tour par tick. */
    private static final int TOUR_MIN = 4;
    /** Ticks visés après la fin du plus long des pas. */
    static final int AVANCE = 2;
    /** Le jeu tourne par le plus court : un but reste à moins d'un demi-tour. */
    private static final double DEMI_TOUR = 170;
    /** Messages par tour et par entité au-delà desquels le flottement se contente de moins, et ce qu'un aller-retour demande au moins. */
    private static final int BUDGET = 4, ONDE_MIN = 8;

    /** Durée du cycle en ticks ; 0 : la pièce ne tourne pas. */
    final int cycle;
    /** Tours par cycle. */
    final int tours;
    /** Ce que reçoit la première entité d'une pièce, et ce que reçoivent les autres. */
    final Cadence porteuse, portees;
    /**
     * Ce que reçoit chaque entité quand rien ne les porte (joueur Bedrock) : le flottement et l'angle, en moins de messages que la
     * porteuse, pour qu'une pièce n'en demande qu'à peine plus en tout.
     */
    final Cadence libre;

    /** Les messages d'une entité pendant un cycle. */
    final class Cadence {
        /** Ticks du cycle où part chaque message. */
        private final int[] departs;
        /** Pour chaque tick du cycle, le message qui part, ou -1. */
        private final int[] partant;
        /**
         * Durée de glissement de l'entité, la même pour tous ses messages et pour toutes les entités d'une pièce : une entité
         * que rien ne porte (joueur Bedrock) peut ainsi suivre la cadence de la première.
         */
        final int glisse;
        /** Hauteur de l'entité au départ de chaque message, et celle qu'il vise, en 4096e de bloc. */
        private final int[] hauteurs, visees;

        /**
         * @param hauteurs hauteur en blocs au départ de chaque message, null pour une entité qui ne fait que tourner
         * @param commune  durée de glissement à prendre, 0 pour la choisir d'après le plus long des pas
         */
        Cadence(int[] departs, double[] hauteurs, int commune) {
            int n = departs.length;
            this.departs = departs;
            this.partant = new int[cycle];
            Arrays.fill(partant, -1);
            int plusLong = 0;
            for (int m = 0; m < n; m++) {
                partant[departs[m]] = m;
                plusLong = Math.max(plusLong, duree(m));
            }
            this.glisse = commune > 0 ? commune
                    : Math.min(DUREE_MAX, plusLong + (tours * 360.0 * (plusLong + AVANCE) / cycle <= DEMI_TOUR ? AVANCE : 0));
            this.hauteurs = new int[n];
            this.visees = new int[n];
            for (int m = 0; m < n && hauteurs != null; m++) {
                double ici = hauteurs[m], la = hauteurs[(m + 1) % n];
                this.hauteurs[m] = (int) Math.round(ici * 4096);
                this.visees[m] = (int) Math.round((ici + (la - ici) * glisse / duree(m)) * 4096);
            }
        }

        int nombre() {
            return departs.length;
        }

        /** Ticks jusqu'au message suivant. */
        int duree(int m) {
            return m + 1 < departs.length ? departs[m + 1] - departs[m] : departs[0] + cycle - departs[m];
        }

        /** Le message qui part à ce tick, ou -1. */
        int partant(long tick) {
            return partant[(int) Math.floorMod(tick, (long) cycle)];
        }

        /** Le premier message qui part à ce tick ou après. */
        int prochain(long tick) {
            int t = (int) Math.floorMod(tick, (long) cycle);
            int m = Arrays.binarySearch(departs, t);
            return m >= 0 ? m : (-m - 1) % departs.length;
        }

        /** Ce message est-il le premier que reçoit une entité qu'on peut bouger depuis ce tick ? */
        boolean premier(int m, long tick, long depuis) {
            return tick - duree(Math.floorMod(m - 1, departs.length)) < depuis;
        }

        /** Angle de l'entité au départ d'un message, en degrés : celui qu'elle a déjà en apparaissant juste avant lui. */
        float angle(int m) {
            return (float) (360.0 * tours * departs[m] / cycle % 360);
        }

        /** Angle visé par un message, en octets du protocole (256 pour un tour). */
        byte vise(int m) {
            return (byte) Math.round(256.0 * tours * (departs[m] + glisse) / cycle);
        }

        /** Hauteur de l'entité au départ d'un message, en 4096e de bloc. */
        int hauteur(int m) {
            return hauteurs[m];
        }

        /** De combien un message la fait monter : depuis le but du précédent, ou depuis là où elle est si c'est son premier. */
        int montee(int m, boolean premier) {
            return visees[m] - (premier ? hauteurs[m] : visees[Math.floorMod(m - 1, departs.length)]);
        }
    }

    private Pas(int cycle, int tours, int ondes, int pas, double amplitude, int entites) {
        this.cycle = cycle;
        this.tours = tours;
        if (cycle == 0) {
            this.porteuse = null;
            this.portees = null;
            this.libre = null;
            return;
        }
        int[] egaux = new int[pas];
        for (int m = 0; m < pas; m++) {
            egaux[m] = m * (cycle / pas);
        }
        this.portees = new Cadence(egaux, null, 0);
        this.porteuse = amplitude > 0
                ? flotter(cycle / ondes, ondes, cycle / pas, amplitude, Math.max(ONDE_MIN, (entites * BUDGET * tours - (entites - 1) * pas) / ondes)) : portees;
        this.libre = amplitude > 0 ? flotter(cycle / ondes, ondes, cycle / pas, amplitude, Math.max(ONDE_MIN, BUDGET * tours / ondes)) : portees;
    }

    /**
     * @param tour        durée voulue d'un tour en ticks, 0 pour une pièce qui ne tourne pas ; la durée réelle s'arrondit pour
     *                    que le cycle compte un nombre entier de pas
     * @param amplitude   du flottement, en blocs ; 0 : aucun
     * @param allerRetour durée voulue d'un aller-retour du flottement en ticks ; la durée réelle tombe juste avec les tours
     * @param entites     entités d'une pièce
     */
    static Pas pour(int tour, double amplitude, int allerRetour, int entites) {
        if (tour <= 0) {
            return new Pas(0, 0, 0, 0, 0, entites);
        }
        tour = Math.max(TOUR_MIN, tour);
        int tours = amplitude > 0 ? Math.max(1, Math.round(allerRetour / (float) tour)) : 2;
        int ondes = amplitude > 0 ? Math.max(1, Math.round(tour / (float) allerRetour)) : 1;
        // un pas : le plus long qui reste sous un demi-tour et sous l'interpolation la plus longue, son avance comprise
        int long1 = (int) Math.max(1, Math.min(DUREE_MAX, DEMI_TOUR / 360 * tour) - AVANCE);
        int pas = Math.max((int) Math.ceil(tour * tours / (double) long1), 3);
        pas = (pas + ondes - 1) / ondes * ondes;
        int duree = Math.max(1, Math.round(tour * tours / (float) pas));
        return new Pas(pas * duree, tours, ondes, pas, amplitude, entites);
    }

    /**
     * Le flottement : une sinusoïde redessinée en droites, aucune plus longue que « plusLong », aussi douce que le permet ce
     * nombre de messages par aller-retour.
     */
    private Cadence flotter(int onde, int ondes, int plusLong, double amplitude, int messages) {
        double[][] porte = new double[onde + 1][3];
        for (int t = 0; t <= onde; t++) {
            porte[t][1] = amplitude * Math.sin(2 * Math.PI * t / onde);
        }
        double[] fixe = {0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 0, 0, 0, 1};
        Courbes.Piste piste = new Courbes.Piste(new Courbes.Cles(new int[] {0}, new double[][][] {{fixe}}),
                new double[][][] {Courbes.coins(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5)});
        for (double prix = 0.3; ; prix *= 1.4) {
            Courbes.Cles cles = Courbes.adoucir(List.of(piste), onde, Courbes.Fin.BOUCLE, 1, porte, prix).getFirst();
            TreeSet<Integer> departs = new TreeSet<>();
            int n = cles.ticks().length;
            for (int k = 0; k < n; k++) {
                int de = cles.ticks()[k], a = k + 1 < n ? cles.ticks()[k + 1] : cles.ticks()[0] + onde;
                int parts = (int) Math.ceil((a - de) / (double) plusLong);
                for (int i = 0; i < parts; i++) {
                    departs.add((de + (a - de) * i / parts) % onde);
                }
            }
            if (departs.size() <= messages || prix > 20) {
                int[] ticks = java.util.stream.IntStream.range(0, ondes).flatMap(o -> departs.stream().mapToInt(t -> t + o * onde)).toArray();
                return new Cadence(ticks, Arrays.stream(ticks).mapToDouble(t -> hauteur(cles, t % onde, onde)).toArray(), portees.glisse);
            }
        }
    }

    /** Hauteur dessinée par ces images clés à un tick de l'aller-retour. */
    private static double hauteur(Courbes.Cles cles, int tick, int onde) {
        int n = cles.ticks().length, k = n - 1;
        for (int i = 0; i < n && cles.ticks()[i] <= tick; i++) {
            k = i;
        }
        int depuis = Math.floorMod(tick - cles.ticks()[k], onde);
        int duree = n == 1 ? onde : Math.floorMod(cles.ticks()[(k + 1) % n] - cles.ticks()[k], onde);
        return Courbes.interpoler(cles.poses()[k][0], cles.poses()[(k + 1) % n][0], depuis / (double) duree)[1];
    }

    boolean actif() {
        return cycle > 0;
    }

    /** La première entité porte-t-elle les autres ? Seulement quand elle flotte. */
    boolean porte() {
        return porteuse != portees;
    }

    /** Un message part-il à ce tick, pour l'une ou l'autre des entités ? */
    boolean partant(long tick) {
        return actif() && (porteuse.partant(tick) >= 0 || portees.partant(tick) >= 0 || libre.partant(tick) >= 0);
    }

    /** La cadence de l'entité de ce rang dans une pièce. */
    Cadence cadence(int rang) {
        return rang == 0 ? porteuse : portees;
    }

    static double blocs(long quantifie) {
        return quantifie / 4096.0;
    }
}
