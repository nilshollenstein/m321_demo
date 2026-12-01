package ch.bbw.publisher;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class MessageController {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final ReplyListener replyListener;

    public MessageController(StringRedisTemplate redis, ObjectMapper objectMapper, ReplyListener replyListener) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.replyListener = replyListener;
    }

    // POST /send  {"channel": "upper", "content": "hello", "copies": 1}
    // -> publishes a ChatMessage as JSON to the Redis channel the user chose
    @PostMapping("/send")
    public Map<String, Object> send(@RequestBody SendRequest request) throws Exception {
        ChatMessage message = new ChatMessage(UUID.randomUUID().toString(), "publisher",
                request.channel(), request.content(), Instant.now());
        String json = objectMapper.writeValueAsString(message);

        int copies = request.copies() == null ? 1 : request.copies();
        long receivers = 0;
        for (int i = 0; i < copies; i++) {
            // Redis tells us how many listeners got the message. 0 = nobody listens -> message is lost.
            receivers = redis.convertAndSend(request.channel(), json);
        }
        return Map.of("sent", message, "copies", copies, "receivers", receivers);
    }

    // GET /replies -> all replies the subscriber has sent back
    @GetMapping("/replies")
    public List<ChatMessage> replies() {
        return replyListener.getReplies();
    }
}
