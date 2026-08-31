/// L'unité d'entrée de tout ce qui mesure.
///
/// Un échantillon est ce que le capteur a rendu, sans transformation : trois
/// composantes et l'horodatage monotone du capteur lui-même. Le plugin Kotlin
/// ne filtre rien, ne moyenne rien, ne décide rien — tout le traitement vit
/// dans `lib/domain/`, en Dart pur.
///
/// Ce fichier n'importe ni `package:flutter` ni le plugin capteur — c'est la
/// contrainte qui rend les algorithmes rejouables sur des traces enregistrées
/// sur de vrais murs, et donc réglables sans remonter sur un escabeau.
/// `dart:math` est la bibliothèque standard de Dart et ne l'enfreint pas.
library;

import 'dart:math' as math;

/// Le capteur d'où vient un échantillon.
///
/// Les noms correspondent exactement au champ `capteur` du format de trace de
/// M7.2 : c'est ce qui permet de relire un fichier sans table de conversion.
enum Capteur {
  /// Accéléromètre trois axes, en m/s².
  accelerometre('accel'),

  /// Gyroscope trois axes, en rad/s.
  ///
  /// Attention : certains appareils d'entrée de gamme n'ont pas de gyroscope
  /// physique et exposent un capteur **virtuel** reconstruit depuis
  /// l'accéléromètre. Android ne le signale par aucun drapeau.
  gyroscope('gyro'),

  /// Magnétomètre **non calibré** (M4.1). Jamais le calibré : sa correction
  /// *hard iron* adaptative fait disparaître l'anomalie recherchée au bout de
  /// quelques secondes.
  magnetometreNonCalibre('magneto_uncal');

  const Capteur(this.code);

  /// Le code tel qu'il apparaît dans une trace CSV.
  final String code;

  /// Rend le capteur portant ce code, ou `null` si le code est inconnu.
  ///
  /// Un code inconnu n'est pas une erreur : une trace peut porter un capteur
  /// qu'une version ultérieure a ajouté, et la relire doit rester possible.
  static Capteur? parCode(String code) {
    for (final capteur in Capteur.values) {
      if (capteur.code == code) return capteur;
    }
    return null;
  }
}

/// Un relevé capteur, horodaté par le capteur lui-même.
///
/// L'horodatage est **monotone et en nanosecondes**, tel que rendu par la
/// couche d'acquisition (M1.5). Il n'est ni recalé sur l'horloge système, ni
/// converti, ni remis à zéro : c'est ce qui rend une trace rejouable à
/// l'identique, des mois plus tard, sur une autre machine.
///
/// Le domaine ne lit jamais l'heure. Toute durée se calcule par différence
/// entre deux horodatages d'échantillons.
class Echantillon {
  /// Construit un échantillon tel que rendu par la couche d'acquisition.
  const Echantillon({
    required this.tNs,
    required this.capteur,
    required this.x,
    required this.y,
    required this.z,
    this.note = '',
  });

  /// Horodatage monotone du capteur, en nanosecondes.
  final int tNs;

  /// Le capteur d'où vient ce relevé.
  final Capteur capteur;

  /// Première composante, dans l'unité du capteur.
  final double x;

  /// Deuxième composante, dans l'unité du capteur.
  final double y;

  /// Troisième composante, dans l'unité du capteur.
  final double z;

  /// Note d'opérateur, présente uniquement sur les échantillons relus d'une
  /// trace (M7.2). Vide en fonctionnement normal.
  ///
  /// Elle porte la vérité terrain — `vis`, `montant`, `rien` — et c'est elle
  /// qui permet de confronter ce que l'algorithme conclut à ce que l'opérateur
  /// voyait. Une trace sans note ne prouve rien.
  ///
  /// **Attention** : une note dit l'intention de l'opérateur au moment où il a
  /// appuyé, pas l'état du téléphone. Un segment marqué `rien` peut contenir
  /// des manipulations. Voir la compétence `signal-et-traces`.
  final String note;

  /// La norme du vecteur.
  ///
  /// Pour le magnétomètre, c'est **le** signal exploité (M4.2) : elle est
  /// invariante à la rotation, ce qui est indispensable puisque l'utilisateur
  /// incline le téléphone en balayant. Sur un axe seul, on ne lirait que le
  /// champ terrestre qui tourne.
  double get norme => math.sqrt(x * x + y * y + z * z);
}
