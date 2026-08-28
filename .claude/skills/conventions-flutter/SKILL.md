---
name: conventions-flutter
description: Conventions de code Flutter/Dart du projet Aplomb — découpage en couches, pureté du domaine, Riverpod, Freezed, nommage français, l10n, gestion d'erreur, checklist avant de rendre. À charger avant d'écrire ou de modifier du code dans lib/.
---

# Conventions Flutter — Aplomb

`docs/ARCHITECTURE.md` donne la vue d'ensemble. Ce document donne les patterns concrets.

## La règle qui prime sur toutes les autres

**`lib/domain/` n'importe jamais `package:flutter` ni le plugin capteur.** Ni `material.dart`,
ni `foundation.dart`, ni `Color`, ni `IconData`, ni un `EventChannel`.

Si tu as besoin d'une couleur d'état dans le domaine, stocke un identifiant et fais la
conversion en présentation. Cette contrainte paraît pénible sur le moment ; c'est elle qui rend
les algorithmes testables en millisecondes et **rejouables sur des traces enregistrées sur de
vrais murs**. Sans elle, régler un seuil de détection redevient un déplacement sur un chantier.

Un test d'architecture le vérifie, sous les deux formes d'écriture — `package:` et relative. Ne
la contourne pas : signale le besoin.

## Couches

```
domain/       Dart pur. Échantillon, incertitude, réducteurs. Ne dépend de rien.
data/         EventChannel côté Dart, préférences, chargement des JSON. Dépend de domain.
features/     UI et providers, un dossier par outil. Dépend de domain et data.
app/          Router, thème, état partagé, wakelock, luminosité.
l10n/         ARB.
```

Le sens des dépendances ne s'inverse jamais, et **une feature n'importe jamais une autre
feature** : ce qui doit être partagé remonte dans `app/`. Le wakelock et le forçage de
luminosité sont typiquement là — ils concernent tout écran d'outil, pas un seul.

## Nommage : le code parle français

Le vocabulaire du code est celui de `METROLOGIE.md`, en français, sans synonymes inventés :
`Echantillon`, `reduire`, `EtatNiveau`, `Incertitude`, `Baseline`, `Entraxe`. Les fichiers
suivent : `echantillon.dart`, `fusion.dart`, `calibration.dart`, `etat_niveau.dart`.

Deux réserves de forme, parce que Dart n'aime pas les accents dans les identifiants :

- **Pas d'accent dans un identifiant.** `Echantillon`, pas `Échantillon`. Les accents vivent
  dans les ARB, les commentaires et la documentation.
- **Les mots-clés Dart restent anglais**, évidemment, et les suffixes de framework aussi :
  un écran se termine par `Screen`, un provider généré par `Provider`.

Fichiers en `snake_case`, classes en `UpperCamelCase`, le reste en `lowerCamelCase`. Un widget
public par fichier.

## Riverpod

Toujours la génération de code, jamais les constructeurs manuels.

```dart
@riverpod
Stream<Echantillon> fluxCapteurs(Ref ref) =>
    ref.watch(acquisitionProvider).flux();

@Riverpod(keepAlive: true)
class NiveauController extends _$NiveauController {
  @override
  EtatNiveau build() {
    ref.listen(fluxCapteursProvider, (_, next) {
      final e = next.valueOrNull;
      if (e != null) state = reduire(state, e);
    });
    return EtatNiveau.initial();
  }
}
```

**Les contrôleurs ne contiennent aucune logique de mesure.** Ils poussent l'échantillon dans le
réducteur et stockent le résultat. Un `if` sur une condition de validité dans un contrôleur ou
dans un `build()` est au mauvais endroit : il va dans le réducteur, où il se teste et se rejoue.

Dans les widgets, `ref.watch` pour lire, `ref.read` uniquement dans les callbacks. **Utilise
`select` systématiquement sur les écrans d'outil** : ils se reconstruisent 50 à 100 fois par
seconde. Un widget qui écoute tout l'état pour n'en afficher qu'un champ coûte de la batterie
sur un téléphone posé une heure sur un chantier.

## Freezed

