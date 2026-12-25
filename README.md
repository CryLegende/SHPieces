<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHPieces

*Des pièces posées dans le spawn, que les joueurs ramassent en marchant dessus, affichées par paquets, posées avec un éditeur en jeu.*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Un petit jeu qui rapporte peu mais occupe les nouveaux et fait visiter le spawn : des pièces flottent çà et là, il suffit
de passer dessus. Chaque joueur a les siennes.

- **Ramasser** : marcher dessus, sans clic. Le trajet entre deux contrôles compte, un joueur qui sprinte, saute ou vole ne
  passe pas au travers. Pas de ramassage en spectateur, en vanish, ni sans la permission `shpieces.ramasser`.
- **Par joueur** : une pièce ramassée disparaît pour lui seul et lui revient après `reapparition` secondes (300 par
  défaut), avec un petit effet (elle grossit depuis presque rien). Se déconnecter ne la fait pas revenir plus tôt : le
  délai court pendant l'absence. Les pièces ramassées ne sont pas écrites sur le disque : elles sont toutes là après un
  redémarrage.
- **Récompense** : `recompense.argent` versé par Vault (50 SHCoins par défaut), plus des commandes console facultatives.
  Une série ne multiplie pas le gain.
- **Palier** : chaque fois que le total d'un joueur atteint un multiple de `palier.tous-les` (5 par défaut), les commandes
  de `palier.commandes` partent de la console (une exp de network par défaut), et le texte qui monte de cette pièce porte
  une ligne de plus sous le gain (`flottant.palier` de `messages.yml`, « +1 exp de network » avec le bonus des cosmétiques),
  lue par PlaceholderAPI pour le joueur. Rien dans le chat. `/shpieces reset` ne remet pas le total à zéro.
- **Série** : une pièce ramassée moins de `serie.delai` secondes après la précédente continue la série, et le son monte
  d'un cran (la gamme majeure par défaut, `serie.demi-tons`). Après le délai, il repart de la note de départ, et une série
  d'au moins `serie.total.des` pièces (5 par défaut, 0 : jamais) dit une fois son total dans la barre d'action (« 14 pièces
  d'affilée • +700 SHCoins »).
- **Retour immédiat** : la pièce disparaît, une petite gerbe de particules, et un texte (`+50 SHCoins`, `+50 SHCoins ×3`
  dans une série) qui monte et s'efface, sans fond, avec ombre, droit. Le son, les particules et le texte ne sont envoyés
  qu'au joueur qui ramasse. Le texte et les particules naissent devant lui, dans le sens où il va (son regard s'il est
  immobile) : celui qui court voit son gain au lieu de le laisser derrière lui (`retour.texte.devant`,
  `retour.particules.devant`). Un mur les rapproche jusqu'à l'air libre. La barre d'action est coupée par défaut. Au
  palier, le texte a deux lignes : le jeu le pose sur sa base et le fait grandir vers le haut, le gain monte d'une ligne
  et la ligne du palier prend sa place ; le bas du texte ne change pas et passe au-dessus de la caméra d'un joueur qui le
  rattrape.
- **Pièces émeraude** : une pièce apparaît parfois en émeraude pour un joueur, au hasard (`emeraude.chance`, en pour cent ;
  0 par défaut, ce qui les coupe), et rapporte `recompense.argent` × `emeraude.multiplicateur` (trois fois plus par
  défaut), plus les commandes de `emeraude.commandes` après celles de `recompense.commandes`. Elle a ses objets
  (`emeraude.objets`), son son (`emeraude.son`, qui monte de même dans une série), ses particules (`emeraude.particules`)
  et ses textes (`flottant.texte-emeraude`, `flottant.texte-serie-emeraude`, `barre.texte-emeraude`, `chat.piece-emeraude`
  de `messages.yml`) ; au palier, la ligne de plus s'écrit sous son gain comme sous un autre. Partout ailleurs elle compte
  pour une pièce (total, série, palier), et elle ajoute un à `%shpieces_emeraudes%`, gardé dans les données du joueur.
  Le tirage se fait quand la pièce devient disponible pour le joueur (la première fois qu'elle lui est montrée, ou à son
  retour) et tient jusqu'à ce qu'il la ramasse : s'éloigner, mourir, changer de monde, se déconnecter un moment ou un
  `/shpieces reload` qui garde la pièce ne le refont pas. Les tirages ne sont pas écrits sur le disque : un redémarrage
  les refait, comme `/shpieces reset`. L'éditeur et la pièce fantôme montrent toujours la pièce d'or.
