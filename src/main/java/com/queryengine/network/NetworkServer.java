package com.queryengine.network;

import com.queryengine.util.SimpleLogger;

import java.io.*;
import java.net.*;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.BiConsumer;

/**
 * TCP server for coordinator-worker communication.
 */
public class NetworkServer {
    
    private static final SimpleLogger logger = SimpleLogger.getLogger(NetworkServer.class);
    
    private final int port;
    private final BiConsumer<Message, String> messageHandler;
    private final Map<String, ClientConnection> clients;
    private final Map<String, String> workerToClient; // workerId -> clientId
    private final ExecutorService executor;
    
    private ServerSocket serverSocket;
    private volatile boolean running;
    
    public NetworkServer(int port, BiConsumer<Message, String> messageHandler) {
        this.port = port;
        this.messageHandler = messageHandler;
        this.clients = new ConcurrentHashMap<>();
        this.workerToClient = new ConcurrentHashMap<>();
        this.executor = Executors.newCachedThreadPool();
    }
    
    public void start() throws IOException {
        serverSocket = new ServerSocket(port);
        running = true;
        
        executor.submit(() -> {
            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    handleNewConnection(clientSocket);
                } catch (IOException e) {
                    if (running) {
                        logger.error("Error accepting connection", e);
                    }
                }
            }
        });
        
        logger.info("Network server started on port {}", port);
    }
    
    public void stop() {
        running = false;
        
        for (ClientConnection client : clients.values()) {
            client.close();
        }
        clients.clear();
        
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException e) {
            logger.error("Error closing server socket", e);
        }
        
        executor.shutdown();
    }
    
    private void handleNewConnection(Socket socket) {
        String clientId = socket.getInetAddress().getHostAddress() + ":" + socket.getPort();
        
        try {
            ClientConnection connection = new ClientConnection(socket, clientId);
            clients.put(clientId, connection);
            
            executor.submit(() -> {
                try {
                    while (running && connection.isConnected()) {
                        String line = connection.readLine();
                        if (line != null) {
                            Message message = Message.fromJson(line);
                            
                            messageHandler.accept(message, clientId);
                        }
                    }
                } catch (IOException e) {
                    logger.debug("Client {} disconnected", clientId);
                } finally {
                    clients.remove(clientId);
                    connection.close();
                }
            });
            
            logger.info("Client connected: {}", clientId);
            
        } catch (IOException e) {
            logger.error("Error handling new connection", e);
        }
    }
    
    public void sendMessage(String clientId, Message message) {
        ClientConnection client = clients.get(clientId);
        if (client != null) {
            try {
                client.writeLine(message.toJson());
            } catch (IOException e) {
                logger.error("Error sending message to {}", clientId, e);
            }
        }
    }
    
    public void sendToWorker(String workerId, Message message) {
        String clientId = workerToClient.get(workerId);
        if (clientId != null) {
            sendMessage(clientId, message);
        } else {
            logger.warn("No client found for worker {}", workerId);
        }
    }
    
    public void registerWorker(String workerId, String clientId) {
        workerToClient.put(workerId, clientId);
        logger.debug("Registered worker {} -> client {}", workerId, clientId);
    }
    
    public void broadcast(Message message) {
        for (String clientId : clients.keySet()) {
            sendMessage(clientId, message);
        }
    }
    
    private static class ClientConnection {
        private final Socket socket;
        private final String clientId;
        private final BufferedReader reader;
        private final PrintWriter writer;
        
        public ClientConnection(Socket socket, String clientId) throws IOException {
            this.socket = socket;
            this.clientId = clientId;
            this.reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            this.writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
        }
        
        public String readLine() throws IOException {
            return reader.readLine();
        }
        
        public void writeLine(String line) throws IOException {
            writer.println(line);
        }
        
        public boolean isConnected() {
            return socket.isConnected() && !socket.isClosed();
        }
        
        public void close() {
            try {
                socket.close();
            } catch (IOException e) {
                // Ignore
            }
        }
    }
}
