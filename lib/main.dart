/// Point d'entrée de l'application.
///
/// **Il n'y a pas encore d'application.** Le lot 1 de `docs/ROADMAP.md` monte
/// la coquille — thème chantier, navigation, accueil, wakelock, forçage de
/// luminosité — et il n'est pas commencé : le point de bascule du magnétomètre
/// vient avant lui.
///
/// Ce qui existe aujourd'hui vit dans `lib/domain/` et dans `tool/` : le format
/// de trace, la lecture, l'estimation de bruit, et le banc de rejeu. C'est
/// l'ordre que la roadmap impose — le banc avant le premier algorithme, parce
/// qu'un algorithme écrit sans son banc se règle à l'œil et ne se corrige plus.
///
/// Cet écran est un jalon honnête, pas un écran d'accueil : il dit où en est le
/// projet plutôt que de faire semblant.
library;

import 'package:flutter/material.dart';

void main() => runApp(const AplombApp());

/// L'application, réduite à ce qu'elle est aujourd'hui.
class AplombApp extends StatelessWidget {
  /// Construit l'application.
  const AplombApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Aplomb',
      debugShowCheckedModeBanner: false,
      // Thème sombre par défaut : un chantier est mal éclairé, et c'est la
      // seule décision d'interface qu'on peut prendre avant le lot 1.
      theme: ThemeData.dark(useMaterial3: true),
      home: const _Jalon(),
    );
  }
}

class _Jalon extends StatelessWidget {
  const _Jalon();

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('Aplomb', style: Theme.of(context).textTheme.displaySmall),
              const SizedBox(height: 16),
              const Text(
                "L'application n'est pas encore construite.\n\n"
                'Ce qui existe : le format de trace, sa lecture, '
                "l'estimation du plancher de bruit, et le banc de rejeu "
                '(tool/rejoue_trace.dart).\n\n'
                'Ce qui vient ensuite : le point de bascule du magnétomètre, '
                'puis le lot 1.',
              ),
            ],
          ),
        ),
      ),
    );
  }
}
