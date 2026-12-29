/// Méthode de protection « Le Double Anneau » (CY-M01, exercice 1).
///
/// Principe : l'alphabet est partagé en deux anneaux disjoints.
/// * l'anneau des voyelles : `A E I O U Y` (6 lettres) ;
/// * l'anneau des consonnes : `B C D F G H J K L M N P Q R S T V W X Z`
///   (20 lettres).
///
/// La clé est une paire de décalages : un pour chaque anneau. Protéger une
/// lettre consiste à avancer de `décalage` pas dans son anneau (en revenant au
/// début après la dernière lettre). Déprotéger consiste à reculer du même
/// nombre de pas.
///
/// Règle d'or : dans un anneau, chaque lettre de départ donne une lettre
/// protégée différente, et réciproquement. Les voyelles ne se mélangent jamais
/// avec les consonnes. La table de protection est donc une bijection de
/// l'alphabet : chaque lettre protégée renvoie à une seule lettre d'origine.
library;

/// Méthode de protection réversible « Le Double Anneau ».
class DoubleAnneau {
  /// Crée la méthode avec deux décalages : [decalageVoyelles] pour l'anneau
  /// des voyelles et [decalageConsonnes] pour celui des consonnes.
  ///
  /// Les décalages peuvent être négatifs ou plus grands que la taille de
  /// l'anneau : ils sont ramenés dans l'intervalle `0 .. taille - 1`.
  ///
  /// Une clé qui ne décale rien du tout (les deux décalages valent `0` après
  /// réduction) est refusée par [ArgumentError] : elle ne protégerait aucune
  /// lettre.
  DoubleAnneau({
    required int decalageVoyelles,
    required int decalageConsonnes,
  })  : decalageVoyelles = decalageVoyelles % voyelles.length,
        decalageConsonnes = decalageConsonnes % consonnes.length {
    if (this.decalageVoyelles == 0 && this.decalageConsonnes == 0) {
      throw ArgumentError(
        'Clé invalide : (0, 0) ne décale aucune lettre, donc ne protège rien.',
      );
    }
  }

  /// Anneau des voyelles, dans l'ordre du cycle (6 lettres).
  static const String voyelles = 'AEIOUY';

  /// Anneau des consonnes, dans l'ordre du cycle (20 lettres).
  static const String consonnes = 'BCDFGHJKLMNPQRSTVWXZ';

  /// Nombre de pas effectués dans l'anneau des voyelles (entre 0 et 5).
  final int decalageVoyelles;

  /// Nombre de pas effectués dans l'anneau des consonnes (entre 0 et 19).
  final int decalageConsonnes;

  /// Table de protection : chaque lettre de l'alphabet (majuscule ou
  /// minuscule) est associée à la lettre qui la remplace.
  late final Map<String, String> tableProtection = Map<String, String>.unmodifiable(
    _construireTable(decalageVoyelles, decalageConsonnes),
  );

  /// Table inverse, utilisée pour déprotéger : chaque lettre protégée est
  /// associée à son unique lettre d'origine.
  late final Map<String, String> tableDeProtection = Map<String, String>.unmodifiable(
    _inverser(tableProtection),
  );

  /// Protège [texte] avec la méthode du Double Anneau.
  ///
  /// Seules les lettres `A`–`Z` (majuscules et minuscules) sont transformées ;
  /// leur casse est conservée. Tous les autres caractères (espaces, chiffres,
  /// ponctuation, lettres accentuées, emoji…) sont recopiés tels quels.
  String proteger(String texte) => _appliquer(texte, tableProtection);

  /// Déprotège [texte] : c'est l'opération inverse exacte de [proteger].
  ///
  /// Pour tout texte `t`, `deproteger(proteger(t)) == t`.
  String deproteger(String texte) => _appliquer(texte, tableDeProtection);

  static Map<String, String> _construireTable(
    int decalageVoyelles,
    int decalageConsonnes,
  ) {
    final table = <String, String>{};
    _remplirAnneau(table, voyelles, decalageVoyelles);
    _remplirAnneau(table, consonnes, decalageConsonnes);
    return table;
  }

  static void _remplirAnneau(
    Map<String, String> table,
    String anneau,
    int decalage,
  ) {
    final taille = anneau.length;
    for (var i = 0; i < taille; i++) {
      final origine = anneau[i];
      final protegee = anneau[(i + decalage) % taille];
      table[origine] = protegee;
      table[origine.toLowerCase()] = protegee.toLowerCase();
    }
  }

  static Map<String, String> _inverser(Map<String, String> table) {
    final inverse = <String, String>{};
    for (final MapEntry(key: origine, value: protegee) in table.entries) {
      if (inverse.containsKey(protegee)) {
        throw StateError(
          'Règle d’or violée : « $protegee » viendrait à la fois de '
          '« ${inverse[protegee]} » et de « $origine ».',
        );
      }
      inverse[protegee] = origine;
    }
    return inverse;
  }

  static String _appliquer(String texte, Map<String, String> table) {
    final resultat = StringBuffer();
    for (final rune in texte.runes) {
      final caractere = String.fromCharCode(rune);
      resultat.write(table[caractere] ?? caractere);
    }
    return resultat.toString();
  }
}
