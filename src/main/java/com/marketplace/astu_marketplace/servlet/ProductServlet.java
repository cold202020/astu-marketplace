package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.CategoryDao;
import com.marketplace.astu_marketplace.dao.ProductDao;
import com.marketplace.astu_marketplace.model.Category;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.view.ErrorView;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Public product catalog ("/" / "/products") and login-protected product detail page ("/products/detail?id=...").
 */
public class ProductServlet extends HttpServlet {

    private ProductDao productDao;
    private CategoryDao categoryDao;

    @Override
    public void init() {
        this.productDao = new ProductDao();
        this.categoryDao = new CategoryDao();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        try {
            if ("/detail".equals(pathInfo)) {
                renderDetail(req, resp);
            } else {
                renderCatalog(req, resp);
            }
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", "Could not load products: " + e.getMessage());
        }
    }

    private void renderCatalog(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        String query = req.getParameter("q");
        if (query == null) query = "";
        Long categoryId = parseLong(req.getParameter("category"));
        String sort = req.getParameter("sort");
        if (sort == null || sort.isBlank()) sort = "newest";
        boolean includeSold = "true".equalsIgnoreCase(req.getParameter("includeSold"));

        List<Category> categories = categoryDao.findAll();
        List<Product> products = productDao.search(query, categoryId, sort, includeSold);
        long availableCount = productDao.countAvailable();
        String ctx = req.getContextPath();

        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Campus Products", "browse"));
        out.println("<main class=\"container\">");
        out.println(LayoutView.flashAlerts(req));

        // Clean polished dark sapphire hero banner + pulsing live badge (centered, balanced, no dots)
        out.println("<section class=\"hero\">");
        out.println("<div class=\"hero-inner\">");
        out.println("<span class=\"hero-eyebrow\"><span class=\"live-dot\" aria-hidden=\"true\"></span>"
                + availableCount + (availableCount == 1 ? " item live on campus" : " items live on campus") + "</span>");
        out.println("<h1>Buy and sell with students across ASTU</h1>");
        out.println("<p>Find textbooks, electronics, clothes, stationery, and dorm essentials posted by fellow students.</p>");

        out.println("<form class=\"search-bar\" method=\"get\" action=\"" + ctx + "/products\">");
        out.println("<div class=\"search-input-wrap\">"
                + "<svg class=\"search-icon\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">"
                + "<circle cx=\"11\" cy=\"11\" r=\"8\"></circle><line x1=\"21\" y1=\"21\" x2=\"16.65\" y2=\"16.65\"></line></svg>"
                + "<input type=\"text\" name=\"q\" value=\"" + Html.esc(query) + "\" placeholder=\"Search textbooks, laptops, calculators, clothes...\">"
                + "</div>");
        out.println("<span class=\"search-sep\" aria-hidden=\"true\"></span>");
        out.println("<div class=\"search-select-wrap\">"
                + "<svg class=\"select-icon\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">"
                + "<path d=\"M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z\"></path><line x1=\"7\" y1=\"7\" x2=\"7.01\" y2=\"7\"></line></svg>"
                + "<select name=\"category\" aria-label=\"Filter by category\"><option value=\"\">All Categories</option>");
        for (Category cat : categories) {
            String sel = (categoryId != null && categoryId.equals(cat.getId())) ? " selected" : "";
            out.println("<option value=\"" + cat.getId() + "\"" + sel + ">" + Html.esc(cat.getName()) + "</option>");
        }
        out.println("</select></div>");
        out.println("<span class=\"search-sep\" aria-hidden=\"true\"></span>");
        out.println("<div class=\"search-select-wrap\">"
                + "<svg class=\"select-icon\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\">"
                + "<line x1=\"3\" y1=\"6\" x2=\"21\" y2=\"6\"></line><line x1=\"6\" y1=\"12\" x2=\"18\" y2=\"12\"></line><line x1=\"10\" y1=\"18\" x2=\"14\" y2=\"18\"></line></svg>"
                + "<select name=\"sort\" aria-label=\"Sort products\">");
        out.println("<option value=\"newest\"" + ("newest".equals(sort) ? " selected" : "") + ">Newest first</option>");
        out.println("<option value=\"price_asc\"" + ("price_asc".equals(sort) ? " selected" : "") + ">Price: Low to High</option>");
        out.println("<option value=\"price_desc\"" + ("price_desc".equals(sort) ? " selected" : "") + ">Price: High to Low</option>");
        out.println("</select></div>");
        out.println("<button type=\"submit\" class=\"btn btn-primary search-btn\">Search</button>");
        out.println("</form></div></section>");

        // Category chips bar
        String encQ = URLEncoder.encode(query, StandardCharsets.UTF_8);
        out.println("<div class=\"filter-bar\"><div class=\"chip-row\">");
        out.println("<a class=\"chip" + (categoryId == null ? " active" : "") + "\" href=\""
                + ctx + "/products?q=" + encQ + "&sort=" + Html.esc(sort) + "&includeSold=" + includeSold + "\">All</a>");
        for (Category cat : categories) {
            boolean active = categoryId != null && categoryId.equals(cat.getId());
            out.println("<a class=\"chip" + (active ? " active" : "") + "\" href=\""
                    + ctx + "/products?q=" + encQ + "&category=" + cat.getId()
                    + "&sort=" + Html.esc(sort) + "&includeSold=" + includeSold + "\">"
                    + Html.esc(cat.getName()) + "</a>");
        }
        out.println("</div><div class=\"filter-meta\">");
        String toggleUrl = ctx + "/products?q=" + encQ
                + (categoryId != null ? "&category=" + categoryId : "")
                + "&sort=" + Html.esc(sort) + "&includeSold=" + (!includeSold);
        out.println("<a class=\"chip\" href=\"" + toggleUrl + "\">" + (includeSold ? "Hide sold" : "Show sold") + "</a>");
        out.println("<span>" + products.size() + (products.size() == 1 ? " result" : " results") + "</span>");
        out.println("</div></div>");

        if (products.isEmpty()) {
            out.println("<section class=\"empty-state\"><h2>No matching products found</h2>");
            out.println("<p>Try clearing your filters or be the first student to post an item for sale.</p>");
            out.println("<div style=\"display:flex;gap:10px;justify-content:center;flex-wrap:wrap;\">");
            if (!query.isBlank() || categoryId != null || includeSold) {
                out.println("<a class=\"btn btn-secondary\" href=\"" + ctx + "/\">Clear Filters</a>");
            }
            out.println("<a class=\"btn btn-primary\" href=\"" + ctx + "/seller/new\">Post an Item</a></div></section>");
        } else {
            out.println("<section class=\"product-grid\">");
            for (Product p : products) {
                String cardHref = ctx + "/products/detail?id=" + p.getId();
                out.println("<article class=\"product-card" + (p.isSold() ? " is-sold" : "") + "\">");
                out.println("<a class=\"product-card-link\" href=\"" + cardHref + "\">");
                out.println("<div class=\"product-image-wrap\">");
                if (p.getImagePath() != null && !p.getImagePath().isBlank()) {
                    out.println("<img src=\"" + ctx + Html.esc(p.getImagePath()) + "\" alt=\"" + Html.esc(p.getTitle()) + "\">");
                } else {
                    out.println("<div class=\"image-placeholder\"><span>No Photo</span></div>");
                }
                out.println("<span class=\"badge " + (p.isSold() ? "badge-sold\">Sold" : "badge-available\">Available") + "</span>");
                out.println("</div>");
                out.println("<div class=\"product-body\">");
                out.println("<div class=\"product-top-row\"><span class=\"product-category\">" + Html.esc(p.getCategoryName()) + "</span>"
                        + "<span class=\"badge-cond\">" + Html.esc(p.getItemCondition() != null ? p.getItemCondition() : "Used") + "</span></div>");
                out.println("<h2 class=\"product-title\">" + Html.esc(p.getTitle()) + "</h2>");
                out.println("<div class=\"product-price\">" + Html.price(p.getPrice()) + "<span class=\"currency\">ETB</span></div>");
                if (p.getDescription() != null && !p.getDescription().isBlank()) {
                    out.println("<p class=\"product-desc\">" + Html.esc(p.getDescription()) + "</p>");
                }
                out.println("</div>");
                out.println("</a>");
                Long viewerId = SessionUtil.getUserId(req);
                boolean isOwn = viewerId != null && viewerId.equals(p.getSellerId());
                if (isOwn) {
                    out.println("<div class=\"product-seller-foot\"><span>Your listing</span>"
                            + "<a style=\"color:var(--primary);font-weight:700;text-decoration:none;\" href=\""
                            + ctx + "/seller/edit?id=" + p.getId() + "\">Edit &rarr;</a></div>");
                } else if (!p.isSold() && viewerId != null) {
                    out.println("<div class=\"product-card-chat\">"
                            + "<form method=\"post\" action=\"" + ctx + "/chat/start\" style=\"margin:0;width:100%;\">"
                            + LayoutView.csrfInput(req)
                            + "<input type=\"hidden\" name=\"productId\" value=\"" + p.getId() + "\">"
                            + "<input type=\"hidden\" name=\"message\" value=\"Is this still available?\">"
                            + "<button type=\"submit\" class=\"btn-quick-avail\">"
                            + "<svg width=\"15\" height=\"15\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"></path></svg>"
                            + "<span>Is this still available?</span></button></form></div>");
                } else if (!p.isSold()) {
                    out.println("<div class=\"product-card-chat\">"
                            + "<a class=\"btn-quick-avail\" href=\"" + cardHref + "\">"
                            + "<svg width=\"15\" height=\"15\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\" stroke-linejoin=\"round\"><path d=\"M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z\"></path></svg>"
                            + "<span>Is this still available?</span></a></div>");
                } else {
                    out.println("<div class=\"product-seller-foot\"><span>Seller: <strong>" + Html.esc(p.getSellerName()) + "</strong></span>"
                            + "<span style=\"font-weight:700;\">Sold</span></div>");
                }
                out.println("</article>");
            }
            out.println("</section>");
        }

        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private void renderDetail(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long id = parseLong(req.getParameter("id"));
        if (id == null) {
            ErrorView.render(req, resp, 400, "Invalid Product", "Missing product ID.");
            return;
        }
        Optional<Product> opt = productDao.findById(id);
        if (opt.isEmpty()) {
            ErrorView.render(req, resp, 404, "Product Not Found", "This listing may have been removed.");
            return;
        }

        Product p = opt.get();
        Long currentUserId = SessionUtil.getUserId(req);
        boolean isOwner = currentUserId != null && currentUserId.equals(p.getSellerId());
        List<Product> related = productDao.findRelated(p.getCategoryId(), p.getId());
        String ctx = req.getContextPath();

        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, p.getTitle(), "browse"));
        out.println("<main class=\"container\">");
        out.println(LayoutView.flashAlerts(req));

