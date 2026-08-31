# Règles canoniques de mesure

**Ce document est la source de vérité de tout ce qui mesure.** Toute implémentation doit s'y
conformer ; en cas de contradiction avec du code existant, c'est le code qui a tort. Chaque
règle numérotée est directement testable — les tests du domaine référencent ces numéros.

Les écrans et les parcours ne sont pas ici : ils sont dans `SPEC.md`, qui référence ces règles
par leur numéro sans les répéter.

---

## 1. Principes

Une application de mesure sur téléphone se juge sur une seule chose : **est-ce qu'on peut lui
faire confiance ?** Tout le reste en découle. Les concurrentes échouent non pas parce que
leurs capteurs sont mauvais, mais parce qu'elles affichent sans réserve des valeurs qu'elles
n'ont pas.

**M1.1** — **Aucune valeur n'est affichée au-delà de la résolution que la chaîne de mesure
peut tenir.** Le nombre de décimales est une propriété de l'outil, jamais un choix
d'affichage. Deux décimales sur un niveau de téléphone sont un mensonge : elles suggèrent une
précision de 0,01° là où la vraie est deux ordres de grandeur au-dessus.

**M1.2** — **L'application refuse de conclure plutôt que de conclure mal.** Chaque outil
définit ses conditions de validité (mouvement résiduel, durée, saturation, calibration
absente). Hors de ces conditions, l'écran affiche pourquoi il ne peut pas répondre, et ce
qu'il faut faire pour qu'il puisse. Un tiret n'est jamais moins utile qu'un chiffre faux.

**M1.3** — **Toute mesure affichée porte son incertitude**, sous une forme lisible par un
bricoleur et non par un métrologue : « 1,4° ± 0,2 » et non « u = 0,17 (k=1) ».

**M1.4** — Les précisions annoncées dans l'application sont **mesurées sur un parc réel
d'appareils**, jamais reprises d'une fiche technique de capteur. Voir la section 7.

**M1.5** — Le temps n'est jamais lu par le domaine. Chaque échantillon porte son horodatage,
fourni à l'acquisition. C'est ce qui rend une trace rejouable à l'identique.

---

## 2. Niveau et inclinomètre

**M2.1** — L'inclinaison ne se calcule **jamais sur l'accéléromètre seul**. La fusion
accéléromètre + gyroscope (filtre complémentaire, l'accéléromètre en référence lente, le
gyroscope en dynamique rapide) est ce qui distingue un affichage stable d'un affichage qui
sautille. C'est la première raison pour laquelle les applications gratuites sont
inutilisables.

**M2.2** — Deux modes de pose, exposés comme un seul écran qui bascule automatiquement selon
l'orientation détectée :

| Pose | Ce qui est mesuré |
|---|---|
| À plat, écran vers le haut | **Deux axes** — l'inclinaison d'une surface horizontale (étagère, plan de travail, appui de fenêtre) |
| Sur la tranche, contre une surface verticale | **Un axe** — l'aplomb d'un mur, d'un montant, d'un cadre |

La bascule est automatique et **annoncée** : l'écran dit dans quel mode il est. Une bascule
silencieuse au mauvais moment fait lire une valeur pour une autre.

**M2.3** — La valeur affichée est **l'écart à l'horizontale ou à la verticale**, jamais un
angle absolu par rapport à un repère du téléphone. L'utilisateur veut savoir de combien il
s'écarte, pas où il est.

**M2.4** — **Verrouillage de la mesure.** Un appui sur un bouton de volume fige la valeur
courante et la conserve à l'écran. Sans cela, lire une mesure prise contre le haut d'un mur
suppose de garder le téléphone en place *et* de le regarder — géométriquement impossible au
bout d'un bras tendu.

**M2.5** — **Retour audio proportionnel.** Un bip dont la fréquence de répétition augmente à
mesure qu'on approche de zéro, continu à l'horizontale exacte. C'est ce qui permet de poser
une étagère sans regarder l'écran, et c'est la fonction qui décide qu'on garde l'application.
Coupable, et coupée par défaut si le téléphone est en mode silencieux.

