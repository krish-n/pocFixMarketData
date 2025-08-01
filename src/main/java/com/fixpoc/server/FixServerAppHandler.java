package com.fixpoc.server;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import quickfix.*;
import quickfix.field.*;
import quickfix.fix50.MarketDataIncrementalRefresh;
import quickfix.fix50.MarketDataRequest;
import quickfix.fix50.MarketDataSnapshotFullRefresh;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

@Component
@Slf4j
public class FixServerAppHandler extends MessageCracker  implements Application {
    
    private final ConcurrentHashMap<SessionID, Boolean> subscribedSessions = new ConcurrentHashMap<>();
    private final DateTimeFormatter timestampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HH:mm:ss.SSS");

   
    @Override
    public void onCreate(SessionID sessionId) {
        log.info("Session created: {}", sessionId);
    }
    
    @Override
    public void onLogon(SessionID sessionId) {
        log.info("Session logged on: {}", sessionId);
    }
    
    @Override
    public void onLogout(SessionID sessionId) {
        log.info("Session logged out: {}", sessionId);
        subscribedSessions.remove(sessionId);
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
        String msgType = message.getHeader().getString(MsgType.FIELD);
        
        //if (MsgType.MARKET_DATA_REQUEST.equals(msgType)) {
        if ("V".equals(msgType)) {
            handleMarketDataRequest(message, sessionId);
           
        }

                       


    }
    

  

     private void handleMarketDataRequest(Message message, SessionID sessionId) throws FieldNotFound {
        
  
        try{
          

            String mdReqID = message.getString(MDReqID.FIELD);
            char subscriptionRequestType = message.getChar(SubscriptionRequestType.FIELD);      
        
            if (subscriptionRequestType == SubscriptionRequestType.SNAPSHOT) {
                subscribedSessions.put(sessionId, true);
                log.info("Market data subscription activated for session: {} with reqID: {}", sessionId, mdReqID);
            } else if (subscriptionRequestType == SubscriptionRequestType.DISABLE_PREVIOUS_SNAPSHOT_UPDATE_REQUEST) {
                subscribedSessions.put(sessionId, false);
                log.info("Market data subscription disabled for session: {}", sessionId);
            }
        }catch(Exception ex){
            log.error("ERROR processing MarketDataRequest ", ex);
        }      
           
    }
    
    @Scheduled(fixedDelay = 3000) // Send market data every 3 seconds
    public void sendMarketData() {
        for (SessionID sessionId : subscribedSessions.keySet()) {
            if (subscribedSessions.get(sessionId)) {
                try {
                    // Send data for SUN.N0000
                    sendMarketDataForSymbol(sessionId, "SUN.N0000", "ECAR");
                    
                    // Send data for ROGE.N0000
                   sendMarketDataForSymbol(sessionId, "ROGE.N0000", "WANI");
                    
                } catch (Exception e) {
                    log.error("Error sending market data to session: {}", sessionId, e);
                }
            }
        }
    }
    
    private void sendMarketDataForSymbol(SessionID sessionId, String symbol, String securityID) {
        try {
            // Generate random market data
            double bidPrice = 15.0 + ThreadLocalRandom.current().nextDouble(-0.5, 0.5);
            double offerPrice = bidPrice + ThreadLocalRandom.current().nextDouble(0.05, 0.15);
            double lastTradePrice = bidPrice + ThreadLocalRandom.current().nextDouble(0, 0.10);
            
            int bidVolume = ThreadLocalRandom.current().nextInt(100, 500);
            int offerVolume = ThreadLocalRandom.current().nextInt(100, 500);
            int tradeVolume = ThreadLocalRandom.current().nextInt(50, 200);
            
            // Send combined bid/offer message
           // MarketDataIncrementalRefresh message = new MarketDataIncrementalRefresh();
            MarketDataSnapshotFullRefresh message = new MarketDataSnapshotFullRefresh();
            
            message.setString(Symbol.FIELD, symbol);
            message.setString(SecurityID.FIELD, securityID);
            message.setString(SecurityIDSource.FIELD, "8");
            message.setString(SecurityType.FIELD, "CS");
            message.setString(MaturityDate.FIELD, "20211231");
            // krisso 21:15 --> Already managed by Quickfix
            // message.setString(SendingTime.FIELD, LocalDateTime.now().format(timestampFormatter));
            
            // Add bid entry
            //MarketDataIncrementalRefresh.NoMDEntries bidEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            MarketDataSnapshotFullRefresh.NoMDEntries bidEntry = new MarketDataSnapshotFullRefresh.NoMDEntries();

            bidEntry.setChar(MDEntryType.FIELD, MDEntryType.BID);
            bidEntry.setDouble(MDEntryPx.FIELD, bidPrice);
            bidEntry.setDouble(MDEntrySize.FIELD, bidVolume);
            bidEntry.setString(QuoteEntryID.FIELD, "100001141");
           // bidEntry.setChar(OrdType.FIELD, OrdType.LIMIT); --> Should not be set for Market data
            message.addGroup(bidEntry);
            
            // Add offer entry
            //MarketDataIncrementalRefresh.NoMDEntries offerEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            MarketDataSnapshotFullRefresh.NoMDEntries offerEntry = new MarketDataSnapshotFullRefresh.NoMDEntries();

            offerEntry.setChar(MDEntryType.FIELD, MDEntryType.OFFER);
            offerEntry.setDouble(MDEntryPx.FIELD, offerPrice);
            offerEntry.setDouble(MDEntrySize.FIELD, offerVolume);
            offerEntry.setString(QuoteEntryID.FIELD, "100001142");
           // offerEntry.setChar(OrdType.FIELD, OrdType.LIMIT); --> Should not be set for Market data
            message.addGroup(offerEntry);
            
            Session.sendToTarget(message, sessionId);
            
            // Occasionally send trade data
            if (ThreadLocalRandom.current().nextDouble() < 0.3) { // 30% chance
                sendTradeData(sessionId, symbol, securityID, lastTradePrice, tradeVolume);
            }
            
        } catch (Exception e) {
            log.error("Error creating market data message for {}", symbol, e);
        }
    }
    
