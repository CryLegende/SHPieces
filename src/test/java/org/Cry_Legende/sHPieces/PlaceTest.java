package org.Cry_Legende.sHPieces;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Où se tiendrait un joueur venu sur le bloc visé : la place d'une pièce posée à l'outil. */
class PlaceTest {

    private static final List<BoundingBox> PLEIN = List.of(new BoundingBox(0, 0, 0, 1, 1, 1));
    private static final List<BoundingBox> DALLE_BAS = List.of(new BoundingBox(0, 0, 0, 1, 0.5, 1));
    private static final List<BoundingBox> DALLE_HAUT = List.of(new BoundingBox(0, 0.5, 0, 1, 1, 1));
    private static final List<BoundingBox> CHEMIN = List.of(new BoundingBox(0, 0, 0, 1, 0.9375, 1));
    private static final List<BoundingBox> TAPIS = List.of(new BoundingBox(0, 0, 0, 1, 0.0625, 1));
    private static final List<BoundingBox> BARRIERE = List.of(new BoundingBox(0.375, 0, 0.375, 0.625, 1.5, 0.625));
    /** Une marche : le bas sur toute la case, le haut sur la moitié nord. */
    private static final List<BoundingBox> MARCHE = List.of(new BoundingBox(0, 0, 0, 1, 0.5, 1), new BoundingBox(0, 0.5, 0, 1, 1, 0.5));
    /** Une trappe ouverte contre le bord ouest : elle ne passe pas sous les pieds d'un joueur centré. */
    private static final List<BoundingBox> TRAPPE_BORD = List.of(new BoundingBox(0, 0, 0, 0.1875, 1, 1));

    /** Un petit monde : de l'air partout, sauf les blocs posés. */
    private static final class Monde implements Place.Formes {
        private final Map<String, List<BoundingBox>> blocs = new HashMap<>();

        Monde pose(int x, int y, int z, List<BoundingBox> formes) {
            blocs.put(x + "," + y + "," + z, formes);
            return this;
        }