Toutes les entités du domaine et tous les états sont `@freezed`. Les unions sont scellées, et le
`switch` dessus est **exhaustif, sans branche `default`** — c'est ce qui fait échouer la
compilation quand on ajoute un cas sans le traiter, et c'est exactement le filet qu'on veut.

```dart
@freezed
sealed class Mesure with _$Mesure {
  const factory Mesure.valide({
    required double valeur,
    required double incertitude,
  }) = MesureValide;
  const factory Mesure.indisponible(CauseIndisponibilite cause) = MesureIndisponible;
}
```

Après toute modification d'une classe annotée :
`dart run build_runner build --delete-conflicting-outputs`. Le code généré n'est pas versionné :
après un clone ou un changement de branche, `build_runner` avant tout le reste.

**Les versions de `freezed`, `json_serializable` et `riverpod_generator` sont solidaires** —
elles tournent sur la même version d'`analyzer`. Ne jamais en monter une seule : la résolution
casse.

## Widgets

- `const` partout où c'est possible, en particulier sur les écrans d'outil.
- Pas de widget de plus de 150 lignes environ : extrais en sous-widgets privés du même fichier,
  puis en fichiers séparés dès que c'est réutilisé.
- Pas de logique métier dans un `build()`, pas d'accès aux préférences depuis un widget.
- `StatelessWidget` par défaut, `ConsumerWidget` quand il faut lire des providers.
- **Aucun formatage de mesure dans un widget.** Pas de `toStringAsFixed` : le nombre de
  décimales est une propriété de la chaîne de mesure (M1.1), il vient du domaine.

Pour tout ce qui touche à la taille, au contraste et à la lisibilité, charge `interface-outils`.

## Textes et i18n

Aucune chaîne affichable en dur. Tout passe par les ARB de `lib/l10n/`, en français d'abord. La
structure est en place dès le lot 1 même si une seule langue existe : rétro-ajouter l'i18n sur
vingt écrans coûte dix fois plus cher que de la tenir dès le départ.

**Le contenu des référentiels n'est pas concerné** : il vit dans `assets/referentiels/`, il est
français par nature, et il n'est pas destiné à être traduit (règle d'or n°6).

Les causes d'indisponibilité d'une mesure sont des enums dans le domaine ; c'est la couche de
présentation qui les traduit en texte via l'ARB. Ne fais jamais circuler un message d'erreur
rédigé depuis le domaine.

## Erreurs

Le domaine ne lance pas d'exception pour des situations prévues. Une mesure indisponible parce
que le téléphone bouge n'est **pas** une erreur : c'est un état de mesure normal, typé, et
fréquent. Une exception dans le domaine signale un bug.

Les couches `data` et les capteurs peuvent échouer pour de vraies raisons — capteur absent,
permission refusée, canal fermé. Ces erreurs sont typées, remontées via `AsyncValue`, et l'UI
prévoit un état exploitable. **Un capteur manquant ne fait pas planter l'application** : il
retire l'outil concerné, et l'écran dit pourquoi.

## Tests

- Les tests du domaine sont purs et rapides : pas de `WidgetTester`, pas de capteur, pas
  d'horloge. Le temps arrive par le `tNs` des échantillons.
- **Le numéro de règle est dans le nom du test** : `test('M2.6 — …')`. C'est ce qui permet de
  retrouver ce qui couvre une règle, et ce qui ne la couvre pas.
- Les constructeurs de test sont partagés dans `test/support/` — sinon un changement de forme
  d'un état casse cinquante tests d'un coup.
- Les widget tests sont réservés aux parcours critiques : une calibration complète, une mesure
  d'onglet de bout en bout.
- Les tests de lisibilité sont dans `interface-outils`. Ils ne sont pas optionnels : la
  lisibilité à 1,50 m est une promesse produit, donc une promesse mesurable.

## Avant de considérer une tâche terminée

```bash
dart run build_runner build --delete-conflicting-outputs
dart format lib test tool   # la CI le lance avec --set-exit-if-changed
flutter analyze             # zéro avertissement
flutter test
```

`dart format` n'est pas un confort : la CI rougit sur un fichier écrit à la main, et
`flutter analyze` ne le voit pas.

`very_good_analysis` est strict. Ne désactive pas une règle de lint pour faire passer le
build : corrige le code, ou signale le cas si la règle est réellement inadaptée au projet.
