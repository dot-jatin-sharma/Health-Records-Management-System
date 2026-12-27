package com.hrms.util;

import com.hrms.exception.AppException;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Manages JDBC connections configured via db.properties (Section 1, Section 10.2).
 */
public final class Database {

    private static final Logger LOG = Logger.getLogger(Database.class.getName());
    private static final String CONFIG_FILE = "db.properties";

    private static String url;
    private static String user;
    private static String password;

    private Database() {}

    public static synchronized void loadConfig() {
        Properties props = new Properties();
        try (InputStream in = openConfigStream()) {
            if (in == null) {
                throw new AppException("Missing db.properties. Copy db.properties.example to db.properties.");
            }
            props.load(in);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Failed to read db.properties", e);
            throw new AppException("Cannot read db.properties.", e);
        }

        url = props.getProperty("db.url");
        user = props.getProperty("db.user");
        password = props.getProperty("db.password", "");

        if (url == null || url.isBlank() || user == null || user.isBlank()) {
            throw new AppException("db.properties must define db.url and db.user.");
        }
    }

    private static InputStream openConfigStream() throws IOException {
        java.io.File localFile = new java.io.File(CONFIG_FILE);
        if (localFile.exists() && localFile.isFile()) {
            return new FileInputStream(localFile);
        }
        return Database.class.getClassLoader().getResourceAsStream(CONFIG_FILE);
    }

    public static Connection getConnection() throws SQLException {
        if (url == null) {
            loadConfig();
        }
        return DriverManager.getConnection(url, user, password);
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn.isValid(5);
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Database connection check failed", e);
            return false;
        }
    }
}
