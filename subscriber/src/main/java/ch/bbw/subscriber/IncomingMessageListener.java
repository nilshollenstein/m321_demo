package ch.bbw.subscriber;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// Receives messages from all command channels, lets the CommandHandler react
// depending on the channel, and sends the result to the channel "replies"
@Component
public class IncomingMessageListener implements MessageListener {

    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redis;
    private final CommandHandler commandHandler;
    private final List<ChatMessage> received = new CopyOnWriteArrayList<>();

    // ids of all messages that were already processed (thread-safe, the listener runs on several threads)
    private final Set<String> processedIds = ConcurrentHashMap.newKeySet();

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

            // Ignore duplicates: add() returns false if the id is already in the set
            if (!processedIds.add(incoming.id())) {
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
