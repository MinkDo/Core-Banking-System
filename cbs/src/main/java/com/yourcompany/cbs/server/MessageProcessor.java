package com.yourcompany.cbs.server;

import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;

import org.jpos.iso.*;

import com.yourcompany.cbs.messages.packager.*;

/**
 * Message processor với xử lý transaction tối ưu và timeout protection
 */
public class MessageProcessor {

    // Danh sách field được giữ lại trong response
    private static final Set<Integer> ALLOWED_RESPONSE_FIELDS = new HashSet<>(
        Arrays.asList(2, 3, 4, 6, 7, 11, 12, 13, 37, 39, 41, 49, 51, 102, 103, 110, 127)
    );
    
    // Formatter cho Field 7: MMddHHmmss
    private static final DateTimeFormatter F7_FORMATTER = 
        DateTimeFormatter.ofPattern("MMddHHmmss");
    
    // Executor cho async processing
    private static final ExecutorService processingExecutor = 
        Executors.newFixedThreadPool(
            Math.max(4, Runtime.getRuntime().availableProcessors()),
            r -> {
                Thread t = new Thread(r);
                t.setName("TxProcessor-" + t.getId());
                t.setDaemon(false);
                return t;
            }
        );
    
    // Timeout configuration
    private static final long PROCESSING_TIMEOUT_MS = 25000; // 25s (before core timeout 30s)
    private static final long DB_CALL_TIMEOUT_MS = 20000; // 20s for DB calls
    
