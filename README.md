<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHPieces

*Des pièces posées sur les chemins du spawn, que les joueurs ramassent en marchant dessus.*

<img src="https://img.shields.io/badge/Paper-26.3-f2a900?style=for-the-badge" alt="Paper 26.3"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Un petit jeu qui rapporte peu mais occupe les nouveaux et fait visiter le spawn : des pièces flottent sur les chemins, il
suffit de passer dessus. Chaque joueur a les siennes.

- **Ramasser** : marcher dessus, sans clic. Le trajet entre deux contrôles compte, un joueur qui sprinte, saute ou vole ne
  passe pas au travers. Pas de ramassage en spectateur, en vanish, ni sans la permission `shpieces.ramasser`.
- **Par joueur** : une pièce ramassée disparaît pour lui seul et lui revient après `reapparition` secondes (300 par
  défaut), avec un petit effet (elle grossit depuis presque rien). Se déconnecter ne la fait pas revenir plus tôt : le
  délai court pendant l'absence. Rien n'est écrit sur le disque, tout est oublié au redémarrage.
- **Récompense** : `recompense.argent` versé par Vault (50 SHCoins par défaut), plus des commandes console facultatives.
  Une série ne multiplie pas le gain.
- **Série** : une pièce ramassée moins de `serie.delai` secondes après la précédente continue la série, et le son monte
  d'un cran (la gamme majeure par défaut, `serie.demi-tons`). Après le délai, il repart de la note de départ.
- **Retour immédiat** : la pièce disparaît, une petite gerbe de particules, et un texte (`+50`, `+50 ×3` dans une série)
  qui monte et s'efface, sans fond, avec ombre, droit. Le son, les particules et le texte ne sont envoyés qu'au joueur
  qui ramasse. Le texte et les particules naissent devant lui, dans le sens où il va (son regard s'il est immobile) : celui
  qui court voit son gain au lieu de le laisser derrière lui (`retour.texte.devant`, `retour.particules.devant`). Un mur
  les rapproche jusqu'à l'air libre. La barre d'action est coupée par défaut.
- **Parcours** : les pièces appartiennent à un parcours. En ramasser toutes avant que la première soit revenue le termine :
  son de réussite, message avec la durée et « nouveau record » si c'est son meilleur temps. Le meilleur temps par parcours
  et le total ramassé sont gardés dans les données du joueur.
- **Pièce seule** : un parcours d'une seule pièce marche comme les autres, il ne se termine jamais (`termine.minimum`, 2 au
  moins). C'est la façon de poser une pièce isolée.

Utilisé sur : **Opale**.

## Comment il travaille

- **Aucune entité sur le serveur.** Chaque pièce est un ou deux item display que le serveur fabrique sans les poser dans
  le monde ; seuls les joueurs à moins de `affichage.distance` blocs en reçoivent les paquets. Rien à suivre, à faire
  tourner ni à sauvegarder. Les paquets d'une pièce sont faits une fois et envoyés tels quels à chaque joueur.
- **Rotation gratuite.** La pièce tourne par la rotation de l'entité, pas par sa transformation : le serveur règle
  `teleport_duration` sur la durée d'un pas puis envoie un petit paquet de rotation à chaque pas, et le jeu du joueur
  interpole l'angle. Un tour compte quatre pas au moins (un pas doit rester sous 180 degrés), plus si un pas dépasserait
  59 ticks, toujours une puissance de deux pour que l'angle tombe juste en octets. Toutes les pièces d'un joueur sont en
  phase ; une pièce qui apparaît arrive déjà dans la pose qu'auront les autres au premier pas qu'on peut lui envoyer.
- **Un display qui apparaît ne se bouge pas tout de suite.** Le jeu le ferait sauter à sa pose : le premier mouvement
  (rotation, croissance) part quatre ticks après l'apparition, et l'objet du display, qui n'arrive jamais avec son
  apparition, deux ticks après.
- **Flottement.** `rotation.flottement` fait monter et descendre la pièce, un aller-retour par tour, avec les mêmes
  paquets de pas. Mis à 0, la pièce reste à sa hauteur.
- **Un seul travail par tick.** Une tâche, sur le fil principal. Un joueur est contrôlé un tick sur deux (ramassage,
  contre une grille de cases de 4 blocs), ses pièces ne sont recalculées que s'il a bougé d'un bloc ou toutes les
  `affichage.periode` ticks (grille de cases de 16 blocs). Rien n'est alloué quand rien ne change.
- **Pas d'entité figée.** Chaque display garde le même numéro toute sa vie et son retrait est toujours envoyé :
  éloignement, ramassage, changement de monde, rechargement, arrêt du plugin. Les événements des joueurs (départ,
  réapparition, changement de monde, téléportation) ne font que déposer une tâche, exécutée sur le fil principal.
- **Rien n'est supposé reçu.** Ce qui part vers un joueur dont le jeu recharge (arrivée, mort, changement de monde) peut se
  perdre. Pendant `affichage.reprise` ticks rien ne lui est envoyé, ou jusqu'à ce que son jeu dise qu'il a fini de charger
  (`PlayerClientLoadedWorldEvent`). Une mort, une téléportation ou ce message rendent douteux tout ce qu'il avait reçu avant :
  le passage suivant renvoie ces pièces, sous le même numéro, ce qui remplace l'ancienne chez lui.
