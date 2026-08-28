# Spécification fonctionnelle

Les règles de mesure ne sont pas répétées ici : elles sont dans `METROLOGIE.md`, référencées
par leur numéro (M2.4, M4.7…). Ce document décrit les écrans et les parcours.

## Contexte d'usage

C'est ce qui doit guider toutes les décisions d'interface. Aplomb ne s'utilise pas assis dans
un canapé : il s'utilise **une main occupée, l'écran loin des yeux, souvent en équilibre**.
Concrètement :

- **Les mains sont sales, plâtreuses ou gantées.** Aucun geste fin, aucun appui long, aucun
  glissement précis. Les cibles tactiles sont surdimensionnées, très au-delà des 48 dp
  habituels.
- **L'écran est souvent hors de portée du regard.** Le téléphone est plaqué contre un mur
  au-dessus de la tête, ou posé sur une étagère qu'on tient à deux mains. Deux conséquences
  structurantes : les chiffres critiques doivent être **lisibles à 1,50 m**, et tout outil de
  mesure doit avoir un **chemin sans écran** — le retour audio (M2.5) et le verrouillage au
  bouton de volume (M2.4) ne sont pas des options d'accessibilité, ce sont le mode d'emploi
  principal.
- **Un chantier est mal éclairé.** Thème sombre par défaut, contrastes poussés, luminosité
  forcée au maximum pendant une mesure.
- **L'écran ne doit jamais s'éteindre pendant une mesure.** `wakelock` actif sur tout écran
  d'outil, relâché en revenant à l'accueil. Un téléphone qui s'éteint pendant qu'on aligne une
  étagère fait recommencer le geste entier.
- **Une seule main est disponible.** Toute action indispensable est atteignable au pouce, dans
  le tiers inférieur de l'écran, quel que soit le côté.
- **L'orientation tourne, et c'est voulu.** Poser le téléphone sur la tranche contre un mur est
  un mode de mesure à part entière (M2.2). Les écrans d'outils sont donc conçus pour les deux
  orientations — et l'écran de niveau **ne pivote pas son contenu** quand le téléphone bascule :
  il change de mode, et il le dit.
- **On ne lit pas, on regarde.** Les écrans d'outils ne portent aucune phrase à lire pendant la
  mesure. Les explications vivent dans l'aide de l'outil, atteignable mais jamais sur le chemin.

## Accueil

Une grille de grandes tuiles, une par outil. Rien d'autre : pas de bandeau, pas de nouveauté,
pas de carrousel. On ouvre Aplomb en sachant déjà ce qu'on vient y faire, et le chemin le plus
court est un tap sur une cible énorme.

**Les tuiles se réordonnent par fréquence d'usage.** Préférence locale, jamais synchronisée,
réinitialisable depuis les réglages.

Une pastille discrète signale les outils qui **demandent une calibration jamais faite** (M3.4,
M4.9, M6.2) : c'est le seul endroit où on peut le dire sans interrompre une mesure.

## Écran de niveau

L'écran le plus important de l'application. Il ne contient rien d'autre que :

- **L'écart, en très grand**, avec son signe et son unité. Seul élément qui compte, il occupe
  la majorité de la hauteur. Lisible à 1,50 m — ce qui se mesure au banc de rendu, et ne
  s'estime pas.
- **L'incertitude**, juste au-dessous, en petit (M1.3).
- **Une représentation graphique** — bulle sur deux axes à plat, trait de fuite sur un axe à la
  tranche — qui donne le sens de l'écart avant même que l'œil ait lu le chiffre.
- **Le mode courant**, nommé, discret mais permanent (M2.2).
- **L'état de calibration**, s'il manque (M3.4).

Un seul bouton : **Verrouiller**. Il double le bouton de volume, qui reste le chemin principal
(M2.4). Une mesure verrouillée s'affiche sur un fond franchement différent — on doit voir en un
dixième de seconde qu'on regarde une valeur figée et non la mesure vivante.

Le retour audio se coupe et se rétablit d'un tap sur une cible large, sans passer par les
réglages : on l'allume en montant sur l'escabeau, on l'éteint en redescendant.

**Quand le téléphone bouge (M2.6), le chiffre disparaît** et laisse la place à un mot —
« stabilise » — plutôt qu'à une valeur qui danse. C'est délibérément plus brutal qu'un grisage :
un chiffre qui vacille se lit quand même, et c'est exactement ce qu'on ne veut pas.

## Calibration du niveau

Trois écrans, pas davantage, et **atteignable depuis l'écran de niveau lui-même** — pas
seulement depuis les réglages. Personne ne va dans les réglages pendant un chantier.

1. **Pose le téléphone sur une surface plane, n'importe laquelle.** L'écran insiste sur
   *n'importe laquelle* : la tentation naturelle est de chercher une surface de niveau, ce que
   la méthode n'exige pas (M3.1) et ce qui découragerait la moitié des utilisateurs.
