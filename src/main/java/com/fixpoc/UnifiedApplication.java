package com.fixpoc;

import lombok.extern.slf4j.Slf4j;
import quickfix.ConfigError;
import quickfix.RuntimeError;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@SpringBootApplication(scanBasePackages = {"com.fixpoc"})
@EnableScheduling
@EnableJpaRepositories(basePackages = "com.fixpoc.common.repository")
@EntityScan(basePackages = "com.fixpoc.common.entity")
@Slf4j
public class UnifiedApplication {
    
    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(UnifiedApplication.class, args);
        
        String[] activeProfiles = context.getEnvironment().getActiveProfiles();
        String profile = activeProfiles.length > 0 ? activeProfiles[0] : "default";
        
        try {
            switch (profile) {
                case "server":
                    startFixServer(context);
                    break;
                case "client":
                    startFixClient(context);
                    break;
                case "subscriber":
                    log.info("Subscriber application started successfully");
                    break;
                default:
                    log.error("No valid profile specified. Use: server, client, or subscriber");
                    System.exit(1);
            }
        } catch (Exception e) {
            log.error("Failed to start application", e);
            System.exit(1);
        }
    }
    
    private static void startFixServer(ConfigurableApplicationContext context) throws InterruptedException, RuntimeError, ConfigError {
        com.fixpoc.server.FixServerService fixServerService = context.getBean(com.fixpoc.server.FixServerService.class);
        fixServerService.start();
        log.info("FIX Server started successfully");
        Thread.currentThread().join();
    }
    
    private static void startFixClient(ConfigurableApplicationContext context) throws InterruptedException, RuntimeError, ConfigError {
        com.fixpoc.client.FixClientService fixClientService = context.getBean(com.fixpoc.client.FixClientService.class);
        fixClientService.start();
        log.info("FIX Client started successfully");
        Thread.currentThread().join();
    }

}