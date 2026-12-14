import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'social_bridge.dart';

class TModelerSocialBridge extends ChangeNotifier
    implements UsersBridge, VideoBridge {
  TModelerSocialBridge({required String myName}) : _myName = myName {
    _events = const EventChannel('com.ngoma/social/events')
        .receiveBroadcastStream()
        .listen(
          (_) => unawaited(_refresh().catchError(_recordError)),
          onError: (Object error, StackTrace stackTrace) {
            _error = error;
            debugPrintStack(
              label: 'TModeler social events failed',
              stackTrace: stackTrace,
            );
            notifyListeners();
          },
        );
    ready = _refresh().catchError(_recordError);
    unawaited(ready);
  }

  static const _channel = MethodChannel('com.ngoma/social');
  final String _myName;
  late final StreamSubscription<Object?> _events;
  @override
  late final Future<void> ready;
  SocialUser _me = const SocialUser(id: 1, name: 'Moi');
  List<SocialUser> _users = const [];
  List<VideoPost> _posts = const [];
  List<PostComment> _comments = const [];
  Object? _error;

  Object? get error => _error;

  @override
  SocialUser get me => _me;

  @override
  List<SocialUser> users([String query = '']) {
    final normalized = query.trim().toLowerCase();
    return _users
        .where(
          (user) =>
              normalized.isEmpty ||
              user.name.toLowerCase().contains(normalized) ||
              user.bio.toLowerCase().contains(normalized),
        )
        .toList(growable: false);
  }

  @override
  SocialUser? user(int id) {
    for (final user in _users) {
      if (user.id == id) return user;
    }
    return null;
  }

  @override
  List<VideoPost> feed() =>
      [..._posts]..sort((left, right) => right.time.compareTo(left.time));

  @override
  List<VideoPost> userPosts(int userId) =>
      feed().where((post) => post.authorId == userId).toList(growable: false);

  @override
  List<PostComment> comments(int postId) =>
      _comments.where((comment) => comment.postId == postId).toList()
        ..sort((left, right) => left.time.compareTo(right.time));

  @override
  Future<void> updateMyProfile({String? name, String? bio}) async {
    await _channel.invokeMethod<Object?>('updateMyProfile', {
      'name': name,
      'bio': bio,
    });
    await _refresh();
  }

  @override
  Future<void> deleteAccount() async {
    await _channel.invokeMethod<Object?>('deleteAccount');
    _users = _users.where((user) => user.id != 1).toList(growable: false);
    _posts = _posts.where((post) => post.authorId != 1).toList(growable: false);
    _comments = _comments
        .where((comment) => comment.authorId != 1)
        .toList(growable: false);
    _me = SocialUser(id: 1, name: _myName.trim().isEmpty ? 'Moi' : _myName);
    notifyListeners();
  }

  @override
  Future<VideoPost> publish({
    required String caption,
    String? mediaPath,
  }) async {
    final result = await _channel.invokeMapMethod<String, dynamic>('publish', {
      'caption': caption,
      'mediaPath': mediaPath,
    });
    if (result == null) {
      throw PlatformException(code: 'SOCIAL_INVALID_RESPONSE');
    }
    final post = _postFromMap(result);
    await _refresh();
    return post;
  }

  @override
  Future<void> editPost(int postId, String caption) async {
    await _channel.invokeMethod<Object?>('editPost', {
      'postId': postId,
      'caption': caption,
    });
    await _refresh();
  }

  @override
  Future<void> removePost(int postId) async {
    await _channel.invokeMethod<Object?>('removePost', {'postId': postId});
    await _refresh();
  }

  @override
  Future<void> toggleLike(int postId) async {
    await _channel.invokeMethod<Object?>('toggleLike', {'postId': postId});
    await _refresh();
  }

  @override
  Future<void> addComment(int postId, String text, {int? parentId}) async {
    await _channel.invokeMethod<Object?>('addComment', {
      'postId': postId,
      'text': text,
      'parentId': parentId,
    });
    await _refresh();
  }

  @override
  Future<void> editComment(int commentId, String text) async {
    await _channel.invokeMethod<Object?>('editComment', {
      'commentId': commentId,
      'text': text,
    });
    await _refresh();
  }

  @override
  Future<void> removeComment(int commentId) async {
    await _channel.invokeMethod<Object?>('removeComment', {
      'commentId': commentId,
    });
    await _refresh();
  }

  @override
  Future<void> toggleCommentLike(int commentId) async {
    await _channel.invokeMethod<Object?>('toggleCommentLike', {
      'commentId': commentId,
    });
    await _refresh();
  }

  Future<void> _refresh() async {
    try {
      final snapshot = await _channel.invokeMapMethod<String, dynamic>(
        'loadSocial',
        {'myName': _myName},
      );
      if (snapshot == null) {
        throw PlatformException(code: 'SOCIAL_INVALID_RESPONSE');
      }
      _users = [
        for (final item in snapshot['users'] as List? ?? const [])
          _userFromMap(Map<String, dynamic>.from(item as Map)),
      ];
      _posts = [
        for (final item in snapshot['posts'] as List? ?? const [])
          _postFromMap(Map<String, dynamic>.from(item as Map)),
      ];
      _comments = [
        for (final item in snapshot['comments'] as List? ?? const [])
          _commentFromMap(Map<String, dynamic>.from(item as Map)),
      ];
      _me =
          _users.where((user) => user.id == 1).firstOrNull ??
          SocialUser(id: 1, name: _myName.trim().isEmpty ? 'Moi' : _myName);
      _error = null;
      notifyListeners();
    } catch (error) {
      _error = error;
      notifyListeners();
      rethrow;
    }
  }

  void _recordError(Object error, StackTrace stackTrace) {
    _error = error;
    debugPrintStack(
      label: 'TModeler social operation failed: $error',
      stackTrace: stackTrace,
    );
    notifyListeners();
  }

  SocialUser _userFromMap(Map<String, dynamic> map) => SocialUser(
    id: (map['id'] as num).toInt(),
    name: map['name'] as String? ?? '',
    bio: map['bio'] as String? ?? '',
    joinedAt: DateTime.tryParse(map['joinedAt'] as String? ?? ''),
  );

  VideoPost _postFromMap(Map<String, dynamic> map) => VideoPost(
    id: (map['id'] as num).toInt(),
    authorId: (map['authorId'] as num).toInt(),
    caption: map['caption'] as String? ?? '',
    mediaPath: map['mediaPath'] as String? ?? '',
    time:
        DateTime.tryParse(map['time'] as String? ?? '') ??
        DateTime.fromMillisecondsSinceEpoch(0),
    edited: map['edited'] as bool? ?? false,
    likes: {
      for (final id in map['likes'] as List? ?? const [])
        if (id is num) id.toInt(),
    },
  );

  PostComment _commentFromMap(Map<String, dynamic> map) => PostComment(
    id: (map['id'] as num).toInt(),
    postId: (map['postId'] as num).toInt(),
    authorId: (map['authorId'] as num).toInt(),
    text: map['text'] as String? ?? '',
    time:
        DateTime.tryParse(map['time'] as String? ?? '') ??
        DateTime.fromMillisecondsSinceEpoch(0),
    parentId: (map['parentId'] as num?)?.toInt(),
    edited: map['edited'] as bool? ?? false,
    deleted: map['deleted'] as bool? ?? false,
    likes: {
      for (final id in map['likes'] as List? ?? const [])
        if (id is num) id.toInt(),
    },
  );

  @override
  void dispose() {
    unawaited(_events.cancel());
    super.dispose();
  }
}
