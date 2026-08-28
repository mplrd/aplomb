## Ce que fait cette PR

<!-- En deux ou trois phrases. Le quoi et le pourquoi, pas le comment. -->

## Lot concerné

<!-- Numéro et nom du lot de docs/ROADMAP.md. -->

## Règles couvertes

<!-- Numéros de docs/METROLOGIE.md implémentés ou modifiés (M2.6, M4.4…), et les
     tests correspondants, qui portent ces numéros dans leur nom. Écrire
     « aucune » si la PR ne touche à rien qui mesure. -->

## Seuils et traces

<!-- Tout seuil, toute tolérance, toute constante de temps introduit ou modifié
     par cette PR, et LA TRACE qui le justifie (M7.3). Si le rejeu a été relancé
     sur les autres traces, dire ce qu'il donne ; sinon, dire qu'il ne l'a pas
     été. Écrire « aucun » si la PR n'en touche pas.

     Un seuil réglé sans trace n'est pas un défaut bloquant — c'est une dette
     qui doit être visible, pas une valeur qui passe pour réglée. -->

## Ce que je n'ai pas fait

<!-- Cas limites laissés de côté, hypothèses prises sur une spec ambiguë, dette
     assumée. Cette section est la plus utile de la PR : une approximation
     annoncée coûte moins cher qu'une approximation découverte. -->

## Vérifications

- [ ] `flutter analyze` sans avertissement
- [ ] `flutter test` vert
- [ ] `dart run build_runner build --delete-conflicting-outputs` passé si une classe générée a changé
- [ ] `lib/domain/` n'importe toujours ni `package:flutter` ni le plugin capteur
- [ ] Aucune lecture d'horloge dans `lib/domain/` — le temps vient du `tNs` des échantillons (M1.5)
- [ ] Aucune valeur affichée sans son incertitude, ni formatée dans un widget (M1.1, M1.3)
- [ ] Aucune chaîne affichable en dur — tout passe par les ARB de `lib/l10n/`
- [ ] Si la PR livre un outil de mesure : son chemin sans écran existe (M2.4, M2.5)
- [ ] Si la PR touche un écran : test de mise en page à l'échelle de texte maximale, aucun texte rogné
- [ ] Revue de l'agent `aplomb-reviewer` passée et remarques traitées
- [ ] `python tool/fumee.py` vert **si la PR touche à Android, à Gradle, au plugin Kotlin ou aux
      règles R8** — rien d'autre n'exerce un build de release lancé sur un vrai téléphone
