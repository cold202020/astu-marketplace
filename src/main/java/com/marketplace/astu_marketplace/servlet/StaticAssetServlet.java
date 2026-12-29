package com.marketplace.astu_marketplace.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.InputStream;

/**
 * Serves static CSS and JS files from /css/* and /js/* under webapp/.
 */
public class StaticAssetServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.contains("..")) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String resourcePath = servletPath + pathInfo;
        try (InputStream in = getServletContext().getResourceAsStream(resourcePath)) {
            if (in == null) {
                resp.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (resourcePath.endsWith(".css")) {
                resp.setContentType("text/css;charset=UTF-8");
            } else if (resourcePath.endsWith(".js")) {
                resp.setContentType("application/javascript;charset=UTF-8");
            }
            resp.setHeader("Cache-Control", "no-cache");
            try (ServletOutputStream out = resp.getOutputStream()) {
                in.transferTo(out);
            }
        }
    }
}
