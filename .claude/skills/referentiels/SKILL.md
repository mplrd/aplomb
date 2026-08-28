---
name: referentiels
description: Rédiger, relire et convertir les tables de référence d'Aplomb — chevilles, forets, zones NF C 15-100, vis métriques — sourçage obligatoire, format JSON de assets/referentiels/, règles d'écriture. À charger avant toute création ou modification de contenu de référentiel.
---

# Écrire un référentiel

`docs/REFERENTIELS.md` est le guide de rédaction destiné à l'auteur du contenu. Ce document dit
comment on contrôle ce contenu et comment on le livre.

## La règle qui prime sur toutes les autres

**Aucune valeur n'entre dans un référentiel sans sa source, nommée et datée.**

Ce n'est pas une exigence de rigueur documentaire, c'est une exigence de sécurité. Quelqu'un va
accrocher un meuble haut de cuisine chargé de vaisselle en se fiant à une ligne de ce fichier.

Une valeur dont on ne retrouve pas la source **sort du référentiel**, même si elle semble juste,
même si elle vient d'un forum bien informé, même si trois sites la répètent. Le doute ne se
documente pas, il s'efface.

Corollaire pour qui génère du contenu : **tu ne connais pas ces valeurs**. Une charge admissible
de cheville n'est pas un fait général qu'un modèle de langage peut restituer — c'est une donnée
de fiche produit, propre à une référence commerciale, à un support et à un mode de
sollicitation. Si tu ne peux pas citer la fiche, tu ne remplis pas la ligne. Tu la signales
comme à sourcer.

## Le piège des charges admissibles

C'est le référentiel le plus demandé et le plus dangereux.

**Une charge admissible n'est pas une propriété de la cheville.** Elle dépend du support (placo
BA13 simple ou double peau, béton, brique creuse, parpaing, carreau de plâtre), du type de
sollicitation (arrachement ou cisaillement), du nombre de points de fixation et de l'entraxe.
Une même cheville tient 5 kg dans un cas et 60 dans un autre.

Trois conséquences non négociables :

1. **La table est indexée par le couple (cheville, support)**, jamais par la cheville seule. Une
   table à une entrée sur ce sujet est fausse par construction, quelle que soit la qualité de
   ses chiffres.
2. **Les valeurs viennent des documentations techniques des fabricants** — fiches produit, ETA
   (Évaluation Technique Européenne), marquage CE — et la ligne cite laquelle, avec sa date. Une
   valeur générique du type « les chevilles à expansion tiennent 25 kg » n'a pas sa place.
3. **L'application affiche des ordres de grandeur avec leur coefficient de sécurité**, et
   renvoie à la fiche du produit pour un cas engageant. Elle dit ce qu'elle est : une aide à la
   décision courante, pas une note de calcul.

La formulation retenue pour l'écran, **à ne pas édulcorer** : *« Valeurs indicatives, support
sain. Pour une charge lourde ou une fixation en hauteur, vérifie la fiche du fabricant. »*

## Tables prévues en v1

| Table | Sourcée sur | Priorité |
|---|---|---|
| Cheville par support et par charge | Fiches et ETA fabricants | 1 — la question la plus posée |
| Foret par cheville et par support | Fiches fabricants | 1 — indissociable de la précédente |
| Foret par vis et avant-trou dans le bois | Tables d'usinage bois | 2 |
| Zones de passage des câbles | **NF C 15-100** | 2 — appuie M8.6 |
| Correspondance vis métriques et pas | ISO 261 / ISO 262 | 3 — sert au gabarit M6.3 |
| Couples de serrage courants | À sourcer, périmètre à réduire | 4 |
| Sections de câble et calibres de protection | **NF C 15-100** | 4 — voir la réserve |

**Réserve sur la dernière ligne, et elle est ouverte.** Le dimensionnement d'un circuit
électrique n'est pas du bricolage : il engage la sécurité des personnes et relève d'une
installation conforme. Soit cette table est publiée en pure lecture avec un renvoi explicite à un
professionnel, soit elle ne l'est pas. **C'est un arbitrage humain, à trancher avant le lot 5**,
et l'abstention est un choix parfaitement défendable. Ne le tranche pas seul en écrivant la
table.

## Format de livraison

Un fichier JSON par table dans `assets/referentiels/`, en UTF-8, nommé d'après son `id`.

