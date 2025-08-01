package com.fixpoc.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ProfileBasedConfiguration {
    
    @Configuration
    @ConditionalOnProperty(name = "spring.profiles.active", havingValue = "server")
    @ComponentScan(basePackages = {"com.fixpoc.server", "com.fixpoc.common"})
    static class ServerConfiguration {
    }
    
    @Configuration
    @ConditionalOnProperty(name = "spring.profiles.active", havingValue = "client") 
    @ComponentScan(basePackages = {"com.fixpoc.client", "com.fixpoc.common"})
    static class ClientConfiguration {
    }
    
    @Configuration
    @ConditionalOnProperty(name = "spring.profiles.active", havingValue = "subscriber")
    @ComponentScan(basePackages = {"com.fixpoc.subscriber", "com.fixpoc.common"})
    static class SubscriberConfiguration {
    }
}