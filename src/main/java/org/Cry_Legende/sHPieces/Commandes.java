package org.Cry_Legende.sHPieces;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** /shpieces : l'éditeur et l'administration des pièces. */
final class Commandes implements TabExecutor {

    private static final List<String> SOUS_COMMANDES = List.of("editor", "undo", "tp", "remove", "list", "theme", "star", "reset", "info", "reload");
    /** Les noms français, acceptés comme les noms de la maison. */
    private static final Map<String, String> ALIAS = Map.of("editeur", "editor", "annuler", "undo", "etoile", "star");

    private final SHPieces plugin;

    Commandes(SHPieces plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Textes textes = plugin.textes();
        String brut = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        String sous = ALIAS.getOrDefault(brut, brut);
        if (!SOUS_COMMANDES.contains(sous) || !sender.hasPermission("shpieces.admin." + sous)) {
            List<String> permises = permises(sender);
            if (permises.isEmpty()) {
                textes.envoyer(sender, "permission");
            } else {
                textes.envoyer(sender, "usage", "sous-commandes", String.join("|", permises));
            }
            return true;
        }
        Moteur moteur = plugin.moteur();
        if (moteur == null && !sous.equals("info") && !sous.equals("reload")) {
            plugin.info(sender);
            return true;
        }
        // les pièces se lisent et se changent sur le fil principal : une commande envoyée d'ailleurs y est déposée
        Runnable action = () -> {
            try {
                executer(sender, sous, args);
            } catch (RuntimeException e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "Erreur dans /shpieces " + sous, e);
            }
        };
        if (moteur == null) {
            action.run();
        } else {
            moteur.surFilPrincipal(action);
        }
        return true;
    }

    private void executer(CommandSender sender, String sous, String[] args) {
        switch (sous) {
            case "editor" -> {
                Player p = joueur(sender);
                if (p != null) {
                    plugin.atelier().basculer(p);
                }
            }
            case "undo" -> plugin.atelier().annuler(sender);
            case "tp" -> aller(sender, args);
            case "remove" -> {
                Integer numero = numero(sender, args, "usage-remove");
                if (numero != null) {
                    plugin.atelier().retirerNumero(sender, numero);
                }
            }
            case "list" -> lister(sender);
            case "theme" -> theme(sender, args);
            case "star" -> etoile(sender, args);
            case "reset" -> remettre(sender, args);
            case "info" -> plugin.info(sender);
            default -> plugin.recharger(sender);
        }
    }

    private Player joueur(CommandSender sender) {
        if (sender instanceof Player p) {
            return p;
        }
        plugin.textes().envoyer(sender, "joueur-seulement");
        return null;
    }

    /** Le numéro donné après la sous-commande (« 12 » ou « #12 ») ; null, et la ligne d'usage, s'il manque ou n'en est pas un. */
    private Integer numero(CommandSender sender, String[] args, String usage) {
        if (args.length >= 2) {
            try {
                return Integer.parseInt(args[1].replace("#", ""));
            } catch (NumberFormatException e) {
                // ligne d'usage plus bas
            }
        }
        plugin.textes().envoyer(sender, usage);
        return null;
    }

    // ------------------------------------------------------------------ tp, list

    private void aller(CommandSender sender, String[] args) {
        Integer numero = numero(sender, args, "usage-tp-piece");
        if (numero == null) {
            return;
        }
        Textes textes = plugin.textes();
        Piece piece = plugin.moteur().registre().piece(numero);
        if (piece == null) {
            textes.envoyer(sender, "numero-inconnu", "numero", Integer.toString(numero));
            return;
        }
        Player p = joueur(sender);
        if (p == null) {
            return;
        }
        World monde = Bukkit.getWorld(piece.nomMonde);
        if (monde == null) {
            textes.envoyer(sender, "tp-monde", "numero", Integer.toString(numero), "monde", piece.nomMonde);
            return;
        }
        Location l = p.getLocation();
        p.teleportAsync(new Location(monde, piece.x, piece.y, piece.z, l.getYaw(), l.getPitch()));
        textes.envoyer(sender, "tp-piece", "numero", Integer.toString(numero));
    }

    /** Le nombre de pièces, par monde ; pour un joueur, les plus proches de lui, un clic pour y aller. */
    private void lister(CommandSender sender) {
        Textes t = plugin.textes();
        Registre registre = plugin.moteur().registre();
        t.envoyer(sender, "liste-entete", "pieces", Integer.toString(registre.nombre()));
        Map<String, Integer> parMonde = new TreeMap<>();
        for (Piece piece : registre.pieces.values()) {
            parMonde.merge(piece.nomMonde, 1, Integer::sum);
        }
        for (Map.Entry<String, Integer> e : parMonde.entrySet()) {
            t.envoyer(sender, "liste-monde-ligne", "monde", e.getKey(), "pieces", Integer.toString(e.getValue()));
        }
        int combien = plugin.reglages().liste().plusProches();
        if (!(sender instanceof Player p) || combien <= 0) {
            return;
        }
        Location l = p.getLocation();
        String monde = p.getWorld().getName();
        List<Piece> proches = new ArrayList<>();
        for (Piece piece : registre.pieces.values()) {
            if (piece.nomMonde.equals(monde)) {
                proches.add(piece);
            }
        }
        if (proches.isEmpty()) {
            return;
        }
        proches.sort(Comparator.comparingDouble(piece -> piece.distance2(l.getX(), l.getY(), l.getZ())));
        t.envoyer(sender, "liste-proches");
        for (Piece piece : proches.subList(0, Math.min(combien, proches.size()))) {
            String numero = Integer.toString(piece.id);
            String ligne = t.texte("chat.liste-ligne", "numero", numero,
                    "distance", Long.toString(Math.round(Math.sqrt(piece.distance2(l.getX(), l.getY(), l.getZ())))),
                    "x", Textes.coordonnee(piece.x), "y", Textes.coordonnee(piece.y), "z", Textes.coordonnee(piece.z));
            if (ligne.isEmpty()) {
                continue;
            }
            Component c = Textes.composant(ligne).clickEvent(ClickEvent.runCommand(t.texte("liste.clic", "numero", numero)));
            String survol = t.texte("liste.survol", "numero", numero);
            if (!survol.isEmpty()) {
                c = c.hoverEvent(HoverEvent.showText(Textes.composant(survol)));
            }
            p.sendMessage(c);
        }
    }

    // ------------------------------------------------------------------ theme, star

    /**
     * Sans rien : le thème en cours et ceux qui existent. Un nom : il habille les pièces. « aucun » : elles retrouvent leur
     * allure ; suivi d'un nom, seulement si c'est ce thème-là qui est en cours, pour qu'une fête qui se ferme n'éteigne pas
     * celle qui vient d'ouvrir.
     */
    private void theme(CommandSender sender, String[] args) {
        Textes t = plugin.textes();
        String actuel = plugin.memoire().theme;
        String tous = String.join(", ", plugin.reglages().themes().keySet());
        if (args.length < 2) {
            String cle = tous.isEmpty() ? "theme-vide" : actuel.isEmpty() ? "theme-liste" : "theme-etat";
            t.envoyer(sender, cle, "theme", actuel, "themes", tous);
            return;
        }
        if (args[1].equalsIgnoreCase(Reglages.SANS_THEME)) {
            if (args.length >= 3 && !args[2].equalsIgnoreCase(actuel)) {
                t.envoyer(sender, "theme-autre", "theme", args[2]);
                return;
            }
            if (!actuel.isEmpty()) {
                plugin.moteur().habiller("");
            }
            t.envoyer(sender, "theme-aucun");
            return;
        }
        Reglages.Theme theme = plugin.reglages().theme(args[1]);
        if (theme == null) {
            t.envoyer(sender, tous.isEmpty() ? "theme-vide" : "theme-inconnu", "theme", args[1], "themes", tous);
            return;
        }
        if (!theme.id().equals(actuel)) {
            plugin.moteur().habiller(theme.id());
        }
        t.envoyer(sender, "theme-actif", "theme", theme.id());
    }

    /** L'étoile du jour : sur quelle pièce, combien l'ont prise, un clic pour y aller. « next » la met sur une autre pièce. */
    private void etoile(CommandSender sender, String[] args) {
        Textes t = plugin.textes();
        if (args.length >= 2 && args[1].equalsIgnoreCase("next")) {
            plugin.moteur().placerEtoile(true);
        } else if (args.length >= 2) {
            t.envoyer(sender, "usage-star");
            return;
        }
        Piece place = plugin.moteur().placeEtoile();
        if (place == null) {
            t.envoyer(sender, "etoile-aucune");
            return;
        }
        String numero = Integer.toString(place.id);
        String texte = t.texte("chat.etoile-place", "numero", numero, "prises", Integer.toString(plugin.memoire().prises));
        if (!texte.isEmpty()) {
            Component c = Textes.composant(texte);
            sender.sendMessage(sender instanceof Player ? c.clickEvent(ClickEvent.runCommand(t.texte("liste.clic", "numero", numero)))
                    .hoverEvent(HoverEvent.showText(Textes.composant(t.texte("liste.survol", "numero", numero)))) : c);
        }
    }

    // ------------------------------------------------------------------ reset

    private void remettre(CommandSender sender, String[] args) {
        Textes textes = plugin.textes();
        if (args.length < 2) {
            textes.envoyer(sender, "usage-reset");
            return;
        }
        Player enLigne = Bukkit.getPlayerExact(args[1]);
        UUID uuid;
        String nom;
        if (enLigne != null) {
            uuid = enLigne.getUniqueId();
            nom = enLigne.getName();
        } else {
            OfflinePlayer connu = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (connu == null) {
                textes.envoyer(sender, "joueur-inconnu", "joueur", args[1]);
                return;
            }
            uuid = connu.getUniqueId();
            nom = connu.getName() == null ? args[1] : connu.getName();
        }
        plugin.moteur().oublier(uuid);
        textes.envoyer(sender, "reset-ok", "joueur", nom);
    }

    // ------------------------------------------------------------------ complétion

    private static List<String> permises(CommandSender sender) {
        List<String> out = new ArrayList<>();
        for (String s : SOUS_COMMANDES) {
            if (sender.hasPermission("shpieces.admin." + s)) {
                out.add(s);
            }
        }
        return out;
    }

    private static void filtrer(List<String> sortie, Iterable<String> choix, String debut) {
        String d = debut.toLowerCase(Locale.ROOT);
        for (String c : choix) {
            if (c.toLowerCase(Locale.ROOT).startsWith(d)) {
                sortie.add(c);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        List<String> out = new ArrayList<>();
        Moteur moteur = plugin.moteur();
        if (args.length == 1) {
            filtrer(out, permises(sender), args[0]);
            return out;
        }
        String brut = args[0].toLowerCase(Locale.ROOT);
        String sous = ALIAS.getOrDefault(brut, brut);
        if (!SOUS_COMMANDES.contains(sous) || !sender.hasPermission("shpieces.admin." + sous)) {
            return out;
        }
        if (sous.equals("theme") && args.length <= 3) {
            List<String> themes = new ArrayList<>(plugin.reglages().themes().keySet());
            if (args.length == 2) {
                themes.add(Reglages.SANS_THEME);
                filtrer(out, themes, args[1]);
            } else if (args[1].equalsIgnoreCase(Reglages.SANS_THEME)) {
                filtrer(out, themes, args[2]);
            }
            return out;
        }
        if (args.length != 2) {
            return out;
        }
        if (sous.equals("star")) {
            filtrer(out, List.of("next"), args[1]);
            return out;
        }
        if ((sous.equals("tp") || sous.equals("remove")) && moteur != null) {
            List<String> numeros = new ArrayList<>();
            try {
                // peut être lu hors du fil principal : une copie des numéros, et rien si elle change sous nos yeux
                for (Integer id : new ArrayList<>(moteur.registre().pieces.keySet())) {
                    numeros.add(Integer.toString(id));
                }
            } catch (java.util.ConcurrentModificationException e) {
                return out;
            }
            filtrer(out, numeros, args[1]);
        } else if (sous.equals("reset")) {
            List<String> noms = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                noms.add(p.getName());
            }
            filtrer(out, noms, args[1]);
        }
        return out;
    }
}
