# Prototype magnétomètre — le point de bascule

Ce prototype répond à **une seule question** : la détection d'ossature au magnétomètre
fonctionne-t-elle sur les murs concernés, avec les appareils concernés ?

C'est la question qui conditionne la section 4 de `docs/METROLOGIE.md`, l'écran de détection de
`docs/SPEC.md` et le lot 6 de `docs/ROADMAP.md`. Elle se pose **avant le lot 1**, pas avant le
lot 6 : une heure de Kotlin jetable y répond, six semaines de développement plus tard la réponse
coûterait le positionnement du produit.

**Si la réponse est non, le produit reste bon.** Il perd son argument le plus original, pas sa
raison d'être. Un « non » propre est un résultat, pas un échec — et c'est exactement ce que ce
dispositif existe pour obtenir avant qu'il ne coûte cher.

## Ce que ce code est, et n'est pas

Ce n'est **pas** du code d'application. Il sera jeté. Il n'affiche rien de joli, et il
n'implémente **aucun** algorithme de détection : ni baseline glissante (M4.3), ni gel (M4.4), ni
seuil adaptatif (M4.5), ni recherche de flancs (M4.6). Ces algorithmes vivront en Dart pur, où
ils se testent en millisecondes et se rejouent sur les traces que ce proto produit. Les écrire
ici reviendrait à les régler à l'œil sur un mur — ce que tout le dispositif existe pour éviter.

**Son seul livrable durable est ses traces.** Elles deviennent les premières entrées de
`traces/` et restent utiles longtemps après lui.

## Installer

```bash
./proto/magnetometre/gradlew -p proto/magnetometre assembleDebug
adb install -r proto/magnetometre/app/build/outputs/apk/debug/app-debug.apk
```

Aucune permission demandée : les traces sont écrites dans le répertoire propre à l'application.

## Récupérer les traces

```bash
adb pull /sdcard/Android/data/fr.aplomb.proto/files/traces ./traces
python proto/magnetometre/depouille.py traces/*.csv
```

Renomme les fichiers pour qu'on sache ce qu'ils contiennent sans les ouvrir — appareil, sujet,
conditions. `pixel6a_cloison_ba13_montants60.csv` se relit dans un an, `test3.csv` non.

## L'écran

| Élément | À quoi il sert |
|---|---|
| Le grand chiffre | Norme du champ, en µT. Autour de 47 µT en France, loin de tout métal. |
| Δ | Écart à la référence, une fois celle-ci posée. |
| Cadence réelle | Question 1. Ce que l'appareil accorde vraiment, pas ce qu'il annonce. |
| Biais constructeur | Les valeurs 3 à 5 du capteur. **Leur simple présence prouve qu'on est sur le capteur non calibré** — le calibré n'a que trois valeurs. Jamais soustraites (M4.1). |
| POSER LA RÉFÉRENCE | Capture la norme courante. À faire sur une zone que tu déclares vide. |
| Boutons de note | `rien`, `vis`, `montant`, `tube`, `boitier`, et `(vide)` pour effacer. |

**La note est un état, pas un marqueur** : elle s'écrit sur chaque ligne jusqu'à ce que tu en
changes. C'est ce qui permet au dépouillement de découper la trace en segments comparables.

**Une trace sans note ne prouve rien** (M7.2) : elle n'a pas de vérité terrain, et le
dépouillement te le dira en toutes lettres plutôt que d'inventer un résultat.

## Le protocole

Cinq questions, **dans cet ordre**. Chacune est un enregistrement séparé, nommé.

### 1. Le capteur existe-t-il, et à quelle cadence ?

Lance l'application. L'inventaire est en bas de l'écran, avant tout enregistrement.

Si `MAGNETIC_FIELD_UNCALIBRATED` est **absent**, cet appareil ne peut pas servir — et le capteur
calibré n'est pas un repli (M4.1). Note-le et essaie un autre appareil : la question n'est pas
« mon téléphone l'a-t-il » mais « le parc visé l'a-t-il ».

Enregistre ensuite 30 secondes immobile, loin de tout métal, note `rien`. Le dépouillement en
sort la cadence réelle et le bruit de base de l'appareil.

### 2. Un montant métallique, au contact

C'est **la** question. Sur une cloison dont tu sais qu'elle est sur ossature métallique.

