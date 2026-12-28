package com.marketplace.astu_marketplace.controller;
import com.marketplace.astu_marketplace.dto.ProductForm;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.model.User;
import com.marketplace.astu_marketplace.service.SellerService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/seller")
public class SellerController {

    private final SellerService sellerService;

    public SellerController(SellerService sellerService) {
        this.sellerService = sellerService;
    }

    @GetMapping
    public String sellerHome() {
        return "redirect:/seller/products";
    }

    @GetMapping("/products")
    public String myListings(Principal principal, Model model) {
        User seller = sellerService.getCurrentSeller(principal.getName());
        List<Product> products = sellerService.getSellerProducts(seller);

        long soldCount = products.stream().filter(product -> product.isSold()).count();
        long activeCount = products.size() - soldCount;

        model.addAttribute("seller", seller);
        model.addAttribute("products", products);
        model.addAttribute("totalCount", products.size());
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("soldCount", soldCount);
        return "seller/listings";
    }

    @GetMapping("/products/new")
    public String showCreateForm(Model model) {
        prepareFormModel(model, new ProductForm(), false, null, null);
        return "seller/form";
    }

    @PostMapping("/products")
    public String createProduct(@Valid @ModelAttribute("productForm") ProductForm form,
                                BindingResult bindingResult,
                                @RequestParam(value = "image", required = false) MultipartFile imageFile,
                                Principal principal,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            prepareFormModel(model, form, false, null, null);
            return "seller/form";
        }

        try {
            User seller = sellerService.getCurrentSeller(principal.getName());
            sellerService.createProduct(form, imageFile, seller);
            redirectAttributes.addFlashAttribute("successMessage", "Product posted successfully.");
            return "redirect:/seller/products";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            prepareFormModel(model, form, false, null, null);
            return "seller/form";
        }
    }

    @GetMapping("/products/{id}/edit")
    public String showEditForm(@PathVariable Long id,
                               Principal principal,
                               Model model,
                               RedirectAttributes redirectAttributes) {
        try {
            User seller = sellerService.getCurrentSeller(principal.getName());
            Product product = sellerService.getOwnedProduct(id, seller);
            prepareFormModel(model, ProductForm.fromProduct(product), true, product.getId(), product.getImagePath());
            return "seller/form";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/seller/products";
        }
    }

    @PostMapping("/products/{id}/edit")
    public String updateProduct(@PathVariable Long id,
                                @Valid @ModelAttribute("productForm") ProductForm form,
                                BindingResult bindingResult,
                                @RequestParam(value = "image", required = false) MultipartFile imageFile,
                                Principal principal,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User seller = sellerService.getCurrentSeller(principal.getName());
        String currentImagePath;
        try {
            currentImagePath = sellerService.getOwnedProduct(id, seller).getImagePath();
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/seller/products";
        }

        if (bindingResult.hasErrors()) {
            prepareFormModel(model, form, true, id, currentImagePath);
            return "seller/form";
        }

        try {
            sellerService.updateProduct(id, form, imageFile, seller);
            redirectAttributes.addFlashAttribute("successMessage", "Product updated successfully.");
            return "redirect:/seller/products";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            prepareFormModel(model, form, true, id, currentImagePath);
            return "seller/form";
        }
    }

    @PostMapping("/products/{id}/toggle-sold")
    public String toggleSold(@PathVariable Long id,
                             Principal principal,
                             RedirectAttributes redirectAttributes) {
        try {
            User seller = sellerService.getCurrentSeller(principal.getName());
            Product updated = sellerService.toggleSoldStatus(id, seller);
            String message = updated.isSold()
                    ? "Product marked as sold."
                    : "Product marked as available again.";
            redirectAttributes.addFlashAttribute("successMessage", message);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/seller/products";
    }

    @PostMapping("/products/{id}/delete")
    public String deleteProduct(@PathVariable Long id,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {
        try {
            User seller = sellerService.getCurrentSeller(principal.getName());
            sellerService.deleteProduct(id, seller);
            redirectAttributes.addFlashAttribute("successMessage", "Product deleted.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/seller/products";
    }

    private void prepareFormModel(Model model,
                                  ProductForm form,
                                  boolean editing,
                                  Long productId,
                                  String currentImagePath) {
        model.addAttribute("productForm", form);
        model.addAttribute("categories", sellerService.getAllCategories());
        model.addAttribute("editing", editing);
        model.addAttribute("productId", productId);
        model.addAttribute("currentImagePath", currentImagePath);
    }
}
