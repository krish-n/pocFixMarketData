package com.fixpoc.common.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "market_data_entries")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MarketDataEntry {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    // Status tracking fields
    @Column(nullable = false)
    private String status; // enrich_pending, ready_to_stream, streamed, failed_enrichment
    
    @Column(name = "raw_received_timestamp")
    private LocalDateTime rawReceivedTimestamp;
    
    @Column(name = "enriched_timestamp")
    private LocalDateTime enrichedTimestamp;
    
    @Column(name = "streamed_timestamp")
    private LocalDateTime streamedTimestamp;
    
    // Market data fields
    @Column(name = "symbol")
    private String symbol;
    
    @Column(name = "security_id")
    private String securityId;
    
    @Column(name = "bid_price")
    private Double bidPrice;
    
    @Column(name = "bid_volume")
    private Double bidVolume;
    
    @Column(name = "offer_price")
    private Double offerPrice;
    
    @Column(name = "offer_volume")
    private Double offerVolume;
    
    @Column(name = "last_trade_price")
    private Double lastTradePrice;
    
    @Column(name = "last_trade_qty")
    private Double lastTradeQty;
    
    @Column(name = "last_trade_timestamp")
    private String lastTradeTimestamp;
    
    @Column(name = "vwap_price")
    private Double vwapPrice;
    
    @Column(name = "opening_price")
    private Double openingPrice;
    
    @Column(name = "prev_closing_price")
    private Double prevClosingPrice;
    
    @Column(name = "closing_price")
    private Double closingPrice;
    
    @Column(name = "trading_session_high_px")
    private Double tradingSessionHighPx;
    
    @Column(name = "trading_session_low_px")
    private Double tradingSessionLowPx;
    
    @Column(name = "trade_volume")
    private Double tradeVolume;
    
    @Column(name = "open_market_cap")
    private Double openMarketCap;
    
    // Enrichment fields
    @Column(name = "enriched_dummy_value")
    private String enrichedDummyValue;

}
