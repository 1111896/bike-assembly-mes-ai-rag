package com.bikeassembly.config;

import net.spy.memcached.MemcachedClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetSocketAddress;

@Configuration
@ConditionalOnProperty(prefix = "training.cache.memcached", name = "enabled", havingValue = "true")
public class MemcachedConfiguration {
    @Bean(destroyMethod = "shutdown")
    MemcachedClient memcachedClient(@Value("${training.cache.memcached.host:localhost}") String host,
                                    @Value("${training.cache.memcached.port:11211}") int port) throws Exception {
        return new MemcachedClient(new InetSocketAddress(host, port));
    }
}