- **Étoile du jour** : chaque jour à `etoile.heure`, une étoile prend la place d'une des pièces posées, tirée au sort, la même
  pour tous, jamais celle de la veille ni une de `etoile.jamais-sur`. De loin c'est une pièce comme les autres ; à moins de
  `etoile.distance` blocs, celui qui ne l'a pas encore prise la voit briller. Chacun la prend une fois par jour (gardé dans les
  données du joueur : ni une reconnexion ni un redémarrage ne la rendent). Elle lance `etoile.commandes`, pour ceux qui ont
  `etoile.permission` si elle est remplie, et la ruée.
- **Ruée** : pendant `ruee.duree` secondes (60 par défaut), toutes les pièces reviennent pour ce joueur, en émeraude, sauf celle
  dont l'étoile avait pris la place. Une barre en haut de l'écran se vide avec le temps et donne ce qu'il a ramassé, les
  dernières secondes s'entendent, puis le total s'affiche. À la fin, les pièces ramassées avant la ruée et pas reprises
  repartent, et reviennent à l'heure prévue. Chaque pièce de la ruée paie comme une émeraude (`emeraude.multiplicateur`, `emeraude.commandes`), même quand
  `emeraude.chance` vaut 0.
- **Thèmes** : `/shpieces theme <nom>` habille toutes les pièces d'un thème de la section `themes` (objets, son, particules),
  sans changer leur place, leur mouvement ni leur gain ; `/shpieces theme aucun` leur rend leur allure. Une pièce émeraude reste
  une pièce émeraude. Le thème est gardé après un redémarrage. Une fête l'allume et l'éteint par ces deux commandes :
  `/shpieces theme aucun <nom>` n'éteint que ce thème-là, pour ne rien enlever à celle qui vient d'ouvrir.
- **Monnaie d'un évènement** : un thème peut donner, à la chance (`monnaie.chance`, en pour cent par pièce), un peu d'une monnaie,
  entre `min` et `max`, au plus `plafond-jour` par joueur et par jour (le jour change à `etoile.heure`), par les commandes de son
  choix (`%montant%`). `monnaie.si` pose des conditions sur des placeholders. Le texte du gain porte une ligne de plus,
  `flottant.monnaie.<thème>` de `messages.yml`.

Utilisé sur : **Opale**.

## L'éditeur

`/shpieces editor` met l'admin en mode édition, `/shpieces editor` encore l'en sort.

- **L'outil** (`editeur.outil`, un bâton de blaze qui brille par défaut) arrive dans une case libre de la barre, en main.
  Il ne se jette pas, ne se range dans aucun conteneur, aucun cadre ni aucun sac, ne casse ni ne pose aucun bloc, et
  disparaît quand le mode s'arrête : par la commande, à la déconnexion, au changement de monde, à la mort, à l'arrêt du
  plugin. Un outil resté après un arrêt brutal du serveur disparaît à l'arrivée du joueur.
- **Ce qu'il voit** : toutes les pièces à moins de `editeur.distance` blocs (64), même celles qu'il a ramassées, chacune
  avec son numéro au-dessus, lisible au travers des blocs. Il n'en ramasse aucune.