    /**
     * Xử lý ISO8583 message và trả về response (với timeout protection)
     */
    public static ISOMsg process(ISOMsg request) throws ISOException {
        long startTime = System.currentTimeMillis();
        String mti = request.getMTI();
        String rrn = getFieldSafe(request, 37);
        
        System.out.println("[RDX] ⏱️ START Processing MTI=" + mti + " RRN=" + rrn);
        
        try {
            // Submit processing task với timeout
            Future<ISOMsg> future = processingExecutor.submit(() -> 
                processInternal(request, startTime)
            );
            
            // Wait với timeout
            ISOMsg response = future.get(PROCESSING_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            
            long duration = System.currentTimeMillis() - startTime;
            System.out.println("[RDX] ✅ END Processing MTI=" + mti + 
                             " Duration=" + duration + "ms" +
                             " RC=" + (response.hasField(39) ? response.getString(39) : "N/A"));
            
            return response;
            
        } catch (TimeoutException e) {
            long duration = System.currentTimeMillis() - startTime;
            System.err.println("[RDX] ⏱️ TIMEOUT after " + duration + "ms for MTI=" + mti);
            
            // Return timeout response
            return createTimeoutResponse(request);
            
        } catch (ExecutionException e) {
            System.err.println("[RDX] ❌ Execution error: " + e.getCause().getMessage());
            return createErrorResponse(request, "00096"); // System error
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Unexpected error: " + e.getMessage());
            e.printStackTrace();
            return createErrorResponse(request, "00096");
        }
    }
    
    /**
     * Internal processing logic (chạy trong thread pool)
     */
    private static ISOMsg processInternal(ISOMsg request, long startTime) throws ISOException {
        String mti = request.getMTI();
        
        // Clone và prepare response
        long cloneStart = System.currentTimeMillis();
        ISOMsg response = (ISOMsg) request.clone();
        System.out.println("[RDX] ⏱️ Clone: " + (System.currentTimeMillis() - cloneStart) + "ms");
        
        // Giữ lại field cần thiết
        long retainStart = System.currentTimeMillis();
        retainAllowedFields(response);
        System.out.println("[RDX] ⏱️ Retain fields: " + (System.currentTimeMillis() - retainStart) + "ms");
        
        // Cập nhật Field 7 với thời gian hiện tại
        updateTransmissionDateTime(response);
        
        try {
            switch (mti) {
                case "0800": // Network Management
                    processNetworkManagement(response);
                    break;
                    
                case "0200": // Financial Transaction (Posting)
                case "0220": // Financial Transaction Advice
                    processFinancialTransaction(request, response, mti, startTime);
                    break;
                    
                case "0100": // Authorization (Hold)
                case "0120": // Authorization Advice
                    processAuthorization(request, response, mti, startTime);
                    break;
                    
                case "0400": // Reversal
                case "0420": // Reversal Advice
                    processReversal(request, response, mti, startTime);
                    break;
                    
                default:
                    processUnsupportedMTI(response, mti);
                    break;
            }
            
        } catch (TimeoutException e) {
            System.err.println("[RDX] ⏱️ Transaction timeout: " + e.getMessage());
            response.setMTI(getResponseMTI(mti));
            response.set(39, "00068"); // Transaction timeout
            
        } catch (Exception e) {
            handleProcessingError(response, mti, e);
        }
        
        return response;
    }
    
    // ============ MESSAGE TYPE HANDLERS ============
    
    /**
     * Xử lý Network Management (0800)
     */
    private static void processNetworkManagement(ISOMsg response) throws ISOException {
        response.setMTI("0810");
        response.set(39, "00001"); // Success
        response.set(70, "001"); // Network management code
        System.out.println("[RDX] ⚙️ Network Management: 0800 → 0810");
    }
    
    /**
     * Xử lý Financial Transaction (0200/0220) - Posting
     */
    private static void processFinancialTransaction(
            ISOMsg request, ISOMsg response, String mti, long startTime
    ) throws Exception {
        
        // Kiểm tra timeout trước khi xử lý
        checkTimeout(startTime, "Financial pre-check");
        
        // Kiểm tra nếu đã có response code → transaction đã xử lý
        if (request.hasField(39)) {
            System.out.println("[RDX] ⚠️ Transaction already processed (has field 39)");
            return;
        }
        
        // Kiểm tra nếu transaction đã bị reverse (late response case)
        if (isTransactionReversed(request)) {
            System.err.println("[RDX] 🚫 Late response detected - transaction already reversed");
            response.setMTI(getRejectMTI(mti)); // 9210
            response.set(39, "00094"); // Duplicate transaction
            return;
        }
        
        System.out.println("[RDX] 💳 Processing financial transaction (Posting)...");
        
        // Extract thông tin từ request
        long extractStart = System.currentTimeMillis();
        TransactionData txData = extractTransactionData(request);
        System.out.println("[RDX] ⏱️ Extract: " + (System.currentTimeMillis() - extractStart) + "ms");
        
        // Validate
        long validateStart = System.currentTimeMillis();
        validateTransactionData(txData);
        System.out.println("[RDX] ⏱️ Validate: " + (System.currentTimeMillis() - validateStart) + "ms");
        
        // Kiểm tra timeout trước DB call
        checkTimeout(startTime, "Financial pre-DB");
        
        // Call procedure với timeout protection
        long procStart = System.currentTimeMillis();
        String result = callTransactionWithTimeout(
            200, txData, request, startTime
        );
        long procDuration = System.currentTimeMillis() - procStart;
        
        System.out.println("[RDX] ⏱️ DB Procedure: " + procDuration + "ms");
        
        if (procDuration > 15000) {
            System.err.println("[RDX] ⚠️ WARNING: DB call took " + procDuration + "ms (>15s)");
        }
        
        // Set response
        response.setMTI(getResponseMTI(mti));
        response.set(39, result);
        
        System.out.println("[RDX] ✅ Financial transaction completed: " + result);
    }
    
    /**
     * Xử lý Authorization (0100/0120) - Hold
     */
    private static void processAuthorization(
            ISOMsg request, ISOMsg response, String mti, long startTime
    ) throws Exception {
        
        checkTimeout(startTime, "Auth pre-check");
        
        if (request.hasField(39)) {
            System.out.println("[RDX] ⚠️ Authorization already processed");
            return;
        }
        
        // Kiểm tra nếu transaction đã bị reverse (late response case)
        if (isTransactionReversed(request)) {
            System.err.println("[RDX] 🚫 Late response detected - authorization already reversed");
            response.setMTI(getRejectMTI(mti)); // 9110
            response.set(39, "00094"); // Duplicate transaction
            return;
        }
        
        System.out.println("[RDX] 🔒 Processing authorization (Hold)...");
        
        TransactionData txData = extractTransactionData(request);
        validateTransactionData(txData);
        
        checkTimeout(startTime, "Auth pre-DB");
        
        String result = callTransactionWithTimeout(
            100, txData, request, startTime
        );
        
        response.setMTI(getResponseMTI(mti));
        response.set(39, result);
        
        System.out.println("[RDX] ✅ Authorization completed: " + result);
    }
    
    /**
     * Xử lý Reversal (0400/0420)
     */
    private static void processReversal(
            ISOMsg request, ISOMsg response, String mti, long startTime
    ) throws Exception {
        
        checkTimeout(startTime, "Reversal pre-check");
        
        System.out.println("[RDX] ↩️ Processing reversal...");
        
        // Kiểm tra nếu có F39 → đây là reversal advice (đã xử lý rồi)
        if (request.hasField(39)) {
            System.out.println("[RDX] ⚠️ Reversal advice with F39 detected - no response needed");
            
            // Đánh dấu transaction đã bị reverse (để phát hiện late response)
            markTransactionAsReversed(request);
            
            // Không gửi response (hoặc gửi simple ACK nếu cần)
            response.setMTI(getResponseMTI(mti)); // 0410 hoặc 0430
            response.set(39, "00000"); // Acknowledged
            
            System.out.println("[RDX] ✅ Reversal advice acknowledged (no processing)");
            return;
        }
        
        TransactionData txData = extractTransactionData(request);
        
        if (txData.tranId == 0) {
            throw new ISOException("Reversal requires original transaction ID");
        }
        
        // Đánh dấu transaction đã bị reverse (để phát hiện late response)
        markTransactionAsReversed(request);
        
        checkTimeout(startTime, "Reversal pre-DB");
        
        String result = callTransactionWithTimeout(
            400, txData, request, startTime
        );
        
        response.setMTI(getResponseMTI(mti));
        response.set(39, result);
        
        System.out.println("[RDX] ✅ Reversal completed: " + result);
    }
    
    /**
     * Call transaction processor với timeout protection
     */
    private static String callTransactionWithTimeout(
            int mti, TransactionData txData, ISOMsg request, long startTime
    ) throws Exception {
        
        long remaining = PROCESSING_TIMEOUT_MS - (System.currentTimeMillis() - startTime);
        long timeout = Math.min(remaining, DB_CALL_TIMEOUT_MS);
        
        if (timeout <= 0) {
            throw new TimeoutException("No time remaining for DB call");
        }
        
        System.out.println("[RDX] ⏱️ DB call timeout: " + timeout + "ms");
        
        Future<String> future = processingExecutor.submit(() -> 
            TransactionProcessor.processTransaction(
                mti,
                txData.tranId,
                txData.procCode,
                txData.acctFrom,
                txData.acctTo,
                txData.amount,
                txData.currency,
                packMessage(request),
                null
            )
        );
        
        try {
            return future.get(timeout, TimeUnit.MILLISECONDS);
            
        } catch (TimeoutException e) {
            future.cancel(true);
            System.err.println("[RDX] ⏱️ DB call timeout after " + timeout + "ms");
            throw new TimeoutException("Database call timeout");
        }
    }
    
    /**
     * Kiểm tra timeout
     */
    private static void checkTimeout(long startTime, String checkpoint) throws TimeoutException {
        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed > PROCESSING_TIMEOUT_MS) {
            throw new TimeoutException("Timeout at " + checkpoint + " after " + elapsed + "ms");
        }
    }
    