```json
{
  "id": "chevilles",
  "titre": "Quelle cheville, sur quel mur ?",
  "sources": [
    {
      "ref": "…",
      "editeur": "…",
      "date": "AAAA-MM",
      "note": "ce que cette source couvre exactement"
    }
  ],
  "avertissement": "Valeurs indicatives, support sain. …",
  "colonnes": [ … ],
  "lignes": [
    { "…": "…", "source": "ref de la source qui couvre CETTE ligne" }
  ]
}
```

Deux points de forme qui ne sont pas cosmétiques :

- **`source` est obligatoire sur chaque ligne**, pas seulement sur la table. Une table qui
  agrège trois fabricants a trois sources, et une ligne doit savoir de laquelle elle vient. **Un
  test de chargement rejette une ligne sans source** — ce test existe avant le premier
  référentiel, pas après.
- **`date` est obligatoire.** Une norme évolue, une fiche produit aussi. Une valeur sans date ne
  peut pas être révisée, parce qu'on ne saura pas si elle l'a déjà été.

Le `note` d'une source dit **ce qu'elle couvre exactement**. « Fiche technique Fischer Duopower,
2024-03, chevilles nylon dans plaque de plâtre » se vérifie ; « documentation Fischer » ne se
vérifie pas.

## Rédaction

- **On répond à la question, on ne présente pas la table.** L'entrée est « J'accroche quoi, sur
  quel mur ? », pas « Charges admissibles ». La table complète reste accessible pour qui la
  cherche.
- **Pas de jargon non expliqué.** « Arrachement » et « cisaillement » se disent d'abord « ça tire
  dans l'axe de la vis » et « ça tire vers le bas » — le terme technique suit entre parenthèses,
  pour qui lira la fiche du fabricant ensuite.
- **Une ligne par cas réel, pas par combinaison théorique.** Personne ne cherche la cheville
  Molly dans du parpaing plein ; une table exhaustive noie les six lignes utiles.
- **Les unités sont écrites en toutes lettres dans la valeur**, jamais seulement en en-tête de
  colonne : un écran lu à 1,50 m se lit ligne par ligne, sans son en-tête.
- Français de France. Le contenu des référentiels n'est pas destiné à être traduit (règle d'or
  n°6) : une table sourcée sur la NF C 15-100 n'a pas de traduction, elle a un domaine de
  validité.

## Le cas NF C 15-100

La table des zones de passage des câbles a un statut particulier : elle est la **contrepartie de
M8.1**, le refus de détecter les câbles électriques.

Les câbles descendent verticalement depuis les interrupteurs et les prises, courent
horizontalement près du plafond et du sol, jamais en diagonale. C'est la réponse honnête que
l'on peut donner à « est-ce que je peux percer ici ? », et **elle ne prétend rien mesurer** —
l'écran doit le dire aussi clairement qu'il affiche les zones.

Deux limites à écrire en clair plutôt qu'à laisser deviner : la norme s'applique aux
installations qui la respectent, ce qui exclut une bonne partie de l'ancien ; et une zone
réglementaire n'est pas une garantie de présence ni d'absence.

## Contrôler un lot livré

Dans cet ordre de gravité :

1. **Sources.** Chaque ligne a la sienne, chaque source a sa date et un `note` qui dit ce
   qu'elle couvre. Une ligne sans source sort du JSON — pas discrètement, elle est listée dans
   le rapport.
2. **Cohérence support / valeur.** Une charge annoncée dans du BA13 qui dépasse ce que la plaque
   elle-même supporte est une erreur de recopie, pas une valeur optimiste.
3. **Unités.** Les kg et les mm sont dans la valeur, pas seulement dans l'en-tête. Une confusion
   arrachement / cisaillement sur une ligne est un défaut bloquant.
4. **Doublons et lignes théoriques.** Deux lignes pour le même couple (cheville, support), ou
   une ligne pour un cas que personne ne rencontre.
5. **Rédaction.** Jargon non expliqué, entrée par la table plutôt que par la question, longueur
   qui ne tient pas à l'écran.

Le rapport distingue toujours trois choses : ce que tu as corrigé toi-même parce que c'était
mécanique et sans ambiguïté, ce que tu as **écarté du JSON** en attendant un arbitrage (avec la
raison, et les lignes écartées listées intégralement — elles ne sont jamais perdues), et ce que
tu signales sans y toucher.

**Signale plutôt que de trancher en silence.** Sur ce contenu-là, une liste de trente points de
vigilance est infiniment plus utile qu'une table faussement propre.
