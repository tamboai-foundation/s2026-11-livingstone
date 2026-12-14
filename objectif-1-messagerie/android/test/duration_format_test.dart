import 'package:flutter_test/flutter_test.dart';
import 'package:ngoma/core/formatting/duration_format.dart';

void main() {
  group('formatClock', () {
    test('formats minutes and seconds', () {
      expect(formatClock(const Duration(minutes: 4, seconds: 5)), '4:05');
    });

    test('formats durations greater than one hour', () {
      expect(formatClock(const Duration(hours: 1, minutes: 2, seconds: 9)), '1:02:09');
    });

    test('returns zero for negative durations', () {
      expect(formatClock(const Duration(seconds: -10)), '0:00');
    });

    test('formats zero duration', () {
      expect(formatClock(Duration.zero), '0:00');
    });
  });
}
