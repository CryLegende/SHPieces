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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    /** Les avertissements d'une lecture qui aboutit : un nom du jeu inconnu est laissé de côté sans tout arrêter. */
    private static String avertissement(String texte) {
        List<String> avertissements = new ArrayList<>();
        Reglages.lire(yaml(texte), jar(), avertissements::add);
        return String.join("\n", avertissements);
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
        assertEquals(120, r.rotation().allerRetour(), "une option neuve prend la valeur du jar");
        assertEquals(120, Pas.pour(r.rotation().tour(), r.rotation().flottement(), r.rotation().allerRetour(), 3).cycle);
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
        assertTrue(avertissement("retour:\n  particules:\n    type: DUST").contains("retour.particules.type"));
        assertTrue(avertissement("retour:\n  particules:\n    type: PAS_UNE_PARTICULE").contains("retour.particules.type"));
        assertEquals(0, Reglages.lire(yaml("retour:\n  particules:\n    type: PAS_UNE_PARTICULE"), jar()).retour().particule().nombre());
        assertEquals(Particle.WAX_ON, Reglages.lire(yaml("retour:\n  particules:\n    type: minecraft:wax_on"), jar()).retour().particule().type());
        assertTrue(erreur("retour:\n  texte:\n    orientation: penche").contains("retour.texte.orientation"));
        assertTrue(erreur("retour:\n  texte:\n    fond: noir").contains("retour.texte.fond"));
        assertTrue(erreur("retour:\n  texte:\n    duree: 3").contains("retour.texte.duree"));
        assertTrue(erreur("rotation:\n  duree-tour: 20000").contains("rotation.duree-tour"));
    }

    @Test
    void lesDisplaysSontVerifies() {
        String e = avertissement("""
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
        e = avertissement("""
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

    /** Une exp de network toutes les 5 pièces ; elle se lit dans le texte de la pièce, aucune ligne de chat ne part. */
    @Test
    void palierParDefaut() {
        Reglages r = Reglages.lire(jar(), jar());
        assertEquals(5, r.palier().tousLes());
        assertEquals(java.util.List.of("shnetworklevel exp give %player% 1"), r.palier().commandes());
        assertEquals(0, Reglages.lire(yaml("palier:\n  tous-les: 0"), jar()).palier().tousLes());
        assertTrue(erreur("palier:\n  tous-les: -1").contains("palier.tous-les"));
        assertTrue(erreur("palier:\n  tous-les: souvent").contains("palier.tous-les"));
    }

    /** Le palier part à chaque multiple, jamais entre deux, jamais quand il est coupé. */
    @Test
    void palierAtteint() {
        int vus = 0;
        for (int total = 1; total <= 30; total++) {
            boolean atteint = Reglages.Palier.atteint(total, 5);
            assertEquals(total % 5 == 0, atteint, "total " + total);
            if (atteint) {
                vus++;
            }
        }
        assertEquals(6, vus);
        assertFalse(Reglages.Palier.atteint(4, 5));
        assertTrue(Reglages.Palier.atteint(5, 5));
        assertTrue(Reglages.Palier.atteint(10, 5));
        assertFalse(Reglages.Palier.atteint(0, 5));
        assertFalse(Reglages.Palier.atteint(5, 0));
        assertTrue(Reglages.Palier.atteint(1, 1));
    }

    @Test
    void editeurParDefaut() {
        Reglages.Edition e = Reglages.lire(jar(), jar()).edition();
        assertEquals(64, e.distance());
        assertEquals(1.0, e.ecart());
        assertEquals(20, e.annulations());
        assertEquals(8, e.delaiClic());
        assertEquals(Material.BLAZE_ROD, e.outil().objet());
        assertEquals("", e.outil().modele());
        assertTrue(e.apercu().lueur());
        assertEquals(0xFFFFFF, e.apercu().couleur().asRGB());
        assertEquals("entity.experience_orb.pickup", e.sonPose().nom());
        assertEquals("entity.villager.no", e.sonRefus().nom());
        assertEquals("", Reglages.lire(yaml("editeur:\n  sons:\n    pose:\n      nom: none"), jar()).edition().sonPose().nom());
        assertEquals(Particle.HAPPY_VILLAGER, e.effetPose().type());
        assertEquals(8, Reglages.lire(jar(), jar()).liste().plusProches());
    }

    @Test
    void editeurValeursFaussesNommees() {
        assertTrue(erreur("editeur:\n  distance: 500").contains("editeur.distance"));
        assertTrue(avertissement("editeur:\n  outil:\n    objet: PAS_UN_OBJET").contains("editeur.outil.objet"));
        assertEquals(Material.BLAZE_ROD, Reglages.lire(yaml("editeur:\n  outil:\n    objet: PAS_UN_OBJET"), jar()).edition().outil().objet());
        assertTrue(erreur("editeur:\n  outil:\n    objet: AIR").contains("editeur.outil.objet"));
        assertTrue(erreur("editeur:\n  outil:\n    modele: Mon Modèle").contains("editeur.outil.modele"));
        assertTrue(erreur("editeur:\n  apercu:\n    couleur: blanc").contains("editeur.apercu.couleur"));
        assertTrue(erreur("editeur:\n  sons:\n    pose:\n      nom: PAS UN SON").contains("editeur.sons.pose.nom"));
        assertTrue(avertissement("editeur:\n  particules:\n    retrait:\n      type: DUST").contains("editeur.particules.retrait.type"));
        assertTrue(erreur("editeur:\n  annulations: -2").contains("editeur.annulations"));
        assertTrue(erreur("liste:\n  plus-proches: 900").contains("liste.plus-proches"));
        Reglages r = Reglages.lire(yaml("""
                editeur:
                  outil:
                    objet: stick
                    modele: monpack:outil
                """), jar());
        assertEquals(Material.STICK, r.edition().outil().objet());
        assertEquals("monpack:outil", r.edition().outil().modele());
    }

    /** La configuration d'Opale (1.2) se lit encore : ses sections de parcours ne servent plus, rien d'autre ne change. */
    @Test
    void configurationDeLaVersionUnSeLit() {
        Reglages r = Reglages.lire(yaml("""
                termine:
                  minimum: 2
                  son:
                    nom: entity.player.levelup
                    volume: 0.8
                    hauteur: 1.0
                  commandes:
                apercu:
                  hauteur: 0.6
                  taille: 1.5
                retour:
                  texte:
                    duree: 16
                    montee: 0.7
                    devant: 3.4
                    hauteur: 1.55
                """), jar());
        assertEquals(16, r.retour().texte().duree());
        assertEquals(3.4, r.retour().texte().devant(), 1e-6);
        assertEquals(5, r.palier().tousLes(), "le palier vient du jar");
        assertEquals(64, r.edition().distance(), "l'éditeur aussi");
    }

    /** Le config.yml d'Opale, celui de la 1.2, tel quel : le modèle Soleil en deux plaques et le texte réglé pour un coureur. */
    @Test
    void leFichierDOpaleDeLaVersionUnSeLit() {
        YamlConfiguration opale = YamlConfiguration.loadConfiguration(new InputStreamReader(
                ReglagesTest.class.getResourceAsStream("/config-1.2-opale.yml"), StandardCharsets.UTF_8));
        Reglages r = Reglages.lire(opale, jar());
        assertEquals(2, r.modele().parties().size());
        assertFalse(r.modele().parties().get(0).tete().isEmpty());
        assertEquals(0.1875f, r.modele().parties().get(0).tz());
        assertEquals(3.4, r.retour().texte().devant(), 1e-6);
        assertEquals(1.55, r.retour().texte().hauteur(), 1e-6);
        assertEquals(16, r.retour().texte().duree());
        assertEquals(300, r.reapparition());
        assertEquals(50.0, r.gain().argent());
        assertEquals(5, r.palier().tousLes());
        assertEquals(Material.BLAZE_ROD, r.edition().outil().objet());
    }

    @Test
    void sonVidePermis() {
        Reglages r = Reglages.lire(yaml("son:\n  nom: \"\""), jar());
        assertEquals("", r.son().nom());
    }

    private static YamlConfiguration opale() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                ReglagesTest.class.getResourceAsStream("/config-1.2-opale.yml"), StandardCharsets.UTF_8));
    }

    /** Les pièces émeraude du jar : coupées, trois fois l'argent, une émeraude pour la pépite d'or, leur son et leurs particules. */
    @Test
    void emeraudeParDefaut() {
        Reglages.Emeraude e = Reglages.lire(jar(), jar()).emeraude();
        assertEquals(0.0, e.chance());
        assertFalse(e.active());
        assertEquals(3.0, e.multiplicateur());
        assertTrue(e.commandes().isEmpty());
        assertEquals(1, e.objets().size());
        assertEquals(Material.EMERALD, e.objets().get(0).objet());
        assertEquals("", e.objets().get(0).tete());
        assertEquals("", e.objets().get(0).modele());
        assertEquals("block.note_block.chime", e.son().nom());
        assertEquals(Particle.HAPPY_VILLAGER, e.particule().type());
        assertEquals(0.8, e.particule().devant(), 1e-6);
        assertEquals(150.0, e.argent(Reglages.lire(jar(), jar()).gain().argent()));
    }

    /** L'argent versé est celui du fichier, au chiffre près : 0.1 ne devient pas 0.10000000149, ni 20 000 001 un compte rond. */
    @Test
    void argentTelQuEcrit() {
        assertEquals(0.1, Reglages.lire(yaml("recompense:\n  argent: 0.1"), jar()).gain().argent());
        assertEquals(20_000_001.0, Reglages.lire(yaml("recompense:\n  argent: 20000001"), jar()).gain().argent());
    }

    /** L'argent d'une pièce émeraude tombe juste au centime, même avec un multiplicateur que le fichier écrit en décimales. */
    @Test
    void argentEmeraudeAuCentime() {
        Reglages r = Reglages.lire(yaml("""
                recompense:
                  argent: 12.5
                emeraude:
                  multiplicateur: 1.1
                """), jar());
        assertEquals(13.75, r.emeraude().argent(r.gain().argent()));
        assertEquals(55.0, r.emeraude().argent(50));
        assertEquals("55", Textes.montant(r.emeraude().argent(50)));
        assertEquals(0.0, Reglages.lire(yaml("emeraude:\n  multiplicateur: 0"), jar()).emeraude().argent(50));
    }

    @Test
    void emeraudeLue() {
        Reglages r = Reglages.lire(yaml("""
                affichage:
                  pieces:
                    - tete: eyJ0ZXh0dXJlcyI6e319
                      taille: 0.5
                    - objet: GOLD_NUGGET
                emeraude:
                  chance: 2.5
                  multiplicateur: 4
                  commandes:
                    - /eco give %player% 10
                  objets:
                    - tete: http://textures.minecraft.net/texture/abc
                    - objet: emerald
                      modele: monpack:emeraude
                  son:
                    nom: ""
                  particules:
                    nombre: 0
                """), jar());
        Reglages.Emeraude e = r.emeraude();
        assertEquals(2.5, e.chance(), 1e-6);
        assertTrue(e.active());
        assertEquals(4.0, e.multiplicateur());
        assertEquals(List.of("eco give %player% 10"), e.commandes());
        assertEquals(2, e.objets().size());
        assertEquals("http://textures.minecraft.net/texture/abc", e.objets().get(0).tete());
        assertNull(e.objets().get(0).objet());
        assertEquals(Material.EMERALD, e.objets().get(1).objet());
        assertEquals("monpack:emeraude", e.objets().get(1).modele());
        // un nom vide : la pièce émeraude garde le son des autres
        assertEquals("", e.son().nom());
        assertEquals(0, e.particule().nombre());
        assertEquals(Particle.HAPPY_VILLAGER, e.particule().type(), "le reste vient du jar");
        // la pose des displays reste celle de affichage.pieces
        assertEquals(0.5f, r.modele().parties().get(0).tx());
    }

    /** Dès que la chance dépasse 0, un objet par display ; à 0, n'importe quel nombre. */
    @Test
    void emeraudeUnObjetParDisplay() {
        String e = erreur("""
                emeraude:
                  chance: 5
                  objets:
                    - objet: EMERALD
                    - objet: EMERALD_BLOCK
                """);
        assertTrue(e.contains("emeraude.objets"), e);
        e = erreur("""
                emeraude:
                  chance: 5
                  objets: []
                """);
        assertTrue(e.contains("emeraude.objets"), e);
        // les deux plaques d'Opale avec la seule émeraude du jar
        YamlConfiguration opale = opale();
        opale.set("emeraude.chance", 5);
        e = assertThrows(IllegalArgumentException.class, () -> Reglages.lire(opale, jar())).getMessage();
        assertTrue(e.contains("emeraude.objets"), e);
        opale.set("emeraude.objets", List.of(java.util.Map.of("tete", "eyJ0ZXh0dXJlcyI6e319"), java.util.Map.of("tete", "eyJ0ZXh0dXJlcyI6e319")));
        assertEquals(2, Reglages.lire(opale, jar()).emeraude().objets().size());
        // coupées, le nombre ne compte pas
        Reglages r = Reglages.lire(yaml("""
                emeraude:
                  chance: 0
                  objets:
                    - objet: EMERALD
                    - objet: EMERALD_BLOCK
                """), jar());
        assertFalse(r.emeraude().active());
        assertEquals(2, r.emeraude().objets().size());
        assertFalse(Reglages.lire(yaml("emeraude:\n  objets: []"), jar()).emeraude().active());
    }

    @Test
    void emeraudeChanceBornee() {
        assertTrue(erreur("emeraude:\n  chance: -1").contains("emeraude.chance"));
        assertTrue(erreur("emeraude:\n  chance: 100.5").contains("emeraude.chance"));
        assertTrue(erreur("emeraude:\n  chance: souvent").contains("emeraude.chance"));
        assertEquals(100.0, Reglages.lire(yaml("emeraude:\n  chance: 100"), jar()).emeraude().chance());
        assertEquals(0.5, Reglages.lire(yaml("emeraude:\n  chance: 0.5"), jar()).emeraude().chance(), 1e-6);
    }

    @Test
    void emeraudeValeursFaussesNommees() {
        assertTrue(erreur("emeraude:\n  multiplicateur: -2").contains("emeraude.multiplicateur"));
        assertTrue(erreur("emeraude:\n  multiplicateur: triple").contains("emeraude.multiplicateur"));
        assertTrue(erreur("emeraude:\n  son:\n    nom: PAS UN SON").contains("emeraude.son.nom"));
        assertTrue(erreur("emeraude:\n  son:\n    hauteur: 3").contains("emeraude.son.hauteur"));
        assertTrue(avertissement("emeraude:\n  particules:\n    type: DUST").contains("emeraude.particules.type"));
        assertTrue(erreur("emeraude:\n  particules:\n    devant: 20").contains("emeraude.particules.devant"));
        assertTrue(erreur("emeraude:\n  objets: EMERALD").contains("emeraude.objets"));
        String e = avertissement("emeraude:\n  objets:\n    - objet: PAS_UN_OBJET");
        assertTrue(e.contains("emeraude.objets[1].objet"), e);
        e = erreur("emeraude:\n  objets:\n    - objet: EMERALD\n      tete: eyJ0ZXh0dXJlcyI6e319");
        assertTrue(e.contains("emeraude.objets[1]"), e);
        e = erreur("emeraude:\n  objets:\n    - modele: monpack:emeraude");
        assertTrue(e.contains("emeraude.objets[1]"), e);
        e = erreur("emeraude:\n  objets:\n    - objet: EMERALD\n      modele: Mon Modèle");
        assertTrue(e.contains("emeraude.objets[1].modele"), e);
        e = erreur("emeraude:\n  objets:\n    - EMERALD");
        assertTrue(e.contains("emeraude.objets[1]"), e);
    }

    @Test
    void textureEnAdresse() {
        String valeur = Fabrique.texture("http://textures.minecraft.net/texture/abc");
        String json = new String(java.util.Base64.getDecoder().decode(valeur), StandardCharsets.UTF_8);
        assertEquals("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc\"}}}", json);
        assertEquals("eyJ0ZXh0dXJlcyI6e319", Fabrique.texture("eyJ0ZXh0dXJlcyI6e319"));
    }

    @Test
    void etoileRueeEtTotalParDefaut() {
        Reglages r = Reglages.lire(jar(), jar());
        assertEquals(5, r.suite().total().des());
        assertTrue(r.etoile().active());
        assertEquals(6, r.etoile().heure());
        assertEquals(12, r.etoile().distance());
        assertEquals(Material.NETHER_STAR, r.etoile().parties().get(0).objet());
        assertEquals(Particle.END_ROD, r.etoile().eclat().type());
        assertTrue(r.etoile().jamaisSur().isEmpty());
        assertEquals("", r.etoile().permission());
        assertTrue(r.etoile().commandes().isEmpty());
        assertEquals(60, r.ruee().duree());
        assertEquals(5, r.ruee().decompte());
    }

    @Test
    void etoileValeursFaussesNommees() {
        assertTrue(erreur("etoile:\n  heure: 24").contains("etoile.heure"));
        assertTrue(erreur("etoile:\n  jamais-sur:\n    - loin").contains("etoile.jamais-sur"));
        assertTrue(erreur("etoile:\n  pieces: []").contains("etoile.pieces"));
        assertTrue(erreur("ruee:\n  duree: -1").contains("ruee.duree"));
        assertTrue(erreur("serie:\n  total:\n    des: beaucoup").contains("serie.total.des"));
        assertEquals(java.util.Set.of(69, 156), Reglages.lire(yaml("etoile:\n  jamais-sur:\n    - 69\n    - 156"), jar()).etoile().jamaisSur());
    }

    /** Sans objet d'émeraude pour chaque display, la ruée garde l'allure ordinaire : c'est dit, et rien ne s'arrête. */
    @Test
    void rueeSansEmeraude() {
        String sans = "emeraude:\n  chance: 0\n  objets: []\n";
        assertTrue(avertissement(sans).contains("emeraude.objets"));
        assertEquals("", avertissement(sans + "ruee:\n  duree: 0\n"));
        assertEquals("", avertissement(sans + "etoile:\n  active: false\n"));
    }

    /** Un thème ne donne que ses pièces : son et gerbe sont alors ceux des autres pièces, et il n'a pas de monnaie. */
    @Test
    void themeLePlusCourt() {
        Reglages r = Reglages.lire(yaml("themes:\n  Fete:\n    pieces:\n      - objet: SNOWBALL"), jar());
        assertEquals(List.of("Fete"), List.copyOf(r.themes().keySet()));
        Reglages.Theme t = r.theme("fete");
        assertEquals("Fete", t.id());
        assertEquals(Material.SNOWBALL, t.parties().get(0).objet());
        assertEquals(r.son(), t.son());
        assertEquals(r.retour().particule(), t.particule());
        assertNull(t.monnaie());
        assertNull(r.theme("neige"), "les thèmes du jar ne sont qu'un exemple");
        assertNull(r.theme("aucun"));
        assertTrue(Reglages.lire(yaml("recompense:\n  argent: 5"), jar()).themes().isEmpty());
    }

    @Test
    void themeAvecMonnaie() {
        Reglages.Monnaie m = Reglages.lire(yaml("""
                themes:
                  fete:
                    pieces:
                      - objet: SNOWBALL
                    monnaie:
                      chance: 3
                      min: 1
                      max: 2
                      plafond-jour: 10
                      si:
                        - "%fete% = oui"
                      commandes:
                        - /points give %player% %montant%
                """), jar()).theme("fete").monnaie();
        assertEquals(3, m.chance());
        assertEquals(2, m.max());
        assertEquals(10, m.plafond());
        assertEquals("%fete%", m.si().get(0).texte());
        assertEquals(List.of("points give %player% %montant%"), m.commandes());
    }

    @Test
    void themeValeursFaussesNommees() {
        assertTrue(erreur("themes:\n  aucun:\n    pieces:\n      - objet: SNOWBALL").contains("themes.aucun"));
        assertTrue(erreur("themes:\n  fete:\n    son:\n      nom: \"\"").contains("themes.fete.pieces"));
        String monnaie = "themes:\n  fete:\n    pieces:\n      - objet: SNOWBALL\n    monnaie:\n      chance: 3\n      min: 3\n      max: %s\n      plafond-jour: 10\n      si:\n        - \"%s\"\n";
        assertTrue(erreur(monnaie.formatted("2", "a = a")).contains("themes.fete.monnaie.max"));
        assertTrue(erreur(monnaie.formatted("4", "toujours")).contains("themes.fete.monnaie.si"));
    }
}
