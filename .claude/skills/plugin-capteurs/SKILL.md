---
name: plugin-capteurs
description: La frontière Dart / Kotlin d'Aplomb — plugin d'acquisition capteur, TYPE_MAGNETIC_FIELD_UNCALIBRATED, EventChannel, cadence réelle, torche. Dit ce que le Kotlin a le droit de faire et surtout ce qu'il n'a pas le droit de faire. À charger avant de toucher à android/ ou à data/capteurs/.
---

# Le plugin capteurs

Aplomb embarque **un plugin Kotlin maison** plutôt qu'un paquet du pub. Ce n'est pas un choix de
confort : `sensors_plus` n'expose que le magnétomètre **calibré**, qui est inutilisable ici
(M4.1). C'est la raison d'être du plugin.

## Le principe

**Le Kotlin ne fait que taper le capteur et pousser des valeurs brutes.** Il ne filtre rien, ne
moyenne rien, ne décide rien, ne fusionne rien.

Tout ce qui vit côté Kotlin est du code qu'on ne peut ni tester vite ni rejouer sur une trace.
Chaque ligne de traitement qui y glisse est une ligne qui sort du banc de mesure — et donc un
réglage qui redevient un déplacement sur un chantier. La frontière est la contrainte la plus
facile à éroder du projet, parce qu'il est toujours tentant de « juste lisser un peu » à la
source.

## Le périmètre exact

Côté Kotlin, dans `android/app/src/main/kotlin/.../capteurs/` — et **rien d'autre** :

1. **`SensorManager.registerListener`** sur `TYPE_ACCELEROMETER`, `TYPE_GYROSCOPE` et
   `TYPE_MAGNETIC_FIELD_UNCALIBRATED`.
2. **Un `EventChannel` par capteur**, qui pousse `(t_ns, x, y, z)` sans transformation.
3. **Le contrôle du taux d'échantillonnage**, et le rapport de ce que l'appareil accorde
   **réellement**.
4. **La disponibilité et la résolution déclarée** de chaque capteur, remontées une fois au
   démarrage.
5. **La torche**, via `CameraManager.setTorchMode` — pas de flux caméra, donc pas de coût.

## Ce qui est interdit côté Kotlin

- **Toute fusion de capteurs.** Elle est en Dart (M2.1), où elle se teste et se rejoue.
- **Tout filtre, tout lissage, toute moyenne.** Même « juste pour enlever le bruit ».
- **`TYPE_ROTATION_VECTOR` et les autres capteurs virtuels.** Ce sont des boîtes noires dont
  l'implémentation varie d'un constructeur à l'autre, et qui appliquent une fusion qu'on veut
  maîtriser. Utiliser un capteur virtuel, c'est déléguer à Samsung une décision de métrologie.
- **`TYPE_MAGNETIC_FIELD`, le magnétomètre calibré.** Voir ci-dessous, c'est le piège central.
- **Toute décision de validité.** Le Kotlin ne sait pas si le téléphone bouge trop ; ce n'est pas
  sa question.
- **Toute conversion d'unité ou de repère.** Les valeurs remontent telles que le capteur les
  donne.

## Le piège central : uncalibrated, jamais calibré (M4.1)

Le capteur calibré applique une correction *hard iron* **adaptative**. Au bout de quelques
secondes, l'algorithme constructeur prend l'anomalie recherchée pour un biais à corriger et
**la fait disparaître**. L'outil de détection de montants s'éteint donc tout seul, exactement au
moment où l'utilisateur s'arrête sur ce qu'il cherche.

Le décalage constant dû aux aimants du téléphone lui-même n'est pas un problème : il est
constant, et la baseline glissante de M4.3 l'absorbe.

Deux conséquences opérationnelles :

- `TYPE_MAGNETIC_FIELD_UNCALIBRATED` remonte **six valeurs** : le champ non corrigé, puis
  l'estimation de biais du constructeur. On ne pousse que les trois premières, et on ne
  soustrait pas les trois autres — c'est précisément la correction qu'on refuse.
- **Vérifie la disponibilité du capteur à l'ouverture.** Tous les appareils ne l'exposent pas.
  Un appareil qui ne l'a pas n'a pas la fonction de détection ; il ne retombe **pas** sur le
  capteur calibré. Retirer l'outil et dire pourquoi vaut mieux qu'une détection qui s'éteint.

## Ce que le prototype a établi sur un vrai appareil

Relevé le 2026-08-28 sur un **Xiaomi Redmi 13C sous Android 15** — entrée de gamme, donc le bon
cas de test. Ces faits ne sont pas des suppositions, ils sortent de `traces/`.

**`SENSOR_DELAY_FASTEST` exige une permission.** Il vaut 0 µs, et depuis Android 12 toute
cadence au-delà de 200 Hz demande `HIGH_SAMPLING_RATE_SENSORS`. Sans elle,
`registerListener` lève une `SecurityException` qui **tue l'activité au premier `onResume`** —
un plantage au lancement, sur un build parfaitement vert.

C'est une permission de niveau **normal** : accordée à l'installation, aucun dialogue, aucune
contradiction avec la règle d'or n°4. Déclare-la au manifeste, ou demande une cadence explicite
en microsecondes.