2. **Tourne-le d'un demi-tour, au même endroit.** Une illustration animée, parce que « demi-
   tour » se comprend de trois façons et qu'une seule est la bonne.
3. **Résultat** : le biais corrigé, en degrés, et la nouvelle incertitude. Montrer le biais
   n'est pas de la coquetterie technique — c'est ce qui démontre à l'utilisateur que son
   téléphone affichait faux jusqu'ici, et c'est l'argument qui le fait rester.

L'écran de résultat rappelle que la calibration vaut pour la coque en place (M3.3).

## Coupe d'onglet

Trois temps, guidés, sans texte à lire pendant le geste :

1. **Téléphone à plat contre la première face.** L'écran attend l'immobilité et en profite pour
   estimer le biais du gyroscope (M5.3). Une jauge montre qu'il se passe quelque chose.
2. **Pivote jusqu'à la seconde face.** L'écran affiche la rotation en cours, en grand, et
   surveille le plan (M5.4) : s'il dérape, il le dit **pendant**, pas après.
3. **Résultat**, dans cet ordre de priorité visuelle : le **réglage de scie** en très grand,
   l'angle du coin en dessous, et le sens de la coupe — rentrant ou saillant — sous forme d'un
   schéma des deux pièces, pas d'un mot (M5.2). Le mot « rentrant » se confond ; un dessin de
   deux plinthes qui se rejoignent, non.

Le jour résiduel en millimètres (M5.5) est affiché en pied d'écran, avec la hauteur de plinthe
comme réglage — 100 mm par défaut, mémorisé d'une mesure à l'autre : on pose toute une pièce
avec la même plinthe.

Si le réglage sort de la plage d'une scie (M5.6), le résultat le dit **à la place du chiffre**,
et propose la solution de repli.

## Détection magnétique

L'écran est une **bande de trace qui défile** (M4.7), pas un cadran. Elle occupe la largeur, se
lit de droite à gauche, et les pics y restent visibles après le passage — c'est ce qui fait la
différence entre « il y a quelque chose » et « il y a trois montants à 60 cm ».

Au-dessus, le **réticule** rappelant où se trouve la puce dans l'appareil (M4.9). Au-dessous,
l'entraxe détecté et la position annoncée du montant suivant, dès que trois pics le permettent.

Le retour audio suit la même logique que le niveau : la hauteur monte avec le signal. Il est
indispensable ici, parce que l'utilisateur regarde son mur et sa main, pas l'écran.

**La table de M4.10 est affichée en toutes lettres au premier lancement de l'outil** et reste
accessible d'un tap permanent. Elle n'est pas dans une aide qu'on ne lit pas : c'est le contrat
de la fonction.

Le calque des **zones NF C 15-100** (M8.6) se superpose à la trace, activable d'un tap. Il ne
mesure rien, et il le dit.

## Lampe

Quatre modes, sur quatre cibles énormes : **flash**, **écran blanc** pleine luminosité (pour un
éclairage diffus, dans un placard ou sous un évier), **écran rouge** (vision nocturne, tableau
électrique de nuit), **lumière fixe forte**.

Aucun stroboscope, aucun SOS clignotant : ce sont les fonctions qui font ressembler une caisse à
outils à une application gratuite.

La permission caméra est demandée **à l'ouverture de la lampe** et nulle part ailleurs (règle
d'or n°4). Un refus laisse les deux modes écran fonctionnels, et le dit.

## Référentiels

Une liste de tables, chacune un écran. Contenu et sources dans `REFERENTIELS.md`.

La règle d'interface est unique, et elle est sévère : **chaque table affiche sa source
normative en pied d'écran**, lisible, pas en note de bas de page. Une charge admissible de
cheville sans sa source est une valeur que personne ne peut vérifier, et sur laquelle quelqu'un
va accrocher un meuble haut.

L'entrée se fait par la question, pas par la table : « J'accroche quoi, sur quel mur ? » plutôt
que « Table des charges admissibles ». La table complète reste atteignable pour qui la cherche.

## Réglages

Unités (degrés / pourcent, mm / pouces), retour audio, retour haptique, thème, recalibrations
(niveau, magnétomètre, gabarit), réinitialisation de l'ordre des tuiles, mentions légales.

**Pas de compte, pas de synchronisation, pas de sauvegarde en ligne** — il n'y a donc aucune
section les concernant, et c'est visible en creux.

## Ce qui est explicitement hors périmètre v1

Refusés, et non reportés — voir `METROLOGIE.md` section 8, qui explique pourquoi : mesure de
distance, sonomètre en dB, détection de câbles électriques, détection de montants non
métalliques.

Reportés, voir `ROADMAP.md` : le **carnet de mur** (photos horodatées des gaines avant fermeture
d'une cloison), l'inventaire de quincaillerie, le fil à plomb en surimpression caméra, l'export
des mesures, l'i18n de l'interface.
