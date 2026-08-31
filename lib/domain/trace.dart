/// Lecture du format de trace de M7.2.
///
/// ```text
/// t_ns,capteur,x,y,z,note
/// ```
///
/// Le parsing vit dans le domaine, et pas dans `tool/`, pour deux raisons :
/// il se teste en Dart pur, et l'enregistrement de trace en build de debug
/// devra écrire exactement ce que ceci relit. Un format lu par un code et écrit
/// par un autre finit toujours par diverger.
///
/// Ce fichier ne fait **pas** d'I/O : il transforme des lignes déjà lues. C'est
/// l'appelant qui ouvre le fichier — `tool/rejoue_trace.dart` en ligne de
/// commande, la couche `data/` dans l'application.
library;

import 'package:aplomb/domain/echantillon.dart';

/// Ce qu'une ligne de trace a produit : un échantillon, ou la raison du rejet.
sealed class LigneTrace {
  const LigneTrace();
}

/// Une ligne lue sans encombre.
final class LigneValide extends LigneTrace {
  /// Construit le resultat d'une ligne valide.
  const LigneValide(this.echantillon);

  /// L'echantillon que la ligne portait.
  final Echantillon echantillon;
}

/// Une ligne qu'on n'a pas su lire.
///
/// Elle n'interrompt pas la lecture : une trace de 40 000 lignes dont trois
/// sont tronquées — coupure d'alimentation, fichier non vidé — reste
/// exploitable, et la jeter entière serait perdre un relevé terrain pour trois
/// lignes. Mais les rejets se comptent et se rapportent : une trace où un quart
/// des lignes est illisible n'est pas une trace, c'est un incident.
final class LigneRejetee extends LigneTrace {
  /// Construit un rejet, avec de quoi le retrouver dans le fichier.
  const LigneRejetee(this.numero, this.raison, this.contenu);

  /// Numero de ligne dans le fichier, en partant de 1.
  final int numero;

  /// Ce qui n'allait pas, en francais et lisible dans un rapport.
  final String raison;

  /// La ligne telle qu'elle etait, pour pouvoir la relire.
  final String contenu;
}

/// Le résultat de la lecture d'une trace entière.
class Trace {
  /// Construit une trace a partir de ce que la lecture a produit.
  const Trace({required this.echantillons, required this.rejets});

  /// Les echantillons lus, tous capteurs meles, dans l'ordre du fichier.
  final List<Echantillon> echantillons;

  /// Les lignes qu'on n'a pas su lire.
  final List<LigneRejetee> rejets;

  /// Vrai si aucune ligne n'a produit d'echantillon.
  bool get estVide => echantillons.isEmpty;

  /// Les échantillons d'un capteur donné, dans l'ordre d'arrivée.
  List<Echantillon> parCapteur(Capteur capteur) =>
      echantillons.where((e) => e.capteur == capteur).toList();

  /// Les notes d'opérateur distinctes, hors note vide.
  ///
  /// Vide veut dire qu'aucune vérité terrain n'accompagne la trace : elle ne
  /// prouve rien (M7.2), et le banc doit le dire plutôt que de rendre un
  /// résultat.
  Set<String> get notes =>
      echantillons.map((e) => e.note).where((n) => n.isNotEmpty).toSet();

  /// Durée couverte, en secondes, d'après les horodatages capteur.
  double get dureeSecondes {
    if (echantillons.length < 2) return 0;
    return (echantillons.last.tNs - echantillons.first.tNs) / 1e9;
  }
}

/// Lit une trace à partir de ses lignes, en-tête compris.
///
/// L'en-tête est reconnu et ignoré s'il est présent ; une trace qui n'en a pas
/// se lit quand même.
Trace lireTrace(Iterable<String> lignes) {
  final echantillons = <Echantillon>[];
  final rejets = <LigneRejetee>[];
  var numero = 0;

  for (final ligne in lignes) {
    numero++;
    final texte = ligne.trim();
    if (texte.isEmpty) continue;
    if (numero == 1 && texte.startsWith('t_ns,')) continue;

    final resultat = lireLigne(texte, numero);
    switch (resultat) {
      case LigneValide(:final echantillon):
        echantillons.add(echantillon);
      case LigneRejetee():
        rejets.add(resultat);
    }
  }

  return Trace(echantillons: echantillons, rejets: rejets);
}

/// Lit une ligne de trace.
///
/// La note est le dernier champ et peut être vide. Elle ne peut pas contenir de
/// virgule — l'enregistreur ne doit pas en produire — mais si elle en contient,
/// on préfère recoller les morceaux plutôt que de rejeter la ligne : perdre un
/// échantillon coûte plus cher qu'une note approximative.
LigneTrace lireLigne(String texte, int numero) {
  final champs = texte.split(',');
  if (champs.length < 5) {
    return LigneRejetee(numero, 'moins de 5 champs', texte);
  }

  final tNs = int.tryParse(champs[0]);
  if (tNs == null) {
    return LigneRejetee(numero, 'horodatage illisible', texte);
  }

  final capteur = Capteur.parCode(champs[1]);
  if (capteur == null) {
    return LigneRejetee(numero, 'capteur inconnu « ${champs[1]} »', texte);
  }

  final x = double.tryParse(champs[2]);
  final y = double.tryParse(champs[3]);
  final z = double.tryParse(champs[4]);
  if (x == null || y == null || z == null) {
    return LigneRejetee(numero, 'composante illisible', texte);
  }

  final note = champs.length > 5 ? champs.sublist(5).join(',').trim() : '';

  return LigneValide(
    Echantillon(tNs: tNs, capteur: capteur, x: x, y: y, z: z, note: note),
  );
}
