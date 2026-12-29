# CY-M01 – Exercice 1 : Le Double Anneau

**Consigne.** Inventer une autre méthode de protection d'un texte alphabétique, qui fonctionne : protéger puis déprotéger redonne exactement le message. Règle d'or : chaque lettre protégée doit renvoyer à une seule lettre d'origine (jamais deux lettres différentes protégées qui donnent la même lettre).

**Notre méthode : « Le Double Anneau »**, implémentée en Dart avec ses tests automatiques.

## L'idée

On range l'alphabet en **deux anneaux disjoints** :

| Anneau | Lettres | Taille |
| --- | --- | --- |
| Voyelles | `A E I O U Y` | 6 |
| Consonnes | `B C D F G H J K L M N P Q R S T V W X Z` | 20 |

La clé est une paire de nombres : un **décalage pour les voyelles** (entre 0 et 5) et un **décalage pour les consonnes** (entre 0 et 19).

- **Protéger** : chaque lettre avance de `décalage` pas dans son propre anneau ; après la dernière lettre de l'anneau, on revient à la première.
- **Déprotéger** : chaque lettre recule du même nombre de pas dans son anneau.

Les autres caractères (espaces, chiffres, ponctuation, accents, emoji…) sont recopiés tels quels, et les majuscules/minuscules sont conservées. La clé `(0, 0)` est refusée : elle ne protégerait rien.

## Exemple avec la clé `(voyelles +2, consonnes +3)`

```
Voyelles  : A→I  E→O  I→U  O→Y  U→A  Y→E
Consonnes : B→F  C→G  D→H  F→J  G→K  H→L  J→M  K→N  L→P  M→Q
            N→R  P→S  Q→T  R→V  S→W  T→X  V→Z  W→B  X→C  Z→D
```

Ce qui donne, pour l'alphabet complet :

```
ABCDEFGHIJKLMNOPQRSTUVWXYZ
IFGHOJKLUMNPQRYSTVWXAZBCED
```

Application :

```
BONJOUR            →  FYRMYAV
Bonjour, le monde ! →  Fyrmyav, po qyrho !

FYRMYAV             →  BONJOUR        (déprotection)
```

## Pourquoi la règle d'or est respectée

1. **Dans un anneau, avancer de `d` pas est une permutation.** Chaque lettre de départ donne une lettre protégée unique, et reculer de `d` pas redonne exactement la lettre de départ. L'opération est donc inversible.
2. **Les deux anneaux ne se mélangent jamais.** Une voyelle protégée reste une voyelle, une consonne protégée reste une consonne. Il ne peut donc pas y avoir de collision entre les deux groupes.
3. **Conclusion :** la réunion de deux permutations sur deux ensembles disjoints est une bijection des 26 lettres (et des 26 minuscules). Chaque lettre protégée a **une seule** lettre d'origine. Le code construit d'ailleurs la table inverse et lève une erreur `StateError` si une collision apparaissait un jour.

Les tests automatiques vérifient cette règle pour **toutes les clés valides** (6 × 20 − 1 = 119 clés) : les 52 lettres protégées sont toutes différentes, et chaque lettre protégée redonne sa lettre d'origine.

## Limites (à connaître)

- C'est une méthode **pédagogique** : il n'y a que 119 clés possibles, et chaque lettre est toujours remplacée de la même façon (on peut donc l'attaquer par analyse de fréquences).
- Les caractères qui ne sont pas des lettres `A`–`Z` (accents, chiffres, espaces, ponctuation) restent **visibles**. C'est un choix assumé : ils sont ainsi restitués à l'identique, mais ils ne sont pas cachés.
- Ce n'est pas un chiffrement de niveau professionnel ; il sert à comprendre et à démontrer la règle d'or.

## Contenu du dossier

| Fichier | Rôle |
| --- | --- |
| `lib/double_anneau.dart` | La méthode `DoubleAnneau` (`proteger`, `deproteger`, `tableProtection`, `tableDeProtection`). |
| `test/double_anneau_test.dart` | Les tests : exemple de référence, règle d'or, aller-retour exact, clés. |
| `example/demo.dart` | Petite démonstration en ligne de commande. |
| `example/tableau.dart` | Affiche les deux anneaux et la table de protection d'une clé (pratique à projeter). |

## Vérifier soi-même

Prérequis : le SDK Dart (fourni avec Flutter). Se placer dans `cy-m01/exercice-1` :

```bash
dart pub get
dart test
dart analyze
dart run example/demo.dart
dart run example/demo.dart "BONJOUR" 2 3
dart run example/tableau.dart          # les deux anneaux côte à côte (clé 2, 3)
```

## Comprendre pour la Mastery Session

**Pitch en 3 phrases.** On range les voyelles dans un anneau de 6 lettres et les consonnes dans un anneau de 20 lettres. Protéger, c'est avancer dans son anneau du nombre de pas indiqué par la clé ; déprotéger, c'est reculer du même nombre de pas. Comme avancer est une permutation de chaque anneau et que les deux anneaux sont disjoints, chaque lettre protégée a une seule origine : la règle d'or est garantie.

**Questions probables.**

- *Pourquoi protéger puis déprotéger redonne le message ?* Parce que reculer de `d` pas annule exactement l'avancée de `d` pas, dans chaque anneau.
- *Pourquoi aucune collision ?* La rotation est une permutation de l'anneau, et voyelles et consonnes ne se mélangent jamais.
- *Combien de clés ?* 6 × 20 = 120 paires, moins `(0, 0)` qui ne protège rien, donc 119 clés valides.
- *Que se passe-t-il avec un décalage négatif ou trop grand ?* Il est ramené dans l'anneau par un modulo (par exemple −4 pas chez les voyelles = +2 pas).
- *Que devient « é » ou un espace ?* Il est recopié tel quel, ce qui garantit le retour exact du message.
- *Qu'est-ce qui est vraiment inventé ?* Le découpage de l'alphabet en deux anneaux de tailles différentes (6 et 20) avec deux décalages indépendants, plutôt qu'un seul anneau de 26 lettres.
