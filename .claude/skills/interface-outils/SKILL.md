---
name: interface-outils
description: Dessiner les écrans d'Aplomb pour un usage sur chantier — lisibilité à 1,50 m, cibles surdimensionnées, thème sombre, chemin sans écran, wakelock et luminosité — et prouver que la promesse tient : banc de rendu et harnais de géométrie. À charger avant d'écrire un écran, un thème ou un test de mise en page.
---

# Écrans d'outil

`docs/SPEC.md` décrit les écrans. Ce document dit comment on les dessine, et surtout **comment
on prouve qu'ils tiennent leur promesse** — parce que « lisible à 1,50 m » est une promesse
mesurable, et qu'elle ne s'estime pas.

## Le contexte d'usage décide de tout

Aplomb ne s'utilise pas assis dans un canapé. Il s'utilise **une main occupée, l'écran loin des
yeux, souvent en équilibre**. Chaque décision d'interface se juge là-dessus, et pas sur ce qui
est joli sur un écran de développement à 40 cm.

| Contrainte réelle | Ce que ça impose |
|---|---|
| Mains sales, plâtreuses ou gantées | Aucun geste fin, aucun appui long, aucun glissement précis. Cibles très au-delà des 48 dp habituels. |
| Écran hors de portée du regard | Chiffres critiques lisibles à 1,50 m, et **chemin sans écran** pour tout outil de mesure. |
| Chantier mal éclairé | Thème sombre par défaut, contrastes poussés, luminosité forcée pendant une mesure. |
| Une seule main | Toute action indispensable dans le tiers inférieur, atteignable au pouce des deux côtés. |
| L'orientation tourne, et c'est voulu | Poser le téléphone sur la tranche est un mode de mesure (M2.2), pas un accident. |
| On ne lit pas, on regarde | Aucune phrase à lire pendant une mesure. Les explications vivent dans l'aide de l'outil. |

## Le chiffre est l'écran

Sur un écran de mesure, **l'écart occupe la majorité de la hauteur**. Ce n'est pas une figure de
style : c'est la seule chose que l'utilisateur regarde, et il le fait de loin.

L'ordre de priorité visuelle ne change jamais :

1. **La valeur**, avec son signe et son unité, en très grand.
2. **L'incertitude**, juste au-dessous, en petit (M1.3).
3. **Une représentation graphique** — bulle sur deux axes, trait de fuite sur un axe — qui donne
   le sens de l'écart avant même que l'œil ait lu le chiffre.
4. **Le mode courant**, nommé, discret mais permanent (M2.2). Une bascule silencieuse au mauvais
   moment fait lire une valeur pour une autre.
5. **L'état de calibration**, s'il manque (M3.4), en invite persistante — pas un message vu une
   fois au premier lancement.

Deux comportements qui sont délibérément brutaux, et qu'il ne faut pas adoucir :

**Quand le téléphone bouge, le chiffre disparaît** et laisse la place à un mot — « stabilise ».
Pas un grisage, pas un fondu : un chiffre qui vacille se lit quand même, et c'est exactement ce
qu'on ne veut pas.

**Une mesure verrouillée s'affiche sur un fond franchement différent.** On doit voir en un
dixième de seconde qu'on regarde une valeur figée et non la mesure vivante. Un liseré ne suffit
pas.

## Le chemin sans écran

