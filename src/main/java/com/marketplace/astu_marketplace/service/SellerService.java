package com.marketplace.astu_marketplace.service;

import com.marketplace.astu_marketplace.dto.ProductForm;
import com.marketplace.astu_marketplace.model.Category;
import com.marketplace.astu_marketplace.model.Product;
import com.marketplace.astu_marketplace.model.User;
import com.marketplace.astu_marketplace.repository.CategoryRepository;
import com.marketplace.astu_marketplace.repository.ProductRepository;
import com.marketplace.astu_marketplace.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SellerService {

    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024; // 5 MB
    private static final String UPLOAD_URL_PREFIX = "/uploads/";

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".gif"
    );

    private static final Map<String, String> CONTENT_TYPE_TO_EXTENSION = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp",
            "image/gif", ".gif"
    );

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final Path uploadRoot;

    public SellerService(ProductRepository productRepository,
                         CategoryRepository categoryRepository,
                         UserRepository userRepository,
                         @Value("${app.upload.dir:uploads}") String uploadDir) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public User getCurrentSeller(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("Logged-in user account was not found."));
    }

    public List<Product> getSellerProducts(User seller) {
        return productRepository.findBySellerOrderByCreatedAtDesc(seller);
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAllByOrderByNameAsc();
    }

    public Product getOwnedProduct(Long productId, User seller) {
        return productRepository.findByIdAndSeller(productId, seller)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Product not found or you do not have permission to manage it."));
    }

    @Transactional
    public Product createProduct(ProductForm form, MultipartFile imageFile, User seller) {
        Category category = findCategoryOrThrow(form.getCategoryId());

        Product product = new Product();
        product.setTitle(form.getTitle().trim());
        product.setDescription(trimToNull(form.getDescription()));
        product.setPrice(form.getPrice());
        product.setCategory(category);
        product.setSeller(seller);
        product.setSold(false);

        if (hasUploadedFile(imageFile)) {
            product.setImagePath(saveImage(imageFile));
        }

        return productRepository.save(product);
    }

    @Transactional
    public Product updateProduct(Long productId, ProductForm form, MultipartFile imageFile, User seller) {
        Product product = getOwnedProduct(productId, seller);
        Category category = findCategoryOrThrow(form.getCategoryId());

        product.setTitle(form.getTitle().trim());
        product.setDescription(trimToNull(form.getDescription()));
        product.setPrice(form.getPrice());
        product.setCategory(category);

        String previousImage = product.getImagePath();
        if (hasUploadedFile(imageFile)) {
            String newImage = saveImage(imageFile);
            product.setImagePath(newImage);
            Product saved = productRepository.save(product);
            deleteImageQuietly(previousImage);
            return saved;
        }

        return productRepository.save(product);
    }

    @Transactional
    public Product toggleSoldStatus(Long productId, User seller) {
        Product product = getOwnedProduct(productId, seller);
        product.setSold(!product.isSold());
        return productRepository.save(product);
    }

    @Transactional
    public void deleteProduct(Long productId, User seller) {
        Product product = getOwnedProduct(productId, seller);
        String imagePath = product.getImagePath();
        productRepository.delete(product);
        deleteImageQuietly(imagePath);
    }

    private Category findCategoryOrThrow(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Selected category does not exist."));
    }

    private boolean hasUploadedFile(MultipartFile file) {
        return file != null && !file.isEmpty();
    }

    private String saveImage(MultipartFile file) {
        if (file.getSize() > MAX_IMAGE_SIZE_BYTES) {
            throw new IllegalArgumentException("Image file must be 5 MB or smaller.");
        }

        String contentType = file.getContentType();
        if (contentType == null || !CONTENT_TYPE_TO_EXTENSION.containsKey(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Only JPG, PNG, WEBP, and GIF images are allowed.");
        }

        String extension = extractSafeExtension(file.getOriginalFilename(), contentType);
        String storedFilename = UUID.randomUUID() + extension;

        try {
            Files.createDirectories(uploadRoot);
            Path targetPath = uploadRoot.resolve(storedFilename).normalize();
            if (!targetPath.startsWith(uploadRoot)) {
                throw new IllegalArgumentException("Invalid upload path.");
            }
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return UPLOAD_URL_PREFIX + storedFilename;
        } catch (IOException e) {
            throw new IllegalStateException("Could not save product image. Please try again.", e);
        }
    }

    private String extractSafeExtension(String originalFilename, String contentType) {
        if (originalFilename != null) {
            int dotIndex = originalFilename.lastIndexOf('.');
            if (dotIndex >= 0) {
                String ext = originalFilename.substring(dotIndex).toLowerCase(Locale.ROOT);
                if (ALLOWED_EXTENSIONS.contains(ext)) {
                    return ext;
                }
            }
        }
        return CONTENT_TYPE_TO_EXTENSION.get(contentType.toLowerCase(Locale.ROOT));
    }

    private void deleteImageQuietly(String imagePath) {
        if (imagePath == null || !imagePath.startsWith(UPLOAD_URL_PREFIX)) {
            return;
        }
        String filename = imagePath.substring(UPLOAD_URL_PREFIX.length());
        if (filename.isBlank()) {
            return;
        }
        try {
            Path targetPath = uploadRoot.resolve(filename).normalize();
            if (targetPath.startsWith(uploadRoot)) {
                Files.deleteIfExists(targetPath);
            }
        } catch (IOException ignored) {
            // Best-effort cleanup so a missing file never breaks deleting/updating a listing.
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
