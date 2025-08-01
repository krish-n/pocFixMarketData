package com.fixpoc.common.service;

import com.fixpoc.common.entity.MarketDataEntry;
import com.fixpoc.common.repository.MarketDataRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class MarketDataService {
    
    @Autowired
    private MarketDataRepository marketDataRepository;
    
    /**
     * Save raw market data with enrich_pending status
     */
    @Transactional
    public MarketDataEntry saveRawMarketData(MarketDataEntry data) {
        try {
           // data.setStatus("enrich_pending");
            data.setRawReceivedTimestamp(LocalDateTime.now());
            MarketDataEntry saved = marketDataRepository.save(data);
            log.debug("Saved raw market data entry with ID: {}", saved.getId());
            return saved;
        } catch (Exception e) {
            log.error("Error saving raw market data", e);
            throw new RuntimeException("Failed to save raw market data", e);
        }
    }
    
    /**
     * Update market data entry after enrichment
     */
    @Transactional
    public MarketDataEntry updateEnrichedMarketData(MarketDataEntry data) {
        try {            
            data.setEnrichedTimestamp(LocalDateTime.now());
            MarketDataEntry updated = marketDataRepository.save(data);
            log.debug("Updated enriched market data entry with ID: {}", updated.getId());
            return updated;
        } catch (Exception e) {
            log.error("Error updating enriched market data for ID: {}", data.getId(), e);
            throw new RuntimeException("Failed to update enriched market data", e);
        }
    }
    
    /**
     * Update market data entry after streaming
     */
    @Transactional
    public MarketDataEntry updateStreamedMarketData(MarketDataEntry data) {
        try {
            
            data.setStreamedTimestamp(LocalDateTime.now());
            MarketDataEntry updated = marketDataRepository.save(data);
            log.debug("Updated streamed market data entry with ID: {}", updated.getId());
            return updated;
        } catch (Exception e) {
            log.error("Error updating streamed market data for ID: {}", data.getId(), e);
            throw new RuntimeException("Failed to update streamed market data", e);
        }
    }
    
    /**
     * Mark market data entry as failed enrichment
     */
    @Transactional
    public MarketDataEntry markAsFailedEnrichment(MarketDataEntry data, String errorMessage) {
        try {
            data.setStatus("failed_enrichment");
            data.setEnrichedDummyValue("ERROR: " + errorMessage);
            MarketDataEntry updated = marketDataRepository.save(data);
            log.warn("Marked market data entry as failed enrichment with ID: {}", updated.getId());
            return updated;
        } catch (Exception e) {
            log.error("Error marking market data as failed enrichment for ID: {}", data.getId(), e);
            throw new RuntimeException("Failed to mark as failed enrichment", e);
        }
    }
    
    /**
     * Find entries pending enrichment
     */
    public List<MarketDataEntry> findEnrichmentPendingEntries() {
        return marketDataRepository.findByStatusOrderByRawReceivedTimestampAsc("enrich_pending");
    }
    
    /**
     * Find entries ready to stream (with limit for batch processing)
     */
    public List<MarketDataEntry> findReadyToStreamEntries(int limit) {
        return marketDataRepository.findReadyToStreamWithLimit("ready_to_stream", limit);
    }
    
    /**
     * Get status counts for monitoring
     */
    public void logStatusCounts() {
        long pending = marketDataRepository.countByStatus("enrich_pending");
        long readyToStream = marketDataRepository.countByStatus("ready_to_stream");
        long streamed = marketDataRepository.countByStatus("streamed");
        long failed = marketDataRepository.countByStatus("failed_enrichment");
        
        log.info("Market Data Status Counts - Pending: {}, Ready to Stream: {}, Streamed: {}, Failed: {}", 
                pending, readyToStream, streamed, failed);
    }
}