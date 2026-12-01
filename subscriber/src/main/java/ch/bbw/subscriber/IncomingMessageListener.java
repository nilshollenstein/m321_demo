package ch.bbw.subscriber;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Receives messages from all command channels, lets the CommandHandler react
// depending on the channel, and sends the result to the channel "replies"
@Component
public class IncomingMessageListener implements MessageListener {

    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redis;
    private final CommandHandler commandHandler;
    private final List<ChatMessage> received = new CopyOnWriteArrayList<>();

    // How long we remember a processed message id (afterwards Redis deletes the key by itself)
    private static final Duration PROCESSED_TTL = Duration.ofMinutes(10);

    public IncomingMessageListener(ObjectMapper objectMapper, StringRedisTemplate redis, CommandHandler commandHandler) {
        this.objectMapper = objectMapper;
        this.redis = redis;
        this.commandHandler = commandHandler;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String channel = new String(message.getChannel());   // which channel did it arrive on?
            ChatMessage incoming = objectMapper.readValue(message.getBody(), ChatMessage.class);

            // Idempotent consumer: SET processed:<id> 1 NX EX 600
            // Only the first copy can create the key -> true. Every further copy -> false.
            // The key lives in Redis, so it also works with several subscriber instances and after a restart.
            Boolean firstTime = redis.opsForValue().setIfAbsent("processed:" + incoming.id(), "1", PROCESSED_TTL);
            if (!Boolean.TRUE.equals(firstTime)) {
                System.out.println("Duplicate ignored: " + incoming.id());
                return;
            }

            received.add(incoming);
            System.out.println("Received on '" + channel + "': " + incoming.content());

            String result = commandHandler.handle(channel, incoming.content());
            ChatMessage reply = new ChatMessage(incoming.id(), "subscriber", channel, result, Instant.now());
            redis.convertAndSend("replies", objectMapper.writeValueAsString(reply));
        } catch (Exception e) {
            System.err.println("Could not read message: " + e.getMessage());
        }
    }

    public List<ChatMessage> getReceived() {
        return received;
    }
}