        out.println("<nav class=\"breadcrumb\"><a href=\"" + ctx + "/\">Marketplace</a><span>/</span>"
                + "<a href=\"" + ctx + "/products?category=" + p.getCategoryId() + "\">" + Html.esc(p.getCategoryName()) + "</a>"
                + "<span>/</span><span>" + Html.esc(p.getTitle()) + "</span></nav>");

        out.println("<div class=\"details-grid\">");
        out.println("<div class=\"details-media\">");
        if (p.getImagePath() != null && !p.getImagePath().isBlank()) {
            out.println("<img src=\"" + ctx + Html.esc(p.getImagePath()) + "\" alt=\"" + Html.esc(p.getTitle()) + "\">");
        } else {
            out.println("<div class=\"image-placeholder\"><span>No photo uploaded</span></div>");
        }
        out.println("<span class=\"badge " + (p.isSold() ? "badge-sold\">Sold" : "badge-available\">Available") + "</span>");
        out.println("</div>");

        out.println("<aside class=\"details-panel\">");
        out.println("<div class=\"product-top-row\"><span class=\"product-category\">" + Html.esc(p.getCategoryName()) + "</span>"
                + "<span class=\"product-meta\">Posted " + Html.date(p.getCreatedAt()) + "</span></div>");
        out.println("<h1 class=\"details-title\">" + Html.esc(p.getTitle()) + "</h1>");
        out.println("<div class=\"details-price\">" + Html.price(p.getPrice()) + " <span style=\"font-size:1rem;color:var(--muted);font-weight:700;\">ETB</span></div>");