    private void sendTradeData(SessionID sessionId, String symbol, String securityID, 
                              double lastTradePrice, int tradeVolume) {
        try {
            //MarketDataIncrementalRefresh tradeMessage = new MarketDataIncrementalRefresh();
            MarketDataSnapshotFullRefresh tradeMessage = new MarketDataSnapshotFullRefresh();
            tradeMessage.setString(Symbol.FIELD, symbol);
            tradeMessage.setString(SecurityID.FIELD, securityID);
            tradeMessage.setString(SecurityIDSource.FIELD, "8");
            tradeMessage.setString(SecurityType.FIELD, "CS");
            tradeMessage.setString(MaturityDate.FIELD, "20211231");
            // krisso 21:15 --> Already managed by Quickfix
            //tradeMessage.setString(SendingTime.FIELD, LocalDateTime.now().format(timestampFormatter));
            
            // Add trade entry
            //MarketDataIncrementalRefresh.NoMDEntries tradeEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            MarketDataSnapshotFullRefresh.NoMDEntries tradeEntry = new MarketDataSnapshotFullRefresh.NoMDEntries();
            tradeEntry.setChar(MDEntryType.FIELD, MDEntryType.TRADE);
            tradeEntry.setDouble(MDEntryPx.FIELD, lastTradePrice);
            tradeEntry.setDouble(MDEntrySize.FIELD, tradeVolume);
            tradeEntry.setString(MDEntryTime.FIELD, LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS")));
            tradeEntry.setString(QuoteEntryID.FIELD, "100000010");
            tradeMessage.addGroup(tradeEntry);
            
            // Add additional market data fields (VWAP, High, Low, etc.)
            addAdditionalMarketDataEntries(tradeMessage, lastTradePrice);
            
            Session.sendToTarget(tradeMessage, sessionId);
            
        } catch (Exception e) {
            log.error("Error creating trade message for {}", symbol, e);
        }
    }
    
    private void addAdditionalMarketDataEntries(MarketDataSnapshotFullRefresh message, double lastTradePrice) {
        try {
            // VWAP
            MarketDataIncrementalRefresh.NoMDEntries vwapEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            vwapEntry.setChar(MDEntryType.FIELD, '9'); // VWAP
            vwapEntry.setDouble(MDEntryPx.FIELD, lastTradePrice - 0.01);
            message.addGroup(vwapEntry);
            
            // Opening Price
            MarketDataIncrementalRefresh.NoMDEntries openEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            openEntry.setChar(MDEntryType.FIELD, '4'); // Opening Price
            openEntry.setDouble(MDEntryPx.FIELD, 18.0);
            message.addGroup(openEntry);
            
            // Previous Closing Price --> krisso e not supported
           /*    MarketDataIncrementalRefresh.NoMDEntries prevCloseEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            prevCloseEntry.setChar(MDEntryType.FIELD, 'e'); // Previous Closing Price
            prevCloseEntry.setDouble(MDEntryPx.FIELD, 18.0);
            message.addGroup(prevCloseEntry);*/
            
            // Trading Session High
            MarketDataIncrementalRefresh.NoMDEntries highEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            highEntry.setChar(MDEntryType.FIELD, '7'); // Trading Session High
            highEntry.setDouble(MDEntryPx.FIELD, lastTradePrice + 1.0);
            message.addGroup(highEntry);
            
            // Trading Session Low
            MarketDataIncrementalRefresh.NoMDEntries lowEntry = new MarketDataIncrementalRefresh.NoMDEntries();
            lowEntry.setChar(MDEntryType.FIELD, '8'); // Trading Session Low
            lowEntry.setDouble(MDEntryPx.FIELD, lastTradePrice - 1.0);
            message.addGroup(lowEntry);
            
        } catch (Exception e) {
            log.error("Error adding additional market data entries", e);
        }
    }
}