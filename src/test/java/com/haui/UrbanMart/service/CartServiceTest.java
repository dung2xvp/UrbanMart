package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.CartResponse;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.BranchInventory;
import com.haui.UrbanMart.entity.Cart;
import com.haui.UrbanMart.entity.CartItem;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.CartItemRepository;
import com.haui.UrbanMart.repository.CartRepository;
import com.haui.UrbanMart.repository.ProductRepository;
import com.haui.UrbanMart.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CartServiceTest {

    @Test
    void getCartReturnsItemsAndStockForEachAssignedBranch() {
        UUID userId = UUID.randomUUID();
        UUID cartId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID firstBranchId = UUID.randomUUID();
        UUID secondBranchId = UUID.randomUUID();

        Product product = new Product();
        product.setId(productId);
        product.setName("Milk");
        product.setImageUrl("milk.png");

        Branch firstBranch = new Branch();
        firstBranch.setId(firstBranchId);
        Branch secondBranch = new Branch();
        secondBranch.setId(secondBranchId);

        Cart cart = new Cart();
        cart.setId(cartId);
        CartItem firstItem = cartItem(cart, product, firstBranch, 2);
        CartItem secondItem = cartItem(cart, product, secondBranch, 1);

        CartRepository cartRepository = mock(CartRepository.class);
        CartItemRepository cartItemRepository = mock(CartItemRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        BranchRepository branchRepository = mock(BranchRepository.class);
        ProductRepository productRepository = mock(ProductRepository.class);
        BranchInventoryRepository inventoryRepository =
                mock(BranchInventoryRepository.class);
        ProductPricingService pricingService = mock(ProductPricingService.class);

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(cartId))
                .thenReturn(List.of(firstItem, secondItem));
        when(pricingService.getCurrentPrices(List.of(product)))
                .thenReturn(Map.of(
                        productId,
                        new ProductPrice(
                                new BigDecimal("10.00"),
                                new BigDecimal("8.00"),
                                null,
                                null,
                                null
                        )
                ));
        when(inventoryRepository.findAllByBranchIdAndProduct_IdIn(
                firstBranchId, List.of(productId)
        )).thenReturn(List.of(inventory(product, firstBranch, 5)));
        when(inventoryRepository.findAllByBranchIdAndProduct_IdIn(
                secondBranchId, List.of(productId)
        )).thenReturn(List.of(inventory(product, secondBranch, 1)));

        CartService service = new CartService(
                cartRepository,
                cartItemRepository,
                userRepository,
                branchRepository,
                productRepository,
                inventoryRepository,
                pricingService
        );

        CartResponse response = service.getCart(userId);

        assertEquals(cartId, response.getCartId());
        assertEquals(2, response.getItems().size());
        assertEquals(firstBranchId, response.getItems().get(0).getBranchId());
        assertEquals(5, response.getItems().get(0).getStock());
        assertEquals(secondBranchId, response.getItems().get(1).getBranchId());
        assertEquals(1, response.getItems().get(1).getStock());
        assertEquals(new BigDecimal("24.00"), response.getTotalAmount());
    }

    private CartItem cartItem(Cart cart, Product product, Branch branch, int quantity) {
        CartItem item = new CartItem();
        item.setCart(cart);
        item.setProduct(product);
        item.setBranch(branch);
        item.setQuantity(quantity);
        return item;
    }

    private BranchInventory inventory(Product product, Branch branch, int stock) {
        BranchInventory inventory = new BranchInventory();
        inventory.setProduct(product);
        inventory.setBranch(branch);
        inventory.setStockQuantity(stock);
        return inventory;
    }
}
