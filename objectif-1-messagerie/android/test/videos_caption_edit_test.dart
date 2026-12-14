import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:ngoma/core/platform/social/social_bridge.dart';
import 'package:ngoma/features/social/videos_screen.dart';

void main() {
  testWidgets('modifier la légende d’une vidéo ne lève pas d’exception', (
    tester,
  ) async {
    final container = ProviderContainer();
    addTearDown(container.dispose);
    final me = container.read(usersBridgeProvider).me.id;
    int? myPostId;
    for (final post in container.read(videoBridgeProvider).feed()) {
      if (post.authorId == me) {
        myPostId = post.id;
        break;
      }
    }
    if (myPostId == null) {
      final post = await container
          .read(videoBridgeProvider)
          .publish(caption: 'avant');
      myPostId = post.id;
    }

    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: const MaterialApp(home: VideosScreen()),
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.byIcon(Icons.more_vert).first);
    await tester.pumpAndSettle();
    await tester.tap(find.text('Modifier la légende').last);
    await tester.pumpAndSettle();

    await tester.enterText(find.byType(TextField).last, 'après');
    await tester.tap(find.text('Enregistrer'));
    await tester.pumpAndSettle();

    expect(tester.takeException(), isNull);
    final edited = container
        .read(videoBridgeProvider)
        .feed()
        .firstWhere((post) => post.id == myPostId);
    expect(edited.caption, 'après');
  });
}
