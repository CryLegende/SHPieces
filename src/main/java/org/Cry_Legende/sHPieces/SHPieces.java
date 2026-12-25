package org.Cry_Legende.sHPieces;

import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** Des pièces posées dans le spawn, que les joueurs ramassent en marchant dessus, affichées par paquets. */
public final class SHPieces extends JavaPlugin {

    private volatile Reglages reglages;
    private volatile Textes textes;
    private Moteur moteur;
    private Atelier atelier;
    private Ecriture ecriture, ecritureEtat;
    private Memoire memoire;
    /** Pourquoi rien n'est affiché, quand le serveur n'expose pas ce qu'il faut ; null si tout va bien. */
    private String panne;
    private boolean vault;
    /** L'expansion PlaceholderAPI, gardée sans son type : la classe n'existe pas sur un serveur sans PlaceholderAPI. */
    private Object expansion;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        Registre registre;
        try {
            for (String fichier : List.of("config.yml", "messages.yml")) {
                if (!new File(getDataFolder(), fichier).exists()) {
                    saveResource(fichier, false);
                }
            }
            reglages = lireReglages();
            textes = new Textes(lireTextes());
            registre = chargerPieces();
            memoire = lireMemoire();
            verifierThemes();
        } catch (RuntimeException | IOException e) {
            getLogger().severe("Configuration invalide, SHPieces s'arrête : " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ecriture = new Ecriture(new File(getDataFolder(), "pieces.yml").toPath());
        ecritureEtat = new Ecriture(new File(getDataFolder(), "etat.yml").toPath());
        Commandes commandes = new Commandes(this);
        PluginCommand c = getCommand("shpieces");
        c.setExecutor(commandes);
        c.setTabCompleter(commandes);
        vault = getServer().getPluginManager().getPlugin("Vault") != null;
        if (!vault) {
            getLogger().warning("Vault est absent : les pièces ne rapportent pas d'argent, seules les commandes de recompense.commandes agissent.");
        }
        try {
            Pont pont = Pont.creer();
            essayer(pont);
            moteur = new Moteur(this, pont);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            panne = "cette version du serveur ne se laisse pas lire (" + e + ")";
            getLogger().severe("Aucun affichage : " + panne + ". Le reste du serveur n'est pas touché.");
            return;
        }
        Outil outil = new Outil(this);
        atelier = new Atelier(this, moteur, outil);
        moteur.atelier(atelier);
        getServer().getPluginManager().registerEvents(moteur, this);
        getServer().getPluginManager().registerEvents(new Gardien(outil, moteur, atelier), this);
        moteur.demarrer(registre);
        Bukkit.getScheduler().runTaskTimer(this, moteur::avancer, 1L, 1L);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            expansion = new Expansion(this);
            ((Expansion) expansion).register();
        }
    }

    /** pieces.yml ; s'il manque, il naît vide. */
    private Registre chargerPieces() throws IOException {
        File pieces = new File(getDataFolder(), "pieces.yml");
        if (!pieces.exists()) {
            Ecriture.ecrire(pieces.toPath(), new Registre().ecrire());
        }
        return Registre.lire(lire("pieces.yml"));
    }

    /** etat.yml ; absent ou illisible, le plugin repart sans thème et tire une nouvelle étoile. */
    private Memoire lireMemoire() {
        if (!new File(getDataFolder(), "etat.yml").exists()) {
            return new Memoire();
        }
        try {
            return Memoire.lire(lire("etat.yml"));
        } catch (IllegalArgumentException e) {
            getLogger().warning(e.getMessage() + " : aucun thème en cours, une nouvelle étoile est tirée.");
            return new Memoire();
        }
    }

    /** Dit ce qui manque aux thèmes : le thème en cours retiré de config.yml, une monnaie sans texte pour l'annoncer. */
    private void verifierThemes() {
        if (!memoire.theme.isEmpty() && theme() == null) {
            getLogger().warning("Le thème en cours « " + memoire.theme + " » n'est plus dans config.yml (themes) : pièces ordinaires.");
        }
        for (Reglages.Theme t : reglages.themes().values()) {
            if (t.monnaie() != null && t.monnaie().chance() > 0 && textes.texte("flottant.monnaie." + t.id()).isEmpty()) {
                getLogger().warning("Thème « " + t.id() + " » : messages.yml n'a pas de texte flottant.monnaie." + t.id()
                        + ", le joueur ne verra pas la monnaie qu'il reçoit.");
            }
        }
    }

    Memoire memoire() {
        return memoire;
    }

    /** Écrit etat.yml, hors du fil principal : après chaque changement de thème ou d'étoile. */
    void retenir() {
        if (ecritureEtat != null) {
            ecritureEtat.demander(memoire.ecrire(), e -> getLogger().warning("etat.yml n'a pas pu être écrit : " + e.getMessage()));
        }
    }

