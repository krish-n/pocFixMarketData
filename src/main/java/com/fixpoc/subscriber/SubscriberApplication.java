
package com.fixpoc.subscriber;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

//@SpringBootApplication(scanBasePackages = {"com.fixpoc.subscriber", "com.fixpoc.common"})
//@EntityScan(basePackages = "com.fixpoc.common.entity")
//@Slf4j
public class SubscriberApplication {
    
    public static void main(String[] args) {
        //SpringApplication.run(SubscriberApplication.class, args);
       // log.info("Market Data Subscriber Application started successfully");
    }
}