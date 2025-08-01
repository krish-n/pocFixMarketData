package com.fixpoc.server;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import quickfix.*;
// Import the correct FIX 5.0 SP2 MessageFactory
//import quickfix.fix50.MessageFactory; // <--- CHANGE THIS IMPORT
import quickfix.fixt11.MessageFactory;

@Service
@Slf4j
public class FixServerService {
    
    @Autowired
    private FixServerAppHandler fixServerAppHandler;
    
    private SocketAcceptor acceptor;
    
    public void start() throws ConfigError, RuntimeError {
        try {
            SessionSettings settings = new SessionSettings("server.cfg");
            MessageStoreFactory storeFactory = new FileStoreFactory(settings);
            LogFactory logFactory = new FileLogFactory(settings);
            //MessageFactory messageFactory = new DefaultMessageFactory();
            // CORRECT: Use the MessageFactory from quickfix.fix50 package
            MessageFactory messageFactory = new MessageFactory(); // <--- This line remains the same, but the import is key

               
            acceptor = new SocketAcceptor(fixServerAppHandler, storeFactory, settings, logFactory, messageFactory);
            acceptor.start();
            
            log.info("FIX Server acceptor started");
        } catch (Exception e) {
            log.error("Error starting FIX Server", e);
            throw new RuntimeException("Failed to start FIX Server", e);
        }
    }
    
    public void stop() {
        if (acceptor != null) {
            acceptor.stop();
            log.info("FIX Server acceptor stopped");
        }
    }
}