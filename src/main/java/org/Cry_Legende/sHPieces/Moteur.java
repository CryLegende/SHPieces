package org.Cry_Legende.sHPieces;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import io.papermc.paper.event.player.PlayerClientLoadedWorldEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Level;

/**
 * Décide qui voit quelles pièces, ramasse, et fait tourner. Tout l'état vit sur le fil principal : les événements (qui
 * arrivent sur le fil de leur monde) ne font que déposer une tâche, exécutée au tick suivant. Une seule tâche tourne,
 * à chaque tick. Un joueur n'est regardé qu'un tick sur deux, ses displays ne sont recalculés que s'il a bougé d'un
 * bloc, et rien n'est alloué tant que rien ne change.
 */
final class Moteur implements Listener {

    /** Ticks avant qu'un display qui vient d'apparaître puisse être bougé : plus tôt, le jeu le fait sauter à sa pose. */
    static final int DELAI_MOUVEMENT = 4;
    /** Ticks entre l'apparition d'un display et l'envoi de son objet : le jeu du joueur a eu le temps de le poser. */
    static final int DELAI_OBJET = 2;
    /**
     * Numéros d'éditeur faits au plus par tick. Chacun coûte une centaine de microsecondes la première fois : un éditeur qui
     * découvre cent pièces les reçoit toutes tout de suite, et leurs numéros en quelques ticks, sans à-coup.
     */
    static final int NUMEROS_PAR_TICK = 10;

    private enum Genre {REVELER, GROSSIR, MONTER, FINIR}

    private record Tache(long echeance, Vue vue, Genre genre, long tick, Flottants.Entree texte) {
    }

    final SHPieces plugin;
    final Pont pont;
    private final NamespacedKey cleTotal, cleEmeraudes;
    /** Le tirage des pièces émeraude, sur le fil principal seulement. */
    private final SplittableRandom hasard = new SplittableRandom();
    private final ConcurrentLinkedQueue<Runnable> file = new ConcurrentLinkedQueue<>();
    private final List<Vue> liste = new ArrayList<>();
    private final Map<UUID, Vue> vues = new HashMap<>();
    /** Lisible depuis n'importe quel fil (PlaceholderAPI). */
    private final Map<UUID, Etat> etats = new ConcurrentHashMap<>();
    /** Les tâches différées, une file par délai : chacune est triée par construction. */
    private final ArrayDeque<Tache> objets = new ArrayDeque<>(), mouvements = new ArrayDeque<>(), fins = new ArrayDeque<>();
    private final Location tampon = new Location(null, 0, 0, 0);
    /** Direction à plat du joueur au ramassage, réutilisée d'un ramassage à l'autre. */
    private final double[] direction = new double[2];

    private volatile Carte carte = Carte.VIDE;
    private Registre registre = new Registre();
    private Atelier atelier;
    private Fabrique fabrique;
    private Pas pas;
    private Flottants flottants;
    private long tick;
    /** Change à chaque pièce posée, retirée ou relue : les éditeurs revoient alors la place qu'ils visent. */
    private long version;
    private int numerosCeTick;
    private int tours;
    private int erreurs;
    private int[] ids = new int[64];
    /** Temps passé par le plugin sur le fil principal, sur la dernière minute glissante : douze tranches de cent ticks. */
    private static final int TRANCHES = 12, TICKS_TRANCHE = 100;
    private final long[] nanos = new long[TRANCHES], pires = new long[TRANCHES], ticks = new long[TRANCHES];
    /** Les mêmes, pour les seuls ticks où un pas de rotation part vers tous les joueurs. */
    private final long[] nanosPas = new long[TRANCHES], piresPas = new long[TRANCHES], ticksPas = new long[TRANCHES];
    private int tranche;

    Moteur(SHPieces plugin, Pont pont) {
        this.plugin = plugin;
        this.pont = pont;
        this.cleTotal = new NamespacedKey(plugin, "total");
        this.cleEmeraudes = new NamespacedKey(plugin, "emeraudes");
    }

    void atelier(Atelier atelier) {
        this.atelier = atelier;
    }

    long tick() {
        return tick;
    }

    long version() {
        return version;
    }

    Carte carte() {
        return carte;
    }

    Registre registre() {
        return registre;
    }

    Fabrique fabrique() {
        return fabrique;
    }

    Etat etat(UUID uuid) {
        return etats.get(uuid);
    }

    int suivis() {
        return etats.size();
    }

    int connectes() {
        return liste.size();
    }

    /** Depuis n'importe quel fil : à faire au prochain tick, sur le fil principal. */
    void plusTard(Runnable r) {
        file.add(r);
    }

    /** Tout de suite si on est sur le fil principal, au prochain tick sinon. */
    void surFilPrincipal(Runnable r) {
        if (Bukkit.isPrimaryThread()) {
            r.run();
        } else {
            file.add(r);
        }
    }

