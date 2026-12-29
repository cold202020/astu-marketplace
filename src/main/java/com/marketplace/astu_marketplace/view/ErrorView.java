package com.marketplace.astu_marketplace.view;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

public final class ErrorView {

    private ErrorView() {}

    public static void render(HttpServletRequest req, HttpServletResponse resp, int status, String heading, String message)
            throws IOException {
        resp.setStatus(status);
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, heading, ""));
        out.println("<main class=\"container container-narrow\"><div class=\"empty-state\">");
        out.println("<div class=\"eyebrow\">Error " + status + "</div>");
        out.println("<h2>" + Html.esc(heading) + "</h2>");
        out.println("<p>" + Html.esc(message) + "</p>");
        out.println("<a class=\"btn btn-primary\" href=\"" + req.getContextPath() + "/\">Back to Marketplace</a>");
        out.println("</div></main>");
        out.println(LayoutView.pageEnd(req));
    }
}