    /** Le thème en cours, null sans thème ou quand il n'est plus dans config.yml. */
    Reglages.Theme theme() {
        return memoire.theme.isEmpty() ? null : reglages.theme(memoire.theme);
    }

    /**
     * Fabrique un display et ses paquets une fois, au démarrage : si une mise à jour du serveur casse quelque chose, on
     * le sait tout de suite et proprement, pas au premier joueur qui passe.
     */
    private void essayer(Pont pont) {
        World monde = Bukkit.getWorlds().get(0);
        Affichage a = Affichage.objet(pont, monde, 0, 0, 0);
        a.objet().setItemStack(new org.bukkit.inventory.ItemStack(Material.GOLD_NUGGET));
        a.objet().setTeleportDuration(10);
        List<Object> paquets = new java.util.ArrayList<>();
        paquets.add(a.ajout(0, 0, 0, 90f));
        paquets.add(a.donnees());
        paquets.add(pont.rotation(a.id, (byte) 64));
        if (pont.montePuisTourne()) {
            paquets.add(pont.rotationHauteur(a.id, 100, (byte) 64));
            paquets.add(pont.deplacement(a.id, -300, 20, 4000, (byte) 0));
        }
        if (pont.porte()) {
            paquets.add(pont.passagers(a.id, a.id + 1, a.id + 2));
        }
        pont.lot(paquets);
        a.objet().setItemStack(new org.bukkit.inventory.ItemStack(Material.DIRT));
        a.relancer(1);
        if (pont.changements(a.handle) == null) {
            throw new IllegalStateException("le serveur ne dit pas ce qui change sur une entité");
        }
        pont.retrait(a.id);
    }

    /**
     * À l'arrêt, PlugMan compris : les pièces, leurs numéros, les textes de gain et les pièces fantômes sont retirés chez
     * chaque joueur, l'outil des éditeurs disparaît, et ce qui attend d'être écrit l'est.
     */
    @Override
    public void onDisable() {
        if (expansion != null) {
            ((Expansion) expansion).unregister();
        }
        if (moteur != null) {
            moteur.fermer();
        }
        if (atelier != null) {
            atelier.fermer();
        }
        if (ecriture != null) {
            ecriture.fermer();
        }
        if (ecritureEtat != null) {
            ecritureEtat.fermer();
        }
    }

    /**
     * Recharge config.yml, messages.yml et pieces.yml ; un fichier illisible ne change rien et le message le nomme. Ce qui
     * attend d'être écrit l'est d'abord ; les nouveaux réglages sont pris sur le fil principal.
     */
    void recharger(CommandSender sender) {
        if (ecriture != null) {
            ecriture.attendre();
        }
        Reglages r;
        Textes t;
        Registre registre;
        String fichier = "config.yml";
        try {
            r = lireReglages();
            fichier = "messages.yml";
            t = new Textes(lireTextes());
            fichier = "pieces.yml";
            registre = Registre.lire(lire("pieces.yml"));
        } catch (RuntimeException e) {
            String message = String.valueOf(e.getMessage());
            int ligne = message.indexOf('\n');
            textes.envoyer(sender, "reload-erreur", "fichier", fichier, "erreur", ligne < 0 ? message : message.substring(0, ligne));
            return;
        }
        Runnable appliquer = () -> {
            reglages = r;
            textes = t;
            verifierThemes();
            if (moteur != null) {
                moteur.appliquer(registre);
            }
            t.envoyer(sender, "reload-ok");
        };
        if (moteur == null) {
            appliquer.run();
        } else {
            moteur.surFilPrincipal(appliquer);
        }
    }

    void info(CommandSender sender) {
        if (moteur == null) {
            textes.envoyer(sender, "info-arrete", "raison", String.valueOf(panne));
            return;
        }
        // l'état du moteur ne se lit que sur le fil principal
        moteur.surFilPrincipal(() -> {
            Textes t = textes;
            int connectes = moteur.connectes();
            t.envoyer(sender, "etat", "pieces", Integer.toString(moteur.registre().nombre()), "suivis", Integer.toString(moteur.suivis()),
                    "connectes", Integer.toString(connectes), "editeurs", Integer.toString(atelier.editeurs()));
            double[] cout = moteur.cout();
            t.envoyer(sender, "info-cout", "moyenne", String.format(Locale.FRENCH, "%.1f", cout[0]), "pire", String.format(Locale.FRENCH, "%.0f", cout[1]),
                    "par-joueur", connectes == 0 ? "0" : String.format(Locale.FRENCH, "%.2f", cout[0] / connectes));
            t.envoyer(sender, "info-pas", "moyenne", String.format(Locale.FRENCH, "%.1f", cout[2]), "pire", String.format(Locale.FRENCH, "%.0f", cout[3]));
            if (moteur.erreurs() > 0) {
                t.envoyer(sender, "info-erreurs", "erreurs", Integer.toString(moteur.erreurs()));
            }
        });
    }

