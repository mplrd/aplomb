---
name: metrologie
description: Traduire les règles de mesure d'Aplomb en code — incertitude, nombre de décimales, conditions de validité et refus de conclure, calibrations, ce que l'application s'interdit de prétendre. À charger avant toute logique qui mesure, qui affiche une valeur, ou qui décide de ne pas répondre.
---

# Métrologie appliquée au code

`docs/METROLOGIE.md` est la source de vérité. Ce document ne la résume pas : il dit **comment
ses règles se traduisent en Dart**, et quels sont les pièges connus.

Lis la règle avant de l'implémenter. En cas de contradiction entre ce document et
`METROLOGIE.md`, c'est `METROLOGIE.md` qui gagne. En cas de contradiction entre `METROLOGIE.md`
et du code existant, **c'est le code qui a tort**.

## Le critère qui décide de tout

Une application de mesure se juge sur une seule chose : est-ce qu'on peut lui faire confiance ?
Les concurrentes n'échouent pas parce que leurs capteurs sont mauvais, mais parce qu'elles
affichent sans réserve des valeurs qu'elles n'ont pas.

Chaque fois que tu écris du code qui produit un nombre destiné à l'écran, pose-toi les trois
questions dans cet ordre :

1. **Ai-je le droit d'afficher cette valeur maintenant ?** (conditions de validité, M1.2)
2. **Avec quelle incertitude ?** (M1.3)
3. **Avec combien de décimales ?** (M1.1)

Si tu ne peux pas répondre aux trois, le code n'est pas fini.

## Une valeur ne circule jamais seule

Il n'existe pas de `double` d'inclinaison qui se promène dans le code. Une mesure est un type
qui porte sa valeur, son incertitude et sa validité — `domain/incertitude.dart`.

```dart
// Le sens de la modélisation, pas son API définitive.
sealed class Mesure {
  const Mesure();
}

/// Une valeur qu'on a le droit d'afficher, avec ce qu'on sait de sa justesse.
final class MesureValide extends Mesure {
  const MesureValide({required this.valeur, required this.incertitude, ...});
  final double valeur;
  final double incertitude;   // demi-étendue, même unité que valeur
}

/// Une absence de valeur qui sait pourquoi elle est absente.
final class MesureIndisponible extends Mesure {
  const MesureIndisponible(this.cause);
  final CauseIndisponibilite cause;   // enum : bougeTrop, nonCalibre, satureeM48, ...
}
```

Deux conséquences que le code doit tenir :

- **La cause est une donnée, pas une chaîne.** C'est l'écran qui la traduit — texte, couleur,
  ce qu'il faut faire pour que ça marche — et c'est l'ARB qui la rédige. Une cause typée se
  teste ; un `String` de message se teste mal et ne se traduit pas.
- **`MesureIndisponible` n'est pas une erreur.** Elle ne lève rien, elle ne remonte pas en
  `AsyncError`. C'est un état de mesure normal, aussi fréquent que l'autre : le téléphone bouge
  presque tout le temps.

## M1.1 — Le nombre de décimales est calculé, pas choisi

La règle la plus facile à trahir sans s'en rendre compte, parce qu'un `toStringAsFixed(1)`
écrit à la main dans un widget passe toutes les revues.

Le formatage vit dans le domaine, à côté de l'incertitude, et **se déduit de l'incertitude** :
on affiche jusqu'au rang où l'incertitude est encore significative, jamais au-delà. Une valeur
à ± 0,2° s'affiche avec une décimale ; la même à ± 1° s'affiche à l'entier.

Corollaire : **une incertitude dégradée change l'affichage**. Un niveau non calibré (M3.4)
n'affiche pas les mêmes décimales qu'un niveau calibré. C'est voulu, c'est visible, et c'est un
argument produit — l'utilisateur voit sa précision s'améliorer quand il calibre.

Ne formate jamais une mesure dans un widget. Si tu as besoin d'un `String` à l'écran, il vient
du domaine ou d'une fonction de présentation qui prend la `Mesure` entière, jamais le `double`
seul.

## M1.2 — Refuser de conclure est un chemin de premier plan

Chaque outil définit ses conditions de validité, et elles sont **dans le domaine** :

| Outil | Condition | Règle |
|---|---|---|
| Niveau | variance du gyroscope sur une fenêtre courte | M2.6 |
| Niveau | calibration absente → incertitude dégradée, pas de masquage | M3.4 |
| Onglet | durée de rotation trop longue, sortie du plan horizontal | M5.4 |
| Magnéto | saturation par une coque magnétique | M4.8 |
| Gabarit | non calibré → **aucune valeur**, pas de valeur par défaut | M6.2 |

Note la différence entre les deux dernières lignes du niveau et celle du gabarit. Un niveau non
calibré reste utile pour comparer deux surfaces : il s'affiche, dégradé. Un gabarit non calibré
est faux de plusieurs pour cent et fait lire M5 pour M4 : il n'affiche rien. **Ne généralise pas
l'une à l'autre.**

Le refus se décide dans le réducteur, sur les échantillons, pas dans le widget. Un `if` sur la
validité dans un `build()` est un défaut, même s'il fonctionne : il ne se teste pas en
millisecondes et il ne se rejoue pas sur une trace.

## M1.5 — Le domaine ne lit jamais l'heure