    /**
     * Xử lý MTI không được hỗ trợ
     */
    private static void processUnsupportedMTI(ISOMsg response, String mti) 
            throws ISOException {
        response.setMTI(getResponseMTI(mti));
        response.set(39, "00082"); // Transaction not supported
        System.out.println("[RDX] ⚠️ Unsupported MTI: " + mti);
    }
    
    /**
     * Xử lý lỗi
     */
    private static void handleProcessingError(
            ISOMsg response, String mti, Exception e
    ) throws ISOException {
        System.err.println("[RDX] ❌ Processing error: " + e.getMessage());
        e.printStackTrace();
        
        response.setMTI(getResponseMTI(mti));
        response.set(39, "00096"); // System error
    }
    
    // ============ HELPER METHODS ============
    
    /**
     * Tạo timeout response
     */
    private static ISOMsg createTimeoutResponse(ISOMsg request) {
        try {
            ISOMsg response = (ISOMsg) request.clone();
            retainAllowedFields(response);
            updateTransmissionDateTime(response);
            
            String mti = request.getMTI();
            response.setMTI(getResponseMTI(mti));
            response.set(39, "00068"); // Transaction timeout
            
            return response;
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Error creating timeout response: " + e.getMessage());
            return createMinimalResponse(request, "00068");
        }
    }
    