- **Clic droit** : une pièce est posée là où se tiendrait un joueur venu sur le bloc visé, au centre du bloc. Le bloc est
  visé comme le joueur le voit (l'herbe et les fleurs comptent, mais se traversent) ; contre un mur ou sous un plafond, la
  pièce descend jusqu'au sol (au plus `editeur.chute` cases). Sur un chemin, une dalle, un tapis ou une barrière, elle
  prend la hauteur des pieds d'un joueur debout dessus. Refusé avec un message : rien de visé à portée, pas de sol, pas la
  place pour un joueur debout (0,6 × 1,8 bloc), ou une pièce à moins de `editeur.ecart` bloc.
- **Clic gauche** : la pièce visée est retirée. Le regard part de l'œil, la pièce dont le centre est le plus près de la
  croix du viseur (à moins de `editeur.visee` bloc du rayon) est prise, sans passer au travers d'un bloc plein. Le bloc
  n'est jamais cassé.
- **Pièce fantôme** : tant qu'il tient l'outil, une pièce au contour lumineux, vue de lui seul, montre où le clic droit
  la poserait. Elle ne bouge que quand la place visée change, d'un petit paquet par display.
- **Barre d'action** : les gestes et le nombre de pièces, tant qu'il tient l'outil ; juste après un geste, le numéro de la
  pièce posée ou retirée.
- **Confirmation** : un son et des particules à chaque pose et à chaque retrait (`editeur.sons`, `editeur.particules`),
  un son de refus.
- **En direct** : chaque geste est écrit tout de suite dans `pieces.yml` (hors du fil principal, le dernier état gagne)
  et se voit chez tous : la pièce posée apparaît en grossissant chez les joueurs à portée, la pièce retirée disparaît chez
  chacun et sort de leur état.
- **Annuler** : `/shpieces undo` défait sa dernière pose ou son dernier retrait, puis le précédent, jusqu'à
  `editeur.annulations` gestes (20). Une pièce retirée revient sous son propre numéro. La console a sa propre pile (ses
  `remove`).

Deux clics trop rapprochés (moins de `editeur.delai-clic` ticks) ne comptent que pour un : un bouton tenu ne pose pas une
rangée de pièces.

## Comment il travaille

- **Aucune entité sur le serveur.** Chaque pièce est un item display ou plus, que le serveur fabrique sans les poser dans
  le monde ; seuls les joueurs à moins de `affichage.distance` blocs en reçoivent les paquets. Rien à suivre, à faire
  tourner ni à sauvegarder. Les paquets d'une pièce sont faits une fois et envoyés tels quels à chaque joueur. Les numéros
  et la pièce fantôme de l'éditeur sont faits de même.
- **La rotation et le flottement coûtent quatre petits messages par seconde et par pièce.** Le plugin règle
  `teleport_duration` sur chaque display, puis lui envoie un but de temps en temps : le jeu du joueur l'y mène tout seul,
  en ligne droite. Une droite suffit à la rotation, tant qu'un but reste à moins d'un demi-tour. Le flottement est une
  courbe redessinée en droites, courtes en haut et en bas où il tourne, longues ailleurs (classe `Courbes` du socle) : la
  pièce ralentit avant de repartir au lieu de rebondir. Le premier display porte les autres (paquet des passagers) et
  reçoit seul la hauteur ; les autres ne reçoivent que leur angle. Chaque but est au moins deux ticks plus loin que la fin du pas :
  un message en retard trouve la pièce encore en mouvement. Toutes les pièces d'un joueur sont en phase ; une pièce qui
  apparaît arrive déjà là où en seront les autres au premier message qu'on peut lui envoyer. Un joueur Bedrock reçoit la
  hauteur sur chaque display : Geyser ne fait glisser que ceux que rien ne porte.
- **Un display qui apparaît ne se bouge pas tout de suite.** Le jeu le ferait sauter à sa pose : le premier mouvement
  (rotation, croissance) part quatre ticks après l'apparition, et l'objet du display, qui n'arrive jamais avec son
  apparition, deux ticks après.
- **Une pièce émeraude ne coûte rien de plus à envoyer.** Elle ne diffère de la pièce d'or que par l'objet de ses displays,
  qui part déjà à part : chaque display a un second paquet d'objet, fait une fois avec les autres et le même pour tous les
  joueurs, envoyé à la place du premier à celui pour qui la pièce est émeraude. L'apparition, la rotation et la croissance
  ne changent pas. L'allure de la pièce est tirée avant que rien ne parte : le joueur ne voit jamais une pièce d'or devenir
  verte. Avec `emeraude.chance` à 0, rien n'est tiré.
- **Un thème et l'étoile non plus.** L'habit d'un thème remplace les displays de la pièce, il ne s'y ajoute pas ; l'étoile prend
  la place de la sienne et n'est cherchée que chez ceux qui n'en sont pas loin. Les conditions d'une monnaie ne sont lues que
  quand le tirage est bon.
- **Flottement.** `rotation.flottement` fait monter et descendre la pièce, un aller-retour en `rotation.duree-flottement`
  ticks (120, deux tours). À nombre de messages égal, un aller-retour plus long est plus doux. Mis à 0, la pièce reste à sa
  hauteur.
- **Un seul travail par tick.** Une tâche, sur le fil principal. Un joueur est contrôlé un tick sur deux (ramassage,
  contre une grille de cases de 4 blocs), ses pièces ne sont recalculées que s'il a bougé d'un bloc ou toutes les
  `affichage.periode` ticks (grille de cases de 16 blocs). Un éditeur qui tient l'outil regarde une fois tous les
  `editeur.apercu.periode` ticks, et rien n'est recalculé tant que son œil et son regard n'ont pas bougé. Le numéro d'une
  pièce se fait la première fois qu'un éditeur la voit, dix par tick au plus : un éditeur qui découvre cent pièces les
  reçoit tout de suite et leurs numéros en quelques ticks, sans à-coup. Rien n'est alloué quand rien ne change.
- **Pas d'entité figée.** Chaque display garde le même numéro toute sa vie et son retrait est toujours envoyé :
  éloignement, ramassage, retrait par l'éditeur, changement de monde, rechargement, arrêt du plugin (PlugMan compris, les
  textes de gain encore en train de monter aussi). Les événements des joueurs ne font que déposer une tâche, exécutée sur
  le fil principal ; ceux de l'outil ne lisent que l'objet en cause.