        out.println("<div class=\"details-meta-row\">");
        out.println("<span class=\"badge-cond\">Condition: " + Html.esc(p.getItemCondition() != null ? p.getItemCondition() : "Used") + "</span>");
        if (p.getLocation() != null && !p.getLocation().isBlank()) {
            out.println("<span class=\"badge-cond\">Pickup: " + Html.esc(p.getLocation()) + "</span>");
        }
        out.println("</div>");

        String descText = (p.getDescription() != null && !p.getDescription().isBlank())
                ? Html.esc(p.getDescription())
                : "No extra description provided by the seller.";
        out.println("<p class=\"details-desc\">" + descText + "</p>");

        // Seller + Facebook-style private chat card
        out.println("<section class=\"seller-card\"><h3>Seller &amp; Private Chat</h3>");
        out.println("<div class=\"seller-info-row\"><span class=\"avatar-circle\">" + Html.initial(p.getSellerName()) + "</span>"
                + "<div><div style=\"font-weight:700;\">" + Html.esc(p.getSellerName()) + "</div>"
                + "<div style=\"font-size:0.84rem;color:var(--muted);\">" + Html.esc(p.getSellerEmail()) + "</div></div></div>");

        if (isOwner) {
            out.println("<div class=\"alert alert-warn\" style=\"margin:0 0 12px;\">"
                    + "<span>This is your own listing. Register or sign in with a second student account to test the buyer &ldquo;Is this still available?&rdquo; chat.</span></div>");
            out.println("<div style=\"display:flex;gap:8px;flex-wrap:wrap;\">"
                    + "<a class=\"btn btn-primary btn-full\" href=\"" + ctx + "/seller/edit?id=" + p.getId() + "\">Edit Listing</a>"
                    + "<a class=\"btn btn-secondary btn-full\" href=\"" + ctx + "/chat\">Open My Chats</a>"
                    + "<form class=\"inline-form\" style=\"width:100%;\" method=\"post\" action=\"" + ctx + "/seller/toggle-sold\">"
                    + LayoutView.csrfInput(req)
                    + "<input type=\"hidden\" name=\"id\" value=\"" + p.getId() + "\">"
                    + "<button type=\"submit\" class=\"btn " + (p.isSold() ? "btn-success-outline" : "btn-warning") + " btn-full\">"
                    + (p.isSold() ? "Mark as Available" : "Mark as Sold") + "</button></form></div>");
        } else {
            if (!p.isSold()) {
                out.println("<form class=\"quick-msg-box\" method=\"post\" action=\"" + ctx + "/chat/start\">");
                out.println(LayoutView.csrfInput(req));
                out.println("<input type=\"hidden\" name=\"productId\" value=\"" + p.getId() + "\">");
                out.println("<div style=\"font-size:0.85rem;font-weight:700;margin-bottom:8px;\">Send a message to the seller</div>");
                out.println("<div class=\"quick-chips\">"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"quickMsg\" data-quick-msg=\"Is this still available?\">Is this still available?</button>"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"quickMsg\" data-quick-msg=\"Is the price negotiable?\">Price negotiable?</button>"
                        + "<button type=\"button\" class=\"quick-chip\" data-target-input=\"quickMsg\" data-quick-msg=\"Can we meet on campus today?\">Meet today?</button>"
                        + "</div>");
                out.println("<div class=\"quick-msg-row\">"
                        + "<input id=\"quickMsg\" type=\"text\" name=\"message\" value=\"Is this still available?\" maxlength=\"2000\" required>"
                        + "<button type=\"submit\" class=\"btn btn-primary btn-sm\">Send</button>"
                        + "</div></form>");
            } else {
                out.println("<div class=\"alert alert-warn\" style=\"margin:0 0 12px;\">This item has already been marked as sold.</div>");
            }

            if (p.getSellerPhone() != null && !p.getSellerPhone().isBlank()) {
                out.println("<div class=\"contact-buttons\">");
                out.println("<a class=\"btn btn-success btn-sm\" href=\"tel:" + Html.esc(p.getSellerPhone()) + "\">Call " + Html.esc(p.getSellerPhone()) + "</a>");
                out.println("</div>");
            }
            out.println("<div class=\"safety-tip\">Campus safety tip: Inspect items in person and meet in public places like the library or main gate.</div>");
        }
        out.println("</section></aside></div>");

