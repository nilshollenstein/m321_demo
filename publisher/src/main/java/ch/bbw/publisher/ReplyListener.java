package ch.bbw.publisher;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Listens on the channel "replies" and keeps every reply in memory
@Component
public class ReplyListener implements MessageListener {

    private final ObjectMapper objectMapper;
    private final List<ChatMessage> replies = new CopyOnWriteArrayList<>();

    public ReplyListener(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            ChatMessage reply = objectMapper.readValue(message.getBody(), ChatMessage.class);
            replies.add(reply);
            System.out.println("Reply received: " + reply);
        } catch (Exception e) {
            System.err.println("Could not read reply: " + e.getMessage());
        }
    }

    public List<ChatMessage> getReplies() {
        return replies;
    }
}
