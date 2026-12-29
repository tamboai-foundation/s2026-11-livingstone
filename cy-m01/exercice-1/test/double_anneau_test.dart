import 'package:cy_m01_exercice_1/double_anneau.dart';
import 'package:test/test.dart';

const String alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ';
const String alphabetMinuscule = 'abcdefghijklmnopqrstuvwxyz';

/// Toutes les clés valides : 6 décalages de voyelles × 20 décalages de
/// consonnes, sans la clé triviale (0, 0) qui ne protège rien.
List<DoubleAnneau> toutesLesCles() {
  final cles = <DoubleAnneau>[];
  for (var dv = 0; dv < DoubleAnneau.voyelles.length; dv++) {
    for (var dc = 0; dc < DoubleAnneau.consonnes.length; dc++) {
      if (dv == 0 && dc == 0) continue;
      cles.add(DoubleAnneau(decalageVoyelles: dv, decalageConsonnes: dc));
    }
  }
  return cles;
}

void main() {
  group('Exemple de référence (clé voyelles +2, consonnes +3)', () {
    final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);

    test('protège BONJOUR en FYRMYAV', () {
      expect(doubleAnneau.proteger('BONJOUR'), 'FYRMYAV');
    });

    test('déprotège FYRMYAV en BONJOUR', () {
      expect(doubleAnneau.deproteger('FYRMYAV'), 'BONJOUR');
    });

    test('conserve la casse et la ponctuation', () {
      expect(doubleAnneau.proteger('Bonjour, le monde !'), 'Fyrmyav, po qyrho !');
      expect(doubleAnneau.deproteger('Fyrmyav, po qyrho !'), 'Bonjour, le monde !');
    });
  });

  group("Règle d'or : chaque lettre protégée a une seule origine", () {
    test('la table de protection couvre les 26 majuscules et 26 minuscules', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      expect(doubleAnneau.tableProtection, hasLength(52));
      expect(doubleAnneau.tableDeProtection, hasLength(52));
    });

    test('les 26 lettres majuscules protégées sont toutes différentes', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      final protegees = alphabet.split('').map(doubleAnneau.proteger).toList();
      expect(protegees.toSet(), hasLength(26));
      expect(protegees.toSet(), equals(alphabet.split('').toSet()));
    });

    test("deux lettres d'origine différentes ne donnent jamais la même lettre protégée", () {
      final toutesLettres = '$alphabet$alphabetMinuscule'.split('');
      for (final cle in toutesLesCles()) {
        final dejaVues = <String>{};
        for (final lettre in toutesLettres) {
          final protegee = cle.proteger(lettre);
          expect(
            dejaVues.add(protegee),
            isTrue,
            reason: 'Clé (${cle.decalageVoyelles}, ${cle.decalageConsonnes}) : '
                '« $protegee » est produite deux fois.',
          );
        }
        expect(dejaVues, hasLength(52));
      }
    });

    test("chaque lettre protégée renvoie à une seule lettre d'origine", () {
      final toutesLettres = '$alphabet$alphabetMinuscule'.split('');
      for (final cle in toutesLesCles()) {
        final originesRetrouvees = <String>{};
        for (final lettre in toutesLettres) {
          final protegee = cle.proteger(lettre);
          final origine = cle.deproteger(protegee);
          expect(origine, lettre);
          expect(originesRetrouvees.add(origine), isTrue);
        }
        expect(originesRetrouvees, hasLength(52));
      }
    });

    test('aucune collision entre voyelles et consonnes', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 4, decalageConsonnes: 7);
      final voyellesProtegees =
          DoubleAnneau.voyelles.split('').map(doubleAnneau.proteger).toSet();
      final consonnesProtegees =
          DoubleAnneau.consonnes.split('').map(doubleAnneau.proteger).toSet();

      expect(voyellesProtegees, hasLength(DoubleAnneau.voyelles.length));
      expect(consonnesProtegees, hasLength(DoubleAnneau.consonnes.length));
      expect(voyellesProtegees.intersection(consonnesProtegees), isEmpty);
    });

    test('les voyelles restent des voyelles et les consonnes restent des consonnes', () {
      for (final cle in toutesLesCles()) {
        for (final voyelle in DoubleAnneau.voyelles.split('')) {
          expect(cle.proteger(voyelle), isIn(DoubleAnneau.voyelles.split('')));
        }
        for (final consonne in DoubleAnneau.consonnes.split('')) {
          expect(cle.proteger(consonne), isIn(DoubleAnneau.consonnes.split('')));
        }
      }
    });
  });

  group('Protéger puis déprotéger redonne exactement le message', () {
    const messages = <String>[
      '',
      'A',
      'Z',
      'a',
      'z',
      'BONJOUR',
      'Bonjour, le monde !',
      'Portez ce vieux whisky au juge blond qui fume',
      'ABCDEFGHIJKLMNOPQRSTUVWXYZ',
      'abcdefghijklmnopqrstuvwxyz',
      "Élève à l'école : ça va ? 123 !",
      'Ligne 1\nLigne 2\tfin',
      'Emoji 😀🚀 et symboles @#%&*()',
      '   espaces   au   début   et   à   la   fin   ',
    ];

    test('avec la clé de référence, sur des messages variés', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      for (final message in messages) {
        final protege = doubleAnneau.proteger(message);
        expect(doubleAnneau.deproteger(protege), message, reason: 'Message : « $message »');
        expect(doubleAnneau.proteger(doubleAnneau.deproteger(message)), message);
      }
    });

    test('avec les 119 clés valides, sur des messages variés', () {
      final cles = toutesLesCles();
      expect(cles, hasLength(119));
      for (final cle in cles) {
        for (final message in messages) {
          final protege = cle.proteger(message);
          expect(
            cle.deproteger(protege),
            message,
            reason: 'Clé (${cle.decalageVoyelles}, ${cle.decalageConsonnes}), '
                'message « $message »',
          );
        }
      }
    });

    test('le texte protégé a exactement la même longueur', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      for (final message in messages) {
        expect(doubleAnneau.proteger(message).length, message.length);
        expect(doubleAnneau.deproteger(message).length, message.length);
      }
    });

    test('les caractères qui ne sont pas des lettres A–Z restent inchangés', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      const inchange = ' 0123456789 !?.,;:()[]{}@#%&*+-_/\n\téèêëàâçùûôîïÉÈÀÇ😀';
      expect(doubleAnneau.proteger(inchange), inchange);
      expect(doubleAnneau.deproteger(inchange), inchange);
    });

    test("un message protégé n'est pas identique au message d'origine", () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      expect(doubleAnneau.proteger('BONJOUR'), isNot('BONJOUR'));
      expect(doubleAnneau.proteger('Bonjour, le monde !'), isNot('Bonjour, le monde !'));
    });
  });

  group('Clé : décalages et anneaux', () {
    test('un décalage 0 sur un anneau laisse ses lettres inchangées', () {
      final doubleAnneau = DoubleAnneau(decalageVoyelles: 0, decalageConsonnes: 3);
      expect(doubleAnneau.proteger('AEIOUYaeiouy'), 'AEIOUYaeiouy');
      expect(doubleAnneau.proteger('BONJOUR'), isNot('BONJOUR'));
    });

    test("un décalage égal à la taille de l'anneau équivaut à 0", () {
      final avecZero = DoubleAnneau(decalageVoyelles: 0, decalageConsonnes: 3);
      final avecTaille = DoubleAnneau(decalageVoyelles: 6, decalageConsonnes: 3);
      const message = 'Portez ce vieux whisky au juge blond qui fume';

      expect(avecTaille.decalageVoyelles, 0);
      expect(avecTaille.proteger(message), avecZero.proteger(message));
    });

    test('un décalage négatif fonctionne et équivaut au décalage positif correspondant', () {
      final negatif = DoubleAnneau(decalageVoyelles: -4, decalageConsonnes: -17);
      final positif = DoubleAnneau(decalageVoyelles: 2, decalageConsonnes: 3);
      const message = 'Bonjour, le monde !';

      expect(negatif.decalageVoyelles, 2);
      expect(negatif.decalageConsonnes, 3);
      expect(negatif.proteger(message), positif.proteger(message));
      expect(negatif.deproteger(negatif.proteger(message)), message);
    });

    test('la clé (0, 0) est refusée car elle ne protège rien', () {
      expect(
        () => DoubleAnneau(decalageVoyelles: 0, decalageConsonnes: 0),
        throwsArgumentError,
      );
      expect(
        () => DoubleAnneau(decalageVoyelles: 6, decalageConsonnes: 20),
        throwsArgumentError,
      );
      expect(
        () => DoubleAnneau(decalageVoyelles: -6, decalageConsonnes: 0),
        throwsArgumentError,
      );
    });

    test('les 119 clés valides donnent 119 tables de protection différentes', () {
      final tables = <String>{};
      for (final cle in toutesLesCles()) {
        final table = alphabet.split('').map(cle.proteger).join();
        expect(
          tables.add(table),
          isTrue,
          reason: 'Clé (${cle.decalageVoyelles}, ${cle.decalageConsonnes}) en double.',
        );
      }
      expect(tables, hasLength(119));
    });
  });
}
