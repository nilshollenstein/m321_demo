package ch.bbw.subscriber;

import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

// Decides how the subscriber reacts, depending on the channel the message arrived on.
@Component
public class CommandHandler {

    // Every channel the subscriber listens on. Add a channel here AND a case below.
    public static final List<String> CHANNELS = List.of("upper", "reverse", "count", "add", "time", "ping");

    public String handle(String channel, String content) {
        return switch (channel) {
            case "upper" -> content.toUpperCase();
            case "reverse" -> new StringBuilder(content).reverse().toString();
            case "count" -> content.isBlank() ? "0 words" : content.trim().split("\\s+").length + " words";
            case "add" -> add(content);
            case "time" -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            case "ping" -> "pong";
            default -> "No reaction defined for channel '" + channel + "'";
        };
    }

    // "3 5 10" -> "18"
    private String add(String content) {
        try {
            int sum = 0;
            for (String number : content.trim().split("\\s+")) {
                sum += Integer.parseInt(number);
            }
            return String.valueOf(sum);
        } catch (NumberFormatException e) {
            return "add needs whole numbers, e.g. '3 5'";
        }
    }
}