- **Rien n'est supposé reçu.** Ce qui part vers un joueur dont le jeu recharge (arrivée, mort, changement de monde) peut se
  perdre. Pendant `affichage.reprise` ticks rien ne lui est envoyé, ou jusqu'à ce que son jeu dise qu'il a fini de charger
  (`PlayerClientLoadedWorldEvent`). Une mort, une téléportation ou ce message rendent douteux tout ce qu'il avait reçu avant :
  le passage suivant renvoie ces pièces, sous le même numéro, ce qui remplace l'ancienne chez lui.
- **Pas de protocole dans le code.** C'est le serveur qui écrit les données de ses propres entités ; le plugin ne connaît
  ni numéros de champs ni format de paquet. Les quelques noms internes dont il a besoin sont cherchés au démarrage : s'il
  en manque un après une mise à jour du serveur, le plugin le dit dans la console et n'affiche rien, sans gêner le reste.

## Placeholders (PlaceholderAPI)

| Placeholder | Valeur |
|---|---|
| `%shpieces_total%` | Pièces ramassées depuis le début. |
| `%shpieces_emeraudes%` | Pièces émeraude ramassées depuis le début. |
| `%shpieces_serie%` | Pièces de la série en cours, 0 si elle est finie. |
| `%shpieces_etoile%` | `oui` si le joueur a pris l'étoile du jour, `non` sinon ; vide quand il n'y a pas d'étoile. |

## Dépendances

- Optionnelles : `Vault` (l'argent des pièces ; sans lui, seules les commandes agissent), `PlaceholderAPI` (les placeholders, le
  texte du palier et les conditions des thèmes ; sans lui, une condition sur un placeholder est fausse)

## Commandes

