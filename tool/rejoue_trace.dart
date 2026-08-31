/// Le banc de mesure : rejoue une trace dans les algorithmes courants.
///
/// ```bash
/// dart run tool/rejoue_trace.dart traces/*.csv
/// ```
///
/// Il existe **avant le premier algorithme**, et c'est délibéré : un algorithme
/// écrit sans son banc se règle à l'œil sur un mur et ne se corrige plus. Tant
/// qu'aucun algorithme n'est branché, il décrit ce que la trace contient et le
/// dit franchement — ce qui est déjà ce qu'il faut pour décider si une trace
/// est exploitable.
///
/// Il n'affiche jamais un résultat qu'une trace ne porte pas. Une trace sans
/// note d'opérateur n'a pas de vérité terrain (M7.2) : il le dit, et il
/// s'arrête là plutôt que de rendre des chiffres qu'on prendrait pour une
/// conclusion.
library;

import 'dart:io';

import 'package:aplomb/domain/echantillon.dart';
import 'package:aplomb/domain/magneto/bruit.dart';
import 'package:aplomb/domain/trace.dart';

/// Le facteur de M4.5 — « de l'ordre de trois écarts types ».
///
/// Il est ici pour donner un repère de lecture, pas pour être appliqué : le
/// seuil de l'application se calcule dans le domaine, avec son plancher dérivé
/// de la résolution du capteur. Le banc affiche des sigmas et laisse la lecture
/// se faire contre ce repère.
const double kSigma = 3;

/// Ecrit une ligne de rapport sur la sortie standard.
///
/// Passer par une fonction plutot que d'appeler `stdout.writeln` partout n'est
/// pas qu'une question de lint : un rapport se lit mieux ecrit comme du texte
/// que comme une cascade d'appels sur un receveur.
void _dis(String ligne) => stdout.writeln(ligne);

Future<int> main(List<String> arguments) async {
  if (arguments.isEmpty) {
    stderr.writeln('usage : dart run tool/rejoue_trace.dart <trace.csv> ...');
    return 64;
  }

  var codeSortie = 0;
  for (final chemin in arguments) {
    final fichier = File(chemin);
    if (!fichier.existsSync()) {
      stderr.writeln('introuvable : $chemin');
      codeSortie = 66;
      continue;
    }
    _rejouer(chemin, lireTrace(await fichier.readAsLines()));
  }
  return codeSortie;
}

void _rejouer(String chemin, Trace trace) {
  final nom = chemin.split(RegExp(r'[/\\]')).last;
  _dis('\n${'=' * 72}\n$nom\n${'=' * 72}');

  if (trace.estVide) {
    _dis('  Aucun échantillon lisible. Rien à rejouer.');
    _rapporterRejets(trace);
    return;
  }

  _acquisition(trace);
  _rapporterRejets(trace);

  final magneto = trace.parCapteur(Capteur.magnetometreNonCalibre);
  if (magneto.isEmpty) {
    _dis("\nPas d'échantillon magnéto : rien de plus à dire ici.");
    return;
  }

  if (trace.notes.isEmpty) {
    _dis("\nNOTES D'OPÉRATEUR");
    _dis("  AUCUNE. Cette trace ne prouve rien (M7.2) : elle n'a pas de");
    _dis("  vérité terrain, et rien ne permet de confronter ce qu'un");
    _dis('  algorithme conclurait à ce qui était réellement là.');
    return;
  }

  _notes(magneto, trace.notes);
  _bruit(magneto, trace.notes);
  _algorithmes();
}

void _acquisition(Trace trace) {
  _dis('\nACQUISITION');
  _dis('  durée                ${trace.dureeSecondes.toStringAsFixed(1)} s');
  for (final capteur in Capteur.values) {
    final n = trace.parCapteur(capteur).length;
    if (n > 0) _dis('  ${capteur.code.padRight(20)} $n échantillons');
  }

  final magneto = trace.parCapteur(Capteur.magnetometreNonCalibre);
  final pas = _pasMs(magneto);
  if (pas.isEmpty) return;

  final median = _mediane(pas);
  _dis(
    '  cadence réelle       ${(1000 / median).toStringAsFixed(1)} Hz'
    '  (pas médian ${median.toStringAsFixed(1)} ms)',
  );

  // Un pas médian correct peut cacher des trous, et un filtre écrit en
  // supposant un pas constant se casse précisément dessus. Le domaine dérive
  // son pas de tNs échantillon par échantillon, mais un trou franc reste une
  // information sur la qualité du relevé.
  final pire = pas.reduce((a, b) => a > b ? a : b);
  final signale = pire > 3 * median ? '   <- trou franc' : '';
  _dis('  pire trou            ${pire.toStringAsFixed(1)} ms$signale');
}

