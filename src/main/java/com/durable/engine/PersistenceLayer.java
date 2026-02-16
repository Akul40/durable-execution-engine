package com.durable.engine;

import com.google.gson.Gson;
import java.sql.*;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread-safe persistence layer for storing and retrieving step results.
 * Uses SQLite as the RDBMS backend.
 */
public class PersistenceLayer {
    private static final String DB_URL = "jdbc:sqlite:workflow_state.db";
    private static final Gson gson = new Gson();
    
    // Lock for thread-safe database operations
    private final ReentrantLock dbLock = new ReentrantLock();
    
    static {
        // Load SQLite JDBC driver
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("SQLite JDBC driver not found", e);
        }
    }
    
    public PersistenceLayer() {
        initializeDatabase();
    }
    
    /**
     * Initializes the database schema.
     */
    private void initializeDatabase() {
        dbLock.lock();
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {
            
            String sql = """
                CREATE TABLE IF NOT EXISTS steps (
                    workflow_id TEXT NOT NULL,
                    step_key TEXT NOT NULL,
                    sequence INTEGER NOT NULL,
                    status TEXT NOT NULL,
                    serialized_output TEXT,
                    error TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (workflow_id, step_key, sequence)
                );
                CREATE INDEX IF NOT EXISTS idx_workflow_step ON steps(workflow_id, step_key);
                """;
            
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize database", e);
        } finally {
            dbLock.unlock();
        }
    }
    
    /**
     * Retrieves a step result if it exists.
     * Thread-safe operation.
     */
    public Optional<StepResult> getStepResult(String workflowId, String stepKey, int sequence) {
        dbLock.lock();
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(
                 "SELECT workflow_id, step_key, sequence, status, serialized_output, error " +
                 "FROM steps WHERE workflow_id = ? AND step_key = ? AND sequence = ?")) {
            
            pstmt.setString(1, workflowId);
            pstmt.setString(2, stepKey);
            pstmt.setInt(3, sequence);
            
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new StepResult(
                        rs.getString("workflow_id"),
                        rs.getString("step_key"),
                        rs.getInt("sequence"),
                        rs.getString("status"),
                        rs.getString("serialized_output"),
                        rs.getString("error")
                    ));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to retrieve step result", e);
        } finally {
            dbLock.unlock();
        }
    }
    
    /**
     * Saves a step result to the database.
     * Uses retry logic to handle SQLITE_BUSY errors during concurrent writes.
     * Thread-safe operation.
     */
    public void saveStepResult(String workflowId, String stepKey, int sequence, 
                              String status, String serializedOutput, String error) {
        int maxRetries = 10;
        int retryDelay = 50; // milliseconds
        
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            dbLock.lock();
            try (Connection conn = DriverManager.getConnection(DB_URL);
                 PreparedStatement pstmt = conn.prepareStatement(
                     "INSERT OR REPLACE INTO steps " +
                     "(workflow_id, step_key, sequence, status, serialized_output, error) " +
                     "VALUES (?, ?, ?, ?, ?, ?)")) {
                
                pstmt.setString(1, workflowId);
                pstmt.setString(2, stepKey);
                pstmt.setInt(3, sequence);
                pstmt.setString(4, status);
                pstmt.setString(5, serializedOutput);
                pstmt.setString(6, error);
                
                pstmt.executeUpdate();
                return; // Success
            } catch (SQLException e) {
                if (e.getErrorCode() == 5 || e.getMessage().contains("database is locked")) {
                    // SQLITE_BUSY - retry with exponential backoff
                    if (attempt < maxRetries - 1) {
                        dbLock.unlock();
                        try {
                            Thread.sleep(retryDelay * (attempt + 1));
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new RuntimeException("Interrupted during retry", ie);
                        }
                        continue;
                    }
                }
                throw new RuntimeException("Failed to save step result", e);
            } finally {
                dbLock.unlock();
            }
        }
    }
    
    /**
     * Serializes an object to JSON string.
     */
    public static String serialize(Object obj) {
        return gson.toJson(obj);
    }
    
    /**
     * Deserializes a JSON string to an object of the specified type.
     */
    public static <T> T deserialize(String json, Class<T> clazz) {
        return gson.fromJson(json, clazz);
    }
}

