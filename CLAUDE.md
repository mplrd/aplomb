# Aplomb

Caisse à outils de bricolage pour Android : un niveau à bulle réellement calibré, un
calculateur de coupe d'onglet, une détection d'ossature métallique, une lampe et des tables de
référence. Flutter, plus un plugin Kotlin maison pour l'acquisition capteur. 100 % hors ligne,
sans publicité, sans compte, sans permission de localisation.

## État du dépôt

**Il n'y a pas encore de code.** Le dépôt ne contient que le cahier des charges et cet
outillage. Aucune des commandes de la section « Commandes » ne tourne aujourd'hui : elles
décrivent ce que le lot 0 met en place, et deviennent vraies au fur et à mesure.

Avant de lancer quoi que ce soit, vérifie que la cible existe. Un `flutter test` sur un dépôt
sans `pubspec.yaml` ne dit rien d'utile.

## Documents de référence

Ne réimplémente pas ce qui est déjà décidé. Avant de coder, lis le document concerné :

| Document | Quand le lire |
|---|---|
| `docs/METROLOGIE.md` | **Toute** logique qui mesure. Source de vérité, règles numérotées `M1.1` à `M8.6`. En cas de contradiction avec du code, c'est le code qui a tort. |
| `docs/SPEC.md` | Écrans, parcours, contexte d'usage sur un chantier. Ne répète pas les règles de mesure, il les cite par leur numéro. |
| `docs/ARCHITECTURE.md` | Structure du code, frontière Dart / Kotlin, banc de mesure, contrôle de lisibilité. |
| `docs/ROADMAP.md` | Découpage en lots, et **le point de bascule** à lever avant tout le reste. |
| `docs/REFERENTIELS.md` | Rédaction et format des tables de référence. Destiné à qui écrit le contenu. |

## Le point de bascule, avant tout le reste

La détection magnétique (section 4 de `METROLOGIE.md`, lot 6) repose sur une hypothèse physique
**jamais vérifiée** sur les murs ni les appareils concernés. Le prototype qui la lève est décrit
dans `ROADMAP.md`, et il vient **avant le lot 1**, pas avant le lot 6.

Tant qu'il n'est pas fait, ne construis rien qui suppose que la réponse est oui. Si elle est
non, la section 4 disparaît et le produit reste bon.

## Règles d'or

1. **Le domaine est du Dart pur, et c'est un réducteur.** `lib/domain/` n'importe jamais
   `package:flutter` ni le plugin capteur. La signature est
   `EtatOutil reduire(EtatOutil etat, Echantillon e)` : pas de `Future`, pas d'I/O, pas de
   `DateTime.now()`. Le temps entre par la porte — chaque échantillon porte son horodatage
   monotone (M1.5). C'est ce qui rend les algorithmes **rejouables sur des traces enregistrées
   sur de vrais murs**, et donc réglables sans remonter sur un escabeau. Un test
   d'architecture vérifie la contrainte.

2. **Aucun chiffre qu'on ne peut pas tenir.** Le nombre de décimales est une propriété de la
   chaîne de mesure, jamais un choix d'affichage (M1.1). Toute valeur porte son incertitude
   (M1.3). Hors des conditions de validité, l'écran dit pourquoi il ne peut pas répondre —
   un tiret n'est jamais moins utile qu'un chiffre faux (M1.2). Corollaire de code : **tout
   seuil se justifie par une trace** (M7.3), et toute incertitude affichée est mesurée sur au
   moins trois appareils, jamais estimée (M7.1).

3. **Ce que l'application ne sait pas faire est écrit dans l'écran concerné.** Pas dans une
   aide, pas dans les mentions légales, pas dans la fiche du store. La table de M4.10 est
   reprise telle quelle à l'écran de détection, et l'application y écrit qu'elle **ne détecte
   pas les câbles électriques** (M8.1). Ce sont des engagements produit, pas des limitations à
   documenter discrètement.

4. **Aucune permission n'est demandée avant son usage.** La caméra est demandée à l'ouverture
   de la lampe et nulle part ailleurs ; un refus laisse les deux modes écran fonctionnels, et
   le dit. Pas de compte, pas de réseau, pas de localisation, pas de télémétrie — il n'y a
   donc aucun écran qui les concerne, et ça se voit en creux.

5. **Tout outil de mesure a un chemin sans écran.** Le retour audio (M2.5) et le verrouillage
   au bouton de volume (M2.4) ne sont pas des options d'accessibilité : c'est le mode d'emploi
   principal. Le téléphone est plaqué contre un mur au-dessus de la tête, ou tenu à deux mains
   sur une étagère. Une fonctionnalité de mesure sans son chemin sans écran est incomplète.

