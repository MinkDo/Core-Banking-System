package com.yourcompany.cbs.server;

import java.io.*;
import java.net.*;
import java.nio.charset.*;

import org.jpos.iso.*;

import com.yourcompany.cbs.messages.packager.*;
import com.yourcompany.cbs.messages.packager.ISOUtil;

public class SocketReceiverThread extends Thread {
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final SocketSenderThread sender;
    private final RdxSocketManager.ClientConnection connection;
    
    private static final int MAX_MESSAGE_SIZE = 10240; // 10KB max message
    private static final int READ_TIMEOUT_MS = 30000; // 30 seconds
    
    public SocketReceiverThread(Socket socket, SocketSenderThread sender, 
                                RdxSocketManager.ClientConnection connection) throws IOException {
        super("Receiver-" + socket.getInetAddress());
        this.socket = socket;
        this.sender = sender;
        this.connection = connection;
        this.in = new BufferedInputStream(socket.getInputStream(), 8192);
        this.out = new BufferedOutputStream(socket.getOutputStream(), 8192);
        
        setDaemon(false);
    }
    
    @Override
    public void run() {
        System.out.println("[RDX] 🟢 Receiver started for " + socket.getInetAddress());
        
        try {
            while (!socket.isClosed() && !Thread.currentThread().isInterrupted()) {
                try {
                    processMessage();
                    RdxSocketManager.updateActivity(socket);
                    
                } catch (SocketTimeoutException e) {
                    System.out.println("[RDX] ⏱️ Read timeout for " + socket.getInetAddress());
                    
                } catch (SocketException e) {
                    if ("Socket closed".equals(e.getMessage()) || 
                        "Connection reset".equals(e.getMessage())) {
                        System.out.println("[RDX] ⚠️ Connection closed by peer: " + socket.getInetAddress());
                    } else {
                        System.err.println("[RDX] ❌ Socket error: " + e.getMessage());
                    }
                    break;
                    
                } catch (EOFException e) {
                    System.out.println("[RDX] ⚠️ Client disconnected: " + socket.getInetAddress());
                    break;
                    
                } catch (Exception e) {
                    System.err.println("[RDX] ❌ Receiver error: " + e.getMessage());
                    e.printStackTrace();
                    break;
                }
            }
        } finally {
            cleanup();
        }
    }
    
    private void processMessage() throws IOException {
        // Read 2-byte length header
        byte[] lenBytes = readFully(in, 2);
        if (lenBytes == null) {
            throw new EOFException("Connection closed while reading length");
        }
        
        int len = ((lenBytes[0] & 0xFF) << 8) | (lenBytes[1] & 0xFF);
        
        if (len <= 0 || len > MAX_MESSAGE_SIZE) {
            System.err.println("[RDX] ❌ Invalid message length: " + len);
            sendNack("Invalid message length");
            return;
        }
        
        // Read message body
        byte[] data = readFully(in, len);
        if (data == null) {
            throw new EOFException("Connection closed while reading data");
        }
        
        System.out.println("[RDX] 🔍 Received (" + len + " bytes) HEX: " + 
                         ISOUtil.hexString(data));
        
        // Parse and process ISO8583 message
        try {
            ISOMsg isoMsg = new ISOMsg();
            isoMsg.setPackager(new CustomPackager());
            isoMsg.unpack(data);
            
            String mti = isoMsg.getMTI();
            System.out.println("[RDX] ✅ Parsed ISO8583 MTI: " + mti);
            
            logKeyFields(isoMsg);
            
            // ============ KIỂM TRA ADVICE MESSAGE ============
            // Advice messages (x2x0 + F39) không cần response
            if (isAdviceMessage(isoMsg)) {
                System.out.println("[RDX] 📝 Advice message detected - no response needed");
                
                // Vẫn xử lý để update state (ví dụ: mark reversed)
                try {
                    MessageProcessor.process(isoMsg);
                } catch (Exception e) {
                    System.err.println("[RDX] ⚠️ Error processing advice: " + e.getMessage());
                }
                
                // KHÔNG GỬI RESPONSE
                System.out.println("[RDX] ✅ Advice processed, no response sent");
                return;
            }
            
            // Process message (with timeout)
            ISOMsg response = processWithTimeout(isoMsg);
            
            if (response != null) {
                System.out.println("[RDX] 📤 Sending response MTI=" + response.getMTI());
                
                if (sender != null && sender.isAlive()) {
                    boolean sent = sender.send(response, 5000);
                    if (!sent) {
                        System.err.println("[RDX] ⚠️ Failed to send response (queue full or timeout)");
                    }
                } else {
                    System.err.println("[RDX] ⚠️ Sender is null or dead, cannot send response");
                }
            } else {
                System.err.println("[RDX] ⚠️ No response generated from MessageProcessor");
            }
            
        } catch (ISOException e) {
            System.err.println("[RDX] ❌ ISO unpack error: " + e.getMessage());
            sendNack("ISO unpack error: " + e.getMessage());
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Message processing error: " + e.getMessage());
            e.printStackTrace();
            sendNack("Processing error");
        }
    }
    
