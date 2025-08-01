package com.fixpoc.client;

import com.fixpoc.common.entity.MarketDataEntry;
import com.fixpoc.common.service.MarketDataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import quickfix.*;
import quickfix.field.*;
import quickfix.fix50.MarketDataIncrementalRefresh;
import quickfix.fix50.MarketDataRequest;
import quickfix.fix50.MarketDataSnapshotFullRefresh;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
@Slf4j
public class FixClientAppHandler implements Application {
    
    @Autowired
    private MarketDataService marketDataService;
    
    private final AtomicBoolean subscriptionSent = new AtomicBoolean(false);
    private SessionID currentSessionId;
    private final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    
    @Override
    public void onCreate(SessionID sessionId) {
        log.info("Session created: {}", sessionId);
        this.currentSessionId = sessionId;
    }
    
    @Override
    public void onLogon(SessionID sessionId) {
        log.info("Session logged on: {}", sessionId);
        this.currentSessionId = sessionId;
        
        // Send market data subscription request
        if (!subscriptionSent.get()) {
            sendMarketDataSubscription(sessionId);
            subscriptionSent.set(true);
        }
    }
    
    @Override
    public void onLogout(SessionID sessionId) {
        log.info("Session logged out: {}", sessionId);
        subscriptionSent.set(false);
    }
    
    @Override
    public void toAdmin(Message message, SessionID sessionId) {
        log.debug("To admin: {}", message);
    }
    
    @Override
    public void fromAdmin(Message message, SessionID sessionId) throws FieldNotFound, IncorrectDataFormat, 
                                                                        IncorrectTagValue, RejectLogon {
        log.debug("From admin: {}", message);
    }
    
    @Override
    public void toApp(Message message, SessionID sessionId) throws DoNotSend {
        log.debug("To app: {}", message);
    }
    
    @Override
    public void fromApp(Message message, SessionID sessionId) throws FieldNotFound, IncorrectDataFormat, 
                                                                     IncorrectTagValue, UnsupportedMessageType {
        log.info("Received message: {}", message);
        log.info("Actual message class: {}", message.getClass().getName());

        try {
            String msgType = message.getHeader().getString(MsgType.FIELD);
            log.info("Message type: {}", msgType);
            
            // Handle both snapshot and incremental refresh messages the same way
            if (MsgType.MARKET_DATA_SNAPSHOT_FULL_REFRESH.equals(msgType) || 
                MsgType.MARKET_DATA_INCREMENTAL_REFRESH.equals(msgType)) {
                
                log.info("Starting Saving....");
                handleMarketDataMessage(message);
                log.info("Save Completed....");
                
            } else {
                log.warn("Received unhandled message type: {} for session {}", msgType, sessionId);
                // Don't throw exception, just log and continue
            }
            
        } catch (FieldNotFound e) {
            log.error("Error accessing message fields: {}", e.getMessage());
            log.error("Raw message: {}", message.toString());
            // Don't rethrow - just log the error and continue
        } catch (Exception e) {
            log.error("ERROR processing message inside handler", e);
            // Don't rethrow - just log the error and continue
        }
  
    }