Racine admin `/shpieces` (aucun alias). Sans argument, une ligne d'usage ne liste que ce que l'émetteur peut utiliser. Les
sous-commandes marchent en console quand elles n'ont pas besoin d'une position.

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shpieces editor` | `/shpieces editeur` | Active ou coupe le mode édition : l'outil, toutes les pièces et leur numéro. | `shpieces.admin.editor` |
| `/shpieces undo` | `/shpieces annuler` | Défait sa dernière pose ou son dernier retrait (20 gestes au plus). | `shpieces.admin.undo` |
| `/shpieces tp <numéro>` | — | Se téléporte à une pièce. | `shpieces.admin.tp` |
| `/shpieces remove <numéro>` | — | Retire une pièce par son numéro ; se défait avec `undo`. | `shpieces.admin.remove` |
| `/shpieces list` | — | Le nombre de pièces par monde ; en jeu, les plus proches, un clic pour y aller. | `shpieces.admin.list` |
| `/shpieces theme [nom]` | — | Habille les pièces d'un thème de `config.yml` ; sans nom, dit lequel est en cours. | `shpieces.admin.theme` |
| `/shpieces theme aucun [nom]` | — | Rend leur allure aux pièces ; avec un nom, seulement si c'est le thème en cours. | `shpieces.admin.theme` |
| `/shpieces star [next]` | `/shpieces etoile` | Où est l'étoile du jour et combien de joueurs l'ont prise ; `next` la met ailleurs. | `shpieces.admin.star` |
| `/shpieces reset <joueur>` | — | Remet toutes les pièces d'un joueur, sa série et l'étoile du jour. Son total reste. | `shpieces.admin.reset` |
| `/shpieces info` | — | Pièces, joueurs suivis, éditeurs, temps pris par le plugin sur la dernière minute. | `shpieces.admin.info` |
| `/shpieces reload` | — | Relit `config.yml`, `messages.yml` et `pieces.yml`. Un fichier illisible annule tout et est nommé. | `shpieces.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shpieces.ramasser` | Voir et ramasser les pièces. | `true` |
| `shpieces.admin` | Toute l'administration (parent des dix suivantes). | `op` |
| `shpieces.admin.editor` | Le mode édition. | `op` |
| `shpieces.admin.undo` | Défaire un geste. | `op` |
| `shpieces.admin.tp` | Se téléporter à une pièce. | `op` |
| `shpieces.admin.remove` | Retirer une pièce par son numéro. | `op` |
| `shpieces.admin.list` | La liste des pièces. | `op` |
| `shpieces.admin.theme` | Habiller les pièces d'un thème. | `op` |
| `shpieces.admin.star` | Voir ou déplacer l'étoile du jour. | `op` |
| `shpieces.admin.reset` | Remettre les pièces d'un joueur. | `op` |
| `shpieces.admin.info` | Voir l'état et le coût du plugin. | `op` |
| `shpieces.admin.reload` | Recharger les fichiers. | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHPieces/
├── <a href="src/main/resources/config.yml">config.yml</a>
├── <a href="src/main/resources/messages.yml">messages.yml</a>
├── pieces.yml   les pièces posées (écrit par l'éditeur)
└── etat.yml     le thème en cours et l'étoile du jour (écrit par le plugin)
</pre>

`config.yml` et `messages.yml` sont créés au premier démarrage. Une clé absente d'un fichier plus ancien que le jar prend la
valeur du jar. `pieces.yml` est écrit par l'éditeur ; il se lit et se modifie à la main (une pièce : `id`, `monde`, `x`, `y`,
`z` des pieds d'un joueur qui la ramasse), puis `/shpieces reload`. Le numéro d'une pièce ne change jamais et n'est jamais
redonné : `prochain-id` ne fait que monter, même si le fichier recule pendant que le serveur tourne.

Le modèle d'une pièce est la liste `affichage.pieces` : un objet du jeu ou une tête à texture, sa taille, son décalage, son
angle. Une pièce peut avoir deux displays, par exemple deux plaques de tête. Rien d'autre à toucher pour changer son allure ;
la pièce fantôme de l'éditeur prend le même modèle.

La taille est un nombre, ou `x`, `y`, `z` pour une échelle par axe (une plaque aplatie sur `z`). Les trois réglages sont ceux
de la transformation du display, telle que le jeu l'applique à un point du modèle : il est mis à l'échelle (`taille`), tourné
(`angle`), puis déplacé (`decalage`).

| Réglage | Devient |
|---|---|
| `decalage` | La translation de la transformation, telle quelle, en blocs. Ni mise à l'échelle ni tournée par `angle` ; elle tourne avec la pièce quand celle-ci tourne sur elle-même. |
| `angle` | La rotation gauche, en degrés : Rx(x) · Ry(y) · Rz(z), soit JOML `rotateXYZ`. Un point du modèle subit d'abord la rotation de `z`, puis celle de `y`, puis celle de `x`. La rotation droite reste nulle. |
| `taille` | L'échelle, par axe, appliquée au modèle avant la rotation. |

La réapparition, comme une pose de l'éditeur, fait grossir la pièce en multipliant chaque axe de la taille, et le décalage,
par `retour.reapparition.taille-depart`.

Une pièce émeraude ne change que l'objet de chaque display : `emeraude.objets` en donne un par display de
`affichage.pieces`, dans le même ordre, avec `objet` ou `tete` et `modele` comme dans `affichage.pieces` ; la
transformation, la taille, le décalage et l'angle restent ceux de `affichage.pieces`. Quand `emeraude.chance` dépasse 0, il
faut autant d'éléments que de displays, sinon la lecture s'arrête et nomme `emeraude.objets`. Le jar n'en donne qu'un, une
émeraude pour sa pépite d'or : une pièce de deux plaques de tête demande deux têtes. Un `emeraude.son.nom` vide garde le son
des autres pièces.

Un thème (`themes.<nom>`) et l'étoile (`etoile.pieces`) ont leur propre liste de displays, écrite comme `affichage.pieces`, avec
autant d'éléments qu'on veut. Le jar donne un thème d'exemple, `neige` ; il ne s'ajoute jamais seul au fichier du serveur, pas plus
qu'un thème retiré n'y revient. Un thème dont la section a disparu est éteint et signalé dans la console.

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
