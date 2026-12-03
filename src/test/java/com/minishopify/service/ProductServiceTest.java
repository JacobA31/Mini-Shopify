package com.minishopify.service;

import com.minishopify.dto.ProductDetails;
import com.minishopify.dto.ProductForm;
import com.minishopify.exception.ProductNotFoundException;
import com.minishopify.model.Product;
import com.minishopify.model.Shop;
import com.minishopify.repository.ProductRepository;
import com.minishopify.repository.ShopRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ShopRepository shopRepository;

    @InjectMocks
    private ProductService productService;

    private ProductForm validForm() {
        ProductForm form = new ProductForm();
        form.setName("Dark Roast ");
        form.setDescription("Fresh beans");
        form.setPrice(new BigDecimal("12.50"));
        form.setInventory(5);
        return form;
    }

    @Test
    void addProduct() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        when(shopRepository.findById(1L)).thenReturn(Optional.of(shop));
        when(productRepository.save(any(Product.class)))
            .thenAnswer(invocation -> (Product) invocation.getArgument(0));

        Product saved = productService.addProduct(1L, validForm());

        assertEquals("Dark Roast", saved.getName());
        assertEquals("Fresh beans", saved.getDescription());
        assertEquals(0, new BigDecimal("12.50").compareTo(saved.getPrice()));
        assertEquals(5, saved.getInventory());
        assertSame(shop, saved.getShop());
        verify(productRepository).save(saved);
    }

    @Test
    void addProductToMissingShop() {
        when(shopRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
            () -> productService.addProduct(99L, validForm()));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void getProductsForShop() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        Product product = new Product(shop, "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        when(productRepository.findByShopId(1L)).thenReturn(List.of(product));

        assertEquals(List.of(product), productService.getProductsForShop(1L));
    }

    private Shop shopWithId(Long id) {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        ReflectionTestUtils.setField(shop, "id", id);
        return shop;
    }

    @Test
    void updateProduct() {
        Shop shop = shopWithId(1L);
        Product product = new Product(shop, "Old Name", "Old description", new BigDecimal("5.00"), 1);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        Product updated = productService.updateProduct(1L, 7L, validForm());

        assertSame(product, updated);
        assertEquals("Dark Roast", updated.getName());
        assertEquals("Fresh beans", updated.getDescription());
        assertEquals(0, new BigDecimal("12.50").compareTo(updated.getPrice()));
        assertEquals(5, updated.getInventory());
        assertSame(shop, updated.getShop());
    }

    @Test
    void productOfAnotherShopIsNotFound() {
        Product product = new Product(shopWithId(2L), "Old Name", "Old description", new BigDecimal("5.00"), 1);
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));

        assertThrows(ProductNotFoundException.class,
            () -> productService.updateProduct(1L, 7L, validForm()));

        assertEquals("Old Name", product.getName());
    }

    @Test
    void addProductWithImageStoresBytesAndContentType() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        when(shopRepository.findById(1L)).thenReturn(Optional.of(shop));
        when(productRepository.save(any(Product.class)))
            .thenAnswer(invocation -> (Product) invocation.getArgument(0));
        byte[] bytes = {1, 2, 3, 4};
        ProductForm form = validForm();
        form.setImage(new MockMultipartFile("image", "beans.png", "IMAGE/PNG", bytes));

        Product saved = productService.addProduct(1L, form);

        assertTrue(saved.hasImage());
        assertArrayEquals(bytes, saved.getImage());
        assertEquals("image/png", saved.getImageContentType());
    }

    @Test
    void updateProductWithNewImageReplacesTheOldOne() {
        Product product = new Product(shopWithId(1L), "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        product.setImage(new byte[] {1, 2, 3}, "image/png");
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));
        byte[] newBytes = {9, 8, 7};
        ProductForm form = validForm();
        form.setImage(new MockMultipartFile("image", "new.jpg", "image/jpeg", newBytes));

        Product updated = productService.updateProduct(1L, 7L, form);

        assertArrayEquals(newBytes, updated.getImage());
        assertEquals("image/jpeg", updated.getImageContentType());
    }

    @Test
    void updateProductWithoutNewImageKeepsTheCurrentOne() {
        Product product = new Product(shopWithId(1L), "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        byte[] currentBytes = {1, 2, 3};
        product.setImage(currentBytes, "image/png");
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));
        ProductForm form = validForm();
        form.setImage(new MockMultipartFile("image", "", "application/octet-stream", new byte[0]));

        Product updated = productService.updateProduct(1L, 7L, form);

        assertArrayEquals(currentBytes, updated.getImage());
        assertEquals("image/png", updated.getImageContentType());
    }

    @Test
    void updateProductWithRemoveImageChecked() {
        Product product = new Product(shopWithId(1L), "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        product.setImage(new byte[] {1, 2, 3}, "image/png");
        when(productRepository.findById(7L)).thenReturn(Optional.of(product));
        ProductForm form = validForm();
        form.setRemoveImage(true);

        Product updated = productService.updateProduct(1L, 7L, form);

        assertFalse(updated.hasImage());
        assertNull(updated.getImageContentType());
    }

    @Test
    void getProductWithImageReturnsTheProduct() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        Product product = new Product(shop, "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        product.setImage(new byte[] {1, 2, 3}, "image/png");
        when(productRepository.findByIdAndShopId(5L, 1L)).thenReturn(Optional.of(product));

        assertSame(product, productService.getProductWithImage(1L, 5L));
    }

    @Test
    void getProductWithImageThrowsWhenProductHasNoImage() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        Product product = new Product(shop, "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        when(productRepository.findByIdAndShopId(5L, 1L)).thenReturn(Optional.of(product));

        assertThrows(NoSuchElementException.class,
            () -> productService.getProductWithImage(1L, 5L));
    }

    @Test
    void getProductDetailsReturnsTheProductWithItsShopAndPicture() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        Product product = new Product(shop, "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 5);
        product.setImage(new byte[] {1, 2, 3}, "image/png");
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));

        ProductDetails details = productService.getProductDetails(5L);

        assertEquals("Dark Roast", details.getName());
        assertEquals("Fresh beans", details.getDescription());
        assertEquals(0, new BigDecimal("12.50").compareTo(details.getPrice()));
        assertEquals(5, details.getInventory());
        assertEquals("Coffee Corner", details.getShopName());
        assertTrue(details.hasImage());
        assertTrue(details.isInStock());
    }

    @Test
    void getProductDetailsForProductWithoutPictureHasNoImage() {
        Shop shop = new Shop("Coffee Corner", "Fresh coffee");
        Product product = new Product(shop, "Dark Roast", "Fresh beans", new BigDecimal("12.50"), 0);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));

        ProductDetails details = productService.getProductDetails(5L);

        assertFalse(details.hasImage());
        assertFalse(details.isInStock());
    }

    @Test
    void getProductDetailsThrowsWhenProductDoesNotExist() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ProductNotFoundException.class, () -> productService.getProductDetails(99L));
    }
}