    /**
     * Persist market data object to DB
     */
    private void handleMarketDataMessage(Message message) {
        try {
            log.info("Processing market data message");
            
            // Extract symbol and security ID - these fields are in the main message body
            String symbol = message.isSetField(Symbol.FIELD) ? message.getString(Symbol.FIELD) : null;
            String securityID = message.isSetField(SecurityID.FIELD) ? message.getString(SecurityID.FIELD) : null;
            
            MarketDataEntry entry = new MarketDataEntry();
            entry.setSymbol(symbol);
            entry.setSecurityId(securityID);
            entry.setRawReceivedTimestamp(LocalDateTime.now());
            // Default value is ok to stream
            entry.setStatus("ready_to_stream");
            
            // Process MD entries - works for both snapshot and incremental
            if (message.isSetField(NoMDEntries.FIELD)) {
                int noMDEntries = message.getInt(NoMDEntries.FIELD);
                log.info("Processing {} MD entries", noMDEntries);
                
                for (int i = 1; i <= noMDEntries; i++) {
                    try {
                        // Create a generic group - works for both message types
                        Group group = new Group(NoMDEntries.FIELD, MDEntryType.FIELD);
                        message.getGroup(i, group);
                        
                        if (group.isSetField(MDEntryType.FIELD)) {
                            char mdEntryType = group.getChar(MDEntryType.FIELD);
                            double mdEntryPx = group.isSetField(MDEntryPx.FIELD) ? group.getDouble(MDEntryPx.FIELD) : 0.0;
                            double mdEntrySize = group.isSetField(MDEntrySize.FIELD) ? group.getDouble(MDEntrySize.FIELD) : 0.0;
                            
                            log.debug("Processing MD entry {}: type={}, price={}, size={}", i, mdEntryType, mdEntryPx, mdEntrySize);
                            
                            // Same switch logic as before
                            switch (mdEntryType) {
                                case MDEntryType.BID:
                                    entry.setBidPrice(mdEntryPx);
                                    entry.setBidVolume(mdEntrySize);
                                    break;
                                case MDEntryType.OFFER:
                                    entry.setOfferPrice(mdEntryPx);
                                    entry.setOfferVolume(mdEntrySize);
                                    break;
                                case MDEntryType.TRADE:
                                    // Additional logic required to enrich the information as it's a trade events
                                    entry.setStatus("enrich_pending");
                                    entry.setLastTradePrice(mdEntryPx);
                                    entry.setLastTradeQty(mdEntrySize);
                                    if (group.isSetField(MDEntryTime.FIELD)) {
                                        entry.setLastTradeTimestamp(group.getString(MDEntryTime.FIELD));
                                    }
                                    break;
                                case '9': // VWAP
                                    entry.setVwapPrice(mdEntryPx);
                                    break;
                                case '4': // Opening Price
                                    entry.setOpeningPrice(mdEntryPx);
                                    break;
                                case 'e': // Previous Closing Price
                                    entry.setPrevClosingPrice(mdEntryPx);
                                    break;
                                case '5': // Closing Price
                                    entry.setClosingPrice(mdEntryPx);
                                    break;
                                case '7': // Trading Session High
                                    entry.setTradingSessionHighPx(mdEntryPx);
                                    break;
                                case '8': // Trading Session Low
                                    entry.setTradingSessionLowPx(mdEntryPx);
                                    break;
                                case 'B': // Trade Volume
                                    entry.setTradeVolume(mdEntrySize);
                                    break;
                                case 'C': // Open Market Cap
                                    entry.setOpenMarketCap(mdEntryPx);
                                    break;
                                default:
                                    log.debug("Unhandled MD entry type: {}", mdEntryType);
                            }
                        }
                    } catch (Exception e) {
                        log.warn("Error processing MD entry {}: {}", i, e.getMessage());
                        // Continue processing other entries
                    }
                }
            }
            
            // Save to database
            marketDataService.saveRawMarketData(entry);
            log.info("Saved market data entry for symbol: {}", symbol);
            
        } catch (Exception e) {
            log.error("Error processing market data message", e);
            // Don't rethrow - just log the error
        }
    }