    /** Fait tourner le plugin : à appeler une fois, avant le premier tick, avec ce que pieces.yml et config.yml décrivent. */
    void demarrer(Registre r) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            arrivee(p);
        }
        appliquer(r);
    }

    // ------------------------------------------------------------------ tick

    void avancer() {
        long debut = System.nanoTime(), t;
        tick++;
        numerosCeTick = 0;
        long maintenant = debut / 1_000_000L;
        Runnable r;
        while ((r = file.poll()) != null) {
            executer(r);
        }
        taches();
        Reglages reg = plugin.reglages();
        boolean front = pas.frontiere(tick);
        int depart = front ? pas.depart(tick) : 0;
        int periode = reg.prise().periode();
        for (int i = 0; i < liste.size(); i++) {
            Vue v = liste.get(i);
            try {
                joueur(v, reg, maintenant, periode, front, depart);
            } catch (Throwable e) {
                signaler(e);
            }
        }
        atelier.avancer(tick);
        t = System.nanoTime() - debut;
        nanos[tranche] += t;
        if (t > pires[tranche]) {
            pires[tranche] = t;
        }
        if (front) {
            nanosPas[tranche] += t;
            ticksPas[tranche]++;
            if (t > piresPas[tranche]) {
                piresPas[tranche] = t;
            }
        }
        if (++ticks[tranche] == TICKS_TRANCHE) {
            tranche = (tranche + 1) % TRANCHES;
            nanos[tranche] = 0;
            pires[tranche] = 0;
            ticks[tranche] = 0;
            nanosPas[tranche] = 0;
            piresPas[tranche] = 0;
            ticksPas[tranche] = 0;
        }
        if (tick % 1200 == 0) {
            purger(maintenant);
        }
    }

    private void joueur(Vue v, Reglages reg, long maintenant, int periode, boolean front, int depart) {
        Player p = v.joueur;
        Etat etat = v.etat;
        if (etat.prochainRetour() <= maintenant) {
            retours(v, reg, maintenant);
        }
        if ((tick + v.tour) % periode == 0) {
            Location l = p.getLocation(tampon);
            World w = l.getWorld();
            if (w != null) {
                if (v.aRevoir || tick >= v.prochain || !w.getUID().equals(v.monde) || distance2(l, v) >= 1.0) {
                    actualiser(v, l, reg);
                }
                if (v.nombre > 0 && v.editeur == null) {
                    ramasser(v, l, reg, maintenant);
                } else {
                    v.dValide = false;
                }
            }
        }
        if (front && v.nombre > 0) {
            avancerPas(v, depart);
        }
    }

    private static double distance2(Location l, Vue v) {
        double dx = l.getX() - v.px, dy = l.getY() - v.py, dz = l.getZ() - v.pz;
        return dx * dx + dy * dy + dz * dz;
    }

    private void taches() {
        Tache t;
        while ((t = objets.peekFirst()) != null && t.echeance <= tick) {
            objets.pollFirst();
            Tache tache = t;
            executer(() -> reveler(tache.vue, tache.tick));
        }
        while ((t = mouvements.peekFirst()) != null && t.echeance <= tick) {
            mouvements.pollFirst();
            Tache tache = t;
            executer(() -> {
                if (tache.genre == Genre.GROSSIR) {
                    grossir(tache.vue, tache.tick);
                } else if (tache.texte.monte != null && tache.vue.joueur.isOnline()) {
                    envoyer(tache.vue, tache.texte.monte);
                }
            });
        }
        while ((t = fins.peekFirst()) != null && t.echeance <= tick) {
            fins.pollFirst();
            Tache tache = t;
            executer(() -> finir(tache));
        }
    }

    private void finir(Tache tache) {
        if (tache.vue.joueur.isOnline()) {
            envoyer(tache.vue, tache.texte.fin);
        }
    }

    private void executer(Runnable r) {
        try {
            r.run();
        } catch (Throwable e) {
            signaler(e);
        }
    }

    /** Une erreur d'affichage ne doit jamais gêner le jeu : elle est comptée, les dix premières avec leur détail. */
    void signaler(Throwable e) {
        if (erreurs++ < 10) {
            plugin.getLogger().log(Level.WARNING, "Erreur d'affichage", e);
        }
    }

    int erreurs() {
        return erreurs;
    }

    // ------------------------------------------------------------------ joueurs

    private void arrivee(Player p) {
        UUID id = p.getUniqueId();
        Etat etat = etats.computeIfAbsent(id, Etat::new);
        etat.departMs = 0;
        if (!etat.charge) {
            charger(p, etat);
        }
        Vue v = new Vue(p, etat, tours++);
        v.prochain = tick + (v.tour % 10);
        v.pret = tick + plugin.reglages().modele().reprise();
        Vue ancienne = vues.put(id, v);
        if (ancienne != null) {
            atelier.depart(ancienne);
            detacher(ancienne, false);
            liste.remove(ancienne);
        }
        liste.add(v);
    }

    /**
     * Relit le total et les émeraudes gardés dans les données du joueur. Les meilleurs temps des parcours de SHPieces 1
     * n'ont plus de sens : ils sont effacés.
     */
    private void charger(Player p, Etat etat) {
        PersistentDataContainer pdc = p.getPersistentDataContainer();
        Integer total = pdc.get(cleTotal, PersistentDataType.INTEGER);
        etat.total = total == null ? 0 : total;
        Integer emeraudes = pdc.get(cleEmeraudes, PersistentDataType.INTEGER);
        etat.emeraudes = emeraudes == null ? 0 : emeraudes;
        List<NamespacedKey> anciennes = null;
        for (NamespacedKey k : pdc.getKeys()) {
            if (k.getNamespace().equals(cleTotal.getNamespace()) && k.getKey().startsWith("record.")) {
                if (anciennes == null) {
                    anciennes = new ArrayList<>();
                }
                anciennes.add(k);
            }
        }
        if (anciennes != null) {
            anciennes.forEach(pdc::remove);
        }
        etat.charge = true;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plusTard(() -> {
            if (p.isOnline()) {
                arrivee(p);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Player p = e.getPlayer();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null && v.joueur == p) {
                vues.remove(id);
                liste.remove(v);
                atelier.depart(v);
                detacher(v, false);
                v.etat.departMs = System.nanoTime() / 1_000_000L;
            }
        });
    }

    /**
     * Le client oublie toutes ses entités en changeant de monde : on les lui retire quand même, puis on repart de zéro, sans
     * rien envoyer avant qu'il ait fini de charger.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null) {
                detacher(v, true);
                douter(v, plugin.reglages().modele().reprise());
            }
        });
    }

    /**
     * Une téléportation ne compte pas comme un trajet : les pièces entre les deux points ne sont pas ramassées. Tout ce que le
     * joueur a reçu avant devient douteux et lui est renvoyé au prochain passage.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null) {
                douter(v, 0);
            }
        });
    }

    /** Mort : le jeu du joueur recharge, ce qu'il avait reçu est douteux et rien ne part avant qu'il ait fini. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null) {
                douter(v, plugin.reglages().modele().reprise());
            }
        });
    }

    /**
     * Le jeu du joueur dit qu'il a fini de charger : les pièces partent maintenant, et ce qui est parti pendant qu'il chargeait
     * encore (l'attente de reprise s'était écoulée) est renvoyé.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChargement(PlayerClientLoadedWorldEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null) {
                v.doute = tick;
                v.pret = tick;
                v.aRevoir = true;
                if (v.editeur != null) {
                    v.editeur.douteux = true;
                }
            }
        });
    }

    /** Ce que le joueur a reçu jusqu'ici a pu se perdre : rien ne part pendant « attente » ticks, puis tout est renvoyé. */
    private void douter(Vue v, int attente) {
        v.doute = tick;
        v.pret = Math.max(v.pret, tick + attente);
        v.aRevoir = true;
        v.dValide = false;
        if (v.editeur != null) {
            v.editeur.douteux = true;
        }
    }

    /** Un monde qui se charge ou se décharge refait les pièces, s'il en a ; les autres mondes ne concernent pas le plugin. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onMondeCharge(WorldLoadEvent e) {
        String nom = e.getWorld().getName();
        plusTard(() -> {
            if (registre.pieces.values().stream().anyMatch(p -> p.nomMonde.equals(nom))) {
                refaire();
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMondeDecharge(WorldUnloadEvent e) {
        String nom = e.getWorld().getName();
        plusTard(() -> {
            if (registre.pieces.values().stream().anyMatch(p -> p.nomMonde.equals(nom))) {
                refaire();
            }
        });
    }

    Vue vue(Player p) {
        return vues.get(p.getUniqueId());
    }

    // ------------------------------------------------------------------ envoi

    void envoyer(Vue v, Object paquet) {
        if (v.connexion == null) {
            v.connexion = pont.connexion(v.joueur);
            if (v.connexion == null) {
                return;
            }
        }
        pont.envoyer(v.connexion, paquet);
    }

    void envoyerLot(Vue v, List<Object> lot) {
        if (lot != null && !lot.isEmpty()) {
            envoyer(v, pont.lot(lot));
        }
    }

    /** Le joueur ne voit plus rien ; « paquets » : lui envoyer les retraits (inutile s'il est parti). */
    private void detacher(Vue v, boolean paquets) {
        if (v.nombre > 0 && paquets) {
            envoyer(v, retrait(v, 0, v.nombre));
        }
        v.vider();
        v.monde = null;
        v.carte = null;
        v.aRevoir = true;
        v.dValide = false;
    }

    /** Un paquet qui retire les pièces de rang « de » à « a » (exclu) de la liste du joueur, avec leur numéro s'il en voit. */
    private Object retrait(Vue v, int de, int a) {
        int n = 0;
        for (int i = de; i < a; i++) {
            Piece p = v.liste[i];
            if (p.parties == null) {
                continue;
            }
            for (Partie pt : p.parties) {
                n = noter(n, pt.id);
            }
            if (v.editeur != null && p.etiquette != null) {
                n = noter(n, p.etiquette.id);
            }
        }
        return pont.retrait(java.util.Arrays.copyOf(ids, n));
    }

    private int noter(int n, int id) {
        if (n == ids.length) {
            ids = java.util.Arrays.copyOf(ids, n * 2);
        }
        ids[n] = id;
        return n + 1;
    }

    // ------------------------------------------------------------------ ce que voit un joueur

    /**
     * Remet à jour les pièces d'un joueur : celles qu'il perd de vue, celles qui arrivent à portée. Un éditeur voit toutes
     * les pièces, même celles qu'il a ramassées, jusqu'à la distance d'édition.
     */
    private void actualiser(Vue v, Location l, Reglages reg) {
        World w = l.getWorld();
        UUID uid = w.getUID();
        v.aRevoir = false;
        v.px = l.getX();
        v.py = l.getY();
        v.pz = l.getZ();
        v.prochain = tick + reg.modele().periode();
        if (!uid.equals(v.monde)) {
            detacher(v, true);
            v.monde = uid;
            v.aRevoir = false;
        }
        v.carte = carte.mondes.get(uid);
        Carte.CarteMonde cm = v.carte;
        if (tick < v.pret) {
            // son jeu charge encore : on ne lui envoie rien, on repasse dès qu'il est prêt
            v.prochain = v.pret;
            return;
        }
        v.droit = v.joueur.hasPermission("shpieces.ramasser") && (reg.modele().bedrock() || !v.bedrock);
        boolean edition = v.editeur != null;
        double portee = edition ? reg.edition().distance() : reg.modele().distance(), limite = portee + reg.modele().marge();
        double hauteur = reg.modele().hauteur();
        boolean autorise = (edition || v.droit) && cm != null;
        Etat etat = v.etat;

        // celles qu'il ne voit plus
        int n = 0;
        for (int i = v.nombre - 1; i >= 0; i--) {
            Piece p = v.liste[i];
            boolean garder = autorise && p.vivante && p.monde == w && p.parties != null && (edition || !etat.collectees.get(p.id))
                    && distance2(p, hauteur, v) <= limite * limite;
            if (!garder) {
                if (p.parties != null) {
                    for (Partie pt : p.parties) {
                        n = noter(n, pt.id);
                    }
                    if (edition && p.etiquette != null) {
                        n = noter(n, p.etiquette.id);
                    }
                }
                v.retirer(i);
            }
        }
        if (n > 0) {
            envoyer(v, pont.retrait(java.util.Arrays.copyOf(ids, n)));
        }

        if (!autorise) {
            return;
        }
        List<Object> lot = null;
        boolean objets = false;
        int pose = pas.actif() ? pas.apparition(tick, DELAI_MOUVEMENT) : 0;
        // celles qu'il a reçues avant un doute : une pièce renvoyée sous le même numéro remplace l'ancienne chez lui
        if (v.doute > 0) {
            for (int i = 0; i < v.nombre; i++) {
                if (v.apparu[i] < v.doute) {
                    if (lot == null) {
                        lot = new ArrayList<>(16);
                    }
                    objets |= emettre(v, v.liste[i], lot, false, pose);
                    v.apparu[i] = tick;
                    v.grandit[i] = false;
                }
            }
            v.doute = 0;
        }
        // un éditeur : les numéros qui n'avaient pas pu partir
        if (edition && !v.sansNumero.isEmpty()) {
            for (int i = 0; i < v.nombre; i++) {
                if (v.sansNumero.get(v.liste[i].id)) {
                    if (lot == null) {
                        lot = new ArrayList<>(16);
                    }
                    numero(v, v.liste[i], lot);
                }
            }
        }
        // celles qui arrivent à portée
        Grille g = cm.large;
        int minX = g.cellule(v.px - portee), maxX = g.cellule(v.px + portee);
        int minZ = g.cellule(v.pz - portee), maxZ = g.cellule(v.pz + portee);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                for (int i = g.premier(cx, cz); i >= 0; i = g.suivant(i)) {
                    Piece p = cm.pieces[i];
                    if (!p.vivante || v.vus.get(p.id) || (!edition && etat.collectees.get(p.id)) || distance2(p, hauteur, v) > portee * portee) {
                        continue;
                    }
                    if (!v.joueur.isChunkSent(Chunk.getChunkKey((int) Math.floor(p.x) >> 4, (int) Math.floor(p.z) >> 4))) {
                        // le décor arrive avant ce qui est posé dessus
                        v.prochain = Math.min(v.prochain, tick + 10);
                        continue;
                    }
                    if (lot == null) {
                        lot = new ArrayList<>(16);
                    }
                    objets |= ajouter(v, p, lot, false, pose);
                }
            }
        }
        if (lot != null) {
            envoyerLot(v, lot);
            programmer(v, objets, false);
        }
    }

    /** Ajoute la pièce à la vue du joueur et ses paquets d'apparition à « lot » ; vrai si elle a un objet à envoyer après. */
    private boolean ajouter(Vue v, Piece p, List<Object> lot, boolean grossit, int pose) {
        v.ajouter(p, tick, grossit && p.parties[0].croissance != null);
        return emettre(v, p, lot, grossit, pose);
    }

    /** Les paquets d'apparition d'une pièce, sans toucher à la liste du joueur ; vrai si elle a un objet à envoyer après. */
    private boolean emettre(Vue v, Piece p, List<Object> lot, boolean grossit, int pose) {
        // émeraude ou non, c'est décidé avant que rien ne parte : son objet, deux ticks plus tard, est déjà le bon
        boolean emeraude = emeraude(v, p);
        boolean objet = false;
        for (Partie pt : p.parties) {
            lot.add(pt.ajout(pose));
            Object d = grossit ? pt.donneesPetites : pt.donnees;
            if (d != null) {
                lot.add(d);
            }
            objet |= pt.objet(emeraude) != null;
        }
        if (v.editeur != null) {
            numero(v, p, lot);
        }
        return objet;
    }

    /** Le numéro de la pièce, pour un éditeur ; s'il n'a pas pu être fait à ce tick, il partira à un prochain passage. */
    private void numero(Vue v, Piece p, List<Object> lot) {
        Etiquette e = etiquette(p);
        if (e != null) {
            lot.add(e.ajout);
            lot.add(e.donnees);
            v.sansNumero.clear(p.id);
        } else if (p.monde != null) {
            v.sansNumero.set(p.id);
            v.prochain = Math.min(v.prochain, tick + 1);
        }
    }

    private Etiquette etiquette(Piece p) {
        if (p.etiquette == null && p.monde != null && numerosCeTick < NUMEROS_PAR_TICK) {
            numerosCeTick++;
            p.etiquette = fabrique.etiquette(p, p.monde, plugin.textes());
        }
        return p.etiquette;
    }

    /** Ce qui suit l'apparition : l'objet des displays deux ticks plus tard, la croissance quatre. */
    private void programmer(Vue v, boolean objets, boolean grossit) {
        if (objets) {
            this.objets.add(new Tache(tick + DELAI_OBJET, v, Genre.REVELER, tick, null));
        }
        if (grossit) {
            mouvements.add(new Tache(tick + DELAI_MOUVEMENT, v, Genre.GROSSIR, tick, null));
        }
    }

    private static double distance2(Piece p, double hauteur, Vue v) {
        double dx = p.x - v.px, dy = p.y + hauteur - v.py, dz = p.z - v.pz;
        return dx * dx + dy * dy + dz * dz;
    }

    /** Envoie leur objet, d'or ou d'émeraude, aux pièces que ce joueur a vues apparaître à ce tick, s'il les voit encore. */
    private void reveler(Vue v, long spawn) {
        if (!v.joueur.isOnline()) {
            return;
        }
        List<Object> lot = null;
        for (int i = 0; i < v.nombre; i++) {
            if (v.apparu[i] == spawn) {
                Piece p = v.liste[i];
                boolean emeraude = emeraude(v, p);
                for (Partie pt : p.parties) {
                    Object o = pt.objet(emeraude);
                    if (o != null) {
                        if (lot == null) {
                            lot = new ArrayList<>(8);
                        }
                        lot.add(o);
                    }
                }
            }
        }
        envoyerLot(v, lot);
    }

    /**
     * La pièce est-elle en émeraude pour ce joueur ? Tirée la première fois qu'on le demande, gardée jusqu'à ce qu'il la
     * ramasse ({@link Etat#emeraude}). Un éditeur la voit toujours en or, et rien n'est tiré quand emeraude.chance vaut 0.
     */
    private boolean emeraude(Vue v, Piece p) {
        return v.editeur == null && v.etat.emeraude(p.id, plugin.reglages().emeraude().chance() / 100.0, hasard);
    }

    /** Les pièces apparues à ce tick par réapparition prennent leur taille, en glissant. */
    private void grossir(Vue v, long spawn) {
        if (!v.joueur.isOnline()) {
            return;
        }
        List<Object> lot = null;
        for (int i = 0; i < v.nombre; i++) {
            if (v.apparu[i] == spawn && v.grandit[i]) {
                for (Partie pt : v.liste[i].parties) {
                    if (pt.croissance != null) {
                        if (lot == null) {
                            lot = new ArrayList<>(8);
                        }
                        lot.add(pt.croissance);
                    }
                }
            }
        }
        envoyerLot(v, lot);
    }

    /** Un pas de rotation, à toutes les pièces que le joueur voit depuis assez longtemps pour qu'on les bouge. */
    private void avancerPas(Vue v, int depart) {
        List<Object> lot = null;
        for (int i = 0; i < v.nombre; i++) {
            if (v.apparu[i] + DELAI_MOUVEMENT > tick) {
                continue;
            }
            for (Partie pt : v.liste[i].parties) {
                if (lot == null) {
                    lot = new ArrayList<>(v.nombre * 2);
                }
                lot.add(pt.mouvement(depart));
            }
        }
        envoyerLot(v, lot);
    }

    /** Des pièces reviennent à ce joueur : celles qui sont à portée apparaissent en grossissant. */
    private void retours(Vue v, Reglages reg, long maintenant) {
        Etat etat = v.etat;
        int n = etat.retours(maintenant);
        if (n == 0 || !v.joueur.isOnline() || v.carte == null || !v.droit || tick < v.pret) {
            return;
        }
        Location l = v.joueur.getLocation(tampon);
        if (l.getWorld() == null || !l.getWorld().getUID().equals(v.monde)) {
            return;
        }
        double portee = reg.modele().distance(), hauteur = reg.modele().hauteur();
        List<Object> lot = null;
        boolean objets = false;
        int pose = pas.actif() ? pas.apparition(tick, DELAI_MOUVEMENT) : 0;
        for (int i = 0; i < n; i++) {
            Piece p = carte.parNumero.get(etat.revenues[i]);
            if (p == null || !p.vivante || p.monde != l.getWorld() || p.parties == null || v.vus.get(p.id)
                    || distance2(p, hauteur, v) > portee * portee) {
                continue;
            }
            if (lot == null) {
                lot = new ArrayList<>(8);
            }
            objets |= ajouter(v, p, lot, true, pose);
        }
        if (lot != null) {
            envoyerLot(v, lot);
            programmer(v, objets, true);
        }
    }

    // ------------------------------------------------------------------ ramassage

    /**
     * Cherche les pièces que le joueur touche : celles dont le centre est à moins de « rayon » du trajet fait depuis le
     * dernier contrôle, à une hauteur que son corps atteint. Le trajet compte pour qu'un joueur rapide ne passe pas au
     * travers ; il est ignoré après une téléportation ou un trop grand écart.
     */
    private void ramasser(Vue v, Location l, Reglages reg, long maintenant) {
        Carte.CarteMonde cm = v.carte;
        if (cm == null || !v.droit) {
            v.dValide = false;
            return;
        }
        double x1 = l.getX(), y1 = l.getY(), z1 = l.getZ();
        double x0 = x1, y0 = y1, z0 = z1;
        Reglages.Prise prise = reg.prise();
        if (v.dValide) {
            double ex = x1 - v.dx, ey = y1 - v.dy, ez = z1 - v.dz;
            if (ex * ex + ey * ey + ez * ez <= prise.distanceMax() * prise.distanceMax()) {
                x0 = v.dx;
                y0 = v.dy;
                z0 = v.dz;
            }
        }
        v.dx = x1;
        v.dy = y1;
        v.dz = z1;
        v.dValide = true;
        double r = prise.rayon();
        Grille g = cm.fine;
        int minX = g.cellule(Math.min(x0, x1) - r), maxX = g.cellule(Math.max(x0, x1) + r);
        int minZ = g.cellule(Math.min(z0, z1) - r), maxZ = g.cellule(Math.max(z0, z1) + r);
        double bas = Math.min(y0, y1) - prise.enDessous(), haut = Math.max(y0, y1) + prise.auDessus();
        double hauteur = reg.modele().hauteur();
        double sx = x1 - x0, sz = z1 - z0, longueur2 = sx * sx + sz * sz;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                for (int i = g.premier(cx, cz); i >= 0; i = g.suivant(i)) {
                    Piece p = cm.pieces[i];
                    if (!v.vus.get(p.id)) {
                        continue;
                    }
                    double t = longueur2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - x0) * sx + (p.z - z0) * sz) / longueur2));
                    double ex = x0 + t * sx - p.x, ez = z0 + t * sz - p.z;
                    if (ex * ex + ez * ez > r * r) {
                        continue;
                    }
                    double centre = p.y + hauteur;
                    if (centre < bas || centre > haut) {
                        continue;
                    }
                    if (peutRamasser(v.joueur)) {
                        ramasserPiece(v, p, reg, maintenant, l, sx, sz);
                    }
                }
            }
        }
    }

    /**
     * Distance, à partir du joueur et dans la direction donnée, du premier bloc qui arrête le regard ; « max » si rien ne
     * l'arrête sur cette longueur. Les blocs que l'on traverse (herbe, fleurs) ne comptent pas.
     */
    private double libre(Location l, double hauteur, double dx, double dz, double max) {
        try {
            Location depart = new Location(l.getWorld(), l.getX(), hauteur, l.getZ());
            org.bukkit.util.RayTraceResult r = l.getWorld().rayTraceBlocks(depart, new org.bukkit.util.Vector(dx, 0, dz), max,
                    org.bukkit.FluidCollisionMode.NEVER, true);
            return r == null ? max + Devant.MARGE : r.getHitPosition().distance(depart.toVector());
        } catch (RuntimeException e) {
            // un monde qu'on ne sait pas lire à cet instant : le texte part à la distance voulue
            return max + Devant.MARGE;
        }
    }

    /** Ni en spectateur, ni invisible : un staff qui se promène ne vide pas les chemins. */
    private static boolean peutRamasser(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR && !p.isDead() && !invisible(p);
    }

    /** Les plugins de vanish posent la métadonnée « vanished » ; certains la laissent à false quand le joueur reparaît. */
    private static boolean invisible(Player p) {
        if (!p.hasMetadata("vanished")) {
            return false;
        }
        for (MetadataValue m : p.getMetadata("vanished")) {
            if (m.asBoolean()) {
                return true;
            }
        }
        return false;
    }

    /** « l » : où est le joueur ; « mx », « mz » : son déplacement à plat depuis le contrôle précédent. */
    private void ramasserPiece(Vue v, Piece p, Reglages reg, long maintenant, Location l, double mx, double mz) {
        Player joueur = v.joueur;
        Etat etat = v.etat;
        Textes textes = plugin.textes();
        // ce qu'il voit, tiré avant que la pièce lui soit montrée ; ramassée, elle l'oublie (Etat.ajouter)
        boolean emeraude = emeraude(v, p);
        Reglages.Emeraude em = reg.emeraude();

        int i = v.index(p);
        if (i >= 0) {
            int n = 0;
            for (Partie pt : p.parties) {
                n = noter(n, pt.id);
            }
            v.retirer(i);
            envoyer(v, pont.retrait(java.util.Arrays.copyOf(ids, n)));
        }
        etat.ajouter(p.id, maintenant + reg.reapparition() * 1000L);

        int rang = Serie.rang(etat.rang, etat.dernierMs, maintenant, Math.round(reg.suite().delai() * 1000));
        etat.rang = rang;
        etat.dernierMs = maintenant;
        etat.total++;
        PersistentDataContainer pdc = joueur.getPersistentDataContainer();
        pdc.set(cleTotal, PersistentDataType.INTEGER, etat.total);
        if (emeraude) {
            etat.emeraudes++;
            pdc.set(cleEmeraudes, PersistentDataType.INTEGER, etat.emeraudes);
        }

        // une pièce émeraude a son son, qui monte de même dans une série ; sans nom, c'est celui des pièces d'or
        Reglages.Son son = emeraude && !em.son().nom().isEmpty() ? em.son() : reg.son();
        jouer(joueur, son, Serie.hauteur(son.hauteur(), reg.suite().demiTons(), rang));

        double cx = p.x, cy = p.y + reg.modele().hauteur(), cz = p.z;
        Reglages.Particule part = emeraude ? em.particule() : reg.retour().particule();
        Reglages.Texte style = reg.retour().texte();
        // le texte et les particules naissent devant le joueur, dans le sens où il va, s'il le demande ; sinon sur la pièce
        double tx = cx, ty = cy + style.hauteur(), tz = cz, qx = cx, qz = cz;
        if (style.devant() > 0 || part.devant() > 0) {
            Devant.direction(mx, mz, l.getYaw(), direction);
            double depart = l.getY() + style.hauteur();
            double libre = libre(l, depart, direction[0], direction[1], Math.max(style.devant(), part.devant()));
            if (style.devant() > 0) {
                double d = Devant.distance(style.devant(), libre);
                tx = l.getX() + direction[0] * d;
                tz = l.getZ() + direction[1] * d;
                ty = depart;
            }
            if (part.devant() > 0) {
                double d = Devant.distance(part.devant(), libre);
                qx = l.getX() + direction[0] * d;
                qz = l.getZ() + direction[1] * d;
            }
        }
        if (part.nombre() > 0) {
            joueur.spawnParticle(part.type(), qx, cy, qz, part.nombre(), part.etalement(), part.etalement(), part.etalement(), part.vitesse());
        }
        double gain = emeraude ? em.argent(reg.gain().argent()) : reg.gain().argent();
        String argent = Textes.montant(gain), serie = Integer.toString(rang + 1);
        String flottant;
        if (emeraude) {
            flottant = rang > 0 ? textes.texte("flottant.texte-serie-emeraude", "argent", argent, "serie", serie)
                    : textes.texte("flottant.texte-emeraude", "argent", argent, "serie", serie);
        } else {
            flottant = rang > 0 ? textes.texte("flottant.texte-serie", "argent", argent, "serie", serie)
                    : textes.texte("flottant.texte", "argent", argent, "serie", serie);
        }
        Reglages.Palier palier = reg.palier();
        boolean auPalier = Reglages.Palier.atteint(etat.total, palier.tousLes());
        if (auPalier) {
            // la pièce qui atteint le palier dit aussi ce qu'il rapporte, sur une ligne de plus sous le gain
            String ligne = textes.texte("flottant.palier", "argent", argent, "serie", serie, "total", Integer.toString(etat.total));
            if (!ligne.isEmpty()) {
                ligne = plugin.placeholders(joueur, ligne);
                flottant = flottant.isEmpty() ? ligne : flottant + "\n" + ligne;
            }
        }
        if (flottants != null && !flottant.isEmpty()) {
            List<Object> lot = new ArrayList<>(2);
            // le jeu pose le texte sur sa base et le fait grandir vers le haut : la ligne de plus prend la place du gain, qui
            // monte d'une ligne. Le bas du texte reste où il est : il passe au-dessus de la caméra d'un joueur qui le rattrape.
            Flottants.Entree e = flottants.prendre(flottant, tx, ty, tz, lot);
            envoyerLot(v, lot);
            mouvements.add(new Tache(tick + DELAI_MOUVEMENT, v, Genre.MONTER, tick, e));
            fins.add(new Tache(tick + style.duree(), v, Genre.FINIR, tick, e));
        }
        if (reg.retour().barre()) {
            String barre = emeraude ? textes.texte("barre.texte-emeraude", "argent", argent, "serie", serie)
                    : textes.texte("barre.texte", "argent", argent, "serie", serie);
            if (!barre.isEmpty()) {
                joueur.sendActionBar(Textes.composant(barre));
            }
        }
        if (emeraude) {
            textes.envoyer(joueur, "piece-emeraude", "argent", argent, "serie", serie);
        } else {
            textes.envoyer(joueur, "piece", "argent", argent, "serie", serie);
        }

        plugin.payer(joueur, gain);
        for (String c : reg.gain().commandes()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c.replace("%player%", joueur.getName()));
        }
        if (emeraude) {
            for (String c : em.commandes()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c.replace("%player%", joueur.getName()));
            }
        }
        if (auPalier) {
            for (String c : palier.commandes()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c.replace("%player%", joueur.getName()));
            }
        }
    }

    private static void jouer(Player joueur, Reglages.Son son, float hauteur) {
        if (!son.nom().isEmpty()) {
            joueur.playSound(Sound.sound(Key.key(son.nom()), Sound.Source.PLAYER, son.volume(), hauteur), Sound.Emitter.self());
        }
    }

    // ------------------------------------------------------------------ pièces

    /**
     * Prend en compte de nouvelles pièces : tout ce que les joueurs voyaient est retiré de chez eux, les displays sont
     * refaits d'après la configuration, et chacun repart de zéro. À appeler sur le fil principal.
     */
    void appliquer(Registre nouveau) {
        for (Vue v : liste) {
            detacher(v, true);
        }
        for (Piece p : registre.pieces.values()) {
            p.vivante = false;
        }
        // un numéro déjà donné pendant que le serveur tourne ne l'est jamais une deuxième fois, même si le fichier recule
        nouveau.prochain = Math.max(nouveau.prochain, registre.prochain);
        registre = nouveau;
        refaire();
    }

    /** Refait les displays et les grilles, sans toucher aux pièces : après un changement de réglages ou de mondes. */
    void refaire() {
        Reglages reg = plugin.reglages();
        for (Vue v : liste) {
            detacher(v, true);
        }
        fabrique = new Fabrique(pont, reg);
        pas = fabrique.pas();
        World premier = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        flottants = premier == null ? null : new Flottants(pont, premier, reg.retour().texte(), DELAI_MOUVEMENT, reg.modele());
        for (Piece p : registre.pieces.values()) {
            construire(p);
        }
        carte = Carte.construire(registre);
        for (Etat e : etats.values()) {
            e.reconcilier(carte);
        }
        version++;
        if (atelier != null) {
            atelier.refaire();
        }
    }

    private void construire(Piece p) {
        World monde = Bukkit.getWorld(p.nomMonde);
        p.monde = monde;
        p.etiquette = null;
        p.parties = monde == null ? null : fabrique.construire(p, monde);
    }

    /** Range les pièces après en avoir posé ou retiré une ; les joueurs gardent ce qu'ils voient. */
    private void reconstruire() {
        carte = Carte.construire(registre);
        for (Vue v : liste) {
            v.carte = v.monde == null ? null : carte.mondes.get(v.monde);
        }
        version++;
    }

    /** Une pièce de plus, sous le prochain numéro : elle apparaît tout de suite, en grossissant, chez ceux qui sont à portée. */
    Piece poser(String monde, double x, double y, double z) {
        Piece p = registre.poser(monde, x, y, z);
        construire(p);
        reconstruire();
        apparaitre(p);
        return p;
    }

    /** Une pièce retirée qui revient sous son numéro : comme une pose. */
    Piece remettre(int id, String monde, double x, double y, double z) {
        Piece p = registre.remettre(id, monde, x, y, z);
        construire(p);
        reconstruire();
        apparaitre(p);
        return p;
    }

    /** Retire la pièce de partout : elle disparaît tout de suite chez tous, et les joueurs l'oublient. */
    void retirer(Piece p) {
        for (Vue v : liste) {
            if (!v.vus.get(p.id)) {
                continue;
            }
            int i = v.index(p);
            if (i < 0) {
                continue;
            }
            int n = 0;
            if (p.parties != null) {
                for (Partie pt : p.parties) {
                    n = noter(n, pt.id);
                }
            }
            if (v.editeur != null && p.etiquette != null) {
                n = noter(n, p.etiquette.id);
            }
            v.retirer(i);
            if (n > 0 && v.joueur.isOnline()) {
                envoyer(v, pont.retrait(java.util.Arrays.copyOf(ids, n)));
            }
        }
        p.vivante = false;
        registre.pieces.remove(p.id);
        reconstruire();
        for (Etat e : etats.values()) {
            e.reconcilier(carte);
        }
    }

    /** Montre une pièce toute neuve à ceux qui la verraient : elle grossit depuis presque rien, comme une pièce qui revient. */
    private void apparaitre(Piece p) {
        if (p.monde == null || p.parties == null) {
            return;
        }
        Reglages reg = plugin.reglages();
        UUID uid = p.monde.getUID();
        double hauteur = reg.modele().hauteur();
        long chunk = Chunk.getChunkKey((int) Math.floor(p.x) >> 4, (int) Math.floor(p.z) >> 4);
        int pose = pas.actif() ? pas.apparition(tick, DELAI_MOUVEMENT) : 0;
        for (Vue v : liste) {
            boolean edition = v.editeur != null;
            if (!uid.equals(v.monde) || v.carte == null || tick < v.pret || v.vus.get(p.id) || (!edition && !v.droit)) {
                continue;
            }
            double portee = edition ? reg.edition().distance() : reg.modele().distance();
            if (distance2(p, hauteur, v) > portee * portee || !v.joueur.isChunkSent(chunk)) {
                continue;
            }
            List<Object> lot = new ArrayList<>(6);
            boolean objets = ajouter(v, p, lot, true, pose);
            envoyerLot(v, lot);
            programmer(v, objets, true);
        }
    }

    /** Un joueur entre en mode édition ou en sort : ce qu'il voit est refait au prochain passage, avec ou sans les numéros. */
    void voir(Vue v, Editeur e) {
        if (v.joueur.isOnline()) {
            detacher(v, true);
        } else {
            detacher(v, false);
        }
        v.editeur = e;
    }

    /**
     * Remet toutes les pièces d'un joueur. Leur allure est oubliée avec le reste : quand des pièces émeraude peuvent
     * sortir, celles qu'il voit lui sont remontrées, tirées de nouveau, pour qu'il ramasse toujours ce qu'il voit.
     */
    void oublier(UUID uuid) {
        Etat e = etats.get(uuid);
        if (e != null) {
            e.oublier();
        }
        Vue v = vues.get(uuid);
        if (v != null) {
            if (v.editeur == null && plugin.reglages().emeraude().active()) {
                detacher(v, v.joueur.isOnline());
            }
            v.aRevoir = true;
        }
    }

    /** Oublie les joueurs partis dont tout est revenu : leur état ne sert plus. */
    private void purger(long maintenant) {
        long delai = Math.round(plugin.reglages().suite().delai() * 1000);
        etats.values().removeIf(e -> e.departMs != 0 && e.fin() < maintenant && !Serie.enCours(e.dernierMs, maintenant, delai)
                && !vues.containsKey(e.uuid));
    }

    /**
     * Ferme tout : à l'arrêt du plugin, pour ne laisser aucune entité figée chez les joueurs. Les pièces, leurs numéros et
     * les textes de gain encore en train de monter leur sont retirés.
     */
    void fermer() {
        Tache t;
        while ((t = fins.pollFirst()) != null) {
            try {
                finir(t);
            } catch (RuntimeException e) {
                // le joueur est peut-être déjà parti
            }
        }
        for (Vue v : liste) {
            try {
                detacher(v, true);
            } catch (RuntimeException e) {
                // le joueur est peut-être déjà parti
            }
        }
        file.clear();
        objets.clear();
        mouvements.clear();
    }

    // ------------------------------------------------------------------ état, pour /shpieces info

    /**
     * Microsecondes par tick sur la dernière minute (moins si le plugin tourne depuis moins longtemps) : moyenne, pire tick,
     * puis les mêmes pour les seuls ticks où part un pas de rotation.
     */
    double[] cout() {
        long somme = 0, pire = 0, n = 0, sommePas = 0, pirePas = 0, nPas = 0;
        for (int i = 0; i < TRANCHES; i++) {
            somme += nanos[i];
            pire = Math.max(pire, pires[i]);
            n += ticks[i];
            sommePas += nanosPas[i];
            pirePas = Math.max(pirePas, piresPas[i]);
            nPas += ticksPas[i];
        }
        return new double[] {n == 0 ? 0 : somme / (double) n / 1000.0, pire / 1000.0,
                nPas == 0 ? 0 : sommePas / (double) nPas / 1000.0, pirePas / 1000.0};
    }
}