**M2.6** — La mesure est **invalidée tant que le téléphone bouge**. Le seuil porte sur la
variance du gyroscope sur une courte fenêtre. Un niveau qui affiche une valeur pendant qu'on
le déplace donne une valeur qui n'appartient à rien.

**M2.7** — La plage d'affichage privilégie les petits angles. Au-delà de ±10°, on n'est plus
en train de mettre de niveau mais de mesurer une pente : l'écran passe à l'inclinomètre, avec
la valeur en degrés **et en pourcentage** (l'unité des pentes de toit et des rampes d'accès).

---

## 3. Calibration

C'est la règle qui fait exister le produit. Un accéléromètre de téléphone porte un biais de
montage de plusieurs dixièmes de degré, et **la coque n'est pas plane**. Une application non
calibrée affiche 0,8° sur une table parfaitement de niveau — et l'utilisateur, lui, conclut
que sa table est de travers.

**M3.1** — **La calibration se fait en deux positions à 180°.** L'utilisateur pose le
téléphone sur une surface quelconque, valide, le tourne d'un demi-tour **sur cette même
surface**, valide à nouveau. La surface n'a aucun besoin d'être de niveau : c'est tout
l'intérêt de la méthode.

**M3.2** — Le calcul, pour chaque axe. Si la surface a une inclinaison vraie `T` et la chaîne
un biais `B` :

```
mesure 1 :  a1 = T + B
mesure 2 :  a2 = -T + B      (après demi-tour)

biais       B = (a1 + a2) / 2      <- c'est ce qu'on mémorise
inclinaison T = (a1 - a2) / 2      <- contrôle : doit valoir la mesure corrigée
```

Le demi-tour annule l'inclinaison de la surface et laisse le biais seul. Il corrige d'un même
geste le biais du capteur **et** la géométrie de la coque, sans exiger aucune référence.

**M3.3** — **La calibration appartient au couple téléphone + coque.** Changer de coque, ou en
retirer une, l'invalide. L'application ne peut pas le détecter : elle le dit au moment de la
calibration, et propose de recalibrer depuis les réglages en deux gestes.

**M3.4** — **Une application non calibrée le dit sur l'écran de mesure, en permanence** — pas
une fois au premier lancement. Tant que la calibration n'est pas faite, la valeur est affichée
avec une incertitude dégradée et une invite persistante. Elle n'est pas masquée pour autant :
un niveau non calibré reste utile pour comparer deux surfaces, il n'est simplement pas juste
dans l'absolu.

**M3.5** — **Aucune calibration silencieuse, jamais.** Rien ne se remet à zéro tout seul, et
il n'existe aucun bouton « mettre à zéro sur la surface actuelle » qui n'annonce pas qu'il
prend la surface courante pour référence. C'est le raccourci qui transforme un instrument en
gadget.

---

## 4. Détection magnétique

Fonctionne en mesurant la **déformation locale du champ terrestre** (environ 47 µT en France)
par un objet ferromagnétique. C'est un capteur passif : il ne détecte que ce qui perturbe un
champ existant.

**M4.1** — **Utiliser `TYPE_MAGNETIC_FIELD_UNCALIBRATED`, jamais le capteur calibré.** Le
capteur calibré applique une correction *hard iron* adaptative : au bout de quelques secondes,
l'algorithme constructeur prend l'anomalie recherchée pour un biais à corriger et la fait
disparaître. Le décalage constant dû aux aimants du téléphone lui-même n'est pas un problème —
il est constant, la baseline de M4.3 l'absorbe.

**M4.2** — **Le signal exploité est la norme du champ.** Elle est invariante à la rotation, ce
qui est indispensable : l'utilisateur incline le téléphone en balayant. Sur un axe seul, on ne
lirait que le champ terrestre qui tourne.

**M4.3** — La détection porte sur l'écart à une **baseline glissante** (moyenne exponentielle,
constante de temps de l'ordre de la seconde), pas sur la valeur absolue. C'est un balayage :
le champ terrestre est quasi continu à cette échelle, l'anomalie est un transitoire.

