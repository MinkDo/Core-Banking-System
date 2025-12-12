package com.yourcompany.cbs.server;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class RdxSocketManager {
    private static ServerSocket serverSocket;
    private static final Map<Socket, ClientConnection> clients = new ConcurrentHashMap<>();
    private static ScheduledExecutorService heartbeatScheduler;
    private static ExecutorService acceptExecutor;
    
    // Configuration
    private static final int MAX_CONNECTIONS = 1000;
    private static final int SOCKET_TIMEOUT_MS = 30000; // 30 seconds
    private static final int HEARTBEAT_INTERVAL_MS = 15000; // 15 seconds
    private static final int ACCEPT_BACKLOG = 100;
    
    private static final AtomicInteger activeConnections = new AtomicInteger(0);
    private static volatile boolean running = false;
    
    public static boolean startServer(String address) {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                System.out.println("[RDX] ⚠️ Server already running");
                return false;
            }
            
            String[] parts = address.split(":");
            String host = parts[0];
            int port = Integer.parseInt(parts[1]);
            
            // Create server socket with optimizations
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.setPerformancePreferences(0, 1, 2); // latency > bandwidth > connection time
            serverSocket.bind(new InetSocketAddress(host, port), ACCEPT_BACKLOG);
            
            running = true;
            
            // Start heartbeat checker
            startHeartbeatChecker();
            
            // Accept connections in separate thread
            acceptExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "RDX-Acceptor");
                t.setDaemon(false);
                return t;
            });
            
            acceptExecutor.submit(() -> acceptLoop());
            
            System.out.println("[RDX] 🚀 Server started on " + host + ":" + port);
            System.out.println("[RDX] ⚙️ Max connections: " + MAX_CONNECTIONS);
            System.out.println("[RDX] ⏱️ Socket timeout: " + SOCKET_TIMEOUT_MS + "ms");
            
            return true;
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Failed to start server: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    private static void acceptLoop() {
        try {
            while (running && !serverSocket.isClosed()) {
                try {
                    Socket client = serverSocket.accept();
                    
                    // Check connection limit
                    if (activeConnections.get() >= MAX_CONNECTIONS) {
                        System.err.println("[RDX] ⚠️ Connection limit reached, rejecting: " + 
                                         client.getInetAddress());
                        sendRejectionMessage(client);
                        client.close();
                        continue;
                    }
                    
                    // Configure socket
                    configureSocket(client);
                    
                    // Create connection wrapper
                    ClientConnection connection = new ClientConnection(client);
                    clients.put(client, connection);
                    activeConnections.incrementAndGet();
                    
                    System.out.println("[RDX] 🟢 Client connected: " + client.getInetAddress() + 
                                     " (Total: " + activeConnections.get() + ")");
                    
                    // Start client threads
                    try {
                        SocketSenderThread sender = new SocketSenderThread(client, connection);
                        connection.setSender(sender);
                        
                        SocketReceiverThread receiver = new SocketReceiverThread(client, sender, connection);
                        connection.setReceiver(receiver);
                        
                        receiver.start();
                        sender.start();
                        
                    } catch (Exception e) {
                        System.err.println("[RDX] ❌ Error starting client threads: " + e.getMessage());
                        removeClient(client);
                        client.close();
                    }
                    
                } catch (SocketTimeoutException e) {
                    // Accept timeout, continue
                } catch (IOException e) {
                    if (running) {
                        System.err.println("[RDX] ❌ Accept error: " + e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Accept loop fatal error: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private static void configureSocket(Socket socket) throws SocketException {
        socket.setTcpNoDelay(true);           // Disable Nagle's algorithm
        socket.setKeepAlive(true);            // Enable TCP keepalive
        socket.setSoTimeout(SOCKET_TIMEOUT_MS); // Read timeout
        socket.setSendBufferSize(65536);      // 64KB send buffer
        socket.setReceiveBufferSize(65536);   // 64KB receive buffer
        socket.setPerformancePreferences(0, 1, 2); // Prioritize latency
    }
    
    private static void sendRejectionMessage(Socket socket) {
        try {
            OutputStream out = socket.getOutputStream();
            // Send ISO8583 0810 with response code 91 (system malfunction)
            byte[] rejection = new byte[]{0x00, 0x04, '0', '8', '1', '0'};
            out.write(rejection);
            out.flush();
        } catch (IOException ignored) {
        }
    }
    
    private static void startHeartbeatChecker() {
        heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "RDX-Heartbeat");
            t.setDaemon(true);
            return t;
        });
        
        heartbeatScheduler.scheduleAtFixedRate(() -> {
            try {
                checkHeartbeats();
            } catch (Exception e) {
                System.err.println("[RDX] ❌ Heartbeat checker error: " + e.getMessage());
            }
        }, HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }
    
    private static void checkHeartbeats() {
        long now = System.currentTimeMillis();
        List<Socket> toRemove = new ArrayList<>();
        
        for (Map.Entry<Socket, ClientConnection> entry : clients.entrySet()) {
            ClientConnection conn = entry.getValue();
            long idleTime = now - conn.getLastActivity();
            
            if (idleTime > SOCKET_TIMEOUT_MS) {
                System.out.println("[RDX] ⏱️ Connection timeout: " + 
                                 entry.getKey().getInetAddress() + 
                                 " (idle: " + idleTime + "ms)");
                toRemove.add(entry.getKey());
            }
        }
        
        for (Socket socket : toRemove) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            removeClient(socket);
        }
        
        if (!toRemove.isEmpty()) {
            System.out.println("[RDX] 🧹 Cleaned up " + toRemove.size() + " idle connections");
        }
    }
    
    public static void stopServer() {
        try {
            running = false;
            
            // Stop heartbeat checker
            if (heartbeatScheduler != null) {
                heartbeatScheduler.shutdown();
                try {
                    if (!heartbeatScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                        heartbeatScheduler.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    heartbeatScheduler.shutdownNow();
                }
            }
            
            // Stop accept executor
            if (acceptExecutor != null) {
                acceptExecutor.shutdown();
                try {
                    if (!acceptExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                        acceptExecutor.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    acceptExecutor.shutdownNow();
                }
            }
            
            // Close all client connections
            for (Socket socket : new ArrayList<>(clients.keySet())) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
            clients.clear();
            activeConnections.set(0);
            
            // Close server socket
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            
            System.out.println("[RDX] 🔴 Server stopped");
            
        } catch (IOException e) {
            System.err.println("[RDX] ❌ Error stopping server: " + e.getMessage());
        }
    }
    
    public static boolean isRunning() {
        return running && serverSocket != null && !serverSocket.isClosed();
    }
    
    public static SocketSenderThread getSender(Socket socket) {
        ClientConnection conn = clients.get(socket);
        return conn != null ? conn.getSender() : null;
    }
    
    public static void removeClient(Socket socket) {
        ClientConnection conn = clients.remove(socket);
        if (conn != null) {
            activeConnections.decrementAndGet();
            System.out.println("[RDX] 🔴 Client removed: " + 
                             socket.getInetAddress() + 
                             " (Remaining: " + activeConnections.get() + ")");
        }
    }
    
    public static void updateActivity(Socket socket) {
        ClientConnection conn = clients.get(socket);
        if (conn != null) {
            conn.updateLastActivity();
        }
    }
    
    public static int getActiveConnections() {
        return activeConnections.get();
    }
    
    // Connection wrapper to track metadata
     static class ClientConnection {
        private final Socket socket;
        private SocketSenderThread sender;
        private SocketReceiverThread receiver;
        private volatile long lastActivity;
        
        public ClientConnection(Socket socket) {
            this.socket = socket;
            this.lastActivity = System.currentTimeMillis();
        }
        
        public Socket getSocket() { return socket; }
        public SocketSenderThread getSender() { return sender; }
        public SocketReceiverThread getReceiver() { return receiver; }
        public long getLastActivity() { return lastActivity; }
        
        public void setSender(SocketSenderThread sender) { this.sender = sender; }
        public void setReceiver(SocketReceiverThread receiver) { this.receiver = receiver; }
        public void updateLastActivity() { this.lastActivity = System.currentTimeMillis(); }
    }
}