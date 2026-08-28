# Roadmap

Découpage en lots livrables et testables indépendamment. Chaque lot laisse l'application dans
un état utilisable sur un chantier — c'est le critère, et il est plus exigeant qu'« ça
compile ».

## Où on en est

| Lot | État |
|---|---|
| 0 — Outillage | Dépôt, CI, `.claude/` et prototype en place ; banc de rejeu et harnais de rendu à monter |
| 1 — Fondations | À faire |
| 2 — Niveau et calibration | À faire |
| 3 — Coupe d'onglet | À faire |
| 4 — Lampe | À faire |
| 5 — Référentiels | À faire ; contenu à rédiger et sourcer |
| 6 — Détection magnétique | **Conditionné au prototype** — voir ci-dessous |
| 7 — Monétisation | À arbitrer |
| 8 — Publication | À faire |

## Le point de bascule : le prototype magnétomètre

**À faire avant le lot 1, pas avant le lot 6.** La détection magnétique est la fonction
différenciante du produit, et elle repose sur une hypothèse physique qui n'a jamais été
vérifiée sur les murs concernés ni sur les appareils concernés. Une heure de Kotlin jetable
répond à la question ; six semaines de développement plus tard, la réponse coûterait le
positionnement du produit.

Ce que le prototype doit établir, dans cet ordre :

1. Le magnétomètre de l'appareil de développement expose bien
   `TYPE_MAGNETIC_FIELD_UNCALIBRATED`, et à quelle cadence réelle.
2. Un montant métallique de cloison produit une anomalie **franchement au-dessus du bruit**,
   au contact.
3. Une vis de placo seule aussi, ou non — c'est ce qui décide si l'outil fonctionne sur
   ossature bois.
4. L'anomalie reste détectable à travers une plaque de 13 mm, et disparaît à quelle distance.
5. Le bruit de fond dans une pièce ordinaire (radiateur, dalle, meubles) laisse un rapport
   signal/bruit exploitable.

**Ce prototype n'est pas du code d'application.** Il enregistre des traces au format M7.2 et
n'affiche rien de joli. Ses traces sont les premières entrées de `traces/`, et elles restent
utiles longtemps après lui.

L'outil est dans `proto/magnetometre/`. Le mode opératoire — installation, ordre des cinq
relevés, ce qui invalide un relevé — et les **seuils de décision** sont dans son README. Le
repère est le sigma du bruit mesuré sur les segments annotés « rien », parce que c'est celui de
M4.5 ; l'essentiel tient en une ligne : moins de 3 σ pour un montant au contact et la fonction
est morte, entre 3 et 10 σ elle marcherait au banc et décevrait sur un chantier.

### Où en est l'essai — au 2026-08-28

Premier relevé mené sur un **Xiaomi Redmi 13C, Android 15**, entrée de gamme. Trace annotée
dans `traces/`.

| Question | État |
|---|---|
| 1 — capteur et cadence | **Répondue, favorable.** `TYPE_MAGNETIC_FIELD_UNCALIBRATED` présent (Memsic mmc56x3x), **100 Hz réels**, résolution 0,0976 µT, plage ±3000 µT. |
| 2 — montant au contact | **Partielle.** Sur objets ferreux de table, pas encore sur un mur : stylo à 32 σ, batterie de cigarette électronique à 128 σ. Plancher de bruit **sous 1 µT**. Il reste à le faire sur une cloison. |
| 3 — vis seule | Non menée. |
| 4 — portée à 13 mm | **Non menée, et c'est la question qui reste ouverte.** Le champ décroît comme le cube de la distance : un objet au contact ne préjuge pas d'un montant derrière une plaque. |
| 5 — pièce ordinaire | Non menée. |

Rien n'infirme l'hypothèse à ce stade, et la marge est large — deux ordres de grandeur entre le
signal d'un objet au contact et le seuil à 3 σ. Mais **le point de bascule n'est pas levé** :
seul un relevé sur cloison, avec cales d'épaisseur, peut le lever.