        if (!related.isEmpty()) {
            out.println("<div class=\"section-header\"><h2 class=\"section-title\">More in " + Html.esc(p.getCategoryName()) + "</h2></div>");
            out.println("<div class=\"product-grid\">");
            for (Product item : related) {
                out.println("<article class=\"product-card\"><a class=\"product-card-link\" href=\"" + ctx + "/products/detail?id=" + item.getId() + "\">");
                out.println("<div class=\"product-image-wrap\">");
                if (item.getImagePath() != null && !item.getImagePath().isBlank()) {
                    out.println("<img src=\"" + ctx + Html.esc(item.getImagePath()) + "\" alt=\"" + Html.esc(item.getTitle()) + "\">");
                } else {
                    out.println("<div class=\"image-placeholder\"><span>No Photo</span></div>");
                }
                out.println("</div><div class=\"product-body\"><span class=\"product-category\">" + Html.esc(item.getCategoryName()) + "</span>"
                        + "<h3 class=\"product-title\">" + Html.esc(item.getTitle()) + "</h3>"
                        + "<div class=\"product-price\">" + Html.price(item.getPrice()) + "<span class=\"currency\">ETB</span></div></div></a></article>");
            }
            out.println("</div>");
        }

        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) return null;
        try { return Long.parseLong(value.trim()); } catch (NumberFormatException e) { return null; }
    }
}