**M4.4** — **La baseline est gelée tant que le signal dépasse la moitié du seuil.** Sans ce
gel, la baseline rattrape le pic : l'utilisateur qui s'arrête sur un montant voit la détection
s'éteindre sous ses yeux et ne sait plus s'il est dessus. C'est le défaut classique de
l'implémentation naïve, et il rend la fonction inutilisable précisément au moment où elle
sert.

**M4.5** — Le seuil est **adaptatif**, calé sur le bruit observé (de l'ordre de trois écarts
types), avec un **plancher** — sans plancher, un environnement magnétiquement calme fait
détecter du bruit.

Ce plancher n'est pas une constante gravée : il se **dérive de la résolution déclarée du
capteur**, que le plugin remonte au démarrage. Un seuil ne peut pas descendre sous ce que le
capteur sait distinguer, et cette limite est une propriété de l'appareil, pas du code. Sur un
Redmi 13C, la résolution déclarée est de 0,0976 µT ; sur un autre appareil elle sera autre, et
le plancher suivra sans qu'on y touche.

Ce qui reste fixe dans le code, et qui se règle sur les traces : le **facteur** appliqué à
l'écart type, le rapport du seuil de gel de M4.4, et la constante de temps de la baseline
(M4.3) — cette dernière dépendant de la vitesse du geste humain, pas de l'appareil. Ces
valeurs-là ne se calibrent pas : il n'existe aucune mesure que l'utilisateur puisse faire pour
les établir.

**M4.6** — **Le centre d'un montant se trouve par ses flancs, pas par un seuil.** L'utilisateur
balaye au-delà, revient, et l'application marque le milieu entre les deux passages de seuil.
C'est ce que font les détecteurs du commerce, et c'est plus précis que le maximum, qui est
plat.

**M4.7** — **L'écran affiche une trace qui défile, pas un chiffre.** Le balayage produit une
carte du mur où les pics apparaissent au fil du geste. C'est de là que sort la fonction qui
n'existe nulle part ailleurs : **trois pics régulièrement espacés donnent l'entraxe de
l'ossature**, et l'application annonce où sera le montant suivant. En France, les cloisons sur
ossature métallique se posent à 60 cm d'entraxe, parfois 40.

**M4.8** — **Une coque magnétique, un anneau MagSafe ou un stylet aimanté saturent le
capteur** et rendent la fonction inopérante. L'application le détecte à l'ouverture de l'outil
(norme aberrante, ou plancher de bruit anormal) et demande de retirer la coque, plutôt que de
laisser croire à un mur sans métal.

**M4.9** — **La position de la puce dans l'appareil doit être connue de l'utilisateur.** Elle
est généralement vers le haut du téléphone, et un balayage fait avec le mauvais bout ne trouve
rien. Une calibration de dix secondes — balayer au-dessus d'une vis visible, faire glisser un
réticule jusqu'au maximum du signal — la localise une fois pour toutes. Le réticule est ensuite
affiché pendant tous les balayages.

**Cette calibration mesure une seconde chose, et c'est gratuit :** le geste passe sur un objet
ferreux dont l'utilisateur a confirmé lui-même la présence. L'application y relève donc le
**rapport signal/bruit réel de cet appareil**, et affine le facteur de M4.5 au lieu de le
supposer. C'est le seul objet connu qu'on puisse demander à quelqu'un de montrer : pour
calibrer sur un montant, il faudrait déjà savoir où sont les montants.

La limite se dit à l'écran plutôt que de se taire : une vis affleurante n'est pas un rail
derrière 13 mm de plâtre. Ce que cette calibration établit est la sensibilité de l'appareil,
pas la portée de l'outil — qui reste celle de M4.11, et qui ne s'annonce jamais en
centimètres.

**M4.10** — Ce que l'outil détecte, et ce qu'il ne détecte pas. Cette table est **reprise
telle quelle à l'écran**, pas résumée :

| Détecté | Non détecté |
|---|---|
| Montants et rails métalliques | Montants bois (sauf par leurs vis) |
| Vis, clous, pointes en acier | Tuyaux cuivre, PER, PVC |
| Tubes acier, fers à béton peu profonds | Gaines ICTA (plastique) |
| Boîtiers d'encastrement métalliques | **Câbles électriques** — voir M8.1 |