- **Pas de protocole dans le code.** C'est le serveur qui écrit les données de ses propres entités ; le plugin ne connaît
  ni numéros de champs ni format de paquet. Les quelques noms internes dont il a besoin sont cherchés au démarrage : s'il
  en manque un après une mise à jour du serveur, le plugin le dit dans la console et n'affiche rien, sans gêner le reste.

## Dépendances

- Optionnelle : `Vault` (l'argent des pièces ; sans lui, seules les commandes de `recompense.commandes` agissent)
- Optionnelle : `PlaceholderAPI`

## Commandes

Racine admin `/shpieces`. Sans argument, une ligne d'usage ne liste que ce que l'émetteur peut utiliser. Les sous-commandes
marchent en console quand elles n'ont pas besoin d'une position.

| Commande | Description | Permission |
|---|---|---|
| `/shpieces trail create <id> <nom>` | Crée un parcours dans le monde où l'on se tient. L'identifiant : lettres minuscules, chiffres, `-` et `_`. | `shpieces.admin.trail` |
| `/shpieces trail delete <id>` | Supprime un parcours et ses pièces. | `shpieces.admin.trail` |
| `/shpieces trail list` | Liste les parcours. | `shpieces.admin.trail` |
| `/shpieces add <parcours>` | Ajoute une pièce là où l'on se tient, au centre du bloc. | `shpieces.admin.add` |
| `/shpieces remove` | Retire la pièce la plus proche, à moins de 2 blocs. | `shpieces.admin.remove` |
| `/shpieces show` | Bascule : voir toutes les pièces avec leur numéro, sans les ramasser. | `shpieces.admin.show` |
| `/shpieces tp <parcours> [numéro]` | Se téléporte à une pièce (la première sans numéro). | `shpieces.admin.tp` |
| `/shpieces reset <joueur>` | Remet toutes les pièces d'un joueur et sa série. Ses statistiques sont gardées. | `shpieces.admin.reset` |
| `/shpieces info` | Parcours, pièces, joueurs suivis, temps pris par le plugin sur la dernière minute. | `shpieces.admin.info` |
| `/shpieces reload` | Relit `config.yml`, `messages.yml` et `parcours.yml`. Un fichier illisible annule tout et est nommé. | `shpieces.admin.reload` |

Pour poser des pièces : `/shpieces show` d'abord, sinon l'admin ramasse chaque pièce en la posant.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shpieces.ramasser` | Voir et ramasser les pièces. | `true` |
| `shpieces.admin` | Toute l'administration (parent des huit suivantes). | `op` |
| `shpieces.admin.trail` | Créer, supprimer et lister les parcours. | `op` |
| `shpieces.admin.add` | Ajouter une pièce. | `op` |
| `shpieces.admin.remove` | Retirer une pièce. | `op` |
| `shpieces.admin.show` | Mode « show ». | `op` |
| `shpieces.admin.tp` | Se téléporter à une pièce. | `op` |
| `shpieces.admin.reset` | Remettre les pièces d'un joueur. | `op` |
| `shpieces.admin.info` | Voir l'état et le coût du plugin. | `op` |
| `shpieces.admin.reload` | Recharger les fichiers. | `op` |

## Placeholders (PlaceholderAPI)

| Placeholder | Valeur |
|---|---|
| `%shpieces_total%` | Pièces ramassées depuis le début. |
| `%shpieces_serie%` | Pièces de la série en cours, 0 si elle est finie. |
| `%shpieces_record_<parcours>%` | Meilleur temps sur un parcours, `-` s'il n'en a pas. |
| `%shpieces_parcours_<parcours>%` | Pièces ramassées en ce moment sur le total du parcours (`3/12`). |

## Configuration

<pre>
plugins/SHPieces/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/messages.yml">messages.yml</a>
└── parcours.yml
</pre>

`config.yml` et `messages.yml` sont créés au premier démarrage avec des valeurs d'exemple. Une clé absente d'un fichier plus
ancien que le jar prend la valeur du jar. `parcours.yml` est écrit par les commandes ; il se lit et se modifie à la main
(un parcours : nom, monde, pièces ; une pièce : numéro, `x`, `y`, `z` des pieds d'un joueur qui la ramasse), puis
`/shpieces reload`. Le numéro d'une pièce ne change jamais et n'est jamais redonné.

Le modèle d'une pièce est la liste `affichage.pieces` : un objet du jeu ou une tête à texture, sa taille, son décalage, son
angle. Une pièce peut avoir deux displays, par exemple deux plaques de tête. Rien d'autre à toucher pour changer son allure.

La taille est un nombre, ou `x`, `y`, `z` pour une échelle par axe (une plaque aplatie sur `z`). Les trois réglages sont ceux
de la transformation du display, telle que le jeu l'applique à un point du modèle : il est mis à l'échelle (`taille`), tourné
(`angle`), puis déplacé (`decalage`).

| Réglage | Devient |
|---|---|
| `decalage` | La translation de la transformation, telle quelle, en blocs. Ni mise à l'échelle ni tournée par `angle` ; elle tourne avec la pièce quand celle-ci tourne sur elle-même. |
| `angle` | La rotation gauche, en degrés : Rx(x) · Ry(y) · Rz(z), soit JOML `rotateXYZ`. Un point du modèle subit d'abord la rotation de `z`, puis celle de `y`, puis celle de `x`. La rotation droite reste nulle. |
| `taille` | L'échelle, par axe, appliquée au modèle avant la rotation. |

La réapparition fait grossir la pièce en multipliant chaque axe de la taille, et le décalage, par `retour.reapparition.taille-depart`.

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le jar est généré dans `target/`.
