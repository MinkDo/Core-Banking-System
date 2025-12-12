package com.yourcompany.cbs.server;

import java.sql.*;
import java.time.*;
import java.time.format.*;

import oracle.jdbc.*;

/**
 * Xử lý transaction qua Oracle stored procedure với lưu XML
 */
public class TransactionProcessor {
    
    private static final String PROC_CALL = 
        "{ call pr_process_transaction(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) }";
    
    private static final DateTimeFormatter DATE_FORMATTER = 
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    /**
     * Xử lý transaction và trả về response code
     */
    public static String processTransaction(
            int mti,
            long tranId,
            String procCode,
            String acctFrom,
            String acctTo,
            double tranAmt,
            int ccy,
            String requestMsg,
            String responseMsg
    ) throws SQLException {
        
        // Validate input
        validateInput(mti, tranId, procCode, acctFrom, tranAmt);
        
        Connection conn = null;
        CallableStatement stmt = null;
        String result = null;
        
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);
            
            stmt = conn.prepareCall(PROC_CALL);
            
            // Log
            logProcedureCall(mti, tranId, procCode, acctFrom, acctTo, tranAmt, ccy);
            
            // Set IN parameters
            stmt.setInt(1, mti);
            stmt.setLong(2, tranId);
            stmt.setString(3, procCode);
            stmt.setString(4, acctFrom);
            
            if (acctTo != null && !acctTo.trim().isEmpty()) {
                stmt.setString(5, acctTo);
            } else {
                stmt.setNull(5, Types.VARCHAR);
            }
            
            stmt.setDouble(6, tranAmt);
            stmt.setInt(7, ccy);
            
            // Tạo XML từ parameters
            String requestXml = buildRequestXML(mti, tranId, procCode, 
                                               acctFrom, acctTo, tranAmt, ccy);
            
            setStringOrNull(stmt, 8, requestXml, 4000);
            setStringOrNull(stmt, 9, null, 4000); // Response XML sẽ update sau
            
            // Register OUT parameters
            stmt.registerOutParameter(10, Types.VARCHAR); // p_result
            stmt.registerOutParameter(11, OracleTypes.CLOB); // p_log
            
            // Execute
            stmt.execute();
            
            // Get result
            result = stmt.getString(10);
            String log = extractClobSafely(stmt, 11);
            
            // Tạo Response XML
            String responseXml = buildResponseXML(mti, tranId, result);
            
            // Update response XML vào database
            updateResponseXML(conn, tranId, responseXml);
            
            // Commit/Rollback
            if (result != null && result.startsWith("00")) {
                conn.commit();
                System.out.println("[RDX] ✅ Transaction committed: " + result);
            } else {
                conn.rollback();
                System.err.println("[RDX] ⚠️ Transaction rolled back: " + result);
            }
            
