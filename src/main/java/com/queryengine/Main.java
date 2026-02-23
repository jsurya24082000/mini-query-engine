package com.queryengine;

import com.queryengine.coordinator.Coordinator;
import com.queryengine.worker.Worker;

import com.queryengine.util.SimpleLogger;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Main entry point for the Mini Distributed Query Engine.
 * 
 * Usage:
 *   java -jar mini-query-engine.jar coordinator <port>
 *   java -jar mini-query-engine.jar worker <host> <port> <coordinator-host> <coordinator-port>
 *   java -jar mini-query-engine.jar demo
 */
public class Main {
    
    private static final SimpleLogger logger = SimpleLogger.getLogger(Main.class);
    
    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            return;
        }
        
        String mode = args[0].toLowerCase();
        
        try {
            switch (mode) {
                case "coordinator" -> runCoordinator(args);
                case "worker" -> runWorker(args);
                case "demo" -> runDemo();
                default -> printUsage();
            }
        } catch (Exception e) {
            logger.error("Error running {}", mode, e);
            System.exit(1);
        }
    }
    
    private static void runCoordinator(String[] args) throws Exception {
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
        
        Coordinator coordinator = new Coordinator(port);
        coordinator.start();
        
        logger.info("Coordinator running on port {}. Press Ctrl+C to stop.", port);
        
        // Keep running until interrupted
        Runtime.getRuntime().addShutdownHook(new Thread(coordinator::stop));
        
        Thread.currentThread().join();
    }
    
    private static void runWorker(String[] args) throws Exception {
        if (args.length < 5) {
            System.out.println("Usage: worker <host> <port> <coordinator-host> <coordinator-port>");
            return;
        }
        
        String host = args[1];
        int port = Integer.parseInt(args[2]);
        String coordinatorHost = args[3];
        int coordinatorPort = Integer.parseInt(args[4]);
        
        Worker worker = new Worker(host, port, coordinatorHost, coordinatorPort);
        worker.start();
        
        logger.info("Worker running. Press Ctrl+C to stop.");
        
        Runtime.getRuntime().addShutdownHook(new Thread(worker::stop));
        
        Thread.currentThread().join();
    }
    
    private static void runDemo() throws Exception {
        logger.info("Starting Mini Distributed Query Engine Demo");
        logger.info("============================================");
        
        // Start coordinator
        Coordinator coordinator = new Coordinator(8080);
        coordinator.start();
        Thread.sleep(1000);
        
        // Start workers
        Worker worker1 = new Worker("localhost", 9001, "localhost", 8080);
        Worker worker2 = new Worker("localhost", 9002, "localhost", 8080);
        Worker worker3 = new Worker("localhost", 9003, "localhost", 8080);
        
        worker1.start();
        worker2.start();
        worker3.start();
        
        Thread.sleep(2000);
        
        logger.info("Active workers: {}", coordinator.getActiveWorkerCount());
        
        // Execute sample query
        String sql = "SELECT city, COUNT(*) AS count, SUM(amount) AS total FROM orders WHERE amount > 100 GROUP BY city";
        String dataPath = "data/orders";
        
        logger.info("Executing query: {}", sql);
        
        CompletableFuture<List<String>> resultFuture = coordinator.executeQuery(sql, dataPath);
        
        try {
            List<String> results = resultFuture.get();
            logger.info("Query results:");
            for (String result : results) {
                logger.info("  {}", result);
            }
        } catch (Exception e) {
            logger.error("Query failed", e);
        }
        
        // Cleanup
        Thread.sleep(1000);
        worker1.stop();
        worker2.stop();
        worker3.stop();
        coordinator.stop();
        
        logger.info("Demo completed");
    }
    
    private static void printUsage() {
        System.out.println("Mini Distributed Query Engine");
        System.out.println("==============================");
        System.out.println();
        System.out.println("Usage:");
        System.out.println("  coordinator <port>                                    - Start coordinator");
        System.out.println("  worker <host> <port> <coordinator-host> <coord-port>  - Start worker");
        System.out.println("  demo                                                  - Run demo");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java -jar mini-query-engine.jar coordinator 8080");
        System.out.println("  java -jar mini-query-engine.jar worker localhost 9001 localhost 8080");
        System.out.println("  java -jar mini-query-engine.jar demo");
    }
}
