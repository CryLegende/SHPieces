package org.Cry_Legende.sHPieces;

import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La pose d'un display : ce que la configuration devient dans la transformation envoyée au jeu. */
class FabriqueTest {

    private static Reglages.Partie partie(float tx, float ty, float tz, float dx, float dy, float dz, float ax, float ay, float az) {
        return new Reglages.Partie(null, "tete", "", ItemDisplay.ItemDisplayTransform.NONE, tx, ty, tz, dx, dy, dz, ax, ay, az);
    }

    private static void proche(float attendu, float obtenu, String nom) {
        assertEquals(attendu, obtenu, 1e-5f, nom);
    }

    private static void proche(Vector3f attendu, Vector3f obtenu, String nom) {
        proche(attendu.x, obtenu.x, nom + ".x");
        proche(attendu.y, obtenu.y, nom + ".y");
        proche(attendu.z, obtenu.z, nom + ".z");
    }

    @Test
    void premierePlaque() {
        Transformation t = Fabrique.pose(partie(1, 1, 0.1875f, 0, 0.25f, 0, 0, 180, 0), 1f);
        proche(new Vector3f(0, 0.25f, 0), t.getTranslation(), "decalage tel quel");
        proche(new Vector3f(1, 1, 0.1875f), t.getScale(), "taille");
        // 180 degrés autour de y : (x, y, z, w) = (0, 1, 0, 0)
        assertEquals(0f, t.getLeftRotation().x, 1e-6f);
        assertEquals(1f, t.getLeftRotation().y, 1e-6f);
        assertEquals(0f, t.getLeftRotation().z, 1e-6f);
        assertEquals(0f, t.getLeftRotation().w, 1e-6f);
        assertEquals(new Quaternionf(), t.getRightRotation());
    }

    @Test
    void deuxiemePlaque() {
        Transformation t = Fabrique.pose(partie(1, 1, 0.1375f, 0.176777f, 0.176777f, 0, 0, 180, 45), 1f);
        proche(new Vector3f(0.176777f, 0.176777f, 0), t.getTranslation(), "decalage tel quel");
        proche(new Vector3f(1, 1, 0.1375f), t.getScale(), "taille");
        // Ry(180) · Rz(45) = (sin 22,5, cos 22,5, 0, 0)
        assertEquals((float) Math.sin(Math.toRadians(22.5)), t.getLeftRotation().x, 1e-6f);
        assertEquals((float) Math.cos(Math.toRadians(22.5)), t.getLeftRotation().y, 1e-6f);
        assertEquals(0f, t.getLeftRotation().z, 1e-6f);
        assertEquals(0f, t.getLeftRotation().w, 1e-6f);
    }

    /** L'ordre des axes : un point subit la rotation de z d'abord, puis celle de y, puis celle de x. */
    @Test
    void ordreDesAxes() {
        Quaternionf q = Fabrique.pose(partie(1, 1, 1, 0, 0, 0, 90, 0, 90), 1f).getLeftRotation();
        // z d'abord : (1,0,0) devient (0,1,0), puis x de 90 degrés : (0,1,0) devient (0,0,1)
        proche(new Vector3f(0, 0, 1), q.transform(new Vector3f(1, 0, 0)), "z puis x");
        // l'ordre inverse (x d'abord) donnerait (0,1,0)
        Quaternionf q2 = Fabrique.pose(partie(1, 1, 1, 0, 0, 0, 0, 90, 90), 1f).getLeftRotation();
        // z d'abord : (1,0,0) devient (0,1,0), puis y : (0,1,0) reste (0,1,0)
        proche(new Vector3f(0, 1, 0), q2.transform(new Vector3f(1, 0, 0)), "z puis y");
        // et x, y, z égaux à zéro : aucune rotation
        proche(new Vector3f(1, 2, 3), Fabrique.pose(partie(1, 1, 1, 0, 0, 0, 0, 0, 0), 1f).getLeftRotation().transform(new Vector3f(1, 2, 3)), "aucune");
    }

    /** L'échelle est appliquée au modèle avant la rotation : le sommet (0,0,1) d'une plaque de 0,1875 d'épaisseur reste sur son axe. */
    @Test
    void echelleAvantRotation() {
        Transformation t = Fabrique.pose(partie(1, 1, 0.1875f, 0, 0, 0, 0, 90, 0), 1f);
        Vector3f sommet = new Vector3f(0, 0, 1).mul(t.getScale());
        t.getLeftRotation().transform(sommet);
        // z mis à 0,1875 puis tourné de 90 degrés autour de y : sur l'axe x
        proche(new Vector3f(0.1875f, 0, 0), sommet, "sommet");
    }

    /** L'effet de réapparition multiplie chaque axe de la taille et le décalage, pas l'angle. */
    @Test
    void facteurDeReapparition() {
        Transformation t = Fabrique.pose(partie(1, 1, 0.1875f, 0, 0.25f, 0, 0, 180, 45), 0.05f);
        proche(new Vector3f(0.05f, 0.05f, 0.009375f), t.getScale(), "taille");
        proche(new Vector3f(0, 0.0125f, 0), t.getTranslation(), "decalage");
        Quaternionf pleine = Fabrique.pose(partie(1, 1, 0.1875f, 0, 0.25f, 0, 0, 180, 45), 1f).getLeftRotation();
        assertEquals(pleine, t.getLeftRotation());
    }

    @Test
    void tailleUniforme() {
        Transformation t = Fabrique.pose(partie(0.8f, 0.8f, 0.8f, 0, 0, 0, 0, 0, 0), 1f);
        proche(new Vector3f(0.8f, 0.8f, 0.8f), t.getScale(), "taille");
    }
}
