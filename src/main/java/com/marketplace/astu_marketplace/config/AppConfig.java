package com.marketplace.astu_marketplace.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Loads application.properties and lets environment variables override defaults.
 */
public final class AppConfig {

    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                PROPS.load(in);
            }
        } catch (IOException ignored) {
            // Fall back to defaults / environment variables
        }
    }

    private AppConfig() {}

    public static String get(String envKey, String propKey, String defaultValue) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isEmpty()) {
            return envVal;
        }
        String sysVal = System.getProperty(propKey);
        if (sysVal != null && !sysVal.isEmpty()) {
            return sysVal;
        }
        String propVal = PROPS.getProperty(propKey);
        if (propVal != null && !propVal.isEmpty()) {
            return propVal;
        }
        return defaultValue;
    }

    public static String dbUrl() {
        return get("DB_URL", "db.url", "jdbc:postgresql://localhost:5432/marketplace");
    }

    public static String dbUsername() {
        return get("DB_USERNAME", "db.username", "postgres");
    }

    public static String dbPassword() {
        return get("DB_PASSWORD", "db.password", "");
    }

    public static int serverPort() {
        String raw = get("PORT", "server.port", "8080");
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 8080;
        }
    }

    public static Path uploadRoot() {
        String dir = get("UPLOAD_DIR", "app.upload.dir", "uploads");
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    public static String adminEmail() {
        return get("ADMIN_EMAIL", "app.admin.email", "admin@astu.edu.et");
    }

    public static String adminPassword() {
        return get("ADMIN_PASSWORD", "app.admin.password", "");
    }
}
