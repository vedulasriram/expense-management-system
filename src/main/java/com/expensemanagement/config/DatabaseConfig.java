package com.expensemanagement.config;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);

    private final String activeProfile;
    private final String url;
    private final String username;
    private final String password;

    public DatabaseConfig() {
        this.activeProfile = System.getenv().getOrDefault("APP_ENV", "dev").toLowerCase();
        String profileFile = "application-" + activeProfile + ".properties";

        Properties props = new Properties();
        String loadedFile = loadPropertiesFile(props, profileFile)
                ? profileFile
                : loadFallback(props);

        this.url = envOrProp("DB_URL", props, "db.url");
        this.username = envOrProp("DB_USERNAME", props, "db.username");
        this.password = envOrProp("DB_PASSWORD", props, "db.password");

        log.info("DatabaseConfig initialized using profile='{}' file='{}'", activeProfile, loadedFile);
    }

    private boolean loadPropertiesFile(Properties props, String filename) {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(filename)) {
            if (input == null) {
                return false;
            }
            props.load(input);
            return true;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load " + filename, e);
        }
    }

    private String loadFallback(Properties props) {
        if (!loadPropertiesFile(props, "application.properties")) {
            throw new IllegalStateException("Neither profile file nor application.properties found in src/main/resources");
        }
        return "application.properties";
    }

    private String envOrProp(String envKey, Properties props, String propKey) {
        String envValue = System.getenv(envKey);
        if (envValue != null && !envValue.isBlank()) {
            return envValue;
        }
        return props.getProperty(propKey);
    }

    public String getActiveProfile() {
        return activeProfile;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

}