    /**
     * Subscribe to Market data
     * @param sessionId
     */
    private void sendMarketDataSubscription(SessionID sessionId) {
        try {
            MarketDataRequest request = new MarketDataRequest();
            request.set(new MDReqID("1157538656"));
            request.set(new SubscriptionRequestType(SubscriptionRequestType.SNAPSHOT));
            request.set(new MarketDepth(0));
            
            // Add entry types (Bid, Offer, Trade)
            MarketDataRequest.NoMDEntryTypes bidEntryType = new MarketDataRequest.NoMDEntryTypes();
            bidEntryType.set(new MDEntryType(MDEntryType.BID));
            request.addGroup(bidEntryType);
            
            MarketDataRequest.NoMDEntryTypes offerEntryType = new MarketDataRequest.NoMDEntryTypes();
            offerEntryType.set(new MDEntryType(MDEntryType.OFFER));
            request.addGroup(offerEntryType);
            
            MarketDataRequest.NoMDEntryTypes tradeEntryType = new MarketDataRequest.NoMDEntryTypes();
            tradeEntryType.set(new MDEntryType(MDEntryType.TRADE));
            request.addGroup(tradeEntryType);
            
            // Add symbols
            MarketDataRequest.NoRelatedSym sunSymbol = new MarketDataRequest.NoRelatedSym();
            sunSymbol.set(new Symbol("SUN.N0000"));
            sunSymbol.set(new SecurityID("ECAR"));
            sunSymbol.set(new SecurityType("CS"));
            sunSymbol.set(new MaturityDate("20211231"));
            request.addGroup(sunSymbol);
            
            MarketDataRequest.NoRelatedSym rogeSymbol = new MarketDataRequest.NoRelatedSym();
            rogeSymbol.set(new Symbol("ROGE.N0000"));
            rogeSymbol.set(new SecurityID("WANI"));
            rogeSymbol.set(new SecurityType("CS"));
            rogeSymbol.set(new MaturityDate("20211231"));
            request.addGroup(rogeSymbol);
            
            Session.sendToTarget(request, sessionId);
            log.info("Market data subscription request sent");
            
        } catch (Exception e) {
            log.error("Error sending market data subscription", e);
        }
    }

 
    /**
     * 
    private void handleMarketDataIncrementalRefresh(MarketDataIncrementalRefresh message){

        try {
            
            log.info("handleMarketDataIncrementalRefresh: ");
            
            MarketDataIncrementalRefresh refresh = (MarketDataIncrementalRefresh) message;
            log.info("Casting ok ****");
             
             String symbol = refresh.isSetField(Symbol.FIELD) ? refresh.getString(Symbol.FIELD) : null;
             String securityID = refresh.isSetField(SecurityID.FIELD) ? refresh.getString(SecurityID.FIELD) : null;
             
             MarketDataEntry entry = new MarketDataEntry();
             entry.setSymbol(symbol);
             entry.setSecurityId(securityID);
             entry.setRawReceivedTimestamp(LocalDateTime.now());
             entry.setStatus("enrich_pending");
             
             // Process MD entries
             int noMDEntries = refresh.isSetField(NoMDEntries.FIELD) ? refresh.getInt(NoMDEntries.FIELD) : 0;
             
             for (int i = 1; i <= noMDEntries; i++) {
                 MarketDataIncrementalRefresh.NoMDEntries group = new MarketDataIncrementalRefresh.NoMDEntries();
                 refresh.getGroup(i, group);
                 
                 char mdEntryType = group.getChar(MDEntryType.FIELD);
                 double mdEntryPx = group.isSetField(MDEntryPx.FIELD) ? group.getDouble(MDEntryPx.FIELD) : 0.0;
                 double mdEntrySize = group.isSetField(MDEntrySize.FIELD) ? group.getDouble(MDEntrySize.FIELD) : 0.0;
                 
                 switch (mdEntryType) {
                     case MDEntryType.BID:
                         entry.setBidPrice(mdEntryPx);
                         entry.setBidVolume(mdEntrySize);
                         break;
                     case MDEntryType.OFFER:
                         entry.setOfferPrice(mdEntryPx);
                         entry.setOfferVolume(mdEntrySize);
                         break;
                     case MDEntryType.TRADE:
                         entry.setLastTradePrice(mdEntryPx);
                         entry.setLastTradeQty(mdEntrySize);
                         if (group.isSetField(MDEntryTime.FIELD)) {
                             entry.setLastTradeTimestamp(group.getString(MDEntryTime.FIELD));
                         }
                         break;
                     case '9': // VWAP
                         entry.setVwapPrice(mdEntryPx);
                         break;
                     case '4': // Opening Price
                         entry.setOpeningPrice(mdEntryPx);
                         break;
                     case 'e': // Previous Closing Price
                         entry.setPrevClosingPrice(mdEntryPx);
                         break;
                     case '5': // Closing Price
                         entry.setClosingPrice(mdEntryPx);
                         break;
                     case '7': // Trading Session High
                         entry.setTradingSessionHighPx(mdEntryPx);
                         break;
                     case '8': // Trading Session Low
                         entry.setTradingSessionLowPx(mdEntryPx);
                         break;
                     case 'B': // Trade Volume
                         entry.setTradeVolume(mdEntrySize);
                         break;
                     case 'C': // Open Market Cap
                         entry.setOpenMarketCap(mdEntryPx);
                         break;
                 }
             }
             
             // Save to database
             marketDataService.saveRawMarketData(entry);
             log.info("Saved market data entry for symbol: {}", symbol);
             
         } catch (Exception e) {
             log.error("Error processing market data incremental refresh", e);
         }


    }

    
    private void handleMarketDataSnapshotRefresh(MarketDataSnapshotFullRefresh message) {
        try {
           // MarketDataIncrementalRefresh refresh = (MarketDataIncrementalRefresh) message;
           log.info("handleMarketDataSnapshotRefresh: ");
           
           MarketDataSnapshotFullRefresh refresh = (MarketDataSnapshotFullRefresh) message;
           log.info("Casting ok ****");
            
            String symbol = refresh.isSetField(Symbol.FIELD) ? refresh.getString(Symbol.FIELD) : null;
            String securityID = refresh.isSetField(SecurityID.FIELD) ? refresh.getString(SecurityID.FIELD) : null;
            
            MarketDataEntry entry = new MarketDataEntry();
            entry.setSymbol(symbol);
            entry.setSecurityId(securityID);
            entry.setRawReceivedTimestamp(LocalDateTime.now());
            entry.setStatus("enrich_pending");
            
            // Process MD entries
            int noMDEntries = refresh.isSetField(NoMDEntries.FIELD) ? refresh.getInt(NoMDEntries.FIELD) : 0;
            
            for (int i = 1; i <= noMDEntries; i++) {
                MarketDataIncrementalRefresh.NoMDEntries group = new MarketDataIncrementalRefresh.NoMDEntries();
                refresh.getGroup(i, group);
                
                char mdEntryType = group.getChar(MDEntryType.FIELD);
                double mdEntryPx = group.isSetField(MDEntryPx.FIELD) ? group.getDouble(MDEntryPx.FIELD) : 0.0;
                double mdEntrySize = group.isSetField(MDEntrySize.FIELD) ? group.getDouble(MDEntrySize.FIELD) : 0.0;
                
                switch (mdEntryType) {
                    case MDEntryType.BID:
                        entry.setBidPrice(mdEntryPx);
                        entry.setBidVolume(mdEntrySize);
                        break;
                    case MDEntryType.OFFER:
                        entry.setOfferPrice(mdEntryPx);
                        entry.setOfferVolume(mdEntrySize);
                        break;
                    case MDEntryType.TRADE:
                        entry.setLastTradePrice(mdEntryPx);
                        entry.setLastTradeQty(mdEntrySize);
                        if (group.isSetField(MDEntryTime.FIELD)) {
                            entry.setLastTradeTimestamp(group.getString(MDEntryTime.FIELD));
                        }
                        break;
                    case '9': // VWAP
                        entry.setVwapPrice(mdEntryPx);
                        break;
                    case '4': // Opening Price
                        entry.setOpeningPrice(mdEntryPx);
                        break;
                    case 'e': // Previous Closing Price
                        entry.setPrevClosingPrice(mdEntryPx);
                        break;
                    case '5': // Closing Price
                        entry.setClosingPrice(mdEntryPx);
                        break;
                    case '7': // Trading Session High
                        entry.setTradingSessionHighPx(mdEntryPx);
                        break;
                    case '8': // Trading Session Low
                        entry.setTradingSessionLowPx(mdEntryPx);
                        break;
                    case 'B': // Trade Volume
                        entry.setTradeVolume(mdEntrySize);
                        break;
                    case 'C': // Open Market Cap
                        entry.setOpenMarketCap(mdEntryPx);
                        break;
                }
            }
            
            // Save to database
            marketDataService.saveRawMarketData(entry);
            log.info("Saved market data entry for symbol: {}", symbol);
            
        } catch (Exception e) {
            log.error("Error processing market data Snapshot refresh", e);
        }
    }*/
}