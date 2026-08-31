import 'package:aplomb/domain/echantillon.dart';
import 'package:aplomb/domain/trace.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('M7.2 — format de trace', () {
    test("M7.2 — l'en-tete est reconnu et n'est pas pris pour une donnee", () {
      final trace = lireTrace([
        't_ns,capteur,x,y,z,note',
        '1000,magneto_uncal,1.0,2.0,2.0,rien',
      ]);

      expect(trace.echantillons, hasLength(1));
      expect(trace.rejets, isEmpty);
    });

    test('M7.2 — une trace sans en-tete se lit quand meme', () {
      final trace = lireTrace(['1000,magneto_uncal,1.0,2.0,2.0,rien']);

      expect(trace.echantillons, hasLength(1));
    });

    test("M1.5 — l'horodatage est repris tel quel, sans recalage", () {
      // Un horodatage monotone de capteur est un grand entier arbitraire. Le
      // recaler sur zero, ou le convertir en millisecondes, casserait le rejeu
      // a l'identique que M1.5 exige.
      final trace = lireTrace(['987654321098765,accel,0,0,9.81,']);

      expect(trace.echantillons.single.tNs, 987654321098765);
    });

    test('M7.2 — les trois capteurs sont reconnus par leur code', () {
      final trace = lireTrace([
        '1,accel,0,0,0,',
        '2,gyro,0,0,0,',
        '3,magneto_uncal,0,0,0,',
      ]);

      expect(
        trace.echantillons.map((e) => e.capteur),
        [
          Capteur.accelerometre,
          Capteur.gyroscope,
          Capteur.magnetometreNonCalibre,
        ],
      );
    });

    test('un capteur inconnu est rejete, pas devine', () {
      final trace = lireTrace(['1,magneto_calibre,0,0,0,']);

      expect(trace.echantillons, isEmpty);
      expect(trace.rejets.single.raison, contains('capteur inconnu'));
    });

    test('une ligne abimee ne fait pas perdre la trace entiere', () {
      // Une coupure d'alimentation tronque la derniere ligne. Jeter le fichier
      // entier serait perdre un releve terrain pour une ligne.
      final trace = lireTrace([
        '1,magneto_uncal,1,0,0,rien',
        '2,magneto_uncal,PAS_UN_NOMBRE,0,0,rien',
        '3,magneto_unc',
        '4,magneto_uncal,3,0,0,rien',
      ]);

      expect(trace.echantillons, hasLength(2));
      expect(trace.rejets, hasLength(2));
      expect(trace.rejets.first.numero, 2);
    });

    test('la note est facultative', () {
      final trace = lireTrace(['1,magneto_uncal,1,0,0,']);

      expect(trace.echantillons.single.note, isEmpty);
    });

    test('une note contenant une virgule est recollee, pas rejetee', () {
      final trace = lireTrace(['1,magneto_uncal,1,0,0,montant, deuxieme']);

      expect(trace.echantillons.single.note, 'montant, deuxieme');
    });

    test('M4.2 — la norme est invariante a la rotation', () {
      // Le meme vecteur, oriente autrement, doit donner la meme norme : c'est
      // ce qui rend la mesure utilisable quand on incline le telephone en
      // balayant.
      const a = Echantillon(
        tNs: 0,
        capteur: Capteur.magnetometreNonCalibre,
        x: 3,
        y: 4,
        z: 0,
      );
      const b = Echantillon(
        tNs: 0,
        capteur: Capteur.magnetometreNonCalibre,
        x: 0,
        y: 3,
        z: 4,
      );

      expect(a.norme, closeTo(5, 1e-9));
      expect(b.norme, closeTo(5, 1e-9));
    });

    test('M7.2 — une trace sans note ne porte aucune verite terrain', () {
      final trace = lireTrace([
        '1,magneto_uncal,1,0,0,',
        '2,magneto_uncal,2,0,0,',
      ]);

      expect(trace.notes, isEmpty);
    });

    test('la duree se calcule sur les horodatages capteur', () {
      final trace = lireTrace([
        '1000000000,magneto_uncal,1,0,0,',
        '3000000000,magneto_uncal,1,0,0,',
      ]);

      expect(trace.dureeSecondes, closeTo(2, 1e-9));
    });
  });
}
