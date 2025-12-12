package com.yourcompany.cbs.server;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;

import org.jpos.iso.*;

import com.yourcompany.cbs.messages.packager.*;

public class SocketSenderThread extends Thread {
    private final Socket socket;
    private final OutputStream out;
    private final BlockingQueue<ISOMsg> queue;
    private final RdxSocketManager.ClientConnection connection;
    
    private static final int QUEUE_CAPACITY = 1000; // Max queued messages
    private static final int SEND_TIMEOUT_MS = 5000; // 5 seconds
    private volatile boolean running = true;
    
    public SocketSenderThread(Socket socket, RdxSocketManager.ClientConnection connection) 
            throws IOException {
        super("Sender-" + socket.getInetAddress());
        this.socket = socket;
        this.connection = connection;
        this.out = new BufferedOutputStream(socket.getOutputStream(), 8192); // 8KB buffer
        this.queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
        
        // Set daemon thread
        setDaemon(false);
    }
    
    /**
     * Send message with timeout
     * @return true if message was queued, false if queue is full or timeout
     */
    public boolean send(ISOMsg msg, long timeoutMs) {
        try {
            return queue.offer(msg, timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
    
    /**
     * Send message without waiting (non-blocking)
     * @return true if message was queued, false if queue is full
     */
    public boolean send(ISOMsg msg) {
        return queue.offer(msg);
    }
    
    @Override
    public void run() {
        System.out.println("[RDX] 🟢 Sender started for " + socket.getInetAddress());
        
        try {
            while (running && !socket.isClosed() && !Thread.currentThread().isInterrupted()) {
                try {
                    // Wait for message with timeout to allow checking running flag
                    ISOMsg msg = queue.poll(1, TimeUnit.SECONDS);
                    
                    if (msg != null) {
                        sendMessage(msg);
                        
                        // Update activity timestamp
                        RdxSocketManager.updateActivity(socket);
                    }
                    
                } catch (InterruptedException e) {
                    System.out.println("[RDX] ⚠️ Sender interrupted for " + socket.getInetAddress());
                    Thread.currentThread().interrupt();
                    break;
                    
                } catch (SocketException e) {
                    if ("Socket closed".equals(e.getMessage()) || 
                        "Broken pipe".equals(e.getMessage())) {
                        System.out.println("[RDX] ⚠️ Connection closed: " + socket.getInetAddress());
                    } else {
                        System.err.println("[RDX] ❌ Socket error: " + e.getMessage());
                    }
                    break;
                    
                } catch (IOException e) {
                    System.err.println("[RDX] ❌ Send error: " + e.getMessage());
                    break;
                    
                } catch (Exception e) {
                    System.err.println("[RDX] ❌ Sender error: " + e.getMessage());
                    e.printStackTrace();
                    break;
                }
            }
        } finally {
            cleanup();
        }
    }
    
    private void sendMessage(ISOMsg msg) throws IOException, ISOException {
        // Pack ISO message
        byte[] body = msg.pack();
        int len = body.length;
        System.err.println("[Sender] ⚠️ Message to response: " + Util.byteArr2String(body));
        // Validate size
        if (len > 10240) { // 10KB max
            System.err.println("[RDX] ⚠️ Message too large: " + len + " bytes");
            return;
        }
        
        // Create frame with 2-byte length prefix
        byte[] frame = new byte[len + 2];
        frame[0] = (byte) ((len >> 8) & 0xFF);
        frame[1] = (byte) (len & 0xFF);
        System.arraycopy(body, 0, frame, 2, len);
        
        // Send with timeout protection
        long startTime = System.currentTimeMillis();
        
        synchronized (out) {
            out.write(frame);
            out.flush();
        }
        
        long elapsed = System.currentTimeMillis() - startTime;
        
        System.out.println("[RDX] 📤 Sent ISO8583 MTI=" + msg.getMTI() + 
                         " (len=" + len + ", time=" + elapsed + "ms)");
        
        // Log if send was slow
        if (elapsed > 1000) {
            System.err.println("[RDX] ⚠️ Slow send detected: " + elapsed + "ms");
        }
    }
    
    public void shutdown() {
        running = false;
        interrupt();
    }
    
    public int getQueueSize() {
        return queue.size();
    }
    
    public boolean isQueueFull() {
        return queue.remainingCapacity() == 0;
    }
    
    private void cleanup() {
        try {
            // Flush remaining messages (with timeout)
            long deadline = System.currentTimeMillis() + 5000; // 5 second deadline
            
            while (!queue.isEmpty() && System.currentTimeMillis() < deadline) {
                try {
                    ISOMsg msg = queue.poll(100, TimeUnit.MILLISECONDS);
                    if (msg != null) {
                        sendMessage(msg);
                    }
                } catch (Exception e) {
                    System.err.println("[RDX] ⚠️ Error flushing queue: " + e.getMessage());
                    break;
                }
            }
            
            int remaining = queue.size();
            if (remaining > 0) {
                System.err.println("[RDX] ⚠️ Dropped " + remaining + " messages in queue");
            }
            
            // Close stream
            if (out != null) {
                try {
                    out.flush();
                    out.close();
                } catch (IOException ignored) {}
            }
            
            // Close socket
            if (socket != null && !socket.isClosed()) {
                try { socket.close(); } catch (IOException ignored) {}
            }
            
            System.out.println("[RDX] 🔴 Sender closed for " + socket.getInetAddress());
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Cleanup error: " + e.getMessage());
        }
    }
}