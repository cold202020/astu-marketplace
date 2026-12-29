package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.CategoryDao;
import com.marketplace.astu_marketplace.dao.ProductDao;
import com.marketplace.astu_marketplace.model.Category;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.service.ImageStorageService;
import com.marketplace.astu_marketplace.view.ErrorView;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Seller dashboard & product management:
 * - Post product (title, price, category, condition, location, description, optional picture)
 * - Edit post after posting
 * - Single toggle button: Mark as Sold <-> Mark as Available
 * - Delete listing
 */
@MultipartConfig(maxFileSize = 5_242_880, maxRequestSize = 6_291_456, fileSizeThreshold = 0)
public class SellerServlet extends HttpServlet {

    private static final List<String> CONDITIONS = List.of("New", "Like New", "Good", "Used");

    private ProductDao productDao;
    private CategoryDao categoryDao;
    private ImageStorageService imageStorage;

    @Override
    public void init() {
        this.productDao = new ProductDao();
        this.categoryDao = new CategoryDao();
        this.imageStorage = new ImageStorageService();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        try {
            if (pathInfo == null || "/".equals(pathInfo) || "/products".equals(pathInfo)) {
                renderListings(req, resp);
            } else if ("/new".equals(pathInfo)) {
                renderForm(req, resp, new Product(), false, null);
            } else if ("/edit".equals(pathInfo)) {
                Long sellerId = SessionUtil.getUserId(req);
                Long id = parseLong(req.getParameter("id"));
                Optional<Product> opt = (id == null) ? Optional.empty() : productDao.findByIdAndSeller(id, sellerId);
                if (opt.isEmpty()) {
                    SessionUtil.flashError(req, "Product not found or you do not own this listing.");
                    resp.sendRedirect(req.getContextPath() + "/seller");
                    return;
                }
                renderForm(req, resp, opt.get(), true, null);
            } else {
                ErrorView.render(req, resp, 404, "Page Not Found", "Seller page does not exist.");
            }
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        Long sellerId = SessionUtil.getUserId(req);
        try {
            if ("/new".equals(pathInfo)) {
                handleSave(req, resp, sellerId, null);
            } else if ("/edit".equals(pathInfo)) {
                Long id = parseLong(req.getParameter("id"));
                if (id == null) {
                    SessionUtil.flashError(req, "Invalid product ID.");
                    resp.sendRedirect(req.getContextPath() + "/seller");
                    return;
                }
                handleSave(req, resp, sellerId, id);
            } else if ("/toggle-sold".equals(pathInfo)) {
                Long id = parseLong(req.getParameter("id"));
                boolean nowSold = productDao.toggleSold(id, sellerId);
                SessionUtil.flashSuccess(req, nowSold ? "Product marked as Sold." : "Product marked as Available again.");
                resp.sendRedirect(req.getContextPath() + "/seller");
            } else if ("/delete".equals(pathInfo)) {
                Long id = parseLong(req.getParameter("id"));
                Optional<Product> existing = productDao.findByIdAndSeller(id, sellerId);
                if (existing.isPresent()) {
                    productDao.delete(id, sellerId);
                    imageStorage.deleteQuietly(existing.get().getImagePath());
                    SessionUtil.flashSuccess(req, "Product deleted.");
                } else {
                    SessionUtil.flashError(req, "Product not found or access denied.");
                }
                resp.sendRedirect(req.getContextPath() + "/seller");
            } else {
                ErrorView.render(req, resp, 404, "Not Found", "Unknown seller action.");
            }
        } catch (IllegalArgumentException e) {
            SessionUtil.flashError(req, e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/seller");
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", e.getMessage());
        }
    }

    private void handleSave(HttpServletRequest req, HttpServletResponse resp, Long sellerId, Long editId)
            throws SQLException, IOException, ServletException {
        boolean editing = editId != null;
        Product product = new Product();
        String previousImage = null;

        if (editing) {
            Optional<Product> opt = productDao.findByIdAndSeller(editId, sellerId);
            if (opt.isEmpty()) {
                SessionUtil.flashError(req, "Product not found or you do not own this listing.");
                resp.sendRedirect(req.getContextPath() + "/seller");
                return;
            }
            product = opt.get();
            previousImage = product.getImagePath();
        }

        String title = trim(req.getParameter("title"));
        String description = trim(req.getParameter("description"));
        String priceRaw = trim(req.getParameter("price"));
        Long categoryId = parseLong(req.getParameter("categoryId"));
        String condition = trim(req.getParameter("itemCondition"));
        String location = trim(req.getParameter("location"));
        boolean removeImage = "true".equalsIgnoreCase(req.getParameter("removeImage"));

        product.setTitle(title);
        product.setDescription(description.isBlank() ? null : description);
        product.setCategoryId(categoryId);
        product.setItemCondition(condition.isBlank() ? null : condition);
        product.setLocation(location.isBlank() ? null : location);
        product.setSellerId(sellerId);

        if (title.isBlank() || title.length() > 160) {
            renderForm(req, resp, product, editing, "Title is required (max 160 characters).");
            return;
        }
        BigDecimal price;
        try {
            price = new BigDecimal(priceRaw);
            if (price.compareTo(BigDecimal.ZERO) <= 0 || price.compareTo(new BigDecimal("99999999.99")) > 0) {
                throw new NumberFormatException();
            }
            product.setPrice(price);
        } catch (NumberFormatException e) {
            renderForm(req, resp, product, editing, "Please enter a valid price greater than 0.");
            return;
        }
        if (categoryId == null || categoryDao.findById(categoryId).isEmpty()) {
            renderForm(req, resp, product, editing, "Please select a valid category.");
            return;
        }
        if (!CONDITIONS.contains(condition)) {
            renderForm(req, resp, product, editing, "Please select the product condition (New, Like New, Good, or Used).");
            return;
        }
        if (description.length() > 1000) {
            renderForm(req, resp, product, editing, "Description must be at most 1000 characters.");
            return;
        }

        // Optional image upload
        String newImagePath = null;
        try {
            Part imagePart = req.getPart("image");
            if (imagePart != null && imagePart.getSize() > 0) {
                newImagePath = imageStorage.save(imagePart);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            renderForm(req, resp, product, editing, e.getMessage());
            return;
        }

        if (newImagePath != null) {
            product.setImagePath(newImagePath);
        } else if (removeImage) {
            product.setImagePath(null);
        }

        if (editing) {
            productDao.update(product);
            if ((newImagePath != null || removeImage) && previousImage != null) {
                imageStorage.deleteQuietly(previousImage);
            }
            SessionUtil.flashSuccess(req, "Product updated successfully.");
        } else {
            product.setSold(false);
            productDao.create(product);
            SessionUtil.flashSuccess(req, "Product posted successfully.");
        }

        resp.sendRedirect(req.getContextPath() + "/seller");
    }

    private void renderListings(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        Long sellerId = SessionUtil.getUserId(req);
        List<Product> products = productDao.findBySeller(sellerId);
        long soldCount = products.stream().filter(Product::isSold).count();
        long activeCount = products.size() - soldCount;
        String ctx = req.getContextPath();

        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "My Listings", "listings"));
        out.println("<main class=\"container\">");
        out.println("<div class=\"page-header\"><div><div class=\"eyebrow\">Seller Dashboard</div><h1>My Listings</h1>"
                + "<p class=\"subtitle\">Manage your items for sale, edit prices, and toggle Sold / Available.</p></div>"
                + "<a class=\"btn btn-primary\" href=\"" + ctx + "/seller/new\">+ Post New Product</a></div>");
        out.println(LayoutView.flashAlerts(req));

        out.println("<section class=\"stats-grid\">");
        out.println("<div class=\"stat-card\"><div><div class=\"stat-label\">Total Listings</div><div class=\"stat-value\">" + products.size() + "</div></div></div>");
        out.println("<div class=\"stat-card stat-active\"><div><div class=\"stat-label\">Available</div><div class=\"stat-value\">" + activeCount + "</div></div></div>");
        out.println("<div class=\"stat-card stat-sold\"><div><div class=\"stat-label\">Sold</div><div class=\"stat-value\">" + soldCount + "</div></div></div>");
        out.println("</section>");

        if (products.isEmpty()) {
            out.println("<section class=\"empty-state\"><h2>No products posted yet</h2>"
                    + "<p>Start selling textbooks, electronics, clothes, or stationery to fellow ASTU students.</p>"
                    + "<a class=\"btn btn-primary\" href=\"" + ctx + "/seller/new\">Post Your First Product</a></section>");
        } else {
            out.println("<section class=\"product-grid\">");
            for (Product p : products) {
                out.println("<article class=\"product-card" + (p.isSold() ? " is-sold" : "") + "\">");
                out.println("<a class=\"product-card-link\" href=\"" + ctx + "/products/detail?id=" + p.getId() + "\">");
                out.println("<div class=\"product-image-wrap\">");
                if (p.getImagePath() != null && !p.getImagePath().isBlank()) {
                    out.println("<img src=\"" + ctx + Html.esc(p.getImagePath()) + "\" alt=\"" + Html.esc(p.getTitle()) + "\">");
                } else {
                    out.println("<div class=\"image-placeholder\"><span>No Photo</span></div>");
                }
                out.println("<span class=\"badge " + (p.isSold() ? "badge-sold\">Sold" : "badge-available\">Available") + "</span>");
                out.println("</div><div class=\"product-body\">");
                out.println("<div class=\"product-top-row\"><span class=\"product-category\">" + Html.esc(p.getCategoryName()) + "</span>"
                        + "<span class=\"product-meta\">" + Html.date(p.getCreatedAt()) + "</span></div>");
                out.println("<h3 class=\"product-title\">" + Html.esc(p.getTitle()) + "</h3>");
                out.println("<div class=\"product-price\">" + Html.price(p.getPrice()) + "<span class=\"currency\">ETB</span></div>");
                if (p.getDescription() != null) {
                    out.println("<p class=\"product-desc\">" + Html.esc(p.getDescription()) + "</p>");
                }
                out.println("</div></a>");

                // Actions: Edit + ONE Mark Sold / Mark Available toggle button + Delete
                out.println("<div class=\"product-actions\">");
                out.println("<a class=\"btn btn-secondary btn-sm btn-edit\" href=\"" + ctx + "/seller/edit?id=" + p.getId() + "\">Edit</a>");
                out.println("<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/seller/toggle-sold\">"
                        + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + p.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-sm " + (p.isSold() ? "btn-success-outline" : "btn-warning") + "\">"
                        + (p.isSold() ? "Mark Available" : "Mark Sold") + "</button></form>");
                out.println("<form class=\"inline-form\" method=\"post\" action=\"" + ctx + "/seller/delete\" "
                        + "onsubmit=\"return confirm('Delete this listing permanently?');\">"
                        + LayoutView.csrfInput(req)
                        + "<input type=\"hidden\" name=\"id\" value=\"" + p.getId() + "\">"
                        + "<button type=\"submit\" class=\"btn btn-danger btn-sm\">Delete</button></form>");
                out.println("</div></article>");
            }
            out.println("</section>");
        }

        out.println("</main>");
        out.println(LayoutView.pageEnd(req));
    }

    private void renderForm(HttpServletRequest req, HttpServletResponse resp, Product p, boolean editing, String error)
            throws SQLException, IOException {
        List<Category> categories = categoryDao.findAll();
        String ctx = req.getContextPath();
        String csrf = SessionUtil.getOrCreateCsrfToken(req);
        String encCsrf = URLEncoder.encode(csrf, StandardCharsets.UTF_8);
        String action = editing
                ? ctx + "/seller/edit?id=" + p.getId() + "&_csrf=" + encCsrf
                : ctx + "/seller/new?_csrf=" + encCsrf;

        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, editing ? "Edit Product" : "Post Product", editing ? "listings" : "post"));
        out.println("<main class=\"container container-narrow\">");
        out.println("<div class=\"page-header\"><div><div class=\"eyebrow\">" + (editing ? "Update Listing" : "New Listing") + "</div>"
                + "<h1>" + (editing ? "Edit Product" : "Post a Product") + "</h1>"
                + "<p class=\"subtitle\">Fill in your product details. Photo is optional.</p></div>"
                + "<a class=\"btn btn-secondary\" href=\"" + ctx + "/seller\">&larr; My Listings</a></div>");

