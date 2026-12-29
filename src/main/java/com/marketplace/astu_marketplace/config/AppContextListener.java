package com.marketplace.astu_marketplace.config;

import com.marketplace.astu_marketplace.dao.DatabaseManager;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

import java.io.IOException;
import java.nio.file.Files;

/**
 * Runs once when the Servlet container starts and stops (Chapter 4 lifecycle).
 */
public class AppContextListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            Files.createDirectories(AppConfig.uploadRoot());
        } catch (IOException e) {
            System.err.println("[WARN] Could not create upload directory: " + e.getMessage());
        }
        DatabaseManager.initializeDatabase();
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        System.out.println("[Server] ASTU Marketplace shutting down.");
    }
}
