# Référentiels

Guide de rédaction et format de livraison des tables de référence. Destiné à qui rédige le
contenu, pas à qui écrit le code — le modèle de données est dans `ARCHITECTURE.md`.

## La règle qui prime sur toutes les autres

**Aucune valeur n'entre dans un référentiel sans sa source, nommée et datée.** Ce n'est pas une
exigence de rigueur documentaire : c'est une exigence de sécurité. Quelqu'un va accrocher un
meuble haut de cuisine chargé de vaisselle en se fiant à une ligne de ce fichier.

Une valeur dont on ne retrouve pas la source **sort du référentiel**, même si elle semble
juste, même si elle vient d'un forum bien informé. Le doute ne se documente pas, il s'efface.

## Le piège des charges admissibles

C'est le référentiel le plus demandé et le plus dangereux, et il demande une prudence
particulière.

**Une charge admissible n'est pas une propriété de la cheville.** Elle dépend du support
(placo BA13 simple ou double peau, béton, brique creuse, parpaing, carreau de plâtre), du type
de sollicitation (arrachement ou cisaillement), du nombre de points de fixation, et de
l'entraxe. Une même cheville tient 5 kg dans un cas et 60 dans un autre.

Trois conséquences pour la rédaction :

1. **La table est indexée par le couple (cheville, support)**, jamais par la cheville seule.
2. **Les valeurs viennent des documentations techniques des fabricants** — fiches produit,
   ETA (Évaluation Technique Européenne), marquage CE — et la ligne cite laquelle, avec sa
   date. Une valeur générique « les chevilles à expansion tiennent 25 kg » n'a pas sa place.
3. **L'application affiche des ordres de grandeur avec leur coefficient de sécurité**, et
   renvoie à la fiche du produit pour un cas engageant. Elle dit ce qu'elle est : une aide à
   la décision courante, pas une note de calcul.

Formulation retenue pour l'écran, à ne pas édulcorer : *« Valeurs indicatives, support sain.
Pour une charge lourde ou une fixation en hauteur, vérifie la fiche du fabricant. »*

## Tables prévues en v1

| Table | Sourcée sur | Priorité |
|---|---|---|
| Cheville par support et par charge | Fiches et ETA fabricants | 1 — c'est la question la plus posée |
| Foret par cheville et par support | Fiches fabricants | 1 — indissociable de la précédente |
| Foret par vis et avant-trou dans le bois | Tables d'usinage bois | 2 |
| Zones de passage des câbles | **NF C 15-100** | 2 — appuie M8.6 |
| Correspondance vis métriques et pas | ISO 261 / ISO 262 | 3 — sert au gabarit M6.3 |
| Couples de serrage courants | À sourcer, périmètre à réduire | 4 |
| Sections de câble et calibres de protection | **NF C 15-100** | 4 — voir la réserve ci-dessous |

**Réserve sur la dernière ligne.** Le dimensionnement d'un circuit électrique n'est pas du
bricolage : il engage la sécurité des personnes et relève d'une installation conforme. Soit
cette table est publiée en pure lecture avec un renvoi explicite à un professionnel, soit elle
ne l'est pas. À arbitrer avant le lot 5, et l'abstention est un choix parfaitement défendable.

## Format de livraison

Un fichier JSON par table, dans `assets/referentiels/`, en UTF-8. Le contenu se rédige hors du
code et s'importe tel quel.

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
  agrège trois fabricants a trois sources, et une ligne doit savoir de laquelle elle vient.
  Un test de chargement rejette une ligne sans source.
- **`date` est obligatoire.** Une norme évolue, une fiche produit aussi. Une valeur sans date
  ne peut pas être révisée, parce qu'on ne saura pas si elle l'a déjà été.

## Rédaction

- **On répond à la question, on ne présente pas la table.** L'entrée est « J'accroche quoi, sur
  quel mur ? », pas « Charges admissibles ». La table complète reste accessible pour qui la
  cherche.
- **Pas de jargon non expliqué.** « Arrachement » et « cisaillement » se disent respectivement
  « ça tire dans l'axe de la vis » et « ça tire vers le bas » — le terme technique suit entre
  parenthèses, pour qui lira la fiche du fabricant ensuite.
- **Une ligne par cas réel, pas par combinaison théorique.** Personne ne cherche la cheville
  Molly dans du parpaing plein ; une table exhaustive noie les six lignes utiles.
- **Les unités sont écrites en toutes lettres** dans la valeur, jamais seulement en en-tête de
  colonne : un écran lu à 1,50 m se lit ligne par ligne, sans son en-tête.