        if (error != null) {
            out.println("<div class=\"alert alert-error\"><span>" + Html.esc(error) + "</span></div>");
        }
        if (categories.isEmpty()) {
            out.println("<div class=\"alert alert-warn\"><span>No categories exist yet. Ask the admin to add categories first.</span></div>");
        }

        out.println("<div class=\"form-card\"><form method=\"post\" enctype=\"multipart/form-data\" action=\"" + action + "\">");
        out.println(LayoutView.csrfInput(req));

        out.println("<div class=\"form-group\"><label for=\"title\">Product Title <span class=\"required\">*</span></label>");
        out.println("<input id=\"title\" type=\"text\" name=\"title\" maxlength=\"160\" value=\"" + Html.esc(p.getTitle()) + "\" placeholder=\"e.g., Calculus Textbook (8th Edition)\" required></div>");

        out.println("<div class=\"form-row\">");
        out.println("<div class=\"form-group\"><label for=\"price\">Price (ETB) <span class=\"required\">*</span></label>");
        out.println("<input id=\"price\" type=\"number\" name=\"price\" step=\"0.01\" min=\"0.01\" value=\""
                + (p.getPrice() != null ? p.getPrice().toPlainString() : "") + "\" placeholder=\"0.00\" required></div>");

        out.println("<div class=\"form-group\"><label for=\"categoryId\">Category <span class=\"required\">*</span></label>");
        out.println("<select id=\"categoryId\" name=\"categoryId\" required><option value=\"\">Select a category</option>");
        for (Category c : categories) {
            String sel = (p.getCategoryId() != null && p.getCategoryId().equals(c.getId())) ? " selected" : "";
            out.println("<option value=\"" + c.getId() + "\"" + sel + ">" + Html.esc(c.getName()) + "</option>");
        }
        out.println("</select></div></div>");

