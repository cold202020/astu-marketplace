package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.config.AppConfig;
import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.CategoryDao;
import com.marketplace.astu_marketplace.dao.ChatDao;
import com.marketplace.astu_marketplace.dao.ProductDao;
import com.marketplace.astu_marketplace.dao.UserDao;
import com.marketplace.astu_marketplace.model.Category;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.model.User;
import com.marketplace.astu_marketplace.service.ImageStorageService;
import com.marketplace.astu_marketplace.view.ErrorView;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Admin Dashboard: manage users, moderate products, manage categories, and view Servlet/System info.
 */
public class AdminServlet extends HttpServlet {

    private UserDao userDao;
    private ProductDao productDao;
    private CategoryDao categoryDao;
    private ChatDao chatDao;
    private ImageStorageService imageStorage;

    @Override
    public void init() {
        this.userDao = new UserDao();
        this.productDao = new ProductDao();
        this.categoryDao = new CategoryDao();
        this.chatDao = new ChatDao();
        this.imageStorage = new ImageStorageService();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        try {
            renderDashboard(req, resp);
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        String ctx = req.getContextPath();
        Long currentUserId = SessionUtil.getUserId(req);
        try {
            switch (pathInfo == null ? "" : pathInfo) {
                case "/users/toggle-role" -> {
                    Long id = parseLong(req.getParameter("id"));
                    if (id == null || id.equals(currentUserId)) {
                        SessionUtil.flashError(req, "You cannot change your own role.");
                    } else {
                        Optional<User> opt = userDao.findById(id);
                        if (opt.isPresent()) {
                            String next = opt.get().isAdmin() ? "USER" : "ADMIN";
                            userDao.updateRole(id, next);
                            SessionUtil.flashSuccess(req, "Updated role for " + opt.get().getEmail() + " to " + next + ".");
                        }
                    }
                    resp.sendRedirect(ctx + "/admin?tab=users");
                }
                case "/users/delete" -> {
                    Long id = parseLong(req.getParameter("id"));
                    if (id == null || id.equals(currentUserId)) {
                        SessionUtil.flashError(req, "You cannot delete your own signed-in account.");
                    } else {
                        List<Product> theirProducts = productDao.findBySeller(id);
                        userDao.delete(id);
                        theirProducts.forEach(p -> imageStorage.deleteQuietly(p.getImagePath()));
                        SessionUtil.flashSuccess(req, "User account and their listings were deleted.");
                    }
                    resp.sendRedirect(ctx + "/admin?tab=users");
                }
                case "/products/toggle-sold" -> {
                    Long id = parseLong(req.getParameter("id"));
                    boolean nowSold = productDao.toggleSold(id, null);
                    SessionUtil.flashSuccess(req, nowSold ? "Listing marked as Sold." : "Listing marked as Available.");
                    resp.sendRedirect(ctx + "/admin?tab=products");
                }
                case "/products/delete" -> {
                    Long id = parseLong(req.getParameter("id"));
                    Optional<Product> opt = (id == null) ? Optional.empty() : productDao.findById(id);
                    if (opt.isPresent()) {
                        productDao.delete(id, null);
                        imageStorage.deleteQuietly(opt.get().getImagePath());
                        SessionUtil.flashSuccess(req, "Inappropriate listing removed.");
                    }
                    resp.sendRedirect(ctx + "/admin?tab=products");
                }
                case "/categories/add" -> {
                    String name = trim(req.getParameter("name"));
                    if (name.length() < 2 || name.length() > 60) {
                        SessionUtil.flashError(req, "Category name must be between 2 and 60 characters.");
                    } else if (categoryDao.findByNameIgnoreCase(name).isPresent()) {
                        SessionUtil.flashError(req, "Category '" + name + "' already exists.");
                    } else {
                        categoryDao.create(name);
                        SessionUtil.flashSuccess(req, "Category added.");
                    }
                    resp.sendRedirect(ctx + "/admin?tab=categories");
                }
                case "/categories/rename" -> {
                    Long id = parseLong(req.getParameter("id"));
                    String name = trim(req.getParameter("name"));
                    Optional<Category> conflict = categoryDao.findByNameIgnoreCase(name);
                    if (id == null || name.length() < 2 || name.length() > 60) {
                        SessionUtil.flashError(req, "Invalid category name.");
                    } else if (conflict.isPresent() && !conflict.get().getId().equals(id)) {
                        SessionUtil.flashError(req, "Another category with that name already exists.");
                    } else {
                        categoryDao.rename(id, name);
                        SessionUtil.flashSuccess(req, "Category renamed.");
                    }
                    resp.sendRedirect(ctx + "/admin?tab=categories");
                }
                case "/categories/delete" -> {
                    Long id = parseLong(req.getParameter("id"));
                    if (id != null) {
                        long used = productDao.countByCategory(id);
                        if (used > 0) {
                            SessionUtil.flashError(req, "Cannot delete category while " + used + " product(s) use it.");
                        } else {
                            categoryDao.delete(id);
                            SessionUtil.flashSuccess(req, "Category deleted.");
                        }
                    }
                    resp.sendRedirect(ctx + "/admin?tab=categories");
                }
                default -> ErrorView.render(req, resp, 404, "Not Found", "Unknown admin endpoint.");
            }
        } catch (IllegalArgumentException e) {
            SessionUtil.flashError(req, e.getMessage());
            resp.sendRedirect(ctx + "/admin");
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    private void renderDashboard(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        String tab = req.getParameter("tab");
        if (tab == null || tab.isBlank()) tab = "overview";
        String ctx = req.getContextPath();

        long totalUsers = userDao.countAll();
        long adminCount = userDao.countByRole("ADMIN");
        long totalProducts = productDao.countAll();
        long availableProducts = productDao.countAvailable();
        long soldProducts = productDao.countSold();
        long totalCategories = categoryDao.countAll();
        long totalConversations = chatDao.countConversations();
        long totalMessages = chatDao.countMessages();

        List<User> users = userDao.findAll();
        List<Product> products = productDao.findAll();
        List<Category> categories = categoryDao.findAll();

        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Admin Dashboard", "admin"));
        out.println("<main class=\"container\">");
        out.println("<div class=\"page-header\"><div><div class=\"eyebrow\">Administration</div><h1>Admin Dashboard</h1>"
                + "<p class=\"subtitle\">Manage student accounts, moderate listings, maintain categories, and inspect system info.</p></div>"
                + "<a class=\"btn btn-secondary\" href=\"" + ctx + "/\">View Marketplace</a></div>");
        out.println(LayoutView.flashAlerts(req));

        out.println("<section class=\"stats-grid\">");
        out.println("<div class=\"stat-card\"><div><div class=\"stat-label\">Total Users</div><div class=\"stat-value\">" + totalUsers + "</div></div></div>");
        out.println("<div class=\"stat-card stat-active\"><div><div class=\"stat-label\">Available Listings</div><div class=\"stat-value\">" + availableProducts + "</div></div></div>");
        out.println("<div class=\"stat-card stat-sold\"><div><div class=\"stat-label\">Sold Listings</div><div class=\"stat-value\">" + soldProducts + "</div></div></div>");
        out.println("<div class=\"stat-card stat-warn\"><div><div class=\"stat-label\">Categories</div><div class=\"stat-value\">" + totalCategories + "</div></div></div>");
        out.println("<div class=\"stat-card\"><div><div class=\"stat-label\">Chat Threads</div><div class=\"stat-value\">" + totalConversations + "</div></div></div>");
        out.println("</section>");

        out.println("<nav class=\"tabs\">"
                + tabLink(ctx, "overview", "Overview", tab)
                + tabLink(ctx, "users", "Users (" + totalUsers + ")", tab)
                + tabLink(ctx, "products", "Products (" + totalProducts + ")", tab)
                + tabLink(ctx, "categories", "Categories (" + totalCategories + ")", tab)
                + tabLink(ctx, "system", "System Info", tab)
                + "</nav>");

        if ("overview".equals(tab) || "users".equals(tab)) {
            out.println("<section class=\"panel-card\"><div class=\"panel-header\"><h2>Student Accounts</h2>"
                    + "<span style=\"font-size:0.84rem;color:var(--muted);font-weight:600;\">" + adminCount + " admin(s)</span></div>");
            out.println("<div class=\"table-scroll\"><table><thead><tr><th>Name</th><th>Email</th><th>Phone</th><th>Role</th><th>Joined</th><th>Actions</th></tr></thead><tbody>");
            for (User u : users) {
                out.println("<tr><td style=\"font-weight:600;\">" + Html.esc(u.getFullName()) + "</td>"
                        + "<td>" + Html.esc(u.getEmail()) + "</td>"
                        + "<td>" + Html.esc(u.getPhone() != null ? u.getPhone() : "-") + "</td>"
                        + "<td><span class=\"badge badge-inline " + (u.isAdmin() ? "badge-admin" : "badge-user") + "\">" + Html.esc(u.getRole()) + "</span></td>"
                        + "<td>" + Html.date(u.getCreatedAt()) + "</td>"
                        + "<td><div class=\"table-actions\">"
                        + "<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/admin/users/toggle-role\">" + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + u.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-secondary btn-sm\">" + (u.isAdmin() ? "Make User" : "Make Admin") + "</button></form>"
                        + "<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/admin/users/delete\" onsubmit=\"return confirm('Delete this user and all their listings?');\">" + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + u.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-danger btn-sm\">Delete</button></form></div></td></tr>");
            }
            out.println("</tbody></table></div></section>");
        }

        if ("overview".equals(tab) || "products".equals(tab)) {
            out.println("<section class=\"panel-card\"><div class=\"panel-header\"><h2>Product Listings Moderation</h2>"
                    + "<span style=\"font-size:0.84rem;color:var(--muted);font-weight:600;\">" + totalProducts + " total</span></div>");
            out.println("<div class=\"table-scroll\"><table><thead><tr><th>Photo</th><th>Title</th><th>Category</th><th>Price</th><th>Seller</th><th>Status</th><th>Actions</th></tr></thead><tbody>");
            if (products.isEmpty()) {
                out.println("<tr><td colspan=\"7\" style=\"text-align:center;color:var(--muted);padding:26px;\">No listings yet.</td></tr>");
            }
            for (Product p : products) {
                out.println("<tr><td>" + (p.getImagePath() != null
                        ? "<img class=\"table-thumb\" src=\"" + ctx + Html.esc(p.getImagePath()) + "\" alt=\"\">"
                        : "<span style=\"color:var(--muted);font-size:0.8rem;\">None</span>") + "</td>"
                        + "<td><a href=\"" + ctx + "/products/detail?id=" + p.getId() + "\" style=\"font-weight:600;color:var(--text);text-decoration:none;\">" + Html.esc(p.getTitle()) + "</a></td>"
                        + "<td>" + Html.esc(p.getCategoryName()) + "</td>"
                        + "<td style=\"font-weight:700;white-space:nowrap;\">" + Html.price(p.getPrice()) + " ETB</td>"
                        + "<td>" + Html.esc(p.getSellerEmail()) + "</td>"
                        + "<td><span class=\"badge badge-inline " + (p.isSold() ? "badge-sold\">Sold" : "badge-available\">Available") + "</span></td>"
                        + "<td><div class=\"table-actions\">"
                        + "<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/admin/products/toggle-sold\">" + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + p.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-warning btn-sm\">" + (p.isSold() ? "Mark Available" : "Mark Sold") + "</button></form>"
                        + "<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/admin/products/delete\" onsubmit=\"return confirm('Remove this listing permanently?');\">" + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + p.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-danger btn-sm\">Remove</button></form></div></td></tr>");
            }
            out.println("</tbody></table></div></section>");
        }

        if ("overview".equals(tab) || "categories".equals(tab)) {
            out.println("<section class=\"panel-card\"><div class=\"panel-header\"><h2>Manage Categories</h2></div>");
            out.println("<form class=\"category-add-form\" method=\"post\" action=\"" + ctx + "/admin/categories/add\">"
                    + LayoutView.csrfInput(req)
                    + "<input type=\"text\" name=\"name\" maxlength=\"60\" placeholder=\"New category name (e.g., Sports, Dorm Gear)\" required>"
                    + "<button type=\"submit\" class=\"btn btn-primary\">+ Add Category</button></form>");
            out.println("<div class=\"table-scroll\"><table><thead><tr><th>ID</th><th>Category Name / Rename</th><th>Action</th></tr></thead><tbody>");
            for (Category c : categories) {
                out.println("<tr><td>" + c.getId() + "</td><td>"
                        + "<form class=\"rename-form\" method=\"post\" action=\"" + ctx + "/admin/categories/rename\">"
                        + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + c.getId() + "\">"
                        + "<input type=\"text\" name=\"name\" value=\"" + Html.esc(c.getName()) + "\" maxlength=\"60\" required>"
                        + "<button type=\"submit\" class=\"btn btn-secondary btn-sm\">Save</button></form></td>"
                        + "<td><form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/admin/categories/delete\" onsubmit=\"return confirm('Delete this category?');\">"
                        + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + c.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-danger btn-sm\">Delete</button></form></td></tr>");
            }
            out.println("</tbody></table></div></section>");
        }

        if ("overview".equals(tab) || "system".equals(tab)) {
            HttpSession session = req.getSession(false);
            out.println("<section class=\"panel-card\"><div class=\"panel-header\"><h2>System &amp; Servlet Session Information</h2></div>");
            out.println("<div class=\"info-grid\">");
            out.println(infoItem("Servlet Container", getServletContext().getServerInfo()));
            out.println(infoItem("Java Version", System.getProperty("java.version")));
            out.println(infoItem("Database URL", AppConfig.dbUrl()));
            out.println(infoItem("Upload Directory", AppConfig.uploadRoot().toString()));
            out.println(infoItem("Chat Messages Stored", String.valueOf(totalMessages)));
            if (session != null) {
                out.println(infoItem("Current JSESSIONID", session.getId()));
                out.println(infoItem("Session Created", Instant.ofEpochMilli(session.getCreationTime()).toString()));
                out.println(infoItem("Last Accessed", Instant.ofEpochMilli(session.getLastAccessedTime()).toString()));
            }
            out.println("</div></section>");
        }

        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private String tabLink(String ctx, String id, String label, String activeTab) {
        return "<a class=\"tab-link" + (id.equals(activeTab) ? " active" : "") + "\" href=\""
                + ctx + "/admin?tab=" + id + "\">" + Html.esc(label) + "</a>";
    }

    private String infoItem(String label, String value) {
        return "<div class=\"info-item\"><div class=\"info-label\">" + Html.esc(label)
                + "</div><div class=\"info-value\">" + Html.esc(value) + "</div></div>";
    }

    private Long parseLong(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { return null; }
    }

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }
}
