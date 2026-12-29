import 'package:cy_m01_exercice_1/double_anneau.dart';

/// Affiche les deux anneaux et la table de protection pour une clé.
///
///     dart run example/tableau.dart
///     dart run example/tableau.dart 4 7
void main(List<String> arguments) {
  final decalageVoyelles = arguments.isNotEmpty ? int.parse(arguments[0]) : 2;
  final decalageConsonnes = arguments.length > 1 ? int.parse(arguments[1]) : 3;
  final doubleAnneau = DoubleAnneau(
    decalageVoyelles: decalageVoyelles,
    decalageConsonnes: decalageConsonnes,
  );

  void afficherAnneau(String titre, String anneau) {
    final origines = anneau.split('').join(' ');
    final protegees = anneau.split('').map(doubleAnneau.proteger).join(' ');
    print('${titre.padRight(22)}$origines');
    print('${''.padRight(22)}$protegees');
  }

  print(
    'Clé : voyelles +${doubleAnneau.decalageVoyelles}, '
    'consonnes +${doubleAnneau.decalageConsonnes}',
  );
  print('');
  print('Origine               Protégée');
  print('--------------------- ---------------------');
  afficherAnneau('Anneau des voyelles', DoubleAnneau.voyelles);
  print('');
  afficherAnneau('Anneau des consonnes', DoubleAnneau.consonnes);
  print('');
  print(
    "Alphabet protégé : "
    "${doubleAnneau.proteger('ABCDEFGHIJKLMNOPQRSTUVWXYZ')}",
  );
  print('Exemple          : BONJOUR -> ${doubleAnneau.proteger('BONJOUR')}');
}