        out.println("<div class=\"form-row\">");
        out.println("<div class=\"form-group\"><label for=\"itemCondition\">Condition <span class=\"required\">*</span></label>"
                + "<select id=\"itemCondition\" name=\"itemCondition\" required>"
                + "<option value=\"\">Select condition (New or Used)</option>");
        String currentCond = editing ? p.getItemCondition() : (p.getItemCondition() != null && CONDITIONS.contains(p.getItemCondition()) ? p.getItemCondition() : "");
        for (String cond : CONDITIONS) {
            out.println("<option value=\"" + cond + "\"" + (cond.equals(currentCond) ? " selected" : "") + ">" + cond + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"form-group\"><label for=\"location\">Campus Pickup Spot (optional)</label>");
        out.println("<input id=\"location\" type=\"text\" name=\"location\" maxlength=\"120\" value=\"" + Html.esc(p.getLocation()) + "\" placeholder=\"e.g., Main Gate, Library, Dorm Block 5\"></div>");
        out.println("</div>");

        out.println("<div class=\"form-group\"><div class=\"label-row\"><label for=\"description\">Description (optional)</label>"
                + "<span class=\"char-counter\" id=\"descCounter\">0 / 1000</span></div>");
        out.println("<textarea id=\"description\" name=\"description\" maxlength=\"1000\" placeholder=\"Describe condition, specs, edition, etc...\">"
                + Html.esc(p.getDescription()) + "</textarea></div>");

        out.println("<div class=\"form-group\"><label for=\"image\">" + (editing ? "Replace Picture (optional)" : "Product Picture (optional)") + "</label>");
        out.println("<div class=\"upload-zone\" id=\"uploadZone\">"
                + "<input id=\"image\" type=\"file\" name=\"image\" accept=\"image/jpeg,image/png,image/webp,image/gif\">"
                + "<div style=\"font-weight:700;\">Click to choose or drag a photo here</div>"
                + "<div style=\"font-size:0.82rem;color:var(--muted);margin-top:4px;\">JPG, PNG, WEBP, or GIF &middot; max 5 MB</div></div>");

        boolean hasImg = p.getImagePath() != null && !p.getImagePath().isBlank();
        out.println("<div class=\"image-preview-box\" id=\"previewBox\" style=\"" + (hasImg ? "" : "display:none;") + "\">"
                + "<img id=\"imagePreview\" src=\"" + (hasImg ? ctx + Html.esc(p.getImagePath()) : "") + "\" alt=\"Preview\"></div>");
        if (editing && hasImg) {
            out.println("<label style=\"display:inline-flex;align-items:center;gap:6px;margin-top:10px;font-weight:500;\">"
                    + "<input type=\"checkbox\" name=\"removeImage\" value=\"true\"> Remove current picture</label>");
        }
        out.println("</div>");

        out.println("<div class=\"form-actions\">"
                + "<button type=\"submit\" class=\"btn btn-primary\"" + (categories.isEmpty() ? " disabled" : "") + ">"
                + (editing ? "Save Changes" : "Post Product") + "</button>"
                + "<a class=\"btn btn-secondary\" href=\"" + ctx + "/seller\">Cancel</a></div>");
        out.println("</form></div></main>");
        out.println(LayoutView.pageEnd(req));
    }

    private Long parseLong(String v) {
        if (v == null || v.isBlank()) return null;
        try { return Long.parseLong(v.trim()); } catch (NumberFormatException e) { return null; }
    }

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }
}
