package com.marketplace.astu_marketplace;

import com.marketplace.astu_marketplace.config.AppConfig;
import com.marketplace.astu_marketplace.config.AppContextListener;
import com.marketplace.astu_marketplace.config.AuthFilter;
import com.marketplace.astu_marketplace.config.CharacterEncodingFilter;
import com.marketplace.astu_marketplace.config.CsrfFilter;
import com.marketplace.astu_marketplace.servlet.AccountServlet;
import com.marketplace.astu_marketplace.servlet.AdminServlet;
import com.marketplace.astu_marketplace.servlet.ChatServlet;
import com.marketplace.astu_marketplace.servlet.HomeServlet;
import com.marketplace.astu_marketplace.servlet.ProductServlet;
import com.marketplace.astu_marketplace.servlet.SellerServlet;
import com.marketplace.astu_marketplace.servlet.StaticAssetServlet;
import com.marketplace.astu_marketplace.servlet.UploadServlet;
import jakarta.servlet.MultipartConfigElement;
import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Embedded Apache Tomcat launcher so the pure Chapter 4 Java Servlet app
 * runs directly from VS Code or PowerShell without installing Tomcat separately.
 *
 * Also deployable as a standard WAR file (target/astu-marketplace.war) on external Tomcat.
 */
public class MarketplaceServer {

    public static void main(String[] args) throws Exception {
        int port = AppConfig.serverPort();
        Path webappDir = Paths.get("src/main/webapp").toAbsolutePath().normalize();
        if (!Files.isDirectory(webappDir)) {
            throw new IllegalStateException("webapp directory not found at " + webappDir);
        }

        Path tomcatBase = Paths.get(System.getProperty("java.io.tmpdir"), "astu-marketplace-tomcat");
        Files.createDirectories(tomcatBase);

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(tomcatBase.toString());
        tomcat.setPort(port);
        tomcat.getConnector(); // Initializes HTTP/1.1 connector

        Context ctx = tomcat.addContext("", webappDir.toString());
        ctx.setSessionTimeout(30);
        ctx.addApplicationListener(AppContextListener.class.getName());

        // Filters
        registerFilter(ctx, "encodingFilter", CharacterEncodingFilter.class.getName(), "/*");
        registerFilter(ctx, "authFilter", AuthFilter.class.getName(),
                "/products/detail", "/seller", "/seller/*", "/chat", "/chat/*", "/admin", "/admin/*");
        registerFilter(ctx, "csrfFilter", CsrfFilter.class.getName(), "/*");

        // Servlets
        registerServlet(ctx, "homeServlet", new HomeServlet(), "", "/about");
        registerServlet(ctx, "productServlet", new ProductServlet(), "/products", "/products/*");
        registerServlet(ctx, "accountServlet", new AccountServlet(), "/login", "/register", "/logout");

        Wrapper seller = registerServlet(ctx, "sellerServlet", new SellerServlet(), "/seller", "/seller/*");
        seller.setMultipartConfigElement(new MultipartConfigElement(
                System.getProperty("java.io.tmpdir"),
                5L * 1024 * 1024,
                6L * 1024 * 1024,
                0
        ));

        registerServlet(ctx, "chatServlet", new ChatServlet(), "/chat", "/chat/*");
        registerServlet(ctx, "adminServlet", new AdminServlet(), "/admin", "/admin/*");
        registerServlet(ctx, "uploadServlet", new UploadServlet(), "/uploads/*");
        registerServlet(ctx, "staticServlet", new StaticAssetServlet(), "/css/*", "/js/*", "/assets/*");

        // Force docBase directory resolution for static assets
        ctx.setDocBase(new File(webappDir.toUri()).getAbsolutePath());

        tomcat.start();
        System.out.println("======================================================");
        System.out.println("  ASTU Marketplace (Java Servlets) is running!");
        System.out.println("  Open: http://localhost:" + port + "/");
        System.out.println("======================================================");
        tomcat.getServer().await();
    }

    private static Wrapper registerServlet(Context ctx, String name, jakarta.servlet.Servlet servlet, String... mappings) {
        Wrapper wrapper = Tomcat.addServlet(ctx, name, servlet);
        wrapper.setLoadOnStartup(1);
        for (String mapping : mappings) {
            wrapper.addMapping(mapping);
        }
        return wrapper;
    }

    private static void registerFilter(Context ctx, String name, String className, String... patterns) {
        FilterDef def = new FilterDef();
        def.setFilterName(name);
        def.setFilterClass(className);
        ctx.addFilterDef(def);

        for (String pattern : patterns) {
            FilterMap map = new FilterMap();
            map.setFilterName(name);
            map.addURLPattern(pattern);
            ctx.addFilterMap(map);
        }
    }
}
