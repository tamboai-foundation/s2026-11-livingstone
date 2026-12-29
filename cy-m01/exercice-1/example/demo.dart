import 'package:cy_m01_exercice_1/double_anneau.dart';

/// Petite démonstration en ligne de commande :
///
///     dart run example/demo.dart
///     dart run example/demo.dart "Bonjour, le monde !" 2 3
void main(List<String> arguments) {
  final message = arguments.isNotEmpty ? arguments[0] : 'Bonjour, le monde !';
  final decalageVoyelles = arguments.length > 1 ? int.parse(arguments[1]) : 2;
  final decalageConsonnes = arguments.length > 2 ? int.parse(arguments[2]) : 3;

  final doubleAnneau = DoubleAnneau(
    decalageVoyelles: decalageVoyelles,
    decalageConsonnes: decalageConsonnes,
  );

  final protege = doubleAnneau.proteger(message);
  final retabli = doubleAnneau.deproteger(protege);

  print('Méthode      : Double Anneau');
  print(
    'Clé          : voyelles +${doubleAnneau.decalageVoyelles}, '
    'consonnes +${doubleAnneau.decalageConsonnes}',
  );
  print('Message      : $message');
  print('Protégé      : $protege');
  print('Déprotégé    : $retabli');
  print('Identique ?  : ${retabli == message}');
}
