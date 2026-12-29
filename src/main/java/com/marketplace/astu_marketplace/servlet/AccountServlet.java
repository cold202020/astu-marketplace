package com.marketplace.astu_marketplace.servlet;

import com.marketplace.astu_marketplace.config.SessionUtil;
import com.marketplace.astu_marketplace.dao.UserDao;
import com.marketplace.astu_marketplace.model.User;
import com.marketplace.astu_marketplace.view.ErrorView;
import com.marketplace.astu_marketplace.view.Html;
import com.marketplace.astu_marketplace.view.LayoutView;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;

/**
 * Handles /login, /register, and /logout using HttpSession + BCrypt password hashing (Chapter 4).
 */
public class AccountServlet extends HttpServlet {

    private UserDao userDao;
    private BCryptPasswordEncoder encoder;

    @Override
    public void init() {
        this.userDao = new UserDao();
        this.encoder = new BCryptPasswordEncoder();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/register".equals(path)) {
            renderRegister(req, resp, null, "", "", "");
        } else {
            renderLogin(req, resp, null, "");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String path = req.getServletPath();
        try {
            switch (path) {
                case "/login" -> handleLogin(req, resp);
                case "/register" -> handleRegister(req, resp);
                case "/logout" -> handleLogout(req, resp);
                default -> ErrorView.render(req, resp, 404, "Not Found", "Unknown account endpoint.");
            }
        } catch (SQLException e) {
            ErrorView.render(req, resp, 500, "Database Error", "Account operation failed: " + e.getMessage());
        }
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        String email = trim(req.getParameter("email")).toLowerCase(Locale.ROOT);
        String password = req.getParameter("password");

        Optional<User> opt = userDao.findByEmail(email);
        if (opt.isEmpty() || password == null || !encoder.matches(password, opt.get().getPassword())) {
            renderLogin(req, resp, "Invalid email or password. Please try again.", email);
            return;
        }

        User user = opt.get();
        SessionUtil.login(req, user);
        String returnTo = SessionUtil.consumeReturnTo(req);
        if (returnTo != null) {
            resp.sendRedirect(req.getContextPath() + returnTo);
        } else {
            resp.sendRedirect(req.getContextPath() + (user.isAdmin() ? "/admin" : "/"));
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        String fullName = trim(req.getParameter("fullName"));
        String email = trim(req.getParameter("email")).toLowerCase(Locale.ROOT);
        String phone = trim(req.getParameter("phone"));
        String password = req.getParameter("password") == null ? "" : req.getParameter("password");
        String confirm = req.getParameter("confirmPassword") == null ? "" : req.getParameter("confirmPassword");

        if (fullName.length() < 2) {
            renderRegister(req, resp, "Full name must be at least 2 characters.", fullName, email, phone);
            return;
        }
        if (email.isBlank() || !email.contains("@")) {
            renderRegister(req, resp, "Please enter a valid email address.", fullName, email, phone);
            return;
        }
        if (password.length() < 6) {
            renderRegister(req, resp, "Password must be at least 6 characters.", fullName, email, phone);
            return;
        }
        if (!password.equals(confirm)) {
            renderRegister(req, resp, "Passwords do not match.", fullName, email, phone);
            return;
        }
        if (userDao.existsByEmail(email)) {
            renderRegister(req, resp, "An account with this email already exists.", fullName, email, phone);
            return;
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone.isBlank() ? null : phone);
        user.setPassword(encoder.encode(password));
        user.setRole("USER");
        userDao.create(user);

        SessionUtil.flashSuccess(req, "Account created! Please sign in with your email and password.");
        resp.sendRedirect(req.getContextPath() + "/login");
    }

    private void handleLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        SessionUtil.logout(req);
        SessionUtil.flashSuccess(req, "You have been signed out.");
        resp.sendRedirect(req.getContextPath() + "/");
    }

