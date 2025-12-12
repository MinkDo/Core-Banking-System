package com.yourcompany.cbs.messages.packager;

import java.util.*;

import org.jpos.iso.*;

/**
 * Utility class cho ISO8583 message processing
 * Optimized version với proper error handling và validation
 */
public class Util {
    
    private static final char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();
    private static final int PROC_CODE_LENGTH = 6; // Standard ISO8583
    
    // ============ HEX CONVERSION ============
    
    /**
     * Convert byte array sang hex string
     * @param buffer Byte array cần convert
     * @return Hex string (uppercase)
     */
    public static String byteArr2String(byte[] buffer) {
        if (buffer == null || buffer.length == 0) {
            return "";
        }
        
        char[] hexChars = new char[buffer.length * 2];
        for (int j = 0; j < buffer.length; j++) {
            int v = buffer[j] & 0xFF;
            hexChars[j * 2] = HEX_ARRAY[v >>> 4];
            hexChars[j * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars);
    }
    
    /**
     * Convert hex string sang byte array
     * @param s Hex string (even length)
     * @return Byte array
     * @throws IllegalArgumentException nếu string length lẻ hoặc không phải hex
     */
    public static byte[] string2ByteArr(String s) {
        if (s == null || s.isEmpty()) {
            return new byte[0];
        }
        
        // Remove whitespace và dash
        s = s.replaceAll("[\\s-]", "");
        
        if (s.length() % 2 != 0) {
            throw new IllegalArgumentException("Hex string must have even length: " + s.length());
        }
        
        int len = s.length();
        byte[] data = new byte[len / 2];
        
        try {
            for (int i = 0; i < len; i += 2) {
                data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                                    + Character.digit(s.charAt(i + 1), 16));
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid hex string: " + s, e);
        }
        
        return data;
    }
    
    /**
     * Convert hex string sang ASCII string
     * @param hex Hex string
     * @return ASCII string
     */
    public static String hexToAscii(String hex) {
        if (hex == null || hex.isEmpty()) {
            return "";
        }
        
        hex = hex.replaceAll("[\\s-]", "");
        
        if (hex.length() % 2 != 0) {
            throw new IllegalArgumentException("Hex string must have even length");
        }
        
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 2) {
            String hexByte = hex.substring(i, i + 2);
            int charCode = Integer.parseInt(hexByte, 16);
            sb.append((char) charCode);
        }
        return sb.toString();
    }
    
    /**
     * Convert ASCII string sang hex string
     * @param ascii ASCII string
     * @return Hex string (uppercase)
     */
    public static String asciiToHex(String ascii) {
        if (ascii == null || ascii.isEmpty()) {
            return "";
        }
        
        StringBuilder sb = new StringBuilder();
        for (char c : ascii.toCharArray()) {
            sb.append(String.format("%02X", (int) c));
        }
        return sb.toString();
    }
    
    // ============ ISO8583 PROCESSING ============
    
    /**
     * Build response message từ request hex string
     * NOTE: Method này cần được review - logic quá đơn giản cho ISO8583 thực tế
     * 
     * @param reqHex Request message in hex format
     * @return Response message in hex format
     * @deprecated Nên sử dụng ISOMsg.clone() và set MTI thay vì parse hex trực tiếp
     */
    @Deprecated
    public static String buildResponse(String reqHex) {
        if (reqHex == null || reqHex.isEmpty()) {
            throw new IllegalArgumentException("Request hex cannot be null or empty");
        }
        
        // Clean hex string
        reqHex = reqHex.replaceAll("[-\\s]", "").toUpperCase();
        
        // Remove leading marker nếu có (ví dụ: 3F)
        if (reqHex.startsWith("3F")) {
            reqHex = reqHex.substring(2);
        }
        
        try {
            // Convert sang ASCII
            String ascii = hexToAscii(reqHex);
            
            // Validate minimum length
            if (ascii.length() < 12) {
                throw new IllegalArgumentException("Message too short: " + ascii.length());
            }
            
            // Parse header + MTI
            String header = ascii.substring(0, 8); // e.g., A4M09000
            String mti = ascii.substring(8, 12);
            String rest = ascii.substring(12);
            
            // Convert MTI to response
            String responseMTI = getResponseMTI(mti);
            
            // Build response với field 39 = "00"
            String responseAscii = header + responseMTI + rest + "00";
            
            return asciiToHex(responseAscii);
            
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to build response from hex: " + e.getMessage(), e);
        }
    }
    