Aucun `DateTime.now()`, aucun `Stopwatch`, aucun `Timer` dans `lib/domain/`. Chaque
`Echantillon` porte le `t_ns` monotone rendu par le capteur, et toute durée se calcule par
différence entre deux horodatages d'échantillons.

C'est la règle qui rend une trace rejouable à l'identique — donc toute la campagne de mesure de
la section 7. Une seule lecture d'horloge dans le domaine et le rejeu ne prouve plus rien.

Le détail qui piège : **la cadence réelle n'est pas la cadence demandée**. Un capteur ne donne
pas toujours ce qu'on lui demande, et l'intervalle entre deux échantillons varie. Ne code jamais
un filtre en supposant un pas fixe — dérive le pas de `t_ns`, échantillon par échantillon. Voir
`signal-et-traces`.

## Section 3 — Calibration

Le calcul est court et il est dans M3.2. Ce qui compte est autour.

**Le demi-tour est le cœur de la méthode.** L'utilisateur pose le téléphone sur une surface
*quelconque*, valide, tourne d'un demi-tour *sur cette même surface*, valide. La surface n'a
aucun besoin d'être de niveau : le demi-tour annule son inclinaison et laisse le biais seul.
Corrige d'un même geste le biais du capteur **et** la géométrie de la coque.

```
a1 = T + B          a2 = -T + B
B  = (a1 + a2) / 2      <- mémorisé
T  = (a1 - a2) / 2      <- contrôle
```

Implémente **les deux** formules, pas seulement `B`. `T` est le contrôle : il doit valoir la
mesure corrigée. Un écart signale que l'utilisateur a bougé la surface entre les deux poses, et
c'est le seul moyen de le détecter.

**M3.5 est une règle de refus, et elle est absolue.** Aucune calibration silencieuse, jamais.
Il n'existe aucun code qui remet un biais à zéro sans que l'utilisateur l'ait demandé, et aucun
bouton « mettre à zéro sur la surface actuelle » qui n'annonce pas qu'il prend la surface
courante pour référence. Si une spec ou une demande te pousse vers un tel raccourci, signale-le
plutôt que de l'écrire : c'est ce qui transforme un instrument en gadget.

**M3.3 — la calibration appartient au couple téléphone + coque.** L'application ne peut pas
détecter un changement de coque. Elle ne fait donc pas semblant : elle le dit au moment de la
calibration, et laisse un chemin de recalibration en deux gestes.

## Section 7 — Aucune incertitude inventée

**M7.1 est une règle qui bloque du code.** Aucune valeur d'incertitude n'entre dans le code
avant d'avoir été relevée sur au moins trois appareils dont un d'entrée de gamme.

Tant que la campagne n'est pas faite, la constante existe mais elle porte l'incertitude
**dégradée**, et elle est commentée comme telle avec un renvoi à la campagne qui la remplacera.
Les cibles de M7.4 sont des cibles : ne les écris pas comme si elles étaient mesurées.

**M7.3 — tout seuil se justifie par une trace.** Un seuil de détection, une tolérance, une
constante de temps : chacun se règle sur des traces enregistrées et se re-vérifie sur toutes
les autres quand on y touche. Voir `signal-et-traces` pour la méthode.

## Section 8 — Ce que le code n'a pas le droit de prétendre

Ces règles ne sont pas des limitations à documenter discrètement, ce sont des engagements
produit (règle d'or n°3). Elles ont deux conséquences directes sur le code :

**Rien dans le dépôt ne prétend détecter un câble électrique** (M8.1) — ni un nom de variable,
ni un libellé, ni un commentaire optimiste. Trois raisons indépendantes rendent la chose
impossible avec un magnétomètre de téléphone, chacune suffisante ; la troisième est
définitive : le champ est à 50 Hz quand le capteur échantillonne à 50–100 Hz, on est au seuil
de Nyquist et ce qui remonte est un repliement de spectre. Si quelqu'un demande cette fonction,
la réponse est la lecture de M8.1, puis le calque NF C 15-100 de M8.6 — qui ne mesure rien et
le dit.

**La table de M4.10 est reprise telle quelle à l'écran**, colonne « détecté » et colonne « non
détecté ». Pas résumée, pas mise dans une aide. Elle est le contrat de la fonction.

**Les refus de M8.2 à M8.5 sont des refus, pas des reports.** Cuivre et aluminium ne sont pas
ferromagnétiques ; la mesure de distance en réalité augmentée contaminerait la confiance dans
tout le reste ; le micro n'est pas calibrable, donc pas de dB(A). N'ouvre pas de porte
« pour plus tard » dans le code : une abstraction posée en prévision d'une fonction refusée est
une invitation à l'écrire.

## Tests

Un test par règle, le numéro dans le nom, en Dart pur :

```dart
test('M3.2 — le biais est la demi-somme des deux poses, quelle que soit la surface', () { … });
test('M2.6 — la mesure est indisponible tant que la variance gyro dépasse le seuil', () { … });
test('M6.2 — le gabarit non calibré ne rend aucune valeur', () { … });
```

Les tests de refus valent les tests de valeur, et sont plus souvent oubliés. Pour chaque règle
qui produit un chiffre, écris aussi le test qui vérifie qu'elle **ne** le produit **pas** hors
de ses conditions — avec la bonne cause, pas seulement une absence.

Attention aux fixtures dégénérées : un test qui vérifie une propriété déjà vraie dans son état
de départ est vert avant même l'appel. Pars d'un état où elle est fausse.
