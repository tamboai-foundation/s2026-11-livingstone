import 'package:flutter_test/flutter_test.dart';
import 'package:ngoma/core/platform/messaging/messaging_models.dart';
import 'package:ngoma/features/messaging/service_event_words.dart';

void main() {
  group('messageContextStatusLabel', () {
    test('returns the label for a known status', () {
      expect(messageContextStatusLabel('pending'), 'En attente');
      expect(messageContextStatusLabel('inProgress'), 'En cours');
    });

    test('returns null for an unknown status', () {
      expect(messageContextStatusLabel('unknown'), isNull);
      expect(messageContextStatusLabel(null), isNull);
    });
  });

  group('messageContextActionLabel', () {
    test('returns the correct label for each known action', () {
      expect(messageContextActionLabel('track'), 'Suivre');
      expect(messageContextActionLabel('pay'), 'Payer');
      expect(messageContextActionLabel('contact'), 'Contacter');
    });

    test('returns Voir for an unknown action', () {
      expect(messageContextActionLabel('unknown'), 'Voir');
    });
  });

  group('messageClosedReasonText', () {
    test('returns null for an unknown reason', () {
      expect(messageClosedReasonText('unknown'), isNull);
      expect(messageClosedReasonText(null), isNull);
    });

    test('returns a message for an ended conversation', () {
      expect(
        messageClosedReasonText('ended'),
        'Cette conversation est terminée.',
      );
    });
  });

  group('messageEventText', () {
    test('returns a generic message for an unknown event', () {
      expect(
        messageEventText(const MessageServiceEventDto(code: 'unknown.event')),
        'Mise à jour du service',
      );
    });

    test('uses the driver name when a trip is assigned', () {
      expect(
        messageEventText(
          const MessageServiceEventDto(
            code: 'trip.assigned',
            params: {'name': 'Alex'},
          ),
        ),
        'Alex est en route',
      );
    });
  });
}
