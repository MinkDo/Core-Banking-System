package com.yourcompany.cbs.server;

import java.sql.*;

public class DBConnection {

    private static final String URL = "jdbc:oracle:thin:@localhost:1521/TX";
    private static final String USER = "C##manhht";
    private static final String PASSWORD = "Manh123.";

    static {
        try {
            Class.forName("oracle.jdbc.driver.OracleDriver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("Không tìm thấy Oracle JDBC driver", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL, USER, PASSWORD);
        conn.setAutoCommit(false); // TẮT auto-commit để dùng COMMIT/ROLLBACK thủ công
        return conn;
    }
}