            if (log != null && !log.isEmpty()) {
                System.out.println("[RDX] Procedure log:\n" + log);
            }
            
        } catch (SQLException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                    System.err.println("[RDX] ❌ Transaction rolled back due to error");
                } catch (SQLException re) {
                    System.err.println("[RDX] ❌ Rollback failed: " + re.getMessage());
                }
            }
            
            System.err.println("[RDX] ❌ SQL Error: " + e.getMessage());
            throw e;
            
        } finally {
            closeQuietly(stmt);
            closeQuietly(conn);
        }
        
        return result != null ? result : "00096";
    }
    
    // ============ XML BUILDER ============
    
    /**
     * Build Request XML từ parameters
     */
    private static String buildRequestXML(
            int mti, long tranId, String procCode,
            String acctFrom, String acctTo, 
            double tranAmt, int ccy
    ) {
        StringBuilder xml = new StringBuilder(512);
        String timestamp = LocalDateTime.now().format(DATE_FORMATTER);
        
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<Transaction type=\"REQUEST\">\n");
        
        // Basic Info
        xml.append("  <MTI>").append(getMTIName(mti)).append("</MTI>\n");
        xml.append("  <TransactionID>").append(tranId).append("</TransactionID>\n");
        xml.append("  <ProcessingCode>").append(escape(procCode)).append("</ProcessingCode>\n");
        xml.append("  <Timestamp>").append(timestamp).append("</Timestamp>\n");
        
        // Account Info
        xml.append("  <Accounts>\n");
        xml.append("    <From>").append(escape(acctFrom)).append("</From>\n");
        if (acctTo != null && !acctTo.trim().isEmpty()) {
            xml.append("    <To>").append(escape(acctTo)).append("</To>\n");
        }
        xml.append("  </Accounts>\n");
        
        // Amount Info
        xml.append("  <Amount>\n");
        xml.append("    <Value>").append(String.format("%.2f", tranAmt)).append("</Value>\n");
        xml.append("    <Currency>").append(getCurrencyName(ccy)).append("</Currency>\n");
        xml.append("    <CurrencyCode>").append(ccy).append("</CurrencyCode>\n");
        xml.append("  </Amount>\n");
        
        xml.append("</Transaction>");
        
        return xml.toString();
    }
    
    /**
     * Build Response XML
     */
    private static String buildResponseXML(int mti, long tranId, String responseCode) {
        StringBuilder xml = new StringBuilder(256);
        String timestamp = LocalDateTime.now().format(DATE_FORMATTER);
        
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<Transaction type=\"RESPONSE\">\n");
        
        xml.append("  <MTI>").append(getMTIName(mti + 10)).append("</MTI>\n");
        xml.append("  <TransactionID>").append(tranId).append("</TransactionID>\n");
        xml.append("  <Timestamp>").append(timestamp).append("</Timestamp>\n");
        
        xml.append("  <Result>\n");
        xml.append("    <Code>").append(escape(responseCode)).append("</Code>\n");
        xml.append("    <Message>").append(escape(getResponseMessage(responseCode))).append("</Message>\n");
        xml.append("  </Result>\n");
        
        xml.append("</Transaction>");
        
        return xml.toString();
    }
    
    /**
     * Update Response XML vào database
     */
    private static void updateResponseXML(Connection conn, long tranId, String responseXml) {
        PreparedStatement pstmt = null;
        try {
            String sql = "UPDATE tran_log SET response_xml = ? WHERE tran_id = ?";
            pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, responseXml);
            pstmt.setLong(2, tranId);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[RDX] ⚠️ Cannot update response XML: " + e.getMessage());
        } finally {
            closeQuietly(pstmt);
        }
    }
    
    // ============ HELPER METHODS ============
    
    /**
     * Get MTI name
     */
    private static String getMTIName(int mti) {
        switch (mti) {
            case 100: return "0100-Authorization";
            case 110: return "0110-AuthorizationResponse";
            case 120: return "0120-AuthorizationAdvice";
            case 200: return "0200-Financial";
            case 210: return "0210-FinancialResponse";
            case 220: return "0220-FinancialAdvice";
            case 400: return "0400-Reversal";
            case 410: return "0410-ReversalResponse";
            case 420: return "0420-ReversalAdvice";
            case 430: return "0430-ReversalAdviceResponse";
            case 800: return "0800-NetworkManagement";
            case 810: return "0810-NetworkManagementResponse";
            default: return String.format("%04d-Unknown", mti);
        }
    }
    
    /**
     * Get currency name
     */
    private static String getCurrencyName(int ccy) {
        switch (ccy) {
            case 704: return "VND";
            case 840: return "USD";
            case 978: return "EUR";
            default: return "Unknown";
        }
    }
    
    /**
     * Get response message
     */
    private static String getResponseMessage(String code) {
        if (code == null) return "Unknown";
        
        switch (code) {
            case "00000": return "Approved";
            case "00001": return "Approved with ID";
            case "00051": return "Insufficient funds";
            case "00057": return "Account blocked";
            case "00061": return "Exceeds withdrawal limit";
            case "00068": return "Response timeout";
            case "00082": return "Transaction not supported";
            case "00094": return "Duplicate transaction";
            case "00096": return "System error";
            default: return "Error code: " + code;
        }
    }
    
    /**
     * XML escape
     */
    private static String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&apos;");
    }
    
    /**
     * Validate input
     */
    private static void validateInput(
            int mti, long tranId, String procCode, 
            String acctFrom, double tranAmt
    ) throws SQLException {
        if (tranId <= 0) {
            throw new SQLException("Invalid transaction ID: " + tranId);
        }
        if (procCode == null || procCode.trim().isEmpty()) {
            throw new SQLException("Processing code cannot be empty");
        }
        if (acctFrom == null || acctFrom.trim().isEmpty()) {
            throw new SQLException("Account from cannot be empty");
        }
        if (tranAmt <= 0) {
            throw new SQLException("Transaction amount must be positive: " + tranAmt);
        }
        if (!isValidMTI(mti)) {
            throw new SQLException("Invalid MTI: " + mti);
        }
    }
    
    private static boolean isValidMTI(int mti) {
        return mti == 100 || mti == 120 || 
               mti == 200 || mti == 220 || 
               mti == 400 || mti == 420;
    }
    
    private static void setStringOrNull(
            CallableStatement stmt, 
            int paramIndex, 
            String value, 
            int maxLength
    ) throws SQLException {
        if (value == null || value.trim().isEmpty()) {
            stmt.setNull(paramIndex, Types.VARCHAR);
        } else {
            String truncated = value.length() > maxLength 
                ? value.substring(0, maxLength) 
                : value;
            stmt.setString(paramIndex, truncated);
        }
    }
    
    private static String extractClobSafely(CallableStatement stmt, int paramIndex) {
        try {
            Clob clob = stmt.getClob(paramIndex);
            if (clob == null) return null;
            
            long length = clob.length();
            if (length == 0) return "";
            
            int readLength = (int) Math.min(length, 100000);
            String result = clob.getSubString(1, readLength);
            
            try {
                clob.free();
            } catch (Exception e) {
                // Ignore
            }
            
            return result;
            
        } catch (SQLException e) {
            System.err.println("[RDX] ⚠️ Cannot extract CLOB: " + e.getMessage());
            return null;
        }
    }
    
    private static void logProcedureCall(
            int mti, long tranId, String procCode,
            String acctFrom, String acctTo, double tranAmt, int ccy
    ) {
        System.out.println(String.format(
            "[RDX] 🔄 Calling procedure: MTI=%d TranID=%d ProcCode=%s From=%s To=%s Amt=%.2f CCY=%d",
            mti, tranId, procCode, acctFrom, 
            (acctTo != null ? acctTo : "N/A"), tranAmt, ccy
        ));
    }
    
    private static void closeQuietly(AutoCloseable resource) {
        if (resource != null) {
            try {
                resource.close();
            } catch (Exception e) {
                System.err.println("[RDX] ⚠️ Error closing resource: " + e.getMessage());
            }
        }
    }
}