---
name: signal-et-traces
description: Écrire et régler les algorithmes de traitement du signal d'Aplomb — réducteurs purs sur échantillons, fusion complémentaire, baseline et gel, intégration gyroscopique, seuils adaptatifs — et le banc qui les valide : format de trace CSV, enregistrement terrain, rejeu. À charger avant de toucher à lib/domain/niveau, onglet, magneto, ou à tool/rejoue_trace.dart.
---

# Traitement du signal et banc de mesure

Le pari central du projet : **le traitement du signal est un ensemble de fonctions pures**.

```dart
EtatNiveau reduire(EtatNiveau etat, Echantillon e);
EtatBalayage reduire(EtatBalayage etat, Echantillon e);
```

Pas de `Future`, pas d'I/O, pas de `DateTime.now()`. Le Kotlin ne fait que taper le capteur et
pousser des valeurs brutes ; il ne filtre rien, ne moyenne rien, ne décide rien.

La raison principale n'est pas l'élégance, c'est le coût de réglage : **on corrige un seuil de
détection en relançant un test, pas en remontant sur un escabeau.** Sans cette contrainte,
chaque ajustement de M4.5 coûterait un déplacement sur un chantier.

## L'échantillon est l'unité d'entrée

```dart
// domain/echantillon.dart
final class Echantillon {
  const Echantillon({
    required this.tNs,        // horodatage monotone du capteur, en nanosecondes
    required this.capteur,    // accel | gyro | magnetoUncal
    required this.x, required this.y, required this.z,
  });
}
```

Un réducteur reçoit les échantillons **dans l'ordre d'arrivée, tous capteurs mêlés**. C'est la
forme réelle du flux, et c'est aussi la forme du fichier de trace : un rejeu qui reconstruirait
des flux séparés ne rejouerait pas ce qui s'est passé.

Trois conséquences pratiques :

- **Le pas de temps se dérive de `tNs`, il ne se suppose jamais.** Un capteur ne donne pas la
  cadence qu'on lui demande, et l'intervalle varie d'un échantillon à l'autre. Un filtre écrit
  avec un `dt` constant en dur est faux sur la moitié du parc.
- **Le premier échantillon d'un capteur n'a pas de `dt`.** L'état doit gérer l'amorçage
  explicitement, sans inventer une valeur initiale plausible.
- **Un échantillon peut arriver dans le désordre ou avec un `tNs` qui recule.** Décide du
  comportement (ignorer, ou repartir) et teste-le. Ne suppose pas que ça n'arrive pas.

## Les invariants du réducteur

Ils ne se négocient pas, et chacun a une raison précise.

**1. Pureté.** `reduire` ne fait aucune I/O, n'est pas `async`, n'écrit nulle part. Elle prend
un état et un échantillon, elle rend un état.

**2. Déterminisme.** Deux exécutions de la même suite d'échantillons produisent exactement le
même état. C'est ce qui permet de reproduire un comportement à partir d'une trace enregistrée
sur un mur, six mois plus tard, sur une autre machine.

**3. Immuabilité.** L'état est `@freezed`. Jamais de mutation en place, jamais de `List.add` sur
une collection de l'état — construis une nouvelle liste. Une fenêtre glissante se modélise comme
une liste courte reconstruite, pas comme un buffer muté.

**4. Totalité.** Tout échantillon est traité dans tout état. Un échantillon de magnétomètre
arrivant dans le réducteur du niveau est ignoré, il ne lève rien. L'acquisition ne doit jamais
pouvoir faire planter le domaine.

**5. Coût borné.** Un réducteur tourne 50 à 100 fois par seconde sur un téléphone d'entrée de
gamme, batterie comprise. Une fenêtre glissante se garde courte, et rien ne se recalcule sur
tout l'historique à chaque échantillon.

## Les quatre algorithmes

Ce sont des rappels d'intention. Les règles font foi : lis-les.

### Fusion complémentaire — niveau (M2.1)

L'accéléromètre en référence lente, le gyroscope en dynamique rapide. C'est ce qui distingue un
affichage stable d'un affichage qui sautille, et c'est la première raison pour laquelle les
applications gratuites sont inutilisables.

La constante de temps est un seuil au sens de M7.3 : elle se justifie par une trace, pas par une
valeur trouvée dans un article de blog. Trop courte, l'affichage sautille ; trop longue,
l'inclinaison traîne derrière le geste et l'utilisateur croit à un bug.

La validité passe par la variance du gyroscope sur une fenêtre courte (M2.6) : tant que le
téléphone bouge, le réducteur rend une mesure indisponible, pas une valeur.

### Baseline glissante et son gel — magnétomètre (M4.3, M4.4)

