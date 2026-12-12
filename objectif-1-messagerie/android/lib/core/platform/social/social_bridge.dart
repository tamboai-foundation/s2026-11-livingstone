import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'dart:io';
import 'package:ngoma/core/providers/user_provider.dart';

import 'social_bridge_native.dart';
import 'social_bridge_mock.dart';
import 'social_models.dart';

export 'social_models.dart';

/// Interface UI <-> TModeler : gestion des utilisateurs (M1 SI, module 1).
/// Lectures synchrones + `Listenable` : l'écran se reconstruit quand les données changent.
/// Remplacer le mock par une implémentation qui s'appuie sur vos modèles TModeler.
abstract class UsersBridge implements Listenable {
  /// Utilisateur connecté.
  SocialUser get me;
  Future<void> get ready;

  /// Tous les utilisateurs (moi en premier), filtrés par la recherche (nom ou description).
  List<SocialUser> users([String query = '']);
  SocialUser? user(int id);
  Future<void> updateMyProfile({String? name, String? bio});
  Future<void> deleteAccount();
}

/// Interface UI <-> TModeler : publications vidéo, likes, commentaires et réponses (M1 SI, module 3).
abstract class VideoBridge implements Listenable {
  /// Fil d'actualité : toutes les publications, la plus récente en premier.
  List<VideoPost> feed();
  List<VideoPost> userPosts(int userId);
  Future<VideoPost> publish({required String caption, String? mediaPath});
  Future<void> editPost(int postId, String caption);
  Future<void> removePost(int postId);

  /// Aime ou n'aime plus (bascule) pour l'utilisateur connecté.
  Future<void> toggleLike(int postId);
  List<PostComment> comments(int postId);
  Future<void> addComment(int postId, String text, {int? parentId});
  Future<void> editComment(int commentId, String text);
  Future<void> removeComment(int commentId);
  Future<void> toggleCommentLike(int commentId);
}

class _SocialBridgePair {
  const _SocialBridgePair(this.users, this.videos);
  final UsersBridge users;
  final VideoBridge videos;
}

final _socialBridgePairProvider = Provider<_SocialBridgePair>((ref) {
  if (Platform.isAndroid) {
    final bridge = TModelerSocialBridge(
      myName: ref
          .watch(
            userProvider.select(
              (user) => (user.fullName, user.isAuthenticated),
            ),
          )
          .$1,
    );
    ref.onDispose(bridge.dispose);
    return _SocialBridgePair(bridge, bridge);
  }
  final users = UsersBridgeMock(meName: () => ref.read(userProvider).fullName);
  final videos = VideoBridgeMock();
  ref.onDispose(users.dispose);
  ref.onDispose(videos.dispose);
  return _SocialBridgePair(users, videos);
});

final usersBridgeProvider = Provider<UsersBridge>(
  (ref) => ref.watch(_socialBridgePairProvider).users,
);

final videoBridgeProvider = Provider<VideoBridge>(
  (ref) => ref.watch(_socialBridgePairProvider).videos,
);
