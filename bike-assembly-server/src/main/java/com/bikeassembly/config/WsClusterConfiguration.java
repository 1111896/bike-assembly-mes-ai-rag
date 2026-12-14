package com.bikeassembly.config;

import com.bikeassembly.ws.WsClusterBroadcaster;
import com.bikeassembly.ws.WsClusterSubscriber;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
@ConditionalOnProperty(prefix = "training.websocket-cluster", name = "enabled", havingValue = "true")
public class WsClusterConfiguration {
    @Bean
    RedisMessageListenerContainer wsRedisListenerContainer(RedisConnectionFactory connectionFactory,
                                                            WsClusterSubscriber subscriber) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(subscriber, new ChannelTopic(WsClusterBroadcaster.CHANNEL));
        return container;
    }
}