**M4.11** — **La portée est courte et non négociable.** Le champ d'un dipôle décroît comme le
cube de la distance : détectable à 15 mm, invisible à 40. L'application exige le contact et le
rappelle. Elle n'annonce jamais une profondeur de détection en centimètres, qui dépendrait de
la masse de l'objet autant que de sa distance.

---

## 5. Coupe d'onglet

La fonction qui n'existe nulle part ailleurs. Un angle de mur ne fait jamais 90° : il fait 87
ou 93, et une plinthe coupée à 45° laisse un jour qu'on rebouche à l'enduit.

**M5.1** — **La mesure est une rotation, pas un angle.** Le téléphone est posé à plat contre
la première face, on démarre, on le fait pivoter dans le plan horizontal jusqu'à le poser à
plat contre la seconde, on arrête. Ce qu'on intègre est la rotation `R` effectuée autour de la
verticale.

**M5.2** — Le réglage de scie s'en déduit directement :

```
réglage de scie = |R| / 2
angle du coin   = 180° - R
```

Le **signe de `R` distingue l'angle rentrant du saillant** — et donc de quel côté se trouve la
pointe longue de la coupe. C'est la moitié de l'information : deux coins, l'un à 95° et
l'autre à 265°, se coupent au même réglage de 42,5° mais en miroir l'un de l'autre.

Contrôle : coin droit rentrant, `R` = 90°, réglage 45°. Coin droit saillant, `R` = -90°,
réglage 45°, coupe inversée.

**M5.3** — **Le biais du gyroscope est estimé juste avant la rotation**, pendant que le
téléphone est immobile contre la première face. Sans cette soustraction, la dérive
d'intégration est le premier poste d'erreur.