6. **Le français est la langue de référence.** Le code, les tests et les documents parlent
   français : `Echantillon`, `reduire`, `EtatNiveau`, `test('M2.6 — …')`. L'i18n de l'interface
   est prévue après la v1 ; celle des référentiels ne l'est pas — une table sourcée sur la
   NF C 15-100 ou sur une ETA n'a pas de traduction, elle a un domaine de validité.

## Compétences et agents

`.claude/skills/` porte le savoir chargeable, `.claude/agents/` les rôles.

| Charger | Quand |
|---|---|
| `metrologie` | Avant toute logique qui mesure, affiche une valeur ou décide d'un refus. |
| `signal-et-traces` | Réducteurs, filtres, seuils, format de trace, banc de rejeu. |
| `conventions-flutter` | Avant d'écrire ou de modifier du code dans `lib/`. |
| `interface-outils` | Écrans d'outil, thème, lisibilité, banc de rendu. |
| `plugin-capteurs` | Frontière Dart / Kotlin, `android/`, acquisition. |
| `referentiels` | Contenu des tables de `assets/referentiels/`. |

| Agent | Rôle |
|---|---|
| `aplomb-feature` | Implémente une fonctionnalité verticale — domaine, données, écran, tests. |
| `aplomb-reviewer` | Relit avant PR : couches, pureté, conformité aux règles `M`, tests. |
| `metrologue` | Rejoue les traces, propose et justifie un seuil, rend compte des régressions. |
| `referentiels-curator` | Audite un lot de contenu de table, contrôle les sources, produit le JSON. |

## Commandes

À mettre en place au lot 0 ; rien de tout ceci ne tourne encore.

```bash
flutter pub get
dart run build_runner build --delete-conflicting-outputs   # freezed, riverpod
flutter gen-l10n                                            # après toute modif des ARB
dart format lib test tool                                   # la CI le vérifie
flutter analyze                                             # zéro avertissement
flutter test                                                # domaine + widgets

dart run tool/rejoue_trace.dart traces/<fichier>.csv         # banc de mesure (M7.3)
flutter test tool/apercus/apercu.dart --update-goldens       # banc de rendu, un PNG par écran

python tool/fumee.py    # AVANT de livrer un APK : construit, installe, lance sur le téléphone
```

Deux de ces commandes ne sont pas des conforts.

**`rejoue_trace.dart` conditionne tout réglage.** Changer un seuil sans rejouer les traces
existantes est le moyen le plus rapide de corriger un mur en cassant les neuf autres (M7.3).
Il existe **avant** le premier algorithme : un algorithme écrit sans son banc se règle à l'œil
et ne se corrige plus.

**`fumee.py` est le seul chemin de livraison.** R8 ne tourne qu'en release et ne casse pas la
compilation — il casse l'exécution. Un APK de release qu'on n'a pas lancé soi-même n'est pas un
APK vérifié.

Après toute modification d'une classe `@freezed` ou `@riverpod`, relancer `build_runner` : le
code généré n'est pas versionné.

## Conventions

- Lints `very_good_analysis`. `flutter analyze` vert avant tout commit ; on corrige le code, on
  ne désactive pas la règle.
- Fichiers en `snake_case`, un widget public par fichier.
- Les tests du domaine sont purs et rapides — pas de `WidgetTester`, pas de capteur, pas
  d'horloge réelle — et **citent le numéro de règle dans leur nom** :
  `test('M3.2 — le biais est la demi-somme des deux poses')`.
- Aucune chaîne affichable en dur : tout passe par les ARB de `lib/l10n/`.

## Workflow git

Le dépôt reste à créer (lot 0). Gitflow allégé, comme sur Cékoi.
**Ne jamais committer directement sur `main` ni sur `develop`.**

| Branche | Rôle |
|---|---|
| `main` | Ce qui est publié. N'avance que par PR depuis `develop`, taguée `vX.Y.Z`. Protégée. |
| `develop` | Branche d'intégration, base de départ et d'arrivée de tout travail courant. |
| `feature/*` | Une par unité de travail : `feature/lot-2-niveau`. Part de `develop`, y retourne par PR. |
| `hotfix/*` | Correction urgente. Part de `main`, se merge dans `main` **et** `develop`. |

Commits en Conventional Commits, en français, un comportement par commit, **avec le numéro de
règle quand le commit en implémente une** : `feat(niveau): filtre complémentaire (M2.1)`,
`fix(magneto): gel de la baseline au-dessus du demi-seuil (M4.4)`. Portées usuelles :
`domaine`, `capteurs`, `ui`, `referentiels`, `outillage`, `ci`, `docs`.

Cycle : partir de `develop`, implémenter avec les numéros de `METROLOGIE.md` dans les tests,
lancer l'agent `aplomb-reviewer` et traiter ses remarques, puis `gh pr create --base develop`
en remplissant honnêtement la section *Ce que je n'ai pas fait*. La remontée vers `main` est un
arbitrage humain, jamais automatique.