void _rapporterRejets(Trace trace) {
  if (trace.rejets.isEmpty) return;
  final total = trace.rejets.length + trace.echantillons.length;
  final part = 100 * trace.rejets.length / total;
  _dis(
    '\n  ${trace.rejets.length} ligne(s) rejetée(s)'
    ' (${part.toStringAsFixed(1)} %)',
  );
  for (final rejet in trace.rejets.take(5)) {
    _dis('    ligne ${rejet.numero} : ${rejet.raison}');
  }
  if (part > 5) {
    _dis("    Au-delà de quelques lignes, ce n'est plus une trace abîmée");
    _dis("    mais un incident d'enregistrement : à refaire.");
  }
}

void _notes(List<Echantillon> magneto, Set<String> notes) {
  _dis("\nNOTES D'OPÉRATEUR");
  for (final note in notes.toList()..sort()) {
    final valeurs = magneto.where((e) => e.note == note).map((e) => e.norme);
    final liste = valeurs.toList()..sort();
    _dis(
      '  ${note.padRight(16)} ${liste.length.toString().padLeft(6)} éch.'
      '  med ${_mediane(liste).toStringAsFixed(2)} µT'
      '  min ${liste.first.toStringAsFixed(2)}'
      '  max ${liste.last.toStringAsFixed(2)}',
    );
  }
}

void _bruit(List<Echantillon> magneto, Set<String> notes) {
  _dis('\nBRUIT ET RAPPORT SIGNAL/BRUIT');
  final bruit = estimerBruit(magneto);

  if (!bruit.estEtabli) {
    _dis('  Pas de segment « rien » exploitable (une seconde continue');
    _dis("  minimum). Le bruit de fond n'est mesuré par rien.");
    return;
  }

  final sigma = bruit.sigma!;
  final calme = magneto.where((e) => e.note == 'rien').map((e) => e.norme);
  final reference = _mediane(calme.toList()..sort());

  _dis('  référence « rien »   ${reference.toStringAsFixed(2)} µT');
  _dis(
    '  sigma du bruit       ${sigma.toStringAsFixed(3)} µT'
    "   (médiane sur ${bruit.fenetresRetenues} fenêtres d'1 s)",
  );
  _dis(
    '  seuil à ${kSigma.toInt()} sigma      '
    '${(kSigma * sigma).toStringAsFixed(3)} µT  (M4.5)',
  );

  if (bruit.fenetresAgitees > 0) {
    _dis('  ${bruit.fenetresAgitees} fenêtre(s) écartée(s) : notées « rien »');
    _dis('  mais le téléphone ou un objet remuait. Une étiquette dit');
    _dis("  l'intention de l'opérateur, pas l'état du téléphone.");
  }

  if (sigma <= 0) {
    _dis('  sigma nul — capteur figé ou trace tronquée. À vérifier.');
    return;
  }

  _dis('');
  for (final note in notes.toList()..sort()) {
    if (note == 'rien') continue;
    final ecarts = magneto
        .where((e) => e.note == note)
        .map((e) => (e.norme - reference).abs());
    if (ecarts.isEmpty) continue;
    final amplitude = ecarts.reduce((a, b) => a > b ? a : b);
    final rapport = amplitude / sigma;
    final verdict = rapport >= 10
        ? 'franchement au-dessus'
        : rapport >= kSigma
        ? 'exploitable'
        : 'DANS LE BRUIT';
    _dis(
      '  ${note.padRight(16)} écart max '
      '${amplitude.toStringAsFixed(2).padLeft(7)} µT'
      '  = ${rapport.toStringAsFixed(1).padLeft(6)} sigma'
      '  -> $verdict',
    );
  }
}

void _algorithmes() {
  _dis('\nALGORITHMES');
  _dis("  Aucun n'est encore branché — le lot 6 est conditionné au point");
  _dis('  de bascule (docs/ROADMAP.md). Ce banc existe avant eux, exprès :');
  _dis("  un algorithme écrit sans son banc se règle à l'œil sur un mur et");
  _dis('  ne se corrige plus.');
  _dis('');
  _dis('  À brancher ici quand ils existeront : baseline et son gel (M4.3,');
  _dis('  M4.4), seuil adaptatif (M4.5), flancs et centre (M4.6), entraxe');
  _dis('  (M4.7) — chacun confronté aux notes ci-dessus.');
}

List<double> _pasMs(List<Echantillon> echantillons) {
  final pas = <double>[];
  for (var i = 1; i < echantillons.length; i++) {
    final delta = echantillons[i].tNs - echantillons[i - 1].tNs;
    if (delta > 0) pas.add(delta / 1e6);
  }
  return pas;
}

double _mediane(List<double> valeurs) {
  final triees = [...valeurs]..sort();
  final milieu = triees.length ~/ 2;
  if (triees.length.isOdd) return triees[milieu];
  return (triees[milieu - 1] + triees[milieu]) / 2;
}