    /** Le texte avec les placeholders de PlaceholderAPI remplacés pour ce joueur ; tel quel sans PlaceholderAPI. */
    String placeholders(Player joueur, String texte) {
        if (texte.indexOf('%') < 0 || !getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return texte;
        }
        try {
            return Papi.remplir(joueur, texte);
        } catch (RuntimeException | LinkageError e) {
            return texte;
        }
    }

    /** Verse l'argent de la pièce au joueur par Vault ; rien sans Vault ou sans économie. */
    void payer(Player joueur, double montant) {
        if (vault && montant > 0) {
            Argent.deposer(joueur, montant);
        }
    }

    /**
     * Écrit pieces.yml, hors du fil principal : à appeler après chaque changement. Si le fichier n'a pas pu être écrit,
     * « qui » l'apprend au tick suivant, et la console aussi.
     */
    void sauver(CommandSender qui) {
        if (ecriture == null || moteur == null) {
            return;
        }
        Moteur m = moteur;
        ecriture.demander(m.registre().ecrire(), e -> {
            getLogger().warning("pieces.yml n'a pas pu être écrit : " + e.getMessage());
            m.plusTard(() -> textes.envoyer(qui, "ecriture-pieces", "erreur", String.valueOf(e.getMessage())));
        });
    }

    Moteur moteur() {
        return moteur;
    }

    Atelier atelier() {
        return atelier;
    }

    private Reglages lireReglages() {
        Reglages r = Reglages.lire(charger("config.yml", "themes"), defauts("config.yml"), getLogger()::warning);
        // ce que seul le serveur sait dire : un bloc qui n'existe pas en objet ne peut pas être montré ni tenu
        verifierObjets(r.modele().parties(), "affichage.pieces");
        verifierObjets(r.etoile().parties(), "etoile.pieces");
        for (Reglages.Theme t : r.themes().values()) {
            verifierObjets(t.parties(), "themes." + t.id() + ".pieces");
        }
        List<Reglages.Objet> emeraudes = r.emeraude().objets();
        for (int i = 0; i < emeraudes.size(); i++) {
            Material m = emeraudes.get(i).objet();
            if (m != null && !m.isItem()) {
                throw new IllegalArgumentException("« emeraude.objets[" + (i + 1) + "].objet » : « " + m + " » n'est pas un objet que l'on peut tenir");
            }
        }
        if (!r.edition().outil().objet().isItem()) {
            throw new IllegalArgumentException("« editeur.outil.objet » : « " + r.edition().outil().objet() + " » n'est pas un objet que l'on peut tenir");
        }
        return r;
    }

    private static void verifierObjets(List<Reglages.Partie> parties, String cle) {
        for (Reglages.Partie p : parties) {
            if (p.objet() != null && !p.objet().isItem()) {
                throw new IllegalArgumentException("« " + cle + " » : « " + p.objet() + " » n'est pas un objet que l'on peut tenir");
            }
        }
    }

    /** Les textes des monnaies d'évènement suivent les thèmes du serveur : ceux du jar ne sont qu'un exemple. */
    private YamlConfiguration lireTextes() {
        return charger("messages.yml", "flottant.monnaie");
    }

    /**
     * config.yml ou messages.yml, créé depuis le jar s'il manque et complété par les options nouvelles du jar ; les
     * valeurs du jar servent de valeurs par défaut. « contenus » : les sections remplies par le serveur, où les exemples du
     * jar ne sont jamais recopiés.
     */
    private YamlConfiguration charger(String nom, String... contenus) {
        try {
            return FichierConfig.charger(this, nom, contenus);
        } catch (InvalidConfigurationException e) {
            // sa cause dit la même chose sans le nom du fichier
            throw new IllegalArgumentException(nom + " illisible, " + (e.getCause() == null ? e : e.getCause()).getMessage());
        } catch (IOException e) {
            throw new IllegalArgumentException(nom + " illisible, " + e.getMessage());
        }
    }

    private YamlConfiguration lire(String nom) {
        YamlConfiguration fichier = new YamlConfiguration();
        try {
            fichier.load(new File(getDataFolder(), nom));
        } catch (Exception e) {
            throw new IllegalArgumentException(nom + " illisible, " + e.getMessage());
        }
        return fichier;
    }

    private YamlConfiguration defauts(String nom) {
        InputStream flux = getResource(nom);
        return flux == null ? new YamlConfiguration() : YamlConfiguration.loadConfiguration(new InputStreamReader(flux, StandardCharsets.UTF_8));
    }

    Reglages reglages() {
        return reglages;
    }

    Textes textes() {
        return textes;
    }
}