    /**
     * Kiểm tra xem có phải advice message không
     * Advice messages: MTI có digit thứ 3 = 2 (x2x0) VÀ có field 39
     * Examples:
     * - 0120: Authorization advice
     * - 0220: Financial advice  
     * - 0420: Reversal advice
     */
    private boolean isAdviceMessage(ISOMsg msg) {
        try {
            String mti = msg.getMTI();
            
            // Kiểm tra MTI có digit thứ 3 = 2 (advice)
            if (mti.length() >= 3 && mti.charAt(2) == '2') {
                // Kiểm tra có field 39 (response code)
                if (msg.hasField(39)) {
                    String responseCode = msg.getString(39);
                    System.out.println("[RDX] 📝 Advice detected: MTI=" + mti + 
                                     " F39=" + responseCode);
                    return true;
                }
            }
            
            return false;
            
        } catch (Exception e) {
            System.err.println("[RDX] ⚠️ Error checking advice: " + e.getMessage());
            return false;
        }
    }
    
    private ISOMsg processWithTimeout(ISOMsg request) {
        try {
            return MessageProcessor.process(request);
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Processing exception: " + e.getMessage());
            return createErrorResponse(request, "96");
        }
    }
    
    private ISOMsg createErrorResponse(ISOMsg request, String responseCode) {
        try {
            ISOMsg response = new ISOMsg();
            response.setPackager(new CustomPackager());
            
            String requestMti = request.getMTI();
            String responseMti = requestMti.substring(0, 2) + "1" + requestMti.substring(3);
            response.setMTI(responseMti);
            
            if (request.hasField(11)) response.set(11, request.getString(11));
            if (request.hasField(7)) response.set(7, request.getString(7));
            if (request.hasField(41)) response.set(41, request.getString(41));
            
            response.set(39, responseCode);
            
            return response;
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Error creating error response: " + e.getMessage());
            return null;
        }
    }
    
    private void logKeyFields(ISOMsg msg) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("  MTI: ").append(msg.getMTI());
            
            for (int field = 2; field <= 128; field++) {
                if (msg.hasField(field)) {
                    sb.append("\n  F").append(field).append(": ");
                    
                    // Mask PAN (field 2)
                    if (field == 2) {
                        String pan = msg.getString(field);
                        if (pan.length() > 10) {
                            sb.append(pan.substring(0, 6))
                              .append("******")
                              .append(pan.substring(pan.length() - 4));
                        } else {
                            sb.append(pan);
                        }
                    } else {
                        sb.append(msg.getString(field));
                    }
                }
            }
            
            System.out.println(sb.toString());
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Error logging fields: " + e.getMessage());
        }
    }
    
    private void sendNack(String reason) {
        try {
            byte[] nack = ("NACK: " + reason).getBytes(StandardCharsets.US_ASCII);
            out.write(nack);
            out.flush();
        } catch (IOException e) {
            System.err.println("[RDX] ❌ Failed to send NACK: " + e.getMessage());
        }
    }
    
    private byte[] readFully(InputStream in, int length) throws IOException {
        byte[] data = new byte[length];
        int totalRead = 0;
        
        while (totalRead < length) {
            int read = in.read(data, totalRead, length - totalRead);
            
            if (read == -1) {
                if (totalRead == 0) {
                    return null;
                }
                throw new EOFException("Unexpected end of stream (read " + 
                                     totalRead + "/" + length + " bytes)");
            }
            
            totalRead += read;
        }
        
        return data;
    }
    
    private void cleanup() {
        try {
            if (in != null) {
                try { in.close(); } catch (IOException ignored) {}
            }
            if (out != null) {
                try { 
                    out.flush();
                    out.close(); 
                } catch (IOException ignored) {}
            }
            
            if (socket != null && !socket.isClosed()) {
                try { socket.close(); } catch (IOException ignored) {}
            }
            
            RdxSocketManager.removeClient(socket);
            
            System.out.println("[RDX] 🔴 Receiver closed for " + socket.getInetAddress());
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Cleanup error: " + e.getMessage());
        }
    }
    
    public void shutdown() {
        interrupt();
    }
}