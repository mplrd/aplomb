# Aplomb

Caisse à outils de bricolage pour Android. Un niveau à bulle qui est **réellement calibré**,
un calculateur de coupe d'onglet, une détection d'ossature métallique, une lampe, et les tables
de référence qu'on cherche sur son téléphone au milieu d'un chantier.

**100 % hors ligne. Aucune publicité. Aucune permission de localisation. Aucun compte.**

## Le parti pris

Un niveau à bulle, c'est cinquante lignes de code. Ce qui est difficile, c'est qu'il soit
*juste* — et les applications existantes échouent sur trois points précis, tous corrigeables :

- **Elles ne se calibrent pas.** Un capteur porte un biais de montage, et la coque n'est pas
  plane : elles affichent 0,8° sur une table parfaitement de niveau.
- **Elles lisent l'accéléromètre brut.** Les chiffres sautillent, faute de fusion avec le
  gyroscope.
- **Elles sont conçues pour un bureau.** Sur un chantier, les mains sont sales, l'écran est à
  1,50 m et les deux mains tiennent l'étagère.

Aplomb ajoute une quatrième exigence, qui est la vraie : **ne jamais afficher un chiffre qu'on
ne peut pas tenir.** Pas de décimale au-delà de la résolution réelle, pas de mesure sans son
incertitude, et un refus explicite de conclure hors des conditions de validité. L'application
dit aussi, en clair et dans l'écran concerné, ce qu'elle **ne sait pas** détecter — les câbles
électriques en premier lieu.

## Documentation

Ce dossier ne contient que le cahier des charges. Il n'y a pas de code, et rien n'est décidé
au-delà de ce qui y est écrit.

| Document | Ce qu'il contient |
|---|---|
| [`docs/METROLOGIE.md`](docs/METROLOGIE.md) | **La source de vérité de tout ce qui mesure** : algorithmes, calibrations, précisions annoncées, et ce que l'application refuse de prétendre. |
| [`docs/SPEC.md`](docs/SPEC.md) | Contexte d'usage sur un chantier, écrans, parcours. |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Structure de code visée, et frontière entre les couches. |
| [`docs/ROADMAP.md`](docs/ROADMAP.md) | Découpage en lots, et le point de bascule à lever avant tout le reste. |
| [`docs/REFERENTIELS.md`](docs/REFERENTIELS.md) | Guide de rédaction des tables de référence et format de livraison. |

## Avant d'écrire une ligne de code

Une hypothèse conditionne le périmètre : la détection d'ossature au magnétomètre. Elle n'a
jamais été vérifiée, ni sur les murs concernés ni sur les appareils concernés.
`docs/ROADMAP.md`, section « Le point de bascule », dit pourquoi la question se pose avant tout
le reste ; le protocole d'essai et les seuils de décision sont dans
[`proto/magnetometre/README.md`](proto/magnetometre/README.md), avec l'outil qui produit les
traces.

Si l'essai échoue, la section 4 de `METROLOGIE.md` et l'écran correspondant de `SPEC.md`
disparaissent, et le produit reste bon — il perd son argument le plus original, pas sa raison
d'être.