    private void renderLogin(HttpServletRequest req, HttpServletResponse resp, String error, String emailVal) throws IOException {
        String ctx = req.getContextPath();
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Login", "login"));
        out.println("<main class=\"container container-auth\"><div class=\"form-card\">");
        out.println("<div class=\"auth-header\"><h1>Welcome Back</h1><p>Sign in to view details, chat with sellers, and post listings.</p></div>");
        out.println(LayoutView.flashAlerts(req));
        if (error != null) {
            out.println("<div class=\"alert alert-error\"><span>" + Html.esc(error) + "</span></div>");
        }
        out.println("<form method=\"post\" action=\"" + ctx + "/login\">");
        out.println(LayoutView.csrfInput(req));
        out.println("<div class=\"form-group\"><label for=\"email\">Email Address</label>");
        out.println("<input id=\"email\" type=\"email\" name=\"email\" value=\"" + Html.esc(emailVal) + "\" placeholder=\"student@astu.edu.et\" required autofocus></div>");
        out.println("<div class=\"form-group\"><label for=\"password\">Password</label>");
        out.println("<input id=\"password\" type=\"password\" name=\"password\" placeholder=\"Enter your password\" required></div>");
        out.println("<button type=\"submit\" class=\"btn btn-primary btn-full\">Sign In</button></form>");
        out.println("<div class=\"auth-footer\">New to ASTU Marketplace? <a href=\"" + ctx + "/register\">Create an account</a></div>");
        out.println("</div></main>");
        out.println(LayoutView.pageEnd(req));
    }

    private void renderRegister(HttpServletRequest req, HttpServletResponse resp, String error,
                                String fullName, String email, String phone) throws IOException {
        String ctx = req.getContextPath();
        resp.setContentType("text/html;charset=UTF-8");
        PrintWriter out = resp.getWriter();
        out.println(LayoutView.pageStart(req, "Register", "register"));
        out.println("<main class=\"container container-auth\"><div class=\"form-card\">");
        out.println("<div class=\"auth-header\"><h1>Create Account</h1><p>Join ASTU students buying and selling on campus.</p></div>");
        if (error != null) {
            out.println("<div class=\"alert alert-error\"><span>" + Html.esc(error) + "</span></div>");
        }
        out.println("<form method=\"post\" action=\"" + ctx + "/register\">");
        out.println(LayoutView.csrfInput(req));
        out.println("<div class=\"form-group\"><label for=\"fullName\">Full Name <span class=\"required\">*</span></label>");
        out.println("<input id=\"fullName\" type=\"text\" name=\"fullName\" value=\"" + Html.esc(fullName) + "\" placeholder=\"e.g., Abebe Bikila\" required></div>");
        out.println("<div class=\"form-group\"><label for=\"email\">Email Address <span class=\"required\">*</span></label>");
        out.println("<input id=\"email\" type=\"email\" name=\"email\" value=\"" + Html.esc(email) + "\" placeholder=\"student@astu.edu.et\" required></div>");
        out.println("<div class=\"form-group\"><label for=\"phone\">Phone Number (optional)</label>");
        out.println("<input id=\"phone\" type=\"tel\" name=\"phone\" value=\"" + Html.esc(phone) + "\" placeholder=\"e.g., 0911223344\"></div>");
        out.println("<div class=\"form-row\">");
        out.println("<div class=\"form-group\"><label for=\"password\">Password <span class=\"required\">*</span></label>");
        out.println("<input id=\"password\" type=\"password\" name=\"password\" placeholder=\"Min 6 chars\" required></div>");
        out.println("<div class=\"form-group\"><label for=\"confirmPassword\">Confirm Password <span class=\"required\">*</span></label>");
        out.println("<input id=\"confirmPassword\" type=\"password\" name=\"confirmPassword\" placeholder=\"Repeat password\" required></div>");
        out.println("</div>");
        out.println("<button type=\"submit\" class=\"btn btn-primary btn-full\">Create Student Account</button></form>");
        out.println("<div class=\"auth-footer\">Already have an account? <a href=\"" + ctx + "/login\">Sign in</a></div>");
        out.println("</div></main>");
        out.println(LayoutView.pageEnd(req));
    }

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }
}
