package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.dao.CategoryDao;
import com.marketplace.astu_marketplace.dao.ProductDao;
import com.marketplace.astu_marketplace.model.Category;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Landing page and About page routes.
 */
public class HomeServlet extends HttpServlet {

    private ProductDao productDao;
    private CategoryDao categoryDao;

    @Override
    public void init() {
        productDao = new ProductDao();
        categoryDao = new CategoryDao();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String ctx = req.getContextPath();
        if ("/about".equals(req.getServletPath())) {
            resp.setContentType("text/html;charset=UTF-8");
            resp.getWriter().println(LayoutView.pageStart(req, "About", "about"));
            resp.getWriter().println("<main class=\"container container-narrow\"><section class=\"form-card\">");
            resp.getWriter().println("<div class=\"eyebrow\">About ASTU Marketplace</div>");
            resp.getWriter().println("<h1>Simple campus buying and selling</h1>");
            resp.getWriter().println("<p class=\"subtitle\">ASTU Marketplace helps students find useful products nearby and sell items they no longer need.</p>");
            resp.getWriter().println("<p>Browse books, electronics, clothes, furniture, stationery, and other student essentials. Sign in to contact sellers and manage your own listings.</p>");
            resp.getWriter().println("</section></main>");
            resp.getWriter().println(LayoutView.pageEnd(req));
            return;
        }
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Home", "home"));
        out.println("<main class=\"landing-page-new\">");
        renderHero(out, ctx);
        renderCategories(out, ctx);
        renderFeatured(out, ctx);
        renderHowItWorks(out, ctx);
        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private void renderHero(PrintWriter out, String ctx) {
        out.println("<section class=\"landing-hero-new\">");
        out.println("<div class=\"landing-hero-inner\">");
        out.println("<div class=\"landing-copy\">");
        out.println("<div class=\"campus-eyebrow\"><span class=\"eyebrow-check\">&#10003;</span>Verified @astu.edu.et Campus Trade</div>");
        out.println("<h1>Find what you need.<br><span>Sell what you do not.</span></h1>");
        out.println("<p class=\"landing-subcopy\">A trusted student marketplace for Adama Science and Technology University books, electronics, essentials, and services.</p>");
        out.println("<div class=\"landing-actions-new\">");
        out.println("<a class=\"btn landing-primary\" href=\"" + ctx + "/products\">Browse Listings</a>");
        out.println("<a class=\"btn landing-secondary\" href=\"" + ctx + "/seller/new\">Start Selling</a>");
        out.println("</div>");
        out.println("<div class=\"trust-pills\"><span><i>&#9679;</i> Campus Pickup</span><span><i>&#9679;</i> ETB Pricing</span><span><i>&#9679;</i> Verified Students</span></div>");
        out.println("</div>");
        out.println("<div class=\"landing-editorial\">");
        out.println("<div class=\"editorial-card\">");
        out.println("<div class=\"editorial-image\"><img src=\"" + ctx + "/assets/landing-campus.svg\" alt=\"ASTU student marketplace laptop\"><span class=\"editorial-badge\">Popular on Campus</span></div>");
        out.println("<div class=\"editorial-info\"><div><span class=\"editorial-kicker\">Campus Favorites</span><strong>Study smarter, spend less</strong></div>");
        out.println("<div class=\"editorial-chips\"><span>Textbooks</span><span>Tech</span><span>Calculators</span></div></div>");
        out.println("</div></div>");
        out.println("</div></section>");
    }

    private void renderCategories(PrintWriter out, String ctx) {
        out.println("<section class=\"landing-categories-new\" aria-label=\"Popular categories\">");
        out.println("<div class=\"landing-section-inner\">");
        out.println("<div class=\"category-strip\">");
        out.println(categoryLink(ctx, "Textbooks & Notes", "Textbooks", "books"));
        out.println(categoryLink(ctx, "Laptops & Tech", "Electronics", "laptop"));
        out.println(categoryLink(ctx, "Calculators & Lab Gear", "Electronics", "calculator"));
        out.println(categoryLink(ctx, "Dorm & Desk", "Furniture", "desk"));
        out.println(categoryLink(ctx, "Clothing", "Clothes", "clothes"));
        out.println(categoryLink(ctx, "Tutoring & Services", null, "services"));
        out.println("</div></div></section>");
    }

    private String categoryLink(String ctx, String label, String categoryName, String icon) {
        Long id = null;
        if (categoryName != null) {
            try {
                Optional<Category> category = categoryDao.findByNameIgnoreCase(categoryName);
                if (category.isPresent()) id = category.get().getId();
            } catch (SQLException ignored) {}
        }
        String href = id == null
                ? ctx + "/products?q=" + (categoryName == null ? "Tutoring" : categoryName)
                : ctx + "/products?category=" + id;
        return "<a class=\"category-pill-new\" href=\"" + href + "\"><span class=\"category-icon-new " + icon + "\"><span>"
                + categoryGlyph(icon) + "</span></span><strong>" + Html.esc(label) + "</strong></a>";
    }

    private String categoryGlyph(String icon) {
        return switch (icon) {
            case "laptop" -> "&#128187;";
            case "calculator" -> "&#128290;";
            case "desk" -> "&#128722;";
            case "clothes" -> "&#128085;";
            case "services" -> "&#127891;";
            default -> "&#128214;";
        };
    }

    private void renderFeatured(PrintWriter out, String ctx) {
        out.println("<section class=\"featured-listings-new\">");
        out.println("<div class=\"landing-section-inner\"><div class=\"section-heading-new\"><div><span class=\"section-kicker\">Fresh this week</span><h2>Featured Listings</h2></div>");
        out.println("<a href=\"" + ctx + "/products\">View all listings <span>&rarr;</span></a></div>");
        out.println("<div class=\"featured-grid-new\">");

        List<Product> products = new ArrayList<>();
        try {
            for (Product product : productDao.findAll()) {
                if (!product.isSold()) products.add(product);
                if (products.size() == 4) break;
            }
        } catch (SQLException ignored) {}

        if (products.isEmpty()) {
            renderFallbackCards(out, ctx);
        } else {
            for (int i = 0; i < products.size(); i++) {
                Product product = products.get(i);
                String image = fallbackImage(i);
                if (product.getImagePath() != null && !product.getImagePath().isBlank()) {
                    image = ctx + Html.esc(product.getImagePath());
                }
                out.println("<article class=\"featured-card-new\">");
                out.println("<a class=\"featured-card-image\" href=\"" + ctx + "/products/detail?id=" + product.getId() + "\">");
                out.println("<img src=\"" + image + "\" alt=\"" + Html.esc(product.getTitle()) + "\">");
                out.println("<span class=\"condition-badge\">" + Html.esc(product.getItemCondition() == null ? "Used" : product.getItemCondition()) + "</span>");
                out.println("</a>");
                out.println("<div class=\"featured-card-body\"><div class=\"featured-location\">" + Html.esc(product.getLocation() == null ? "Campus pickup" : product.getLocation()) + "</div>");
                out.println("<h3><a href=\"" + ctx + "/products/detail?id=" + product.getId() + "\">" + Html.esc(product.getTitle()) + "</a></h3>");
                out.println("<div class=\"featured-card-foot\"><strong>" + Html.price(product.getPrice()) + " <span>ETB</span></strong>");
                out.println("<a href=\"" + ctx + "/products/detail?id=" + product.getId() + "\">View <span>&rarr;</span></a></div></div>");
                out.println("</article>");
            }
            if (products.size() < 4) {
                String[][] cards = fallbackCards();
                for (int i = products.size(); i < 4; i++) {
                    String[] card = cards[i];
                    out.println("<article class=\"featured-card-new\">");
                    out.println("<div class=\"featured-card-image\"><img src=\"" + ctx + fallbackImage(i) + "\" alt=\"" + Html.esc(card[0]) + "\">");
                    out.println("<span class=\"condition-badge\">" + card[2] + "</span></div>");
                    out.println("<div class=\"featured-card-body\"><div class=\"featured-location\">" + card[3] + "</div>");
                    out.println("<h3>" + Html.esc(card[0]) + "</h3>");
                    out.println("<div class=\"featured-card-foot\"><strong>" + card[1] + " <span>ETB</span></strong>");
                    out.println("<a href=\"" + ctx + "/products\">View <span>&rarr;</span></a></div></div>");
                    out.println("</article>");
                }
            }
        }
        out.println("</div></div></section>");
    }

    private void renderFallbackCards(PrintWriter out, String ctx) {
        String[][] cards = fallbackCards();
        for (int i = 0; i < cards.length; i++) {
            out.println("<article class=\"featured-card-new\">");
            out.println("<div class=\"featured-card-image\"><img src=\"" + ctx + fallbackImage(i) + "\" alt=\"" + Html.esc(cards[i][0]) + "\">");
            out.println("<span class=\"condition-badge\">" + cards[i][2] + "</span></div>");
            out.println("<div class=\"featured-card-body\"><div class=\"featured-location\">" + cards[i][3] + "</div>");
            out.println("<h3>" + Html.esc(cards[i][0]) + "</h3>");
            out.println("<div class=\"featured-card-foot\"><strong>" + cards[i][1] + " <span>ETB</span></strong>");
            out.println("<a href=\"" + ctx + "/products\">View <span>&rarr;</span></a></div></div>");
            out.println("</article>");
        }
    }

    private String[][] fallbackCards() {
        return new String[][]{
                {"Engineering Mechanics Textbook", "1,800", "Like New", "Main Campus", "textbook"},
                {"Scientific Calculator", "900", "Used", "Library Area", "calculator"},
                {"Campus Study Desk", "2,500", "Good", "Boys Dorm", "desk"},
                {"Student Laptop", "28,000", "Good", "Main Campus", "laptop"}
        };
    }

    private String fallbackImage(int index) {
        return switch (index % 4) {
            case 1 -> "/assets/featured-calculator.svg";
            case 2 -> "/assets/featured-desk.svg";
            case 3 -> "/assets/featured-laptop.svg";
            default -> "/assets/featured-textbook.svg";
        };
    }

    private void renderHowItWorks(PrintWriter out, String ctx) {
        out.println("<section class=\"how-it-works-new\">");
        out.println("<div class=\"landing-section-inner\"><div class=\"section-heading-new centered\"><div><span class=\"section-kicker\">Simple on campus</span><h2>How It Works</h2></div></div>");
        out.println("<div class=\"how-grid-new\">");
        out.println("<article><span class=\"how-number\">01</span><div class=\"how-icon\">&#10133;</div><h3>List in 60s</h3><p>Add a photo, price, and pickup location.</p></article>");
        out.println("<article><span class=\"how-number\">02</span><div class=\"how-icon\">&#128205;</div><h3>Meet on Campus</h3><p>Arrange a safe meetup with another verified student.</p></article>");
        out.println("<article><span class=\"how-number\">03</span><div class=\"how-icon\">&#128737;</div><h3>Trade Safely</h3><p>Check the item, agree on ETB pricing, and trade.</p></article>");
        out.println("</div></div></section>");
    }
}
