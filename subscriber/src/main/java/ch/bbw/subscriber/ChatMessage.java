package ch.bbw.subscriber;

import java.time.Instant;

// The message object that is sent as JSON over Redis
public record ChatMessage(String from, String channel, String content, Instant timestamp) {
}
