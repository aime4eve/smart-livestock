import 'dart:async';
import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:hkt_livestock_agentic/core/sync/sse_parser.dart';

Stream<List<int>> _chunks(List<String> parts) async* {
  for (final part in parts) {
    yield utf8.encode(part);
  }
}

Stream<List<int>> _bytesChunks(List<List<int>> parts) async* {
  for (final part in parts) {
    yield part;
  }
}

Future<List<SseEvent>> _parse(List<String> parts) =>
    parseSseEvents(_chunks(parts)).toList();

void main() {
  group('parseSseEvents', () {
    test('dispatches two events split by blank lines with event/data/id', () async {
      final events = await _parse([
        'id:1:2:3\nevent:signal-changed\ndata:{"a":1}\n\n'
            'id:9:8:7\nevent:signal-reconnect\ndata:{"b":2}\n\n',
      ]);
      expect(events, hasLength(2));
      expect(events[0].id, '1:2:3');
      expect(events[0].event, 'signal-changed');
      expect(events[0].data, '{"a":1}');
      expect(events[0].comment, isNull);
      expect(events[1].id, '9:8:7');
      expect(events[1].event, 'signal-reconnect');
      expect(events[1].data, '{"b":2}');
    });

    test('LF, CRLF and CR endings produce identical events', () async {
      final expected = [
        predicate<SseEvent>((e) => e.event == 'a' && e.data == '1'),
      ];
      // Each variant ends with a blank line (the dispatching terminator).
      final lf = await _parse(['event:a\ndata:1\n\n']);
      final crlf = await _parse(['event:a\r\ndata:1\r\n\r\n']);
      final cr = await _parse(['event:a\rdata:1\r\r']);
      expect(lf, expected);
      expect(crlf, expected);
      expect(cr, expected);
    });

    test('multi-line data is joined with \\n and one space is stripped', () async {
      final events = await _parse(['data: line1\ndata:line2\ndata: line3\n\n']);
      expect(events, hasLength(1));
      expect(events.single.data, 'line1\nline2\nline3');
      expect(events.single.event, isNull);
    });

    test('comment-only blocks dispatch comment events', () async {
      final events = await _parse([':connected\n\n:heartbeat\n\n:\n\n']);
      expect(events, hasLength(3));
      expect(events[0].comment, 'connected');
      expect(events[0].data, isNull);
      expect(events[0].event, isNull);
      expect(events[1].comment, 'heartbeat');
      expect(events[2].comment, '');
    });

    test('chunk boundaries splitting a line and a CRLF pair', () async {
      final events = await parseSseEvents(_chunks([
        'event:signal-cha',
        'nged\nda',
        'ta:{"x":1}',
        '\r',
        '\n\n',
      ])).toList();
      expect(events, hasLength(1));
      expect(events.single.event, 'signal-changed');
      expect(events.single.data, '{"x":1}');
    });

    test('multi-byte UTF-8 character split across chunks survives', () async {
      // 中 encodes to three bytes; cut inside it.
      final bytes = utf8.encode('data:中\n\n');
      final events =
          await parseSseEvents(_bytesChunks([bytes.sublist(0, 7), bytes.sublist(7)]))
              .toList();
      expect(events, hasLength(1));
      expect(events.single.data, '中');
    });

    test('unterminated trailing block is discarded', () async {
      final events = await _parse([
        'event:a\ndata:1\n\nevent:b\ndata:2',
      ]);
      expect(events, hasLength(1));
      expect(events.single.event, 'a');
      expect(events.single.data, '1');
    });

    test('retry field parses when a valid non-negative integer', () async {
      final events = await _parse(['retry:5000\ndata:x\n\nretry:nope\n\n']);
      expect(events, hasLength(2));
      expect(events[0].retry, const Duration(milliseconds: 5000));
      expect(events[0].data, 'x');
      expect(events[1].retry, isNull);
      expect(events[1].data, isNull);
    });

    test('blank lines without any field or comment dispatch nothing', () async {
      final events = await _parse(['\n\n\n']);
      expect(events, isEmpty);
    });
  });
}
