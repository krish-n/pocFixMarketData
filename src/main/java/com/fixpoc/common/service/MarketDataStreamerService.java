package com.fixpoc.common.service;

import com.fixpoc.common.entity.MarketDataEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Service
@Slf4j
public class MarketDataStreamerService {
    
    @Autowired
    private MarketDataService marketDataService;
    
    @Autowired
    private RestTemplate restTemplate;
    
    @Value("${market.data.subscriber.url:http://localhost:8081/api/marketdata/update}")
    private String subscriberUrl;
    
    private static final int BATCH_SIZE = 10; // Process 10 entries per batch
    
    /**
     * Scheduled method to stream ready market data entries to downstream subscriber
     * Runs every 5 seconds for POC purposes
     */
    @Scheduled(fixedDelay = 30000)
    public void streamMarketDataToSubscriber() {
        try {
            List<MarketDataEntry> readyEntries = marketDataService.findReadyToStreamEntries(BATCH_SIZE);
            
            if (readyEntries.isEmpty()) {
                log.debug("No entries ready to stream");
                return;
            }
            
            log.info("Streaming {} entries to downstream subscriber", readyEntries.size());
            
            int successCount = 0;
            int failureCount = 0;
            
            for (MarketDataEntry entry : readyEntries) {
                try {
                    boolean streamSuccess = streamSingleEntry(entry);
                    if (streamSuccess) {
                        entry.setStatus("streamed"); // Success
                        marketDataService.updateStreamedMarketData(entry);
                        successCount++;
                        log.debug("Successfully streamed entry ID: {}", entry.getId());
                    } else {
                        failureCount++;
                        log.warn("Failed to stream entry ID: {}", entry.getId());
                    }
                } catch (Exception e) {
                    failureCount++;
                    log.error("Error streaming entry ID: {}", entry.getId(), e);
                    // In a production system, you might want to implement retry logic here
                }
            }
            
            log.info("Streaming completed - Success: {}, Failures: {}", successCount, failureCount);
            
        } catch (Exception e) {
            log.error("Error in streaming process", e);
        }
    }
    
    /**
     * Stream a single market data entry to the subscriber
     */
    private boolean streamSingleEntry(MarketDataEntry entry) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<MarketDataEntry> request = new HttpEntity<>(entry, headers);
            
            log.debug("Sending POST request to: {} for entry ID: {}", subscriberUrl, entry.getId());
            
            ResponseEntity<String> response = restTemplate.postForEntity(subscriberUrl, request, String.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("Successfully sent entry ID: {} to subscriber. Response: {}", 
                         entry.getId(), response.getStatusCode());
                return true;
            } else {
                log.warn("Received non-success response for entry ID: {}. Status: {}", 
                        entry.getId(), response.getStatusCode());
                return false;
            }
            
        } catch (RestClientException e) {
            log.error("REST client error streaming entry ID: {}", entry.getId(), e);
            return false;
        } catch (Exception e) {
            log.error("Unexpected error streaming entry ID: {}", entry.getId(), e);
            return false;
        }
    }
    
    /**
     * Health check method to verify subscriber connectivity
     * Runs every 60 seconds
     */
    //@Scheduled(fixedDelay = 60000)
    public void performHealthCheck() {
        try {
            // Simple GET request to check if subscriber is accessible
            String healthUrl = subscriberUrl.replace("/update", "/health");
            ResponseEntity<String> response = restTemplate.getForEntity(healthUrl, String.class);
            
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("Subscriber health check passed");
            } else {
                log.warn("Subscriber health check failed with status: {}", response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.warn("Subscriber health check failed: {}", e.getMessage());
        }
    }
}