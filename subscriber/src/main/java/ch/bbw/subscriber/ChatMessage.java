package ch.bbw.subscriber;

import java.time.Instant;

// The message object that is sent as JSON over Redis.
// id: unique per message (UUID). A reply carries the id of the message it answers.
public record ChatMessage(String id, String from, String channel, String content, Instant timestamp) {
}