    /**
     * Get response MTI từ request MTI
     * @param requestMTI Request MTI (4 digits)
     * @return Response MTI (request + 10)
     */
    public static String getResponseMTI(String requestMTI) {
        if (requestMTI == null || requestMTI.length() != 4) {
            throw new IllegalArgumentException("MTI must be 4 digits: " + requestMTI);
        }
        
        try {
            int mti = Integer.parseInt(requestMTI);
            
            // Validate MTI range
            if (mti < 100 || mti > 9999) {
                throw new IllegalArgumentException("Invalid MTI value: " + mti);
            }
            
            // Response MTI = Request MTI + 10
            int responseMTI = mti + 10;
            return String.format("%04d", responseMTI);
            
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid MTI format: " + requestMTI, e);
        }
    }
    
    // ============ PROCESSING CODE ============
    
    /**
     * Parse processing code thành các phần
     * Standard format: TTFFTT (6 digits)
     * - TT: Transaction type (2 digits)
     * - FF: From account type (2 digits)
     * - TT: To account type (2 digits)
     * 
     * @param procCode Processing code (6 digits)
     * @return List gồm [transaction_type, from_account, to_account]
     * @throws IllegalArgumentException nếu format không hợp lệ
     */
    public static List<String> parseProcCode(String procCode) {
        if (procCode == null) {
            throw new IllegalArgumentException("Processing code cannot be null");
        }
        
        // Remove leading zeros và whitespace
        procCode = procCode.trim();
        
        // Validate length (có thể 6 hoặc 7 tùy implementation)
        if (procCode.length() != PROC_CODE_LENGTH && procCode.length() != 7) {
            throw new IllegalArgumentException(
                String.format("Processing code must be %d or 7 digits, got: %d", 
                    PROC_CODE_LENGTH, procCode.length())
            );
        }
        
        // Validate all digits
        if (!procCode.matches("\\d+")) {
            throw new IllegalArgumentException("Processing code must contain only digits: " + procCode);
        }
        
        List<String> parts = new ArrayList<>();
        
        if (procCode.length() == 6) {
            // Standard format: TTFFTT
            parts.add(procCode.substring(0, 2)); // Transaction type
            parts.add(procCode.substring(2, 4)); // From account
            parts.add(procCode.substring(4, 6)); // To account
        } else {
            // Extended format: TTTFFTT (7 digits)
            parts.add(procCode.substring(0, 3)); // Transaction type
            parts.add(procCode.substring(3, 5)); // From account
            parts.add(procCode.substring(5, 7)); // To account
        }
        
        return parts;
    }
    
    /**
     * Get transaction type từ processing code
     * @param procCode Processing code
     * @return Transaction type (first 2-3 digits)
     */
    public static String getTransactionType(String procCode) {
        List<String> parts = parseProcCode(procCode);
        return parts.get(0);
    }
    
    // ============ FIELD EXTRACTION ============
    
    /**
     * Get field value với offset và validation
     * @param msg ISO message
     * @param fieldNumber Field number
     * @param offset Offset to skip (e.g., 2 for LLVAR length)
     * @return Field value sau khi skip offset
     * @throws ISOException nếu field không tồn tại hoặc quá ngắn
     */
    public static String getFieldValue(ISOMsg msg, int fieldNumber, int offset) throws ISOException {
        if (msg == null) {
            throw new ISOException("ISOMsg cannot be null");
        }
        
        if (!msg.hasField(fieldNumber)) {
            throw new ISOException("Field " + fieldNumber + " not found in message");
        }
        
        String value = msg.getString(fieldNumber);
        
        if (value == null) {
            throw new ISOException("Field " + fieldNumber + " is null");
        }
        
        if (value.length() < offset) {
            throw new ISOException(
                String.format("Field %d too short (length=%d, offset=%d)", 
                    fieldNumber, value.length(), offset)
            );
        }
        
        return value.substring(offset);
    }
    
