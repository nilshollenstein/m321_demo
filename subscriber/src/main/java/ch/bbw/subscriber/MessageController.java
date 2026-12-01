package ch.bbw.subscriber;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MessageController {

    private final IncomingMessageListener messageListener;

    public MessageController(IncomingMessageListener messageListener) {
        this.messageListener = messageListener;
    }

    // GET /messages -> all messages this service has received
    @GetMapping("/messages")
    public List<ChatMessage> messages() {
        return messageListener.getReceived();
    }
}