**M5.4** — **La mesure est refusée si la rotation dure trop longtemps** (l'erreur
d'intégration croît avec le temps) **ou si le téléphone quitte le plan horizontal** au-delà
d'une tolérance. Les deux conditions sont contrôlées pendant le geste, pas après : l'écran dit
« reste à plat » au moment où ça dérape.

**M5.5** — **La précision annoncée est de l'ordre du degré sur la rotation**, donc d'un demi-
degré sur le réglage de scie, et l'application la traduit en millimètres plutôt qu'en degrés :
un demi-degré d'erreur sur une plinthe de 100 mm ouvre un jour d'environ **0,9 mm** en haut de
la coupe. C'est l'information dont le poseur a besoin pour décider s'il coupe ou s'il
recommence.

**M5.6** — Quand le réglage calculé **dépasse la plage de la scie** — beaucoup de scies à
onglet s'arrêtent à 45°, certaines vont à 47 ou 50 — l'application le signale et propose la
seule solution réelle : reprendre à la scie à main, ou couper en deux passes. Elle ne donne
jamais un réglage impossible à afficher sur une machine.

---

## 6. Gabarit à l'écran

**M6.1** — **L'échelle de l'écran se calibre sur un objet de dimension normalisée**, pas sur
la densité de pixels déclarée par le système, qui est arrondie et fausse de plusieurs pour
cent. La référence est la **carte bancaire au format ID-1 : 85,60 mm sur 53,98 mm**, que tout
le monde a dans sa poche. Une pièce de 2 € (25,75 mm) sert de contrôle.

**M6.2** — **Tant que la calibration n'est pas faite, le gabarit n'affiche aucune valeur.** Il
n'existe pas de valeur par défaut : un gabarit faux de 4 % fait lire M5 pour M4, ce qui est
pire que pas de gabarit du tout.

**M6.3** — Le gabarit donne le **diamètre nominal et le pas** d'une vis métrique, le diamètre
d'une vis à bois, et le diamètre de foret correspondant. Il ne prétend pas mesurer une
longueur au-delà de la largeur de l'écran.

---

## 7. Précisions annoncées

**M7.1** — **Les chiffres affichés dans l'application sont mesurés, pas estimés.** Aucune
valeur d'incertitude n'entre dans le code avant d'avoir été relevée sur au moins trois
appareils différents, dont un modèle d'entrée de gamme. Un capteur haut de gamme donne une
image flatteuse de ce que l'application promet à tout le monde.

**M7.2** — **Toute campagne produit des traces versionnées**, dans `traces/`, au format CSV :

```
t_ns,capteur,x,y,z,note
```

`t_ns` est l'horodatage monotone en nanosecondes tel que rendu par le capteur ; `capteur` vaut
`accel`, `gyro` ou `magneto_uncal` ; `note` est libre et sert à marquer ce que l'opérateur
voyait au moment du relevé (`vis visible`, `montant confirmé`, `rien`). **Une trace sans note
d'opérateur ne prouve rien** : elle n'a pas de vérité terrain.

**M7.3** — **Tout seuil du code se justifie par une trace.** `dart run tool/rejoue_trace.dart`
rejoue une trace dans les algorithmes courants et affiche ce qu'ils en concluent. Changer un
seuil sans rejouer les traces existantes est le moyen le plus rapide de corriger un mur en
cassant les neuf autres.

**M7.4** — Les objectifs de précision, à confirmer par la campagne. Ce sont des **cibles, pas
des valeurs à afficher** tant qu'elles ne sont pas mesurées :

| Mesure | Cible |
|---|---|
| Niveau, après calibration | ± 0,2° |
| Niveau, non calibré | ± 1° |
| Rotation d'onglet | ± 1° |
| Entraxe d'ossature | ± 2 cm |

---

## 8. Ce que l'application ne mesure pas

Ces règles ne sont pas des limitations à documenter discrètement : ce sont des **engagements
produit**, écrits en clair dans les écrans concernés (règle d'or n°3).

**M8.1** — **L'application ne détecte pas les câbles électriques, et l'écrit.** Trois raisons
indépendantes, chacune suffisante :

1. Phase et neutre voyagent ensemble dans la même gaine et leurs champs se compensent presque
   entièrement ;
2. il faut qu'un courant circule — un circuit d'éclairage éteint ne produit rien, et le faux
   négatif tomberait exactement sur le câble qu'on veut éviter ;
3. le champ est à 50 Hz quand le magnétomètre échantillonne à 50–100 Hz : on est au seuil de
   Nyquist, la reconstruction est impossible, et ce qui remonte est un repliement de spectre.

Ce que détecte le testeur sans contact du commerce n'est d'ailleurs pas ce champ magnétique
mais le **champ électrique** des 230 V, présent à courant nul, par couplage capacitif. Le
téléphone n'a pas ce capteur.

**M8.2** — **L'application ne détecte pas le cuivre, l'aluminium ni l'inox austénitique.** Ils
ne sont pas ferromagnétiques : leur susceptibilité magnétique est de l'ordre de 10⁻⁵, contre
une perméabilité relative de 100 à 5 000 pour l'acier. Un détecteur de métaux du commerce y
arrive parce qu'il **émet** un champ alternatif et lit les courants de Foucault induits — c'est
de l'induction, pas de la magnétométrie. Les bobines NFC et Qi du téléphone ne sont pas
accessibles pour ça.

**M8.3** — **Pas de mesure de distance en réalité augmentée.** ARCore le fait nativement à
± 2 à 5 cm ; l'intégrer reviendrait à mettre le nom d'Aplomb sur une mesure à laquelle on ne
peut pas se fier, ce qui contaminerait la confiance dans tout le reste.

**M8.4** — **Pas de sonomètre en décibels.** Le micro est compressé et à gain automatique, il
n'est pas calibrable. Un indicateur qualitatif « au-delà du seuil, mets un casque » reste
envisageable ; une valeur en dB(A) ne l'est pas.

**M8.5** — **Pas de détection de montants non métalliques.** La détection capacitive des
détecteurs du commerce demande une électrode dédiée. Aucune astuce logicielle n'y supplée.

**M8.6** — En contrepartie de M8.1, l'écran de détection **affiche les zones de passage
réglementaires de la NF C 15-100** : les câbles descendent verticalement depuis les
interrupteurs et les prises, courent horizontalement près du plafond et du sol, jamais en
diagonale. C'est la réponse honnête que l'on peut donner à « est-ce que je peux percer ici ? »,
et elle ne prétend rien mesurer. Voir `REFERENTIELS.md`.
