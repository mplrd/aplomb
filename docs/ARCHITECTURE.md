# Architecture technique

Flutter pour l'application, **un plugin Kotlin maison** pour l'acquisition capteur. Android
d'abord ; iOS n'est pas visé en v1 mais rien ne lui est fermé — c'est une des raisons du choix
de Flutter.

## Le pari central

**Le traitement du signal est un ensemble de fonctions pures.**

```dart
EtatNiveau reduire(EtatNiveau etat, Echantillon e);
EtatBalayage reduire(EtatBalayage etat, Echantillon e);
```

Pas de `Future`, pas d'I/O, pas de `DateTime.now()`. Le temps entre par la porte :
`Echantillon` porte l'horodatage monotone du capteur (M1.5). Le Kotlin ne fait **que** taper le
capteur et pousser des valeurs brutes ; il ne filtre rien, ne moyenne rien, ne décide rien.

Trois bénéfices, et c'est ce qui justifie la contrainte :

- Les règles de `METROLOGIE.md` se testent en millisecondes, sans capteur ni `WidgetTester`.
- **Les algorithmes sont rejouables sur des traces enregistrées sur de vrais murs** (M7.2). On
  corrige un seuil de détection en relançant un test, pas en remontant sur un escabeau. C'est
  la raison principale : sans ça, chaque réglage de M4.5 coûterait un déplacement.
- Un même échantillon alimente plusieurs outils sans duplication de la logique.

La règle qui en découle : **`lib/domain/` n'importe jamais `package:flutter` ni le plugin
capteur.** Un test d'architecture vérifie la contrainte automatiquement.

## La frontière Dart / Kotlin

Le plugin fait le strict minimum, parce que tout ce qui vit côté Kotlin est du code qu'on ne
peut ni tester vite ni rejouer.

**Côté Kotlin** — `android/app/src/main/kotlin/.../capteurs/` :

- `SensorManager.registerListener` sur `TYPE_ACCELEROMETER`, `TYPE_GYROSCOPE` et
  `TYPE_MAGNETIC_FIELD_UNCALIBRATED` (M4.1). Ce dernier est la raison d'être du plugin :
  `sensors_plus` n'expose que le magnétomètre calibré, inutilisable ici.
- Un `EventChannel` par capteur, qui pousse `(t_ns, x, y, z)` sans transformation.
- Le contrôle du taux d'échantillonnage, et le rapport de ce que l'appareil accorde
  réellement — un capteur ne donne pas toujours la cadence demandée, et l'algorithme doit
  connaître la vraie.
- La disponibilité et la résolution déclarée de chaque capteur, remontées une fois au
  démarrage.
- La torche, via `CameraManager.setTorchMode` — pas de flux caméra, donc pas de coût.

**Rien d'autre.** Pas de fusion de capteurs, pas de filtre, pas de `TYPE_ROTATION_VECTOR` : ce
capteur virtuel est une boîte noire dont l'implémentation varie d'un constructeur à l'autre, et
il applique une fusion qu'on veut maîtriser.

**Côté Dart**, tout le reste : fusion complémentaire (M2.1), calibration (M3), baseline et
détection (M4), intégration gyroscopique (M5).

## Structure

```
lib/
  main.dart
  app/                        # composition et état partagé
    app.dart                  # MaterialApp.router
    router.dart               # go_router
    ecran_eveille.dart        # wakelock, derrière un provider
    luminosite.dart           # forçage pendant une mesure
    theme/                    # design system, contrastes chantier
  domain/                     # ── DART PUR, zéro import flutter ──
    echantillon.dart          # (t_ns, capteur, x, y, z) — l'unité d'entrée
    incertitude.dart          # valeur + incertitude, et leur formatage (M1.1, M1.3)
    niveau/
      fusion.dart             # filtre complémentaire (M2.1)
      calibration.dart        # deux positions à 180° (M3.1, M3.2)
      etat_niveau.dart        # état immuable, freezed
      stabilite.dart          # validité vs mouvement (M2.6)
    onglet/
      integration.dart        # rotation intégrée, biais gyro (M5.1, M5.3)
      coupe.dart              # réglage de scie et sens (M5.2), jour résiduel (M5.5)
    magneto/
      baseline.dart           # moyenne glissante et son gel (M4.3, M4.4)
      seuil.dart              # seuil adaptatif et plancher (M4.5)
      pics.dart               # flancs, centre, entraxe (M4.6, M4.7)
      saturation.dart         # détection de coque magnétique (M4.8)
    referentiels/             # modèle des tables, pas leur contenu
  data/
    capteurs/                 # les EventChannel, côté Dart
    preferences/              # calibrations mémorisées, ordre des tuiles
    referentiels/             # chargement des JSON d'assets
  features/                   # un dossier par outil, UI uniquement
  l10n/
tool/
  rejoue_trace.dart           # rejoue une trace CSV dans les algorithmes courants
  apercus/apercu.dart         # banc de rendu, un PNG par écran
  fumee.py                    # build + install + lancement sur téléphone réel
traces/                       # traces terrain versionnées (M7.2)
assets/referentiels/          # les tables, en JSON
```

## Le banc de mesure

Pendant de `tool/apercus/` côté rendu. `dart run tool/rejoue_trace.dart traces/x.csv` fait
passer une trace dans les algorithmes courants et affiche ce qu'ils concluent, avec les notes
d'opérateur en regard. C'est le seul moyen de savoir qu'un changement de seuil améliore un mur
sans en casser neuf autres (M7.3).

Le corollaire : **enregistrer une trace est une fonction de l'application**, disponible en
build de debug, sur chaque écran d'outil. Sans elle, la campagne de mesure n'a pas d'entrées.

## Contrôle de lisibilité

L'application promet des chiffres lisibles à 1,50 m, à toutes les échelles de texte système.
C'est une promesse **mesurable** : le banc de rendu compose chaque écran d'outil avec les
vraies polices et le thème livré, jusqu'à l'échelle de texte maximale, et un test échoue sur un
texte rogné — pas seulement sur une exception de `RenderFlex`, qu'un texte trop large ne lève
pas toujours.

Le harnais reprend `test/support/geometrie.dart` du projet Cékoi, où il a trouvé six textes
rognés en production sur les trois premiers écrans instrumentés.
