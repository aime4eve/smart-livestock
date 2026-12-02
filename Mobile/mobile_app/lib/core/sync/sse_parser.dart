import 'dart:async';
import 'dart:convert';

/// One dispatched SSE block (WHATWG "server-sent events" frame).
///
/// A block is everything between two blank lines. It is dispatched when it
/// contained at least one comment line or at least one field — the server's
/// `:connected` / `:heartbeat` frames are comment-only blocks and must still
/// surface, which is why [comment] exists alongside the regular fields.
class SseEvent {
  const SseEvent({
    this.event,
    this.data,
    this.id,
    this.retry,
    this.comment,
  });

  /// `event:` field.
  final String? event;

  /// `data:` lines joined with "\n" (null when the block had no data field).
  final String? data;

  /// `id:` field (the signal transport ignores it; parsed for completeness).
  final String? id;

  /// `retry:` field when it is a valid non-negative integer of milliseconds.
  final Duration? retry;

  /// Text after the leading ":" of a comment line (may be "").
  final String? comment;
}

/// Parses a byte stream of SSE frames into [SseEvent]s.
///
/// Decoding is incremental (a multi-byte UTF-8 character split across chunks
/// survives), line endings may be LF, CRLF or CR — a CR that ends a chunk
/// waits for the next byte because it may turn into a CRLF pair — and an
/// unterminated trailing block is discarded at end of stream per the WHATWG
/// spec. Kept allocation-light: heartbeats and events arrive every few
/// seconds per client.
Stream<SseEvent> parseSseEvents(Stream<List<int>> bytes) async* {
  final parser = _SseParser();
  final byteSink = const Utf8Decoder(allowMalformed: true)
      .startChunkedConversion(_FeedSink(parser.feed, parser.finish));
  try {
    await for (final chunk in bytes) {
      byteSink.add(chunk);
      yield* parser.drain();
    }
  } catch (_) {
    // Source failure while nobody is listening any more: the consumer
    // cancelled mid-read (transport teardown closes the client right after
    // cancelling) and the error would otherwise surface as an unhandled zone
    // error. Consumers treat "error" and "done" the same way — the stream
    // ended early — so swallowing it here loses nothing.
  }
  byteSink.close();
  yield* parser.drain();
}

/// Bridges the chunked UTF-8 decoder into the line parser.
class _FeedSink implements Sink<String> {
  _FeedSink(this._onText, this._onClose);

  final void Function(String text) _onText;
  final void Function() _onClose;

  @override
  void add(String data) => _onText(data);

  @override
  void close() => _onClose();
}

class _SseParser {
  final StringBuffer _line = StringBuffer();
  final StringBuffer _data = StringBuffer();
  // Events decoded since the last drain(); almost always 0-1 items.
  final List<SseEvent> _ready = [];

  String? _event;
  String? _id;
  Duration? _retry;
  String? _comment;
  int _dataLines = 0;
  bool _hasContent = false;
  bool _pendingCr = false;

  void feed(String text) {
    for (var i = 0; i < text.length; i++) {
      final char = text[i];
      if (_pendingCr) {
        _pendingCr = false;
        // CR LF is a single terminator; a bare CR terminates the line too.
        if (char != '\n') _endLine();
      }
      if (char == '\r') {
        _pendingCr = true;
      } else if (char == '\n') {
        _endLine();
      } else {
        _line.write(char);
      }
    }
  }

  /// End of stream: a trailing CR still terminates its line, but any
  /// unterminated block after that is discarded (WHATWG EOF behaviour).
  void finish() {
    if (_pendingCr) {
      _pendingCr = false;
      _endLine();
    }
  }

  Stream<SseEvent> drain() async* {
    if (_ready.isEmpty) return;
    for (final event in _ready) {
      yield event;
    }
    _ready.clear();
  }

  void _endLine() {
    final line = _line.toString();
    _line.clear();
    _processLine(line);
  }

  void _processLine(String line) {
    if (line.isEmpty) {
      // Blank line dispatches the accumulated block.
      if (_hasContent) _ready.add(_buildEvent());
      _resetBlock();
      return;
    }
    if (line.startsWith(':')) {
      _comment = line.substring(1);
      _hasContent = true;
      return;
    }
    final colon = line.indexOf(':');
    final field = colon == -1 ? line : line.substring(0, colon);
    var value = colon == -1 ? '' : line.substring(colon + 1);
    // One optional space after the colon is part of the separator.
    if (value.startsWith(' ')) value = value.substring(1);
    _hasContent = true;
    switch (field) {
      case 'data':
        if (_dataLines > 0) _data.write('\n');
        _data.write(value);
        _dataLines++;
      case 'event':
        _event = value;
      case 'id':
        _id = value;
      case 'retry':
        final ms = int.tryParse(value);
        _retry = (ms != null && ms >= 0) ? Duration(milliseconds: ms) : null;
      default:
        // Unknown fields are ignored per the spec.
        break;
    }
  }

  SseEvent _buildEvent() {
    return SseEvent(
      event: _event,
      data: _dataLines > 0 ? _data.toString() : null,
      id: _id,
      retry: _retry,
      comment: _comment,
    );
  }

  void _resetBlock() {
    _event = null;
    _id = null;
    _retry = null;
    _comment = null;
    _data.clear();
    _dataLines = 0;
    _hasContent = false;
  }
}
