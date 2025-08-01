package com.fixpoc.common.service;

import com.fixpoc.common.entity.MarketDataEntry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class EnrichmentService {
    
    @Autowired
    private MarketDataService marketDataService;
    
    /**
     * Scheduled method to process enrichment for pending market data entries
     * Runs every 5 seconds for POC purposes
     */
    @Scheduled(fixedDelay = 10000)
    public void processEnrichmentQueue() {
        try {
            List<MarketDataEntry> pendingEntries = marketDataService.findEnrichmentPendingEntries();
            
            if (pendingEntries.isEmpty()) {
                log.debug("No entries pending enrichment");
                return;
            }
            
            log.info("Processing {} entries for enrichment", pendingEntries.size());
            
            for (MarketDataEntry entry : pendingEntries) {
                try {
                    enrichMarketDataEntry(entry);
                    entry.setStatus("ready_to_stream"); // Updating the record status for streaming handler
                    marketDataService.updateEnrichedMarketData(entry);
                    log.debug("Successfully enriched entry ID: {}", entry.getId());
                } catch (Exception e) {
                    log.error("Failed to enrich entry ID: {}", entry.getId(), e);
                    marketDataService.markAsFailedEnrichment(entry, e.getMessage());
                }
            }
            
            log.info("Completed enrichment processing for {} entries", pendingEntries.size());
            
        } catch (Exception e) {
            log.error("Error in enrichment processing", e);
        }
    }
    
    /**
     * Perform dummy enrichment on market data entry
     */
    private void enrichMarketDataEntry(MarketDataEntry entry) {
        // Set enriched timestamp
        entry.setEnrichedTimestamp(LocalDateTime.now());    
              
        // Perform additional dummy calculations/enrichments
        performDummyCalculations(entry);
        
        log.debug("Enriched market data for symbol: {} at {}", 
                entry.getSymbol(), entry.getEnrichedTimestamp());
    }
    
    /**
     * Perform dummy calculations for enrichment
     */
    private void performDummyCalculations(MarketDataEntry entry) {
        try {
      
            entry.setEnrichedDummyValue("Krisso - Enrichment Done!");
            // Derived 52 week prices, etc here....
            
            // Simulate processing time
            Thread.sleep(10); // 10ms processing delay per entry
            
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Enrichment processing interrupted", e);
        } catch (Exception e) {
            log.error("Error in dummy calculations for entry ID: {}", entry.getId(), e);
            throw e;
        }
    }
    
    /**
     * Log enrichment statistics - runs every 30 seconds
     */
    //@Scheduled(fixedDelay = 30000)
    public void logEnrichmentStatistics() {
        marketDataService.logStatusCounts();
    }
}