    /**
     * Get field value safely (return null if not exists)
     * @param msg ISO message
     * @param fieldNumber Field number
     * @param offset Offset to skip
     * @return Field value hoặc null
     */
    public static String getFieldValueSafe(ISOMsg msg, int fieldNumber, int offset) {
        try {
            return getFieldValue(msg, fieldNumber, offset);
        } catch (ISOException e) {
            return null;
        }
    }
    
    /**
     * Get field value without offset
     * @param msg ISO message
     * @param fieldNumber Field number
     * @return Field value
     * @throws ISOException nếu field không tồn tại
     */
    public static String getFieldValue(ISOMsg msg, int fieldNumber) throws ISOException {
        return getFieldValue(msg, fieldNumber, 0);
    }
    
    // ============ TRANSACTION ID GENERATION ============
    
    /**
     * Generate unique transaction ID từ RRN (Retrieval Reference Number)
     * Format: timestamp(13 digits) + RRN
     * 
     * @param rrn Retrieval Reference Number (field 37)
     * @return Transaction ID (long)
     */
    public static long genTranID() {
       
        
        // Get current timestamp (milliseconds)
        long timestamp = System.currentTimeMillis();
        
        // Combine timestamp với RRN
        // Option 1: Concatenate string và parse
        String tranIdStr = timestamp +"";
        
     
            return Long.parseLong(tranIdStr);

    }
    

    
    // ============ VALIDATION HELPERS ============
    
    /**
     * Validate MTI format
     * @param mti Message Type Indicator
     * @return true nếu hợp lệ
     */
    public static boolean isValidMTI(String mti) {
        return mti != null 
            && mti.matches("\\d{4}") 
            && Integer.parseInt(mti) >= 100 
            && Integer.parseInt(mti) <= 9999;
    }
    
    /**
     * Validate processing code format
     * @param procCode Processing code
     * @return true nếu hợp lệ
     */
    public static boolean isValidProcCode(String procCode) {
        return procCode != null 
            && (procCode.matches("\\d{6}") || procCode.matches("\\d{7}"));
    }
    
    /**
     * Check nếu MTI là request message
     * @param mti Message Type Indicator
     * @return true nếu là request (x0x0, x1x0)
     */
    public static boolean isRequestMTI(String mti) {
        if (!isValidMTI(mti)) {
            return false;
        }
        char secondDigit = mti.charAt(1);
        return secondDigit == '0' || secondDigit == '1';
    }
    
    /**
     * Check nếu MTI là response message
     * @param mti Message Type Indicator
     * @return true nếu là response (x1x0, x3x0)
     */
    public static boolean isResponseMTI(String mti) {
        if (!isValidMTI(mti)) {
            return false;
        }
        char secondDigit = mti.charAt(1);
        return secondDigit == '1' || secondDigit == '3';
    }
    
    // ============ DEBUGGING ============
    
    /**
     * Print ISO message fields cho debugging
     * @param msg ISO message
     * @return String representation của message
     * @throws ISOException 
     */
    public static String dumpISOMsg(ISOMsg msg) throws ISOException {
        if (msg == null) {
            return "ISOMsg is null";
        }
        
        StringBuilder sb = new StringBuilder();
        sb.append("MTI: ").append(msg.getMTI()).append("\n");
        
        for (int i = 1; i <= msg.getMaxField(); i++) {
            if (msg.hasField(i)) {
                try {
                    sb.append(String.format("Field %03d: %s\n", i, msg.getString(i)));
                } catch (Exception e) {
                    sb.append(String.format("Field %03d: [ERROR: %s]\n", i, e.getMessage()));
                }
            }
        }
        
        return sb.toString();
    }
}