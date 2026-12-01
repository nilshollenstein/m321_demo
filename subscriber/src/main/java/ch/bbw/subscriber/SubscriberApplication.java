package ch.bbw.subscriber;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@SpringBootApplication
public class SubscriberApplication {

    public static void main(String[] args) {
        SpringApplication.run(SubscriberApplication.class, args);
    }

    // Subscribes the listener to every command channel (upper, reverse, count, ...)
    @Bean
    RedisMessageListenerContainer container(RedisConnectionFactory factory, IncomingMessageListener listener) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        for (String channel : CommandHandler.CHANNELS) {
            container.addMessageListener(listener, new ChannelTopic(channel));
        }
        return container;
    }
}
