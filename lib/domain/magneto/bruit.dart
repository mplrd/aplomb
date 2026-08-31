/// Estimation du plancher de bruit du magnétomètre.
///
/// C'est la grandeur sur laquelle M4.5 cale son seuil : « de l'ordre de trois
/// écarts types ». Elle est donc au cœur de la détection, et se trompe dessus
/// se paie deux fois — en montants ratés si on la surestime, en fausses
/// détections si on la sous-estime.
library;

import 'dart:math' as math;

import 'package:aplomb/domain/echantillon.dart';

/// Ce qu'une estimation de bruit a produit.
class Bruit {
  /// Construit un résultat d'estimation.
  const Bruit({
    required this.sigma,
    required this.fenetresRetenues,
    required this.fenetresAgitees,
  });

  /// Écart type du bruit, en µT. `null` si la trace ne permet pas de l'établir.
  final double? sigma;

  /// Nombre de fenêtres d'une seconde effectivement utilisées.
  final int fenetresRetenues;

  /// Fenêtres écartées parce qu'elles bougeaient franchement.
  ///
  /// Ce compte n'est pas un détail de calcul : il dit à l'opérateur que son
  /// segment de repos n'en était pas un, ce qui est la première chose à
  /// corriger au relevé suivant.
  final int fenetresAgitees;

  /// Vrai si la trace a permis d'établir un plancher de bruit.
  bool get estEtabli => sigma != null;
}

/// Estime le plancher de bruit sur les échantillons portant [noteCalme].
///
/// **Le bruit ne se mesure jamais sur l'écart type global d'un segment
/// étiqueté.** Trouvé sur la première trace annotée du projet, le 2026-08-28 :
/// l'opérateur laisse la note « rien » active pendant qu'il repose un objet ou
/// déplace le téléphone. Douze des vingt-huit secondes étiquetées « rien »
/// étaient des manipulations, et l'écart type global donnait 15 µT là où le
/// plancher réel est de 0,15 — un facteur cent, qui classait un signal à trente
/// sigmas « dans le bruit ».
///
/// Une étiquette dit l'intention de l'opérateur, pas l'état du téléphone. Et il
/// n'y a pas de correction possible côté protocole : personne ne peut appuyer
/// sur un bouton pendant le geste même qui rend le segment invalide.
///
/// D'où le découpage en fenêtres et la **médiane** des écarts types : une
/// fenêtre agitée est un point haut de la distribution, la médiane l'ignore.
/// C'est ce qu'est un plancher de bruit — le calme habituel, pas la moyenne des
/// accidents.
Bruit estimerBruit(
  List<Echantillon> echantillons, {
  String noteCalme = 'rien',
  int dureeFenetreNs = 1000000000,
  int minEchantillonsParFenetre = 20,
  double facteurAgitation = 10,
}) {
  final fenetres = _decouper(
    echantillons.where((e) => e.note == noteCalme).toList(),
    dureeFenetreNs,
    minEchantillonsParFenetre,
  );

  if (fenetres.isEmpty) {
    return const Bruit(sigma: null, fenetresRetenues: 0, fenetresAgitees: 0);
  }

  final etendues = fenetres.map(_etendue).toList();
  final seuilAgitation = facteurAgitation * _mediane(etendues);
  final retenues = <List<double>>[];
  var agitees = 0;

  for (var i = 0; i < fenetres.length; i++) {
    if (etendues[i] <= seuilAgitation) {
      retenues.add(fenetres[i]);
    } else {
      agitees++;
    }
  }

  if (retenues.isEmpty) {
    return Bruit(
      sigma: null,
      fenetresRetenues: 0,
      fenetresAgitees: agitees,
    );
  }

  return Bruit(
    sigma: _mediane(retenues.map(_ecartType).toList()),
    fenetresRetenues: retenues.length,
    fenetresAgitees: agitees,
  );
}

/// Découpe en fenêtres de durée fixe, d'après les horodatages capteur.
///
/// Le découpage porte sur le temps et non sur un nombre d'échantillons : la
/// cadence réelle varie, et une fenêtre de « 100 échantillons » ne couvre pas
/// la même durée d'un appareil à l'autre.
List<List<double>> _decouper(
  List<Echantillon> echantillons,
  int dureeFenetreNs,
  int minParFenetre,
) {
  final fenetres = <List<double>>[];
  var courante = <double>[];
  int? debut;

  for (final e in echantillons) {
    debut ??= e.tNs;
    if (e.tNs - debut >= dureeFenetreNs) {
      if (courante.length >= minParFenetre) fenetres.add(courante);
      courante = <double>[];
      debut = e.tNs;
    }
    courante.add(e.norme);
  }
  if (courante.length >= minParFenetre) fenetres.add(courante);

  return fenetres;
}

double _etendue(List<double> v) => v.reduce(math.max) - v.reduce(math.min);

double _mediane(List<double> valeurs) {
  final triees = [...valeurs]..sort();
  final milieu = triees.length ~/ 2;
  if (triees.length.isOdd) return triees[milieu];
  return (triees[milieu - 1] + triees[milieu]) / 2;
}

/// Écart type de population, pas d'échantillon.
///
/// On mesure le bruit d'une population complète de relevés, pas un
/// sous-ensemble tiré d'une population plus large. La différence est de
/// l'ordre du pour cent sur cent échantillons, mais le choix se justifie.
double _ecartType(List<double> valeurs) {
  final moyenne = valeurs.reduce((a, b) => a + b) / valeurs.length;
  final variance =
      valeurs
          .map((v) => (v - moyenne) * (v - moyenne))
          .reduce((a, b) => a + b) /
      valeurs.length;
  return math.sqrt(variance);
}
