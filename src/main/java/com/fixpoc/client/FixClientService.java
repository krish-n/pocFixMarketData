package com.fixpoc.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import quickfix.*;

import quickfix.fixt11.MessageFactory; // <--- CHANGE THIS IMPORT

@Service
@Slf4j
public class FixClientService {
    
    @Autowired
    private FixClientAppHandler fixClientAppHandler;
    
    private SocketInitiator initiator;
    
    public void start() throws ConfigError, RuntimeError {
        try {
            SessionSettings settings = new SessionSettings("client.cfg");
            MessageStoreFactory storeFactory = new FileStoreFactory(settings);
            LogFactory logFactory = new FileLogFactory(settings);
            //MessageFactory messageFactory = new DefaultMessageFactory();
              //MessageFactory messageFactory = new DefaultMessageFactory();
            // CORRECT: Use the MessageFactory from quickfix.fix50 package
            MessageFactory messageFactory = new MessageFactory(); // <--- This line remains the same, but the import is key

            
            initiator = new SocketInitiator(fixClientAppHandler, storeFactory, settings, logFactory, messageFactory);
            initiator.start();
            
            log.info("FIX Client initiator started");
        } catch (Exception e) {
            log.error("Error starting FIX Client", e);
            throw new RuntimeException("Failed to start FIX Client", e);
        }
    }
    
    public void stop() {
        if (initiator != null) {
            initiator.stop();
            log.info("FIX Client initiator stopped");
        }
    }
}