package org.Cry_Legende.sHPieces;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Les quelques rouages du serveur qu'il faut pour montrer une entité à des joueurs sans qu'elle existe dans le monde :
 * lire ses données, fabriquer les paquets d'apparition, de données, de rotation et de retrait, les envoyer.
 * <p>
 * Tout est cherché une fois, par son nom Mojang. C'est le serveur lui-même qui écrit les données de l'entité : le
 * plugin ne connaît ni le protocole ni les numéros de champs, qui changent d'une version à l'autre. Sur un serveur où
 * un nom manque, {@link #creer()} échoue et le plugin n'affiche rien.
 */
final class Pont {

    private final MethodHandle getHandle;
    private final MethodHandle getEntityData;
    private final MethodHandle getType;
    private final MethodHandle nonDefault;
    private final MethodHandle packDirty;
    private final MethodHandle newAdd;
    private final MethodHandle newData;
    private final MethodHandle newRemove;
    private final MethodHandle newBundle;
    private final MethodHandle newRot;
    /** Rotation avec déplacement vertical ; null sur un serveur qui le nomme autrement (le flottement est alors coupé). */
    private final MethodHandle newPosRot;
    /** L'écart d'un déplacement tel que la 26 le range dans un paquet ; null sur les serveurs où ce sont trois nombres. */
    private final MethodHandle newEcart;
    private final MethodHandle getConnection;
    private final MethodHandle send;
    private final Object immobile;
    /** De quoi reconnaître l'objet d'un display parmi ses données ; null sur un serveur qui les range autrement. */
    private final MethodHandle valeurDe;
    private final Class<?> pile;

    private Pont() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        String craftBukkit = Bukkit.getServer().getClass().getPackage().getName();

        Method handle = Class.forName(craftBukkit + ".entity.CraftEntity").getMethod("getHandle");
        Class<?> entity = handle.getReturnType();
        getHandle = lookup.unreflect(handle);

        Method entityData = entity.getMethod("getEntityData");
        getEntityData = lookup.unreflect(entityData);
        nonDefault = lookup.unreflect(entityData.getReturnType().getMethod("getNonDefaultValues"));
        packDirty = lookup.unreflect(entityData.getReturnType().getMethod("packDirty"));

        Method type = entity.getMethod("getType");
        getType = lookup.unreflect(type);

        ClassLoader serveur = entity.getClassLoader();
        Class<?> vec3 = Class.forName("net.minecraft.world.phys.Vec3", true, serveur);
        immobile = vec3.getField("ZERO").get(null);

        String paquets = "net.minecraft.network.protocol.game.";
        newAdd = lookup.findConstructor(Class.forName(paquets + "ClientboundAddEntityPacket", true, serveur),
                MethodType.methodType(void.class, int.class, UUID.class, double.class, double.class, double.class,
                        float.class, float.class, type.getReturnType(), int.class, vec3, double.class));
        newData = lookup.findConstructor(Class.forName(paquets + "ClientboundSetEntityDataPacket", true, serveur),
                MethodType.methodType(void.class, int.class, List.class));
        newRemove = lookup.findConstructor(Class.forName(paquets + "ClientboundRemoveEntitiesPacket", true, serveur),
                MethodType.methodType(void.class, int[].class));
        newBundle = lookup.findConstructor(Class.forName(paquets + "ClientboundBundlePacket", true, serveur),
                MethodType.methodType(void.class, Iterable.class));
        newRot = lookup.findConstructor(Class.forName(paquets + "ClientboundMoveEntityPacket$Rot", true, serveur),
                MethodType.methodType(void.class, int.class, byte.class, byte.class, boolean.class));

        MethodHandle posRot = null, ecart = null;
        try {
            Class<?> classe = Class.forName(paquets + "ClientboundMoveEntityPacket$PosRot", true, serveur);
            try {
                // depuis la 26 : l'écart est un objet, qui sait aussi décrire un chemin en plusieurs étapes
                Class<?> ligne = Class.forName(paquets + "VecDelta$Linear", true, serveur);
                ecart = lookup.findConstructor(ligne, MethodType.methodType(void.class, short.class, short.class, short.class));
                posRot = lookup.findConstructor(classe, MethodType.methodType(void.class, int.class,
                        Class.forName(paquets + "VecDelta", true, serveur), byte.class, byte.class, boolean.class));
            } catch (ReflectiveOperationException e) {
                ecart = null;
                posRot = lookup.findConstructor(classe, MethodType.methodType(void.class, int.class, short.class, short.class,
                        short.class, byte.class, byte.class, boolean.class));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            posRot = null;
        }
        newPosRot = posRot;
        newEcart = ecart;

        Class<?> serverPlayer = Class.forName(craftBukkit + ".entity.CraftPlayer").getMethod("getHandle").getReturnType();
        Field connection = serverPlayer.getField("connection");
        getConnection = lookup.unreflectGetter(connection);
        send = lookup.unreflect(connection.getType().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet", true, serveur)));

        MethodHandle valeur = null;
        Class<?> objet = null;
        try {
            valeur = lookup.unreflect(Class.forName("net.minecraft.network.syncher.SynchedEntityData$DataValue", true, serveur).getMethod("value"));
            objet = Class.forName("net.minecraft.world.item.ItemStack", true, serveur);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            valeur = null;
        }
        valeurDe = valeur;
        pile = objet;
    }

    /** @throws ReflectiveOperationException quand ce serveur n'expose pas ce qu'il faut */
    static Pont creer() throws ReflectiveOperationException {
        return new Pont();
    }

    /** L'objet serveur d'une entité. */
    Object handle(Entity entite) {
        try {
            return getHandle.invoke(entite);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Paquet d'apparition d'une entité à un endroit, tournée de « yaw » degrés. */
    Object apparition(Object handle, int id, UUID uuid, double x, double y, double z, float yaw) {
        try {
            return newAdd.invoke(id, uuid, x, y, z, 0f, yaw, getType.invoke(handle), 0, immobile, 0.0d);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Tout ce qui distingue l'entité d'une entité neuve de son type : ce que reçoit un joueur qui la découvre. */
    List<?> valeurs(Object handle) {
        try {
            List<?> v = (List<?>) nonDefault.invoke(getEntityData.invoke(handle));
            return v == null ? List.of() : v;
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /**
     * Sépare les données d'une entité en deux : [tout sauf l'objet qu'elle montre, cet objet]. Un display reçoit son
     * objet après son apparition, jamais avec. Sur un serveur où on ne sait pas le reconnaître, tout reste ensemble.
     */
    List<?>[] separer(List<?> valeurs) {
        if (valeurDe == null || valeurs.isEmpty()) {
            return new List<?>[] {valeurs, List.of()};
        }
        try {
            List<Object> reste = new ArrayList<>(valeurs.size()), objet = new ArrayList<>(1);
            for (Object v : valeurs) {
                (pile.isInstance(valeurDe.invoke(v)) ? objet : reste).add(v);
            }
            return new List<?>[] {reste, objet};
        } catch (Throwable e) {
            return new List<?>[] {valeurs, List.of()};
        }
    }

    /** Ce qui a changé depuis le dernier appel : ce que reçoivent les joueurs qui voient déjà l'entité. */
    List<?> changements(Object handle) {
        try {
            return (List<?>) packDirty.invoke(getEntityData.invoke(handle));
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    Object donnees(int id, List<?> valeurs) {
        try {
            return newData.invoke(id, valeurs);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    Object retrait(int... ids) {
        try {
            return newRemove.invoke(ids);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Plusieurs paquets que le client applique dans la même image. La liste est gardée telle quelle : ne plus y toucher. */
    Object lot(List<Object> paquets) {
        try {
            return paquets.size() == 1 ? paquets.get(0) : newBundle.invoke((Iterable<Object>) paquets);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Paquet qui tourne une entité montrée vers « yaw » (en octets, 256 pour un tour), sans la déplacer. */
    Object rotation(int id, byte yaw) {
        try {
            return newRot.invoke(id, yaw, (byte) 0, false);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Ce serveur sait-il tourner une entité en la montant ou la descendant ? */
    boolean montePuisTourne() {
        return newPosRot != null;
    }

    /** Paquet qui tourne une entité vers « yaw » en la déplaçant de « dy » 4096e de blocs vers le haut. */
    Object rotationHauteur(int id, int dy, byte yaw) {
        return deplacement(id, 0, dy, 0, yaw);
    }

    /**
     * Paquet qui déplace une entité de (dx, dy, dz) 4096e de blocs, chacun de -32768 à 32767 (un peu moins de 8 blocs), et
     * la tourne vers « yaw ». À n'appeler que si {@link #montePuisTourne()}.
     */
    Object deplacement(int id, int dx, int dy, int dz, byte yaw) {
        try {
            if (newEcart != null) {
                return newPosRot.invoke(id, newEcart.invoke((short) dx, (short) dy, (short) dz), yaw, (byte) 0, false);
            }
            return newPosRot.invoke(id, (short) dx, (short) dy, (short) dz, yaw, (byte) 0, false);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** La connexion d'un joueur, à garder le temps de sa session ; null s'il n'en a pas encore. */
    Object connexion(Player joueur) {
        try {
            return getConnection.invoke(getHandle.invoke(joueur));
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    void envoyer(Object connexion, Object paquet) {
        try {
            send.invoke(connexion, paquet);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    private static RuntimeException echec(Throwable e) {
        if (e instanceof RuntimeException r) {
            return r;
        }
        if (e instanceof Error err) {
            throw err;
        }
        return new IllegalStateException(e);
    }
}
