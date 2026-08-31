import 'dart:math' as math;

import 'package:aplomb/domain/echantillon.dart';
import 'package:aplomb/domain/magneto/bruit.dart';
import 'package:flutter_test/flutter_test.dart';

/// Fabrique une suite d'echantillons magneto a 100 Hz.
///
/// [amplitude] est l'etendue crete-a-crete du signal ajoute autour de [base] :
/// on veut controler exactement ce que l'estimateur doit trouver, donc on
/// n'utilise pas de tirage aleatoire — un test qui depend d'une graine se
/// debogue mal.
List<Echantillon> echantillons({
  required int nombre,
  required String note,
  double base = 640,
  double amplitude = 0,
  int depart = 0,
}) {
  return List.generate(nombre, (i) {
    // Une dent de scie : etendue exactement egale a `amplitude`, et un ecart
    // type qui en decoule de facon deterministe.
    final phase = (i % 4) / 3;
    return Echantillon(
      tNs: depart + i * 10000000,
      capteur: Capteur.magnetometreNonCalibre,
      x: base + amplitude * (phase - 0.5),
      y: 0,
      z: 0,
      note: note,
    );
  });
}

void main() {
  group('M4.5 — plancher de bruit', () {
    test("sans segment « rien », le bruit n'est pas etabli", () {
      // Une trace sans repos declare ne permet pas de caler un seuil. Rendre
      // un chiffre quand meme serait pire que ne rien rendre (M1.2).
      final bruit = estimerBruit(echantillons(nombre: 500, note: 'montant'));

      expect(bruit.estEtabli, isFalse);
      expect(bruit.sigma, isNull);
    });

    test('un segment trop court ne suffit pas', () {
      // Dix echantillons a 100 Hz, c'est un dixieme de seconde : en dessous du
      // minimum par fenetre.
      final bruit = estimerBruit(echantillons(nombre: 10, note: 'rien'));

      expect(bruit.estEtabli, isFalse);
    });

    test('sur un segment calme, le sigma correspond au bruit injecte', () {
      final bruit = estimerBruit(
        echantillons(nombre: 500, note: 'rien', amplitude: 0.6),
      );

      expect(bruit.estEtabli, isTrue);
      // Dent de scie d'etendue 0,6 : ecart type theorique proche de 0,224.
      expect(bruit.sigma, closeTo(0.224, 0.02));
      expect(bruit.fenetresRetenues, greaterThanOrEqualTo(4));
      expect(bruit.fenetresAgitees, 0);
    });

    test(
      'M4.5 — une fenetre agitee etiquetee « rien » ne gonfle pas le sigma',
      () {
        // LE test de ce fichier, et il vient d'un vrai defaut trouve le
        // 2026-08-28 sur la premiere trace annotee du projet.
        //
        // L'operateur laisse la note « rien » active pendant qu'il repose un
        // objet ou deplace le telephone. L'ecart type calcule sur l'ensemble
        // du segment donnait 15 µT la ou le plancher reel etait de 0,15 — un
        // facteur cent, qui classait un signal a trente sigmas « dans le
        // bruit » et aurait fait conclure que la fonction ne marche pas.
        //
        // Une etiquette dit l'intention de l'operateur, pas l'etat du
        // telephone. La mediane des fenetres doit donc ignorer l'agitation.
        final calme = echantillons(nombre: 800, note: 'rien', amplitude: 0.6);
        final agitee = echantillons(
          nombre: 200,
          note: 'rien',
          amplitude: 60,
          depart: 800 * 10000000,
        );

        final bruit = estimerBruit([...calme, ...agitee]);

        expect(bruit.estEtabli, isTrue);
        expect(bruit.fenetresAgitees, greaterThan(0));
        // Sans la mediane, le sigma partirait a plusieurs µT.
        expect(bruit.sigma, lessThan(0.5));
      },
    );

    test('le decoupage porte sur le temps, pas sur un nombre de points', () {
      // Deux appareils, deux cadences, meme bruit physique : le sigma estime
      // doit etre le meme. Une fenetre definie en nombre d'echantillons ne
      // couvrirait pas la meme duree et donnerait deux resultats.
      final cent = echantillons(nombre: 500, note: 'rien', amplitude: 0.6);
      final cinquante = List.generate(250, (i) {
        final phase = (i % 4) / 3;
        return Echantillon(
          tNs: i * 20000000,
          capteur: Capteur.magnetometreNonCalibre,
          x: 640 + 0.6 * (phase - 0.5),
          y: 0,
          z: 0,
          note: 'rien',
        );
      });

      final a = estimerBruit(cent).sigma!;
      final b = estimerBruit(cinquante).sigma!;

      expect(a, closeTo(b, 0.05));
    });

    test('un capteur fige rend un sigma nul, et le dit', () {
      // Pas une erreur : un sigma nul est une information, et l'appelant doit
      // pouvoir la distinguer d'une absence de mesure.
      final bruit = estimerBruit(echantillons(nombre: 500, note: 'rien'));

      expect(bruit.estEtabli, isTrue);
      expect(bruit.sigma, closeTo(0, 1e-9));
    });
  });

  group('estimation robuste', () {
    test('la mediane resiste a une minorite de fenetres tres agitees', () {
      final calme = echantillons(nombre: 1000, note: 'rien', amplitude: 0.4);
      final bruyantes = <Echantillon>[];
      for (var bloc = 0; bloc < 3; bloc++) {
        bruyantes.addAll(
          echantillons(
            nombre: 100,
            note: 'rien',
            amplitude: 100,
            depart: (1000 + bloc * 100) * 10000000,
          ),
        );
      }

      final bruit = estimerBruit([...calme, ...bruyantes]);

      expect(bruit.sigma, lessThan(0.3));
      expect(bruit.fenetresAgitees, 3);
    });

    test('sqrt et ecart type restent coherents sur un cas connu', () {
      // Garde-fou contre une erreur de formule : population, pas echantillon.
      final valeurs = [2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0];
      final moyenne = valeurs.reduce((a, b) => a + b) / valeurs.length;
      final variance =
          valeurs
              .map((v) => (v - moyenne) * (v - moyenne))
              .reduce((a, b) => a + b) /
          valeurs.length;

      expect(math.sqrt(variance), closeTo(2, 1e-9));
    });
  });
}
