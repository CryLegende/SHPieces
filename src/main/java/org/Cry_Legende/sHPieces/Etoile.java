package org.Cry_Legende.sHPieces;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * L'étoile du jour : elle prend la place d'une des pièces posées, la même pour tous, tirée au sort chaque jour. Rien ici ne
 * touche au serveur.
 */
final class Etoile {

    /** Numéro de la pièce qui la montre. Les pièces commencent à 1 : il ne sert à aucune autre. */
    static final int NUMERO = 0;

    private Etoile() {
    }

    /** Le numéro du jour (des jours depuis 1970) ; un nouveau jour commence à « heure », pas à minuit. */
    static long jour(LocalDateTime maintenant, int heure) {
        return maintenant.minusHours(heure).toLocalDate().toEpochDay();
    }

    /**
     * La pièce dont l'étoile prend la place : une des « candidates », jamais celle de « veille » tant qu'il y en a une autre.
     *
     * @return 0 s'il n'y a aucune candidate
     */
    static int tirer(List<Integer> candidates, int veille, RandomGenerator hasard) {
        List<Integer> restantes = new ArrayList<>(candidates);
        if (restantes.size() > 1) {
            restantes.remove(Integer.valueOf(veille));
        }
        return restantes.isEmpty() ? 0 : restantes.get(hasard.nextInt(restantes.size()));
    }
}
