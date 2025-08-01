package com.fixpoc.common.repository;

import com.fixpoc.common.entity.MarketDataEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MarketDataRepository extends JpaRepository<MarketDataEntry, Long> {
    
    /**
     * Find all entries with enrich_pending status for enrichment processing
     */
    List<MarketDataEntry> findByStatus(String status);
    
    /**
     * Find entries by status with limit for batch processing
     */
    @Query("SELECT m FROM MarketDataEntry m WHERE m.status = :status ORDER BY m.rawReceivedTimestamp ASC")
    List<MarketDataEntry> findByStatusOrderByRawReceivedTimestampAsc(@Param("status") String status);
    
    /**
     * Find entries ready to stream (limited batch for performance)
     */
    @Query(value = "SELECT * FROM market_data_entries WHERE status = :status ORDER BY enriched_timestamp ASC LIMIT :limit", 
           nativeQuery = true)
    List<MarketDataEntry> findReadyToStreamWithLimit(@Param("status") String status, @Param("limit") int limit);
    
    /**
     * Count entries by status for monitoring
     */
    long countByStatus(String status);
}