Le retour audio (M2.5) et le verrouillage au bouton de volume (M2.4) ne sont pas des options
d'accessibilité, ce sont **le mode d'emploi principal** (règle d'or n°5). Un écran d'outil de
mesure sans son chemin sans écran est incomplet, même s'il est beau.

- Le bip dont la fréquence de répétition augmente en approchant de zéro est **la fonction qui
  décide qu'on garde l'application** : elle permet de poser une étagère sans regarder l'écran.
- Il est coupable, et coupé par défaut si le téléphone est en mode silencieux.
- Il se coupe et se rétablit **d'un tap sur une cible large**, sans passer par les réglages : on
  l'allume en montant sur l'escabeau, on l'éteint en redescendant.
- Le bouton de volume est le chemin principal du verrouillage ; le bouton « Verrouiller » à
  l'écran le double, il ne le remplace pas.

## Thème, wakelock, luminosité

- **Sombre par défaut**, contrastes poussés bien au-delà des minima. Le thème vit dans
  `app/theme/`.
- **`wakelock` actif sur tout écran d'outil**, relâché en revenant à l'accueil. Un téléphone qui
  s'éteint pendant qu'on aligne une étagère fait recommencer le geste entier.
- **Luminosité forcée pendant une mesure**, restaurée en sortant.
- Ces trois-là vivent dans `app/`, derrière des providers, pas dupliqués dans chaque feature.
- L'écran de niveau **ne pivote pas son contenu** quand le téléphone bascule : il change de mode,
  et il le dit.

## L'accueil

Une grille de grandes tuiles, une par outil. **Rien d'autre** : pas de bandeau, pas de
nouveauté, pas de carrousel. On ouvre Aplomb en sachant déjà ce qu'on vient y faire.

Les tuiles se réordonnent par fréquence d'usage — préférence locale, jamais synchronisée,
réinitialisable. Une pastille discrète signale les outils qui demandent une calibration jamais
faite (M3.4, M4.9, M6.2) : c'est le seul endroit où on peut le dire sans interrompre une mesure.

## Prouver la lisibilité

C'est la partie qui distingue une intention d'une promesse. Deux outils, deux rôles distincts.

### Le banc de rendu — `tool/apercus/apercu.dart`

Compose chaque écran avec les vraies polices et le thème livré, et rend **un PNG par écran**.

```bash
flutter test tool/apercus/apercu.dart --update-goldens
```

Ce n'est **pas** une suite de non-régression : aucune assertion, rien à casser. C'est un banc
qu'on regarde — le seul moyen de contrôler la cohérence visuelle d'un écran à l'autre sans
réinstaller l'application à chaque essai. Sur Cékoi, il a trouvé en une passe un bouton blanc
oublié, un bouton flottant cerné de noir et un écran sans surface : aucun test fonctionnel ne
voit ces défauts-là.

Deux détails repris tels quels, et qui ont chacun coûté une séance :

- **Il vit hors de `test/` exprès.** `matchesGoldenFile` échoue quand l'image de référence
  manque, et ces images ne sont pas versionnées — elles dépendent du moteur de rendu de la
  machine. Dans `test/`, il rendrait `flutter test` rouge sur tout clone neuf.
- **Le chemin du fichier est nécessaire.** `flutter test tool/apercus`, avec le seul dossier,
  retombe silencieusement sur toute la suite de `test/`.

### Le harnais de géométrie — `test/support/geometrie.dart`

Repris de Cékoi, où il a trouvé six textes rognés en production sur les trois premiers écrans
instrumentés. Il tient trois fonctions :

```dart
poserEcran(tester, taille: …, echelleTexte: …);  // taille d'écran et agrandissement système
aucunTexteRogne(tester);                          // aucun texte plus large que sa boîte
resteCentre(tester, cible);                       // un élément reste où il doit être
```

**Le défaut qu'il attrape est silencieux.** Un débordement de `RenderFlex` remonte comme
exception et se voit. Un texte trop large pour sa boîte est simplement **rogné**, et l'écran
reste vert : il ne se découvre qu'en regardant l'écran avec le bon réglage système. C'est le
pire des deux.

Trois réserves à connaître avant de s'y fier :

- **Il faut les vraies polices.** La police de secours de `flutter test` rend chaque glyphe
  comme un carré de la taille du corps : mesuré sur Cékoi, « 36 » réclame 45,9 px en Roboto
  contre 79,2 px en Ahem, un rapport de 1,7. Une assertion de largeur qui tourne dessus invente
  des débordements — c'est arrivé. `exigerLesVraiesPolices()` doit échouer bruyamment si elles
  manquent, jamais retomber sur Ahem en silence.
- **Il ne voit pas un enfant qui peint hors de son parent.** `RenderTable` écrête sa propre
  boîte et peint ses cellules par-dessus ; les cellules obtiennent la place qu'elles demandent,
  donc le harnais les trouve saines. Les tables de référentiels ont besoin de leur propre
  contrôle.
- **Les mesures valent pour la police de la plateforme**, donc pour Roboto, donc pour Android.
  iOS pousse l'agrandissement plus loin.

### Ce qu'on exige d'un écran d'outil

Un écran d'outil n'est pas fini tant qu'un test ne le passe pas :

- aux tailles d'écran du parc visé, **dont un petit téléphone d'entrée de gamme** ;
- **jusqu'à l'échelle de texte système maximale** — c'est là que tout casse, et un utilisateur
  qui lit son écran à bout de bras a de bonnes raisons de l'avoir montée ;
- dans les **deux orientations**, puisque la tranche est un mode de mesure ;
- sans aucun texte rogné.

La règle sur les tailles tactiles se teste de la même façon : la cible du bouton audio et celle
du verrouillage se mesurent, elles ne s'estiment pas à l'œil sur une maquette.

## Les référentiels ont une règle à eux

**Chaque table affiche sa source normative en pied d'écran**, lisible, pas en note de bas de
page. Une charge admissible de cheville sans sa source est une valeur que personne ne peut
vérifier, et sur laquelle quelqu'un va accrocher un meuble haut.

L'entrée se fait par la question — « J'accroche quoi, sur quel mur ? » — pas par le nom de la
table. La table complète reste atteignable pour qui la cherche. Voir la skill `referentiels`.

## Ce qui n'a pas sa place dans un écran d'outil

- Une phrase à lire pendant la mesure.
- Un stroboscope ou un SOS clignotant dans la lampe : ce sont les fonctions qui font ressembler
  une caisse à outils à une application gratuite.
- Une animation qui retarde l'affichage d'une valeur.
- Un chiffre formaté à l'écran par un `toStringAsFixed` : les décimales viennent du domaine
  (M1.1).