        /** Un sol plein de 3 × 3 autour de (0, y, 0). */
        Monde sol(int y) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    pose(x, y, z, PLEIN);
                }
            }
            return this;
        }

        @Override
        public Collection<BoundingBox> boites(int x, int y, int z) {
            return blocs.getOrDefault(x + "," + y + "," + z, List.of());
        }
    }

    private static Place.Resultat dessus(Monde m, int x, int y, int z) {
        return Place.calculer(m, x, y, z, 0, 1, 0, 8);
    }

    private static void place(double x, double y, double z, Place.Resultat r) {
        assertEquals(x, r.x(), 1e-9, "x");
        assertEquals(y, r.y(), 1e-9, "y");
        assertEquals(z, r.z(), 1e-9, "z");
        assertNull(r.refus(), "refus");
    }

    @Test
    void surUnBlocPlein() {
        place(0.5, 65, 0.5, dessus(new Monde().sol(64), 0, 64, 0));
        place(-0.5, 65, -0.5, dessus(new Monde().sol(64), -1, 64, -1));
    }

    @Test
    void surUneDalleUnCheminUnTapis() {
        place(0.5, 64.5, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, DALLE_BAS), 0, 64, 0));
        place(0.5, 64.9375, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, CHEMIN), 0, 64, 0));
        // le tapis se vise lui-même : il a une forme, la place est sur lui
        place(0.5, 65.0625, 0.5, dessus(new Monde().sol(64).pose(0, 65, 0, TAPIS), 0, 65, 0));
        // une dalle du haut : on se tient dessus, pas dessous
        place(0.5, 65, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, DALLE_HAUT), 0, 64, 0));
    }

    @Test
    void surUneBarriereEtUneMarche() {
        place(0.5, 65.5, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, BARRIERE), 0, 64, 0));
        // au centre, le corps touche le haut de la marche : il se tient en haut
        place(0.5, 65, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, MARCHE), 0, 64, 0));
    }

    /** L'herbe et les fleurs se visent mais se traversent : la pièce va sur le sol, sous elles. */
    @Test
    void lHerbeSeTraverse() {
        Monde m = new Monde().sol(64);
        place(0.5, 65, 0.5, Place.calculer(m, 0, 65, 0, 0, 1, 0, 8));
        // de côté aussi : c'est la case de l'herbe qui compte
        place(0.5, 65, 0.5, Place.calculer(m, 0, 65, 0, 1, 0, 0, 8));
    }

    /** La face d'un mur : le joueur se tiendrait devant, il tombe jusqu'au sol. */
    @Test
    void contreUnMurOnDescendJusquAuSol() {
        Monde m = new Monde().sol(64).pose(1, 65, 0, PLEIN).pose(1, 66, 0, PLEIN).pose(1, 67, 0, PLEIN);
        // la face ouest du bloc du mur à 67 : la case devant est (0, 67, 0), le sol est en 64
        place(0.5, 65, 0.5, Place.calculer(m, 1, 67, 0, -1, 0, 0, 8));
        // sous un plafond : la face du dessous mène à la case d'en dessous, puis au sol
        Monde p = new Monde().sol(64).pose(0, 68, 0, PLEIN);
        place(0.5, 65, 0.5, Place.calculer(p, 0, 68, 0, 0, -1, 0, 8));
    }

    @Test
    void pasDeSolAssezPres() {
        Monde m = new Monde().pose(0, 64, 0, PLEIN);
        // la face est du bloc donne une case dans le vide
        Place.Resultat r = Place.calculer(m, 0, 64, 0, 1, 0, 0, 8);
        assertEquals(Place.Refus.SOL, r.refus());
        // à 3 cases sous la case de départ, avec une chute de 2 : refusé ; de 3 : posé
        Monde n = new Monde().pose(1, 61, 0, PLEIN).pose(0, 64, 0, PLEIN);
        assertEquals(Place.Refus.SOL, Place.calculer(n, 0, 64, 0, 1, 0, 0, 2).refus());
        place(1.5, 62, 0.5, Place.calculer(n, 0, 64, 0, 1, 0, 0, 3));
    }

    /** Un joueur debout fait 1,8 bloc : un plafond à 1 bloc du sol le refuse, à 2 il passe. */
    @Test
    void laPlaceDoitEtreLibre() {
        Monde bas = new Monde().sol(64).pose(0, 66, 0, PLEIN);
        Place.Resultat r = dessus(bas, 0, 64, 0);
        assertEquals(Place.Refus.PLACE, r.refus());
        assertEquals(65, r.y(), 1e-9);
        place(0.5, 65, 0.5, dessus(new Monde().sol(64).pose(0, 67, 0, PLEIN), 0, 64, 0));
        // une dalle du haut à 66 laisse 1,5 bloc : refusé ; une dalle du bas à 67 laisse 2 blocs : posé
        assertEquals(Place.Refus.PLACE, dessus(new Monde().sol(64).pose(0, 66, 0, DALLE_HAUT), 0, 64, 0).refus());
        place(0.5, 65, 0.5, dessus(new Monde().sol(64).pose(0, 67, 0, DALLE_BAS), 0, 64, 0));
        // sur un chemin (15/16), 1,8 bloc arrive à 66,7375 : un plafond en 67 passe
        place(0.5, 64.9375, 0.5, dessus(new Monde().sol(63).pose(0, 64, 0, CHEMIN).pose(0, 67, 0, PLEIN), 0, 64, 0));
    }

    /** Une forme contre un bord de la case ne touche pas un joueur centré : elle n'est ni un sol ni un obstacle. */
    @Test
    void lesBordsNeComptentPas() {
        Monde m = new Monde().sol(64).pose(0, 65, 0, TRAPPE_BORD).pose(0, 66, 0, TRAPPE_BORD);
        place(0.5, 65, 0.5, Place.calculer(m, 0, 65, 0, 0, 1, 0, 8));
        assertEquals(Double.NaN, Place.dessus(TRAPPE_BORD));
        assertEquals(1.5, Place.dessus(BARRIERE));
    }
}