Un fait sans rapport avec le magnétomètre est sorti du même dump, et il touche deux autres
lots : **cet appareil n'a pas de gyroscope physique**, seulement un `virtual_gyroscope`
reconstruit par le constructeur. M2.1 ne peut pas fusionner avec une grandeur dérivée de ce
qu'elle doit stabiliser, et M5 ne peut pas intégrer une vitesse angulaire qui n'est pas mesurée.
Le périmètre n'est pas réduit pour autant — le parc ne se déduit pas d'un téléphone — mais **ce
que l'application affiche sur un appareil sans gyroscope reste à arbitrer**, et M1.2 donne la
direction : refuser de conclure plutôt que conclure mal. Voir la skill `plugin-capteurs`.

Si la réponse est non, `SPEC.md` et `METROLOGIE.md` perdent leur section 4 et le produit reste
bon — il perd son argument le plus original, pas sa raison d'être.

## Lot 0 — Outillage

Dépôt, gitflow, CI (`analyze`, `format --set-exit-if-changed`, `test`, build de release),
`.gitattributes`, modèle de PR, agents et compétences `.claude/`. Banc de rendu et harnais de
géométrie repris de Cékoi. `tool/rejoue_trace.dart` et le format de trace, **avant** le premier
algorithme : un algorithme écrit sans son banc se règle à l'œil et ne se corrige plus.

## Lot 1 — Fondations

Coquille de l'application : thème chantier, navigation, accueil, wakelock, forçage de
luminosité. **Le plugin capteurs Kotlin**, avec sa remontée de disponibilité et de cadence
réelle. L'enregistrement de trace en build de debug. Rien qui mesure encore.

## Lot 2 — Niveau et calibration

Le cœur du produit, et le lot qui doit être irréprochable avant qu'un seul autre commence.
Fusion (M2.1), les deux modes de pose (M2.2), calibration deux positions (M3), verrouillage
(M2.4), retour audio (M2.5), invalidation au mouvement (M2.6), inclinomètre au-delà de 10°
(M2.7).

**Livrable de fin de lot : la campagne de mesure de M7.1**, sur au moins trois appareils. Les
incertitudes affichées sortent de là et de nulle part ailleurs. Tant qu'elle n'est pas faite,
l'application affiche l'incertitude dégradée.

## Lot 3 — Coupe d'onglet

Intégration gyroscopique et estimation de biais (M5.1, M5.3), formule et sens de coupe (M5.2),
refus hors conditions (M5.4), jour résiduel (M5.5), plage de scie (M5.6). Le lot le plus court
en code et le plus long en réglage : la tolérance de M5.4 se cale sur des traces, pas sur une
intuition.

## Lot 4 — Lampe

Quatre modes, permission caméra à l'ouverture, repli propre sur refus. Une journée.

## Lot 5 — Référentiels

Modèle de données, chargement des JSON, écrans de consultation, affichage de la source (M8.6
et `REFERENTIELS.md`). **Le goulot est la rédaction et le sourçage du contenu, pas le code.**
Il commence donc tôt et en parallèle, comme le contenu de Cékoi.

## Lot 6 — Détection magnétique

Conditionné au prototype. Baseline et gel (M4.3, M4.4), seuil adaptatif (M4.5), flancs et
centre (M4.6), trace défilante et entraxe (M4.7), détection de saturation (M4.8), localisation
de la puce (M4.9), calque NF C 15-100 (M8.6).

Ce lot ne se valide pas en test unitaire seul : il demande une **recette terrain sur au moins
trois cloisons de constructions différentes**, dont une sur ossature bois et une sur ossature
métallique.

## Lot 7 — Monétisation

À arbitrer en temps voulu.

## Lot 8 — Publication

Icône, écran de lancement, signature, fiche store, pages légales, `tool/fumee.py` avant tout
artefact livré.

## Reporté après la v1

- **Le carnet de mur** — photos horodatées et localisées par pièce, prises avant de refermer
  une cloison ou de carreler, pour savoir où passent les gaines deux ans plus tard. Zéro
  capteur, valeur d'usage très élevée. C'est le premier candidat pour la v2, et probablement
  la meilleure idée du projet après le niveau lui-même.
- Inventaire de quincaillerie.
- Fil à plomb en surimpression caméra.
- Export des mesures d'une pièce.
- i18n de l'interface (pas des référentiels, voir règle d'or n°6).
- iOS.
