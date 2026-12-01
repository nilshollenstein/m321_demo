package ch.bbw.publisher;

// The JSON body of POST /send, e.g. {"channel": "upper", "content": "hello"}
public record SendRequest(String channel, String content) {
}