    /**
     * Tạo error response
     */
    private static ISOMsg createErrorResponse(ISOMsg request, String responseCode) {
        try {
            ISOMsg response = (ISOMsg) request.clone();
            retainAllowedFields(response);
            updateTransmissionDateTime(response);
            
            String mti = request.getMTI();
            response.setMTI(getResponseMTI(mti));
            response.set(39, responseCode);
            
            return response;
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Error creating error response: " + e.getMessage());
            return createMinimalResponse(request, responseCode);
        }
    }
    
    /**
     * Tạo minimal response (fallback)
     */
    private static ISOMsg createMinimalResponse(ISOMsg request, String responseCode) {
        try {
            ISOMsg response = new ISOMsg();
            response.setPackager(new CustomPackager());
            
            String mti = request.getMTI();
            response.setMTI(getResponseMTI(mti));
            
            if (request.hasField(11)) response.set(11, request.getString(11));
            if (request.hasField(37)) response.set(37, request.getString(37));
            if (request.hasField(41)) response.set(41, request.getString(41));
            
            updateTransmissionDateTime(response);
            response.set(39, responseCode);
            
            return response;
            
        } catch (Exception e) {
            System.err.println("[RDX] ❌ Fatal: Cannot create response: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Cập nhật Field 7 (Transmission Date and Time) với thời gian hiện tại
     * Format: MMddHHmmss (10 digits)
     */
    private static void updateTransmissionDateTime(ISOMsg msg) throws ISOException {
        try {
            ZonedDateTime now = ZonedDateTime.now(ZoneId.of("UTC"));
            String transmissionDateTime = now.format(F7_FORMATTER);
            msg.set(7, transmissionDateTime);
            
        } catch (Exception e) {
            System.err.println("[RDX] ⚠️ Error updating Field 7: " + e.getMessage());
        }
    }
    
    /**
     * Extract transaction data từ ISO message
     */
    private static TransactionData extractTransactionData(ISOMsg msg) throws ISOException {
        TransactionData data = new TransactionData();
        
        data.procCode = getFieldSafe(msg, 3);
        if (data.procCode.isEmpty()) {
            throw new ISOException("Missing processing code (field 3)");
        }
        
        String amtStr = getFieldSafe(msg, 4);
        data.amount = parseAmount(amtStr);
        
        data.tranId = Util.genTranID();
        
        data.currency = msg.hasField(49) ? 
            Integer.parseInt(msg.getString(49)) : 704;
        
        data.acctFrom = msg.hasField(102) ? 
            Util.getFieldValue(msg, 102, 2) : null;
        
        data.acctTo = msg.hasField(103) ? 
            Util.getFieldValue(msg, 103, 2) : null;
        
        return data;
    }
    
    /**
     * Validate transaction data
     */
    private static void validateTransactionData(TransactionData data) throws ISOException {
        if (data.acctFrom == null || data.acctFrom.isEmpty()) {
            throw new ISOException("Missing account from (field 102)");
        }
        if (data.amount <= 0) {
            throw new ISOException("Invalid transaction amount: " + data.amount);
        }
        if (data.tranId == 0) {
            throw new ISOException("Invalid transaction ID");
        }
    }
    
    private static String getFieldSafe(ISOMsg msg, int field) {
        return msg.hasField(field) ? msg.getString(field) : "";
    }
    
    private static double parseAmount(String amtStr) {
        if (amtStr == null || amtStr.isEmpty()) return 0.0;
        try {
            return Double.parseDouble(amtStr);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }
    
    private static String getResponseMTI(String requestMTI) {
        int mti = Integer.parseInt(requestMTI);
        return String.format("%04d", mti + 10);
    }
    
    /**
     * Get reject MTI (9xxx) cho late response
     */
    private static String getRejectMTI(String requestMTI) {
        // 0100 → 9110, 0200 → 9210
        String responseMTI = getResponseMTI(requestMTI);
        return "9" + responseMTI.substring(1);
    }
    
    private static String packMessage(ISOMsg msg) {
        try {
            byte[] packed = msg.pack();
            return new String(packed);
        } catch (Exception e) {
            return msg.toString();
        }
    }
    
    /**
     * Giữ lại các field được phép trong response
     */
    private static void retainAllowedFields(ISOMsg msg) throws ISOException {
        for (int i = 2; i <= msg.getMaxField(); i++) {
            if (msg.hasField(i) && !ALLOWED_RESPONSE_FIELDS.contains(i)) {
                msg.unset(i);
            }
        }
    }
    
    /**
     * Shutdown executor gracefully
     */
    public static void shutdown() {
        processingExecutor.shutdown();
        try {
            if (!processingExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                processingExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            processingExecutor.shutdownNow();
        }
    }
    
    // ============ REVERSAL TRACKING ============
    
    // Cache để track các transaction đã bị reverse
    // Key: STAN + Date (Field 11 + Field 13 hoặc RRN Field 37)
    private static final Map<String, Long> reversedTransactions = new ConcurrentHashMap<>();
    private static final long REVERSAL_CACHE_TTL_MS = 300000; // 5 minutes
    
    /**
     * Kiểm tra transaction đã bị reverse chưa
     */
    private static boolean isTransactionReversed(ISOMsg msg) {
        String key = getTransactionKey(msg);
        if (key == null) return false;
        
        Long reversalTime = reversedTransactions.get(key);
        if (reversalTime == null) return false;
        
        // Kiểm tra TTL
        long age = System.currentTimeMillis() - reversalTime;
        if (age > REVERSAL_CACHE_TTL_MS) {
            reversedTransactions.remove(key);
            return false;
        }
        
        System.out.println("[RDX] 🚫 Found reversed transaction: " + key + 
                         " (age: " + age + "ms)");
        return true;
    }
    
    /**
     * Đánh dấu transaction đã bị reverse
     */
    private static void markTransactionAsReversed(ISOMsg msg) {
        String key = getTransactionKey(msg);
        if (key != null) {
            reversedTransactions.put(key, System.currentTimeMillis());
            System.out.println("[RDX] 📝 Marked as reversed: " + key);
            
            // Cleanup old entries
            cleanupReversalCache();
        }
    }
    
    /**
     * Tạo unique key cho transaction
     * Dựa trên STAN (F11) + Date (F13) hoặc RRN (F37)
     */
    private static String getTransactionKey(ISOMsg msg) {
        try {
            String stan = getFieldSafe(msg, 11);  // STAN
            String date = getFieldSafe(msg, 13);  // Date
            String rrn = getFieldSafe(msg, 37);   // RRN
            
            if (!stan.isEmpty() && !date.isEmpty()) {
                return stan + "-" + date;
            } else if (!rrn.isEmpty()) {
                return "RRN-" + rrn;
            }
            
            return null;
            
        } catch (Exception e) {
            System.err.println("[RDX] ⚠️ Error getting transaction key: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * Cleanup expired entries từ reversal cache
     */
    private static void cleanupReversalCache() {
        long now = System.currentTimeMillis();
        reversedTransactions.entrySet().removeIf(entry -> 
            (now - entry.getValue()) > REVERSAL_CACHE_TTL_MS
        );
    }
    
    // ============ INNER CLASS ============
    
    private static class TransactionData {
        long tranId;
        String procCode;
        String acctFrom;
        String acctTo;
        double amount;
        int currency;
    }
}