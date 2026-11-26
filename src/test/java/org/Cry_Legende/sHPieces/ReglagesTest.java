package org.Cry_Legende.sHPieces;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La configuration livrée dans le jar se lit sans erreur, dit ce qu'on attend d'elle, et une valeur fausse est nommée. */
class ReglagesTest {

    private static YamlConfiguration jar() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                ReglagesTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
    }

    private static YamlConfiguration yaml(String texte) {
        YamlConfiguration f = new YamlConfiguration();
        try {
            f.loadFromString(texte);
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
        return f;
    }

    private static String erreur(String texte) {
        return assertThrows(IllegalArgumentException.class, () -> Reglages.lire(yaml(texte), jar())).getMessage();
    }

    @Test
    void configParDefautValide() {
        Reglages r = Reglages.lire(jar(), jar());
        assertEquals(32, r.modele().distance());
        assertEquals(1, r.modele().parties().size());
        Reglages.Partie p = r.modele().parties().get(0);
        assertEquals(Material.GOLD_NUGGET, p.objet());
        assertEquals("", p.tete());
        assertEquals(300, r.reapparition());
        assertEquals(50.0, r.gain().argent());
        assertTrue(r.gain().commandes().isEmpty());
        assertTrue(r.fin().commandes().isEmpty());
        assertEquals(3.0f, r.suite().delai());
        assertEquals(8, r.suite().demiTons().length);
        assertEquals(12, r.suite().demiTons()[7]);
        assertEquals("entity.experience_orb.pickup", r.son().nom());
        assertFalse(r.retour().barre());
        // textes : sans fond, avec ombre, debout
        assertEquals(Display.Billboard.VERTICAL, r.retour().texte().orientation());
        assertEquals(0, r.retour().texte().fond().getAlpha());
        assertTrue(r.retour().texte().ombre());
        assertEquals(0.9f, r.prise().rayon());
        assertEquals(15, r.modele().luminositeBloc());
        assertEquals(Particle.WAX_ON, r.retour().particule().type());
        // le gain naît devant le joueur : le texte à 1,6 bloc, 1,2 bloc au-dessus de ses pieds, les particules à 0,8
        assertEquals(1.6, r.retour().texte().devant(), 1e-6);
        assertEquals(1.2, r.retour().texte().hauteur(), 1e-6);
        assertEquals(0.8, r.retour().particule().devant(), 1e-6);
        // le tour par défaut se découpe en 4 pas de 15 ticks
        assertEquals(15, Pas.pour(r.rotation().tour()).duree);
    }

    @Test
    void cleAbsenteDuFichierPrendLeJar() {
        Reglages r = Reglages.lire(new YamlConfiguration(), jar());
        assertEquals(300, r.reapparition());
        assertEquals(1, r.modele().parties().size());
    }

    @Test
    void valeurDuServeurPrimeSurLeJar() {
        Reglages r = Reglages.lire(yaml("""
                reapparition: 5
                recompense:
                  argent: 12.5
                  commandes:
                    - /eco give %player% 3
                """), jar());
        assertEquals(5, r.reapparition());
        assertEquals(12.5, r.gain().argent());
        assertEquals("eco give %player% 3", r.gain().commandes().get(0));
    }

    @Test
    void valeurFausseNommee() {
        assertTrue(erreur("reapparition: bientôt").contains("reapparition"));
        assertTrue(erreur("ramassage:\n  rayon: -1").contains("ramassage.rayon"));
        assertTrue(erreur("serie:\n  demi-tons:\n    - do").contains("serie.demi-tons"));
        assertTrue(erreur("son:\n  nom: ENTITY_ITEM_PICKUP").contains("son.nom"));
        assertTrue(erreur("retour:\n  particules:\n    type: DUST").contains("retour.particules.type"));
        assertTrue(erreur("retour:\n  particules:\n    type: PAS_UNE_PARTICULE").contains("retour.particules.type"));
        assertTrue(erreur("retour:\n  texte:\n    orientation: penche").contains("retour.texte.orientation"));
        assertTrue(erreur("retour:\n  texte:\n    fond: noir").contains("retour.texte.fond"));
        assertTrue(erreur("retour:\n  texte:\n    duree: 3").contains("retour.texte.duree"));
        assertTrue(erreur("rotation:\n  duree-tour: 20000").contains("rotation.duree-tour"));
    }

    @Test
    void lesDisplaysSontVerifies() {
        String e = erreur("""
                affichage:
                  pieces:
                    - objet: PAS_UN_OBJET
                """);
        assertTrue(e.contains("affichage.pieces[1].objet"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      tete: eyJ0ZXh0dXJlcyI6e319
                """);
        assertTrue(e.contains("affichage.pieces[1]"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - taille: 1
                """);
        assertTrue(e.contains("affichage.pieces[1]"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      taille: 100
                """);
        assertTrue(e.contains("affichage.pieces[1].taille"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      transformation: PENCHE
                """);
        assertTrue(e.contains("affichage.pieces[1].transformation"), e);
    }

    @Test
    void deuxDisplaysAvecUneTete() {
        Reglages r = Reglages.lire(yaml("""
                affichage:
                  pieces:
                    - tete: http://textures.minecraft.net/texture/abc
                      taille: 0.5
                      decalage:
                        y: 0.1
                      angle:
                        x: 90
                    - objet: SUNFLOWER
                      modele: monpack:piece
                      transformation: GROUND
                """), jar());
        assertEquals(2, r.modele().parties().size());
        Reglages.Partie tete = r.modele().parties().get(0);
        assertEquals("http://textures.minecraft.net/texture/abc", tete.tete());
        assertEquals(0.5f, tete.tx());
        assertEquals(0.5f, tete.ty());
        assertEquals(0.5f, tete.tz());
        assertEquals(0.1f, tete.dy());
        assertEquals(0f, tete.dx());
        assertEquals(90f, tete.ax());
        Reglages.Partie fleur = r.modele().parties().get(1);
        assertEquals(Material.SUNFLOWER, fleur.objet());
        assertEquals("monpack:piece", fleur.modele());
        assertEquals(1f, fleur.tx());
        assertEquals(1f, fleur.tz());
    }

    /** Deux plaques de tête aplaties sur un axe : la taille se donne par axe. */
    @Test
    void tailleParAxe() {
        Reglages r = Reglages.lire(yaml("""
                affichage:
                  pieces:
                    - tete: eyJ0ZXh0dXJlcyI6e319
                      transformation: NONE
                      taille:
                        x: 1
                        y: 1
                        z: 0.1875
                      decalage:
                        x: 0
                        y: 0.25
                        z: 0
                      angle:
                        x: 0
                        y: 180
                        z: 0
                    - tete: eyJ0ZXh0dXJlcyI6e319
                      transformation: NONE
                      taille:
                        x: 1
                        y: 1
                        z: 0.1375
                      decalage:
                        x: 0.176777
                        y: 0.176777
                        z: 0
                      angle:
                        x: 0
                        y: 180
                        z: 45
                """), jar());
        assertEquals(2, r.modele().parties().size());
        Reglages.Partie a = r.modele().parties().get(0), b = r.modele().parties().get(1);
        assertEquals(ItemDisplay.ItemDisplayTransform.NONE, a.contexte());
        assertEquals(1f, a.tx());
        assertEquals(1f, a.ty());
        assertEquals(0.1875f, a.tz());
        assertEquals(0.25f, a.dy());
        assertEquals(180f, a.ay());
        assertEquals(0.1375f, b.tz());
        assertEquals(0.176777f, b.dx());
        assertEquals(0.176777f, b.dy());
        assertEquals(45f, b.az());
    }

    @Test
    void tailleParAxeIncomplete() {
        // un axe absent vaut 1
        Reglages r = Reglages.lire(yaml("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      taille:
                        z: 0.5
                """), jar());
        Reglages.Partie p = r.modele().parties().get(0);
        assertEquals(1f, p.tx());
        assertEquals(1f, p.ty());
        assertEquals(0.5f, p.tz());
    }

    @Test
    void tailleFausseNommee() {
        String e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      taille:
                        x: 1
                        y: 1
                        z: 100
                """);
        assertTrue(e.contains("affichage.pieces[1].taille.z"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      taille: grande
                """);
        assertTrue(e.contains("affichage.pieces[1].taille"), e);
        e = erreur("""
                affichage:
                  pieces:
                    - objet: GOLD_NUGGET
                      taille:
                        - 1
                        - 1
                        - 0.2
                """);
        assertTrue(e.contains("affichage.pieces[1].taille"), e);
    }

    @Test
    void repriseApresUneArrivee() {
        assertEquals(20, Reglages.lire(jar(), jar()).modele().reprise());
        assertTrue(erreur("affichage:\n  reprise: -1").contains("affichage.reprise"));
    }

    @Test
    void gainDevantLeJoueur() {
        Reglages r = Reglages.lire(yaml("""
                retour:
                  texte:
                    devant: 0
                  particules:
                    devant: 3
                """), jar());
        assertEquals(0.0, r.retour().texte().devant());
        assertEquals(3.0, r.retour().particule().devant());
        assertTrue(erreur("retour:\n  texte:\n    devant: -1").contains("retour.texte.devant"));
        assertTrue(erreur("retour:\n  particules:\n    devant: 20").contains("retour.particules.devant"));
    }

    @Test
    void sonVidePermis() {
        Reglages r = Reglages.lire(yaml("son:\n  nom: \"\""), jar());
        assertEquals("", r.son().nom());
    }

    @Test
    void textureEnAdresse() {
        String valeur = Fabrique.texture("http://textures.minecraft.net/texture/abc");
        String json = new String(java.util.Base64.getDecoder().decode(valeur), StandardCharsets.UTF_8);
        assertEquals("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc\"}}}", json);
        assertEquals("eyJ0ZXh0dXJlcyI6e319", Fabrique.texture("eyJ0ZXh0dXJlcyI6e319"));
    }
}
