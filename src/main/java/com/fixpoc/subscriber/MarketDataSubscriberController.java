package com.fixpoc.subscriber;

import com.fixpoc.common.entity.MarketDataEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api/marketdata")
@Slf4j
public class MarketDataSubscriberController {
    
    private final AtomicLong receivedCount = new AtomicLong(0);
    private final AtomicLong lastReceivedTimestamp = new AtomicLong(System.currentTimeMillis());
    
    /**
     * Endpoint to receive market data updates from the streaming service
     */
    @PostMapping("/update")
    public ResponseEntity<Map<String, Object>> receiveMarketDataUpdate(@RequestBody MarketDataEntry marketData) {
        try {
            long count = receivedCount.incrementAndGet();
            lastReceivedTimestamp.set(System.currentTimeMillis());
            
            log.info("Received market data update #{} - Symbol: {}, Status: {}, Last Trade Price: {}, Bid: {}, Offer: {}",
                    count,
                    marketData.getSymbol(),
                    marketData.getStatus(),
                    marketData.getLastTradePrice(),
                    marketData.getBidPrice(),
                    marketData.getOfferPrice());
            
            log.debug("Full market data entry: ID={}, Enriched at={}, VWAP={}, Volume={}", 
                     marketData.getId(),
                     marketData.getEnrichedTimestamp(),
                     marketData.getVwapPrice(),
                     marketData.getTradeVolume());
            
            // Create response
            Map<String, Object> response = new HashMap<>();
            response.put("status", "success");
            response.put("message", "Market data received successfully");
            response.put("receivedAt", LocalDateTime.now());
            response.put("entryId", marketData.getId());
            response.put("totalReceived", count);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error processing market data update", e);
            
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("status", "error");
            errorResponse.put("message", "Failed to process market data: " + e.getMessage());
            errorResponse.put("receivedAt", LocalDateTime.now());
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("timestamp", LocalDateTime.now());
        health.put("totalReceived", receivedCount.get());
        health.put("lastReceivedTimestamp", lastReceivedTimestamp.get());
        
        return ResponseEntity.ok(health);
    }
    
    /**
     * Get subscriber statistics
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalReceived", receivedCount.get());
        stats.put("lastReceivedTimestamp", lastReceivedTimestamp.get());
        stats.put("uptime", System.currentTimeMillis());
        stats.put("currentTime", LocalDateTime.now());
        
        return ResponseEntity.ok(stats);
    }
    
    /**
     * Reset statistics (for testing purposes)
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> resetStatistics() {
        receivedCount.set(0);
        lastReceivedTimestamp.set(System.currentTimeMillis());
        
        Map<String, String> response = new HashMap<>();
        response.put("status", "success");
        response.put("message", "Statistics reset successfully");
        
        log.info("Subscriber statistics reset");
        
        return ResponseEntity.ok(response);
    }
}