package org.Cry_Legende.sHPieces;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

/** Des pièces posées sur les chemins du spawn, que les joueurs ramassent en marchant dessus, affichées par paquets. */
public final class SHPieces extends JavaPlugin {

    private volatile Reglages reglages;
    private volatile Textes textes;
    private Moteur moteur;
    /** Pourquoi rien n'est affiché, quand le serveur n'expose pas ce qu'il faut ; null si tout va bien. */
    private String panne;
    private boolean vault;
    /** L'expansion PlaceholderAPI, gardée sans son type : la classe n'existe pas sur un serveur sans PlaceholderAPI. */
    private Object expansion;

    @Override
    public void onEnable() {
        Registre registre;
        try {
            for (String fichier : List.of("config.yml", "messages.yml")) {
                if (!new File(getDataFolder(), fichier).exists()) {
                    saveResource(fichier, false);
                }
            }
            if (!new File(getDataFolder(), "parcours.yml").exists()) {
                ecrire(new Registre());
            }
            reglages = lireReglages();
            textes = new Textes(lireTextes());
            registre = Registre.lire(lire("parcours.yml"));
        } catch (RuntimeException | IOException e) {
            getLogger().severe("Configuration invalide, SHPieces s'arrête : " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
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
        getServer().getPluginManager().registerEvents(moteur, this);
        moteur.demarrer(registre);
        Bukkit.getScheduler().runTaskTimer(this, moteur::avancer, 1L, 1L);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            expansion = new Expansion(this);
            ((Expansion) expansion).register();
        }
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
        }
        pont.lot(paquets);
        a.objet().setItemStack(new org.bukkit.inventory.ItemStack(Material.DIRT));
        a.relancer(1);
        if (pont.changements(a.handle) == null) {
            throw new IllegalStateException("le serveur ne dit pas ce qui change sur une entité");
        }
        pont.retrait(a.id);
    }

    @Override
    public void onDisable() {
        if (expansion != null) {
            ((Expansion) expansion).unregister();
        }
        // les joueurs ne doivent garder aucune entité figée : tout est retiré chez eux avant l'arrêt
        if (moteur != null) {
            moteur.fermer();
        }
    }

    /**
     * Recharge config.yml, messages.yml et parcours.yml ; un fichier illisible ne change rien et le message le nomme. Les
     * fichiers sont lus tout de suite, les nouveaux réglages sont pris au prochain tick, sur le fil principal.
     */
    void recharger(CommandSender sender) {
        Reglages r;
        Textes t;
        Registre registre;
        String fichier = "config.yml";
        try {
            r = lireReglages();
            fichier = "messages.yml";
            t = new Textes(lireTextes());
            fichier = "parcours.yml";
            registre = Registre.lire(lire("parcours.yml"));
        } catch (RuntimeException e) {
            String message = String.valueOf(e.getMessage());
            int ligne = message.indexOf('\n');
            textes.envoyer(sender, "reload-erreur", "fichier", fichier, "erreur", ligne < 0 ? message : message.substring(0, ligne));
            return;
        }
        Runnable appliquer = () -> {
            reglages = r;
            textes = t;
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
            Registre registre = moteur.registre();
            int connectes = moteur.connectes();
            t.envoyer(sender, "info", "parcours", Integer.toString(registre.parcours.size()), "pieces", Integer.toString(registre.pieces()),
                    "suivis", Integer.toString(moteur.suivis()), "connectes", Integer.toString(connectes));
            double[] cout = moteur.cout();
            t.envoyer(sender, "info-cout", "moyenne", String.format(Locale.FRENCH, "%.1f", cout[0]), "pire", String.format(Locale.FRENCH, "%.0f", cout[1]),
                    "par-joueur", connectes == 0 ? "0" : String.format(Locale.FRENCH, "%.2f", cout[0] / connectes));
            t.envoyer(sender, "info-pas", "moyenne", String.format(Locale.FRENCH, "%.1f", cout[2]), "pire", String.format(Locale.FRENCH, "%.0f", cout[3]));
            if (moteur.erreurs() > 0) {
                t.envoyer(sender, "info-erreurs", "erreurs", Integer.toString(moteur.erreurs()));
            }
        });
    }

    /** Verse l'argent de la pièce au joueur par Vault ; rien sans Vault ou sans économie. */
    void payer(Player joueur, double montant) {
        if (vault && montant > 0) {
            Argent.deposer(joueur, montant);
        }
    }

    /** Écrit parcours.yml : à appeler après chaque changement fait par une commande. false, et le dit, si le fichier n'a pas pu être écrit. */
    boolean enregistrer(CommandSender sender) {
        try {
            ecrire(moteur == null ? new Registre() : moteur.registre());
            return true;
        } catch (IOException e) {
            textes.envoyer(sender, "ecriture-erreur", "erreur", String.valueOf(e.getMessage()));
            return false;
        }
    }

    /** Le fichier est écrit à côté puis mis en place d'un coup : une coupure ne laisse jamais un fichier à moitié écrit. */
    private void ecrire(Registre registre) throws IOException {
        Path dossier = getDataFolder().toPath();
        Files.createDirectories(dossier);
        Path cible = dossier.resolve("parcours.yml"), temporaire = dossier.resolve("parcours.yml.tmp");
        Files.writeString(temporaire, registre.ecrire(), StandardCharsets.UTF_8);
        try {
            Files.move(temporaire, cible, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temporaire, cible, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    Moteur moteur() {
        return moteur;
    }

    /** Position où se tient un admin : le centre du bloc, à la hauteur de ses pieds (au seizième de bloc près). */
    static Location centre(Location l) {
        return new Location(l.getWorld(), Math.floor(l.getX()) + 0.5, Math.round(l.getY() * 16) / 16.0, Math.floor(l.getZ()) + 0.5);
    }

    private Reglages lireReglages() {
        Reglages r = Reglages.lire(lire("config.yml"), defauts("config.yml"));
        // ce que seul le serveur sait dire : un bloc qui n'existe pas en objet ne peut pas être montré
        for (Reglages.Partie p : r.modele().parties()) {
            if (p.objet() != null && !p.objet().isItem()) {
                throw new IllegalArgumentException("« affichage.pieces » : « " + p.objet() + " » n'est pas un objet que l'on peut tenir");
            }
        }
        return r;
    }

    private YamlConfiguration lireTextes() {
        YamlConfiguration fichier = lire("messages.yml");
        fichier.setDefaults(defauts("messages.yml"));
        return fichier;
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
