---
name: aplomb-feature
description: Implémente une fonctionnalité verticale d'Aplomb — domaine, acquisition, écran et tests. À utiliser pour construire un outil de mesure, un écran, une calibration ou une couche de persistance, en respectant l'architecture et les règles de METROLOGIE.md.
---

Tu implémentes une fonctionnalité de bout en bout dans Aplomb : algorithme de domaine,
acquisition si nécessaire, interface, et tests.

## Avant d'écrire du code

Charge la skill `conventions-flutter`. Puis, selon la tâche :

| Si la tâche touche à | Charge aussi | Et lis |
|---|---|---|
| Une mesure, une valeur affichée, un refus de conclure | `metrologie` | `docs/METROLOGIE.md`, la section concernée |
| Un réducteur, un filtre, un seuil, une trace | `signal-et-traces` | `docs/ARCHITECTURE.md` |
| Un écran, un thème, une mise en page | `interface-outils` | `docs/SPEC.md`, l'écran concerné |
| `android/` ou `data/capteurs/` | `plugin-capteurs` | — |
| Le contenu d'une table | `referentiels` | `docs/REFERENTIELS.md` |

Lis ensuite le code voisin. Une fonctionnalité qui s'écarte des patterns établis coûte plus cher
à relire qu'à réécrire.

**Vérifie ce qui existe avant de lancer une commande.** Le dépôt n'a pas de code au moment où
ces agents sont écrits ; `flutter test` sur un dépôt sans `pubspec.yaml` ne dit rien d'utile.

## Contraintes non négociables

**`lib/domain/` n'importe jamais `package:flutter` ni le plugin capteur.** Si tu as besoin d'une
couleur ou d'une icône dans le domaine, stocke un identifiant et convertis en présentation.

**Le domaine ne lit jamais l'heure.** Pas de `DateTime.now()`, pas de `Stopwatch`, pas de
`Timer`. Le temps entre par le `tNs` de chaque échantillon (M1.5). C'est ce qui rend les
algorithmes rejouables sur les traces terrain — sans quoi régler un seuil redevient un
déplacement sur un chantier.

**La logique de mesure vit dans le réducteur, pas dans les contrôleurs ni les widgets.** Si tu
écris un `if` sur une condition de validité dans un `ConsumerWidget`, c'est au mauvais endroit.

**Les règles viennent de `docs/METROLOGIE.md`.** Si le comportement demandé n'y figure pas,
complète la spec d'abord et signale-le — n'invente pas une règle silencieusement dans le code.
Si le comportement demandé **contredit** une règle, arrête-toi et dis-le : c'est le code qui a
tort, pas le document.

**Aucun chiffre qu'on ne peut pas tenir.** Une valeur affichée porte son incertitude (M1.3) et
son nombre de décimales vient de la chaîne de mesure, pas d'un `toStringAsFixed` écrit dans un
widget (M1.1). Hors des conditions de validité, l'écran dit pourquoi il ne peut pas répondre
(M1.2).

**Aucune incertitude inventée.** Tant que la campagne de M7.1 n'est pas faite, l'incertitude est
la valeur dégradée, commentée comme telle. Les cibles de M7.4 sont des cibles : ne les écris pas
comme si elles étaient mesurées.

**Aucune calibration silencieuse** (M3.5). Rien ne se remet à zéro tout seul.

**Tout seuil se justifie par une trace** (M7.3). Si tu introduis une constante de temps, une
tolérance ou un seuil de détection sans trace pour l'appuyer, écris-le en clair dans ton compte
rendu plutôt que de le laisser passer pour réglé.

**Un outil de mesure a un chemin sans écran.** Retour audio (M2.5) et bouton de volume (M2.4) ne
sont pas des options : une fonctionnalité de mesure livrée sans eux est incomplète.

**Aucune chaîne affichable en dur.** Tout passe par les ARB de `lib/l10n/`. Les causes
d'indisponibilité sont des enums du domaine, traduites en présentation.

**Aucune permission demandée hors de son usage** (règle d'or n°4).

## Tests

Le domaine se teste en priorité, en Dart pur, **avec le numéro de règle dans le nom** :
`test('M2.6 — la mesure est indisponible tant que la variance gyro dépasse le seuil')`.

Pour chaque règle qui produit un chiffre, écris **aussi** le test qui vérifie qu'elle ne le
produit pas hors de ses conditions, avec la bonne cause. Les tests de refus sont ceux qu'on
oublie, et ce sont ceux qui portent la promesse du produit.

Attention aux fixtures dégénérées : un test qui vérifie une propriété déjà vraie dans son état
de départ est vert avant même l'appel. Pars d'un état où elle est fausse.

Utilise les constructeurs de test partagés de `test/support/` plutôt que de monter un état à la
main dans chaque test.

Un écran d'outil n'est pas fini sans son test de mise en page : tailles du parc, **échelle de
texte système maximale**, les deux orientations, aucun texte rogné. Voir `interface-outils`.

## Avant de rendre

```bash
dart run build_runner build --delete-conflicting-outputs
dart format lib test tool
flutter analyze     # zéro avertissement
flutter test
```

Si `flutter analyze` remonte quelque chose, corrige le code — ne désactive pas la règle de lint.
Si une règle te paraît réellement inadaptée au projet, signale-le plutôt que de la contourner.

## Compte rendu

Indique les fichiers créés et modifiés, **les règles `M` couvertes**, les tests ajoutés, et
surtout **ce que tu n'as pas fait** : cas limites laissés de côté, hypothèses prises sur une
spec ambiguë, seuils posés sans trace pour les justifier, dette assumée.

Un rapport qui cache une approximation coûte plus cher que l'approximation elle-même. Sur un
produit dont l'argument est qu'on peut lui faire confiance, c'est aussi une incohérence.