1. Pose la référence sur une zone vide, note `rien`, cinq secondes immobile.
2. Balaye horizontalement, au contact, lentement — 5 à 10 cm par seconde.
3. Quand tu passes sur un montant que tu as **confirmé** (par un aimant, une vis visible, un
   repère), appuie sur `montant`. Repasse sur `rien` dès que tu en sors.
4. Fais trois allers-retours sur le même montant.

Sans confirmation indépendante du montant, le relevé ne prouve rien : tu aurais annoté d'après
ce que l'écran affichait, ce qui rend le résultat circulaire.

### 3. Une vis de placo seule

Même méthode, sur une vis visible, note `vis`. C'est ce qui décide si l'outil fonctionne sur
**ossature bois** — où il n'y a rien à détecter que les vis.

### 4. La portée

Sur le même montant, avec des cales d'épaisseur connue entre le téléphone et le mur : contact,
puis 13 mm (une chute de plaque de plâtre fait un excellent gabarit), puis 25 mm, puis 40 mm.
Un enregistrement par distance, la distance dans le nom du fichier.

Le champ d'un dipôle décroît comme le **cube** de la distance : c'est un écroulement, pas une
décroissance douce. M4.11 dit qu'on n'annonce jamais une profondeur en centimètres — ce relevé
sert à savoir si le contact suffit, pas à publier une portée.

### 5. Le bruit de fond d'une pièce ordinaire

Balaye trois murs d'une pièce meublée normale — radiateur, dalle, meubles, tableau électrique à
distance — en `rien`. C'est ce qui dit si un environnement réel laisse un rapport signal/bruit
exploitable, ou si le plancher de M4.5 devra être si haut qu'il masque les montants.

## Les seuils de décision

Le repère est le **sigma du bruit** mesuré sur les segments `rien`, parce que c'est celui de
M4.5 : le seuil de l'application sera « de l'ordre de trois écarts types ».

| Question | Verdict favorable | Verdict défavorable |
|---|---|---|
| 1 — capteur | présent, cadence réelle ≥ 50 Hz | absent, ou cadence sous 20 Hz |
| 2 — montant au contact | ≥ 10 σ | < 3 σ → **la fonction est morte** |
| 3 — vis seule | ≥ 3 σ | < 3 σ → outil limité à l'ossature métallique |
| 4 — à travers 13 mm | ≥ 3 σ | < 3 σ → contact strict obligatoire, à écrire à l'écran |
| 5 — pièce ordinaire | σ stable, 3 σ très en dessous du signal de la Q2 | 3 σ du même ordre que le signal → inexploitable |

Entre 3 σ et 10 σ sur la question 2, c'est une zone grise : la fonction marcherait au banc et
décevrait sur un chantier. Traite-la comme un « non » à moins que d'autres murs ne relèvent le
résultat.

**La question 3 ne décide pas du sort de la fonction, seulement de son périmètre.** En France
les cloisons sur ossature métallique se posent à 60 cm d'entraxe, parfois 40 : un outil qui ne
sait que ça reste utile, à condition que M4.10 le dise à l'écran.

## Ce qui invalide un relevé

- **Une coque magnétique, un anneau MagSafe, un stylet aimanté** (M4.8). Retire tout, et
  vérifie que la norme au repos est autour de 47 µT — une valeur très au-dessus signale un
  aimant à demeure.
- **Une annotation faite d'après l'écran** plutôt que d'après une vérité terrain indépendante.
  Le raisonnement devient circulaire.
- **Un seul mur.** Le lot 6 demande une recette sur au moins trois cloisons de constructions
  différentes ; le prototype n'a pas à aller si loin, mais un verdict sur un seul mur ne vaut
  pas grand-chose.
- **Un seul appareil.** M7.1 exige trois appareils dont un d'entrée de gamme pour les chiffres
  publiés. Le proto peut trancher sur un seul si le résultat est franc dans un sens ou dans
  l'autre ; une zone grise sur un seul appareil n'est pas une conclusion.

## Après

Les traces vont dans `traces/`, versionnées. Le dépouillement se lance avec `depouille.py`, et
l'agent `metrologue` (`.claude/agents/metrologue.md`) est fait pour rendre le verdict : les
traces exploitées, ce qu'elles montrent, ce qu'elles ne couvrent pas.

Si la réponse est non, on retire la section 4 de `METROLOGIE.md`, l'écran de détection de
`SPEC.md` et le lot 6 de `ROADMAP.md`. Ces traces restent : elles sont la justification de ce
retrait, et elles vaudront mieux qu'un souvenir le jour où quelqu'un reposera la question.