**Le magnétomètre non calibré rend bien six valeurs.** Vérifié : les trois premières sont le
champ, les trois suivantes l'estimation de biais du constructeur — ici −119 / −585 / −143 µT.
Leur simple présence est le moyen le plus sûr de vérifier qu'on est sur le bon capteur, le
calibré n'en ayant que trois.

**L'offset constant n'est pas un problème, et c'est mesuré.** Le champ de base relevé était de
**640 µT**, treize fois le champ terrestre — il y a un aimant dans l'appareil. Le bruit, lui,
restait sous **1 µT** crête-à-crête au repos. M4.1 avait raison : ce qui compte est la
stabilité de l'offset, pas sa valeur, et la baseline de M4.3 l'absorbe.

**Beaucoup d'appareils d'entrée de gamme n'ont pas de gyroscope physique.** Celui-ci expose
`virtual_gyroscope | xiaomi`, reconstruit depuis l'accéléromètre et le magnétomètre ; son
accéléromètre est un `bma4xy` Bosch, un capteur trois axes seul, pas une centrale six axes.

Android **ne le signale par aucun drapeau** : le nom du capteur est le seul indice, et
l'heuristique sur `"virt"` dans `Sensor.getName()` est tout ce qu'on a. Sans conséquence pour
la détection magnétique, mais M2.1 ne peut pas fusionner avec une grandeur dérivée de ce
qu'elle doit stabiliser, et M5 ne peut pas intégrer une vitesse angulaire qui n'est pas
mesurée. Le plugin doit donc remonter **le nom et le fabricant** de chaque capteur, pas
seulement sa présence.

**MIUI bloque la réinstallation par ADB, pas la première installation.** `adb install -r` sur
une application déjà présente rend `INSTALL_FAILED_USER_RESTRICTED`, sans dialogue et sans
délai. Il faut désinstaller d'abord — ce qui **efface les données de l'application**, traces
comprises. Récupère toujours `getExternalFilesDir` avant. C'est une contrainte pour
`tool/fumee.py` au lot 8, pas seulement pour le proto : un test de fumée qui réinstalle
détruira les traces du même appareil.

## La cadence réelle n'est pas la cadence demandée

`registerListener` prend une cadence **souhaitée**. L'appareil accorde ce qu'il veut, et
l'intervalle entre deux échantillons varie au sein d'une même session.

Le plugin remonte donc ce que l'appareil accorde réellement, et le domaine s'en sert. Mais la
règle de fond reste celle de `signal-et-traces` : **le pas de temps se dérive de `t_ns`
échantillon par échantillon**, il ne se suppose jamais, même quand la cadence annoncée est
connue.

L'horodatage est monotone et **spécifique au capteur** : il ne se recale pas sur l'horloge
système, ne se convertit pas en millisecondes, ne se remet pas à zéro. C'est ce que M1.5 exige,
et c'est ce qui rend une trace rejouable à l'identique.

## Côté Dart — `data/capteurs/`

Cette couche transforme les `EventChannel` en un flux d'`Echantillon` typés, et **rien de plus**.
Pas de filtrage, pas de tri, pas de tampon intelligent. Si tu écris une moyenne ici, tu as
déplacé le problème d'un côté à l'autre de la frontière sans le résoudre.

Le flux est **unique et mêlé** : les échantillons des trois capteurs arrivent dans leur ordre
d'arrivée, chacun portant son type. C'est la forme réelle du flux et la forme du fichier de
trace — un flux reconstruit par capteur ne rejouerait pas ce qui s'est passé.

C'est aussi ici que se branche **l'enregistrement de trace** en build de debug : on écrit ce qui
passe, sans transformation, au format CSV de M7.2.

## Saturation et coque magnétique (M4.8)

Une coque magnétique, un anneau MagSafe ou un stylet aimanté saturent le capteur et rendent la
fonction inopérante. La **détection** de cette situation est en Dart — norme aberrante, ou
plancher de bruit anormal — mais elle a besoin de valeurs brutes pour exister. C'est un argument
de plus pour ne rien traiter côté Kotlin : un lissage à la source masquerait précisément le
symptôme.

L'application demande alors de retirer la coque, plutôt que de laisser croire à un mur sans
métal.

## Torche

`CameraManager.setTorchMode`, sans flux caméra. La permission est demandée **à l'ouverture de la
lampe et nulle part ailleurs** (règle d'or n°4), et un refus laisse les deux modes écran
fonctionnels — l'écran le dit.

## Le prototype magnétomètre

Le premier Kotlin du projet n'est pas ce plugin : c'est le **prototype jetable** du point de
bascule (`ROADMAP.md`), qui vient avant le lot 1. Il enregistre des traces au format M7.2 et
n'affiche rien de joli.

Ne le confonds pas avec le plugin, et n'essaie pas de le faire évoluer en plugin : son seul
livrable durable est ses traces, qui deviennent les premières entrées de `traces/` et restent
utiles longtemps après lui.

## Tester ce qui ne se teste pas vite

Le Kotlin ne se rejoue pas. La parade n'est pas d'écrire des tests d'instrumentation lourds,
c'est de **garder la surface minuscule** : cinq responsabilités, aucune décision. Ce qui reste à
vérifier tient dans un contrôle manuel au premier lancement sur un appareil neuf —
disponibilité, cadence réelle, six valeurs sur le magnétomètre non calibré — et ce contrôle
produit une trace, qu'on garde.
