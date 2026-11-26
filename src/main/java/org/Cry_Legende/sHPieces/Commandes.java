package org.Cry_Legende.sHPieces;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /shpieces : l'administration des parcours et des pièces. */
final class Commandes implements TabExecutor {

    private static final List<String> SOUS_COMMANDES = List.of("trail", "add", "remove", "show", "tp", "reset", "info", "reload");
    private static final List<String> TRAIL = List.of("create", "delete", "list");
    /** Distance maximale, en blocs, entre un admin et la pièce qu'il retire. */
    private static final double PORTEE_RETRAIT = 2.0;

    private final SHPieces plugin;

    Commandes(SHPieces plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Textes textes = plugin.textes();
        String sous = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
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
        // les parcours se lisent et se changent sur le fil principal : une commande envoyée d'ailleurs y est déposée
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
            case "trail" -> trail(sender, args);
            case "add" -> ajouter(sender, args);
            case "remove" -> retirer(sender);
            case "show" -> apercu(sender);
            case "tp" -> aller(sender, args);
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

    // ------------------------------------------------------------------ parcours

    private void trail(CommandSender sender, String[] args) {
        Textes textes = plugin.textes();
        Moteur moteur = plugin.moteur();
        Registre registre = moteur.registre();
        String action = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "create" -> {
                if (args.length < 4) {
                    textes.envoyer(sender, "usage-trail-create");
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                if (!Registre.IDENTIFIANT.matcher(id).matches()) {
                    textes.envoyer(sender, "parcours-identifiant", "id", args[2]);
                    return;
                }
                if (registre.parcours.containsKey(id)) {
                    textes.envoyer(sender, "parcours-existe", "id", id);
                    return;
                }
                Player p = joueur(sender);
                if (p == null) {
                    return;
                }
                String nom = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                String monde = p.getWorld().getName();
                moteur.creerParcours(id, nom, monde);
                plugin.enregistrer(sender);
                textes.envoyer(sender, "parcours-cree", "id", id, "nom", nom, "monde", monde);
            }
            case "delete" -> {
                if (args.length < 3) {
                    textes.envoyer(sender, "usage-trail-delete");
                    return;
                }
                Parcours p = registre.parcours.get(args[2].toLowerCase(Locale.ROOT));
                if (p == null) {
                    textes.envoyer(sender, "parcours-inconnu", "id", args[2]);
                    return;
                }
                int pieces = p.pieces.size();
                moteur.supprimerParcours(p);
                plugin.enregistrer(sender);
                textes.envoyer(sender, "parcours-supprime", "id", p.id, "nom", p.nom, "pieces", Integer.toString(pieces));
            }
            case "list" -> {
                textes.envoyer(sender, "parcours-liste-entete", "n", Integer.toString(registre.parcours.size()));
                for (Parcours p : registre.parcours.values()) {
                    textes.envoyer(sender, "parcours-liste-ligne", "id", p.id, "nom", p.nom, "monde", p.monde,
                            "pieces", Integer.toString(p.pieces.size()));
                }
            }
            default -> textes.envoyer(sender, "usage-trail");
        }
    }

    // ------------------------------------------------------------------ pièces

    private void ajouter(CommandSender sender, String[] args) {
        Textes textes = plugin.textes();
        if (args.length < 2) {
            textes.envoyer(sender, "usage-add");
            return;
        }
        Moteur moteur = plugin.moteur();
        Parcours parcours = moteur.registre().parcours.get(args[1].toLowerCase(Locale.ROOT));
        if (parcours == null) {
            textes.envoyer(sender, "parcours-inconnu", "id", args[1]);
            return;
        }
        Player p = joueur(sender);
        if (p == null) {
            return;
        }
        if (!p.getWorld().getName().equals(parcours.monde)) {
            textes.envoyer(sender, "piece-monde", "id", parcours.id, "monde", parcours.monde);
            return;
        }
        Location l = SHPieces.centre(p.getLocation());
        for (Piece existante : parcours.pieces) {
            if (Math.abs(existante.x - l.getX()) < 0.5 && Math.abs(existante.z - l.getZ()) < 0.5 && Math.abs(existante.y - l.getY()) < 1.0) {
                textes.envoyer(sender, "piece-existe", "numero", Integer.toString(existante.id), "id", parcours.id);
                return;
            }
        }
        Piece piece = moteur.ajouterPiece(parcours, l.getX(), l.getY(), l.getZ());
        plugin.enregistrer(sender);
        textes.envoyer(sender, "piece-ajoutee", "numero", Integer.toString(piece.id), "id", parcours.id,
                "total", Integer.toString(parcours.pieces.size()));
    }

    private void retirer(CommandSender sender) {
        Player p = joueur(sender);
        if (p == null) {
            return;
        }
        Textes textes = plugin.textes();
        Moteur moteur = plugin.moteur();
        Location l = p.getLocation();
        double hauteur = plugin.reglages().modele().hauteur();
        Piece proche = null;
        double meilleure = PORTEE_RETRAIT * PORTEE_RETRAIT;
        for (Parcours parcours : moteur.registre().parcours.values()) {
            if (!parcours.monde.equals(p.getWorld().getName())) {
                continue;
            }
            for (Piece piece : parcours.pieces) {
                // la distance à l'endroit enregistré ou à la pièce telle qu'on la voit, la plus courte
                double dx = piece.x - l.getX(), dz = piece.z - l.getZ();
                double dy = piece.y - l.getY(), dc = piece.y + hauteur - l.getY();
                double d = dx * dx + dz * dz + Math.min(dy * dy, dc * dc);
                if (d < meilleure) {
                    meilleure = d;
                    proche = piece;
                }
            }
        }
        if (proche == null) {
            textes.envoyer(sender, "piece-aucune", "distance", Textes.montant(PORTEE_RETRAIT));
            return;
        }
        Parcours parcours = proche.parcours;
        moteur.retirerPiece(proche);
        plugin.enregistrer(sender);
        textes.envoyer(sender, "piece-retiree", "numero", Integer.toString(proche.id), "id", parcours.id,
                "total", Integer.toString(parcours.pieces.size()));
    }

    private void apercu(CommandSender sender) {
        Player p = joueur(sender);
        if (p != null) {
            plugin.textes().envoyer(sender, plugin.moteur().basculerApercu(p) ? "apercu-actif" : "apercu-coupe");
        }
    }

    private void aller(CommandSender sender, String[] args) {
        Textes textes = plugin.textes();
        if (args.length < 2) {
            textes.envoyer(sender, "usage-tp");
            return;
        }
        Parcours parcours = plugin.moteur().registre().parcours.get(args[1].toLowerCase(Locale.ROOT));
        if (parcours == null) {
            textes.envoyer(sender, "parcours-inconnu", "id", args[1]);
            return;
        }
        Piece piece = null;
        if (args.length >= 3) {
            try {
                piece = parcours.piece(Integer.parseInt(args[2].replace("#", "")));
            } catch (NumberFormatException e) {
                textes.envoyer(sender, "usage-tp");
                return;
            }
            if (piece == null) {
                textes.envoyer(sender, "piece-inconnue", "id", parcours.id, "numero", args[2].replace("#", ""));
                return;
            }
        } else if (!parcours.pieces.isEmpty()) {
            piece = parcours.pieces.get(0);
        } else {
            textes.envoyer(sender, "parcours-vide", "id", parcours.id);
            return;
        }
        Player p = joueur(sender);
        if (p == null) {
            return;
        }
        org.bukkit.World monde = Bukkit.getWorld(parcours.monde);
        if (monde == null) {
            textes.envoyer(sender, "piece-monde", "id", parcours.id, "monde", parcours.monde);
            return;
        }
        Location l = p.getLocation();
        p.teleportAsync(new Location(monde, piece.x, piece.y, piece.z, l.getYaw(), l.getPitch()));
        textes.envoyer(sender, "tp-ok", "numero", Integer.toString(piece.id), "id", parcours.id);
    }

    private void remettre(CommandSender sender, String[] args) {
        Textes textes = plugin.textes();
        if (args.length < 2) {
            textes.envoyer(sender, "usage-reset");
            return;
        }
        Player en_ligne = Bukkit.getPlayerExact(args[1]);
        UUID uuid;
        String nom;
        if (en_ligne != null) {
            uuid = en_ligne.getUniqueId();
            nom = en_ligne.getName();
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
        String sous = args[0].toLowerCase(Locale.ROOT);
        if (!SOUS_COMMANDES.contains(sous) || !sender.hasPermission("shpieces.admin." + sous)) {
            return out;
        }
        if (sous.equals("trail")) {
            if (args.length == 2) {
                filtrer(out, TRAIL, args[1]);
            } else if (args.length == 3 && args[1].equalsIgnoreCase("delete") && moteur != null) {
                filtrer(out, new ArrayList<>(moteur.registre().parcours.keySet()), args[2]);
            }
        } else if ((sous.equals("add") || sous.equals("tp")) && args.length == 2 && moteur != null) {
            filtrer(out, new ArrayList<>(moteur.registre().parcours.keySet()), args[1]);
        } else if (sous.equals("tp") && args.length == 3 && moteur != null) {
            Parcours p = moteur.registre().parcours.get(args[1].toLowerCase(Locale.ROOT));
            if (p != null) {
                List<String> numeros = new ArrayList<>();
                for (Piece piece : p.pieces) {
                    numeros.add(Integer.toString(piece.id));
                }
                filtrer(out, numeros, args[2]);
            }
        } else if (sous.equals("reset") && args.length == 2) {
            List<String> noms = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                noms.add(p.getName());
            }
            filtrer(out, noms, args[1]);
        }
        return out;
    }
}