Moyenne exponentielle, constante de temps de l'ordre de la seconde, sur **la norme** du champ
(M4.2 : invariante à la rotation, indispensable puisqu'on incline le téléphone en balayant).

**Le gel est la partie qu'on rate.** La baseline est gelée tant que le signal dépasse la moitié
du seuil. Sans ce gel, la baseline rattrape le pic : l'utilisateur qui s'arrête sur un montant
voit la détection s'éteindre sous ses yeux. C'est le défaut classique de l'implémentation naïve,
et il rend la fonction inutilisable précisément au moment où elle sert.

Écris le test du gel **avant** le reste : c'est une trace où le signal reste haut plusieurs
secondes, et l'assertion est que la détection tient.

### Seuil adaptatif — magnétomètre (M4.5)

Calé sur le bruit observé, de l'ordre de trois écarts types, **avec un plancher absolu**. Sans
plancher, un environnement magnétiquement calme fait détecter du bruit.

Le centre d'un montant se trouve **par ses flancs**, pas par un seuil ni par le maximum, qui est
plat (M4.6). L'utilisateur balaye au-delà, revient : on marque le milieu entre les deux passages
de seuil.

### Intégration gyroscopique — coupe d'onglet (M5.1, M5.3)

On intègre la rotation autour de la verticale entre les deux faces. **Le biais du gyroscope est
estimé juste avant, pendant l'immobilité contre la première face** : sans cette soustraction, la
dérive d'intégration est le premier poste d'erreur.

Le signe de `R` porte la moitié de l'information — rentrant ou saillant, donc de quel côté est
la pointe longue. Ne prends pas la valeur absolue trop tôt dans la chaîne.

Les deux conditions de refus (M5.4) se contrôlent **pendant** le geste, pas après : durée trop
longue, sortie du plan horizontal. L'état porte donc la raison du refus au moment où elle
apparaît, pour que l'écran puisse dire « reste à plat » quand ça dérape.

## Le format de trace (M7.2)

```
t_ns,capteur,x,y,z,note
```

- `t_ns` : horodatage monotone en nanosecondes **tel que rendu par le capteur**. Ni recalé, ni
  converti en millisecondes, ni remis à zéro à l'ouverture du fichier.
- `capteur` : `accel`, `gyro` ou `magneto_uncal`.
- `note` : libre, marque ce que l'opérateur voyait au moment du relevé — `vis visible`,
  `montant confirmé`, `rien`.

**Une trace sans note d'opérateur ne prouve rien** : elle n'a pas de vérité terrain. Un fichier
de 40 000 lignes sans une seule note est un fichier qu'on ne peut pas exploiter, et il vaut
mieux le refaire que le garder.

### Une étiquette dit l'intention de l'opérateur, pas l'état du téléphone

C'est le piège le plus coûteux du dépouillement, et il a été trouvé sur la première trace
annotée du projet, le 2026-08-28.

L'opérateur laisse la note `rien` active pendant qu'il repose un objet, déplace le téléphone ou
range sa main. Douze secondes de manipulation se retrouvent étiquetées « rien ». L'écart type
calculé sur l'ensemble du segment donnait alors **15 µT de bruit là où le plancher réel est de
0,15** — un facteur cent, qui classait un signal à trente sigmas « dans le bruit » et aurait
fait conclure que la fonction ne marche pas.

La parade tient en une règle : **le bruit ne se mesure jamais sur l'écart type global d'un
segment étiqueté**. Découpe en fenêtres d'une seconde et prends la **médiane** des écarts
types. Une fenêtre agitée est un point haut de la distribution, la médiane l'ignore — c'est ce
qu'est un plancher de bruit : le calme habituel, pas la moyenne des accidents.

Et **compte les fenêtres écartées, puis dis-le**. Le nombre de fenêtres agitées dans un segment
de repos n'est pas un détail de calcul : il apprend à l'opérateur que son segment de repos n'en
était pas un, ce qui est la première chose à corriger au relevé suivant.

La portée dépasse le prototype. La campagne de M7.1 produira des incertitudes **affichées dans
l'application comme des mesures** ; la même erreur d'estimation y donnerait des incertitudes
fausses, présentées avec l'autorité d'un chiffre relevé. C'est précisément ce que M1.3 et M7.1
existent pour empêcher.

Les traces vivent dans `traces/` et sont **versionnées**. Elles survivent largement à
l'algorithme qui les a motivées : les premières entrées viennent du prototype magnétomètre, qui
n'est pas du code d'application et sera jeté.

### Enregistrer une trace est une fonction de l'application

Disponible en build de debug, sur chaque écran d'outil. C'est le corollaire du banc : sans elle,
la campagne de mesure n'a pas d'entrées.

Nomme les fichiers de façon à ce qu'on sache ce qu'ils contiennent sans les ouvrir — appareil,
sujet, conditions. `traces/pixel6a_cloison_ba13_montants60.csv` se relit dans un an ;
`traces/test3.csv` non.

## Régler un seuil, la méthode

C'est la boucle de travail du projet. Elle n'a pas de raccourci.

1. **Enregistre une trace** sur le cas réel, avec les notes d'opérateur.
2. `dart run tool/rejoue_trace.dart traces/x.csv` — la trace passe dans les algorithmes
   courants, qui affichent ce qu'ils concluent, **avec les notes en regard**. C'est la
   confrontation qui fait le verdict : l'algorithme a-t-il vu ce que l'opérateur a vu ?
3. Change le seuil.
4. **Rejoue toutes les traces existantes, pas seulement celle qui t'a motivé.** Changer un seuil
   sans ça est le moyen le plus rapide de corriger un mur en cassant les neuf autres (M7.3).
5. Le commit qui change un seuil **nomme la trace qui le justifie**.

Une trace qui a servi à régler un seuil devient un test de non-régression. Si l'exécution est
trop lente pour la suite courante, garde-en un extrait représentatif dans `test/` et laisse la
trace complète dans `traces/`.

## Ce que le banc ne voit pas

Sois honnête sur ses limites, sinon il donne une fausse assurance :

- **Il ne voit que ce qui a été enregistré.** Un mur jamais traversé n'est pas couvert. Le lot 6
  demande explicitement une recette terrain sur au moins trois cloisons de constructions
  différentes.
- **Il rejoue une cadence, pas une latence.** Le comportement d'un filtre sur un appareil qui
  livre ses échantillons par paquets irréguliers ne se reproduit que si la trace elle-même porte
  cette irrégularité — donc si elle vient de cet appareil.
- **Il ne dit rien de l'ergonomie du geste.** Un algorithme qui détecte parfaitement sur une
  trace enregistrée par un développeur attentif peut échouer sur le balayage d'un utilisateur
  pressé. C'est la campagne de M7.1 qui le dit, pas le banc.
