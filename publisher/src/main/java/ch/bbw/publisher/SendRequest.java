package ch.bbw.publisher;

// The JSON body of POST /send, e.g. {"channel": "upper", "content": "hello"}
// copies (optional): sends the SAME message (same id) several times.
// This simulates a publisher that retries after a timeout ("at-least-once" delivery).
public record SendRequest(String channel, String content, Integer copies) {
}
