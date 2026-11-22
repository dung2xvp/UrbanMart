package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.AddCartItemRequest;
import com.haui.UrbanMart.dto.request.UpdateCartItemRequest;
import com.haui.UrbanMart.dto.response.CartItemResponse;
import com.haui.UrbanMart.dto.response.CartResponse;
import com.haui.UrbanMart.entity.*;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final BranchInventoryRepository branchInventoryRepository;
    private final ProductPricingService productPricingService;

    @Transactional(readOnly = true)
    public CartResponse getCart(UUID userId) {
        return cartRepository.findByUserId(userId)
                .map(this::buildCartResponse)
                .orElseGet(() -> new CartResponse(null, List.of(), 0, BigDecimal.ZERO));
    }
    @Transactional
    public CartResponse addItem(UUID userId, AddCartItemRequest request) {
        Branch branch = validateSellingBranch(request.getBranchId());

        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy saản phẩm"
                ));

        if (product.getStatus() != ProductStatus.ACTIVE) {
            throw new ResourceNotFoundException(
                    "Sản phẩm đã ngừng kinh doanh"
            );
        }

        BranchInventory inventory = branchInventoryRepository
                .findByBranchIdAndProductId(branch.getId(), product.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sản phẩm không được bán tại chi nhánh này"
                ));

        User user = userRepository.findForUpdateById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy người dùng"
                ));
        Cart cart = cartRepository.findForUpdateByUserId(userId)
                .orElseGet(() -> {
                    Cart newCart = new Cart();
                    newCart.setUser(user);
                    return cartRepository.save(newCart);
                });
        CartItem item = cartItemRepository
                .findByCartIdAndBranchIdAndProductId(
                        cart.getId(),
                        branch.getId(),
                        product.getId()
                )
                .orElseGet(() -> {
                    CartItem newItem = new CartItem();
                    newItem.setCart(cart);
                    newItem.setProduct(product);
                    newItem.setBranch(branch);
                    newItem.setQuantity(0);
                    return newItem;
                });
        int updatedQuantity = item.getQuantity() + request.getQuantity();

        if (updatedQuantity > inventory.getStockQuantity()) {
            throw new BadRequestException("Số lượng vượt quá tồn kho hiện tại");
        }

        item.setQuantity(updatedQuantity);
        item.setUnitPrice(productPricingService.getCurrentPrice(product).price());
        cartItemRepository.save(item);

        return buildCartResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(
            UUID userId,
            UUID itemId,
            UpdateCartItemRequest request
    ) {
        userRepository.findForUpdateById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy người dùng"
                ));
        CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy sản phẩm trong giỏ hàng"
                ));

        Branch branch = request.getBranchId() == null
                ? item.getBranch()
                : validateSellingBranch(request.getBranchId());
        UUID branchId = branch.getId();
        UUID productId = item.getProduct().getId();

        BranchInventory inventory = branchInventoryRepository
                .findByBranchIdAndProductId(branchId, productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Sản phẩm hiện không còn được bán tại chi nhánh này"
                ));

        CartItem destinationItem = branchId.equals(item.getBranch().getId())
                ? null
                : cartItemRepository.findByCartIdAndBranchIdAndProductId(
                        item.getCart().getId(),
                        branchId,
                        productId
                ).orElse(null);
        int updatedQuantity = request.getQuantity()
                + (destinationItem == null ? 0 : destinationItem.getQuantity());
        if (updatedQuantity > inventory.getStockQuantity()) {
            throw new BadRequestException(
                    "Số lượng yêu cầu vượt quá tồn kho hiện tại"
            );
        }

        BigDecimal currentPrice = productPricingService.getCurrentPrice(
                item.getProduct()
        ).price();
        if (destinationItem != null) {
            destinationItem.setQuantity(updatedQuantity);
            destinationItem.setUnitPrice(currentPrice);
            cartItemRepository.save(destinationItem);
            cartItemRepository.delete(item);
        } else {
            item.setBranch(branch);
            item.setQuantity(request.getQuantity());
            item.setUnitPrice(currentPrice);
            cartItemRepository.save(item);
        }

        return buildCartResponse(item.getCart());
    }

    @Transactional
    public void removeItem(UUID userId, UUID itemId) {
        userRepository.findForUpdateById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy người dùng"
                ));
        CartItem item = cartItemRepository.findByIdAndCartUserId(itemId, userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy sản phẩm trong giỏ hàng"
                ));

        cartItemRepository.delete(item);
    }

    @Transactional
    public void clearCart(UUID userId) {
        userRepository.findForUpdateById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy người dùng"
                ));
        cartRepository.findForUpdateByUserId(userId)
                .ifPresent(cart ->
                        cartItemRepository.deleteAllByCartId(cart.getId())
                );
    }

    private CartResponse buildCartResponse(Cart cart) {
        List<CartItemResponse> responseItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        List<CartItem> cartItems = cartItemRepository.findAllByCartId(cart.getId());
        if (cartItems.isEmpty()) {
            return new CartResponse(cart.getId(), List.of(), 0, BigDecimal.ZERO);
        }
        List<Product> products = cartItems.stream()
                .map(CartItem::getProduct)
                .collect(Collectors.toMap(
                        Product::getId,
                        product -> product,
                        (first, duplicate) -> first
                ))
                .values()
                .stream()
                .toList();
        Map<UUID, ProductPrice> prices = productPricingService.getCurrentPrices(products);
        Map<UUID, Map<UUID, Integer>> stockByBranchAndProduct = new HashMap<>();
        Map<UUID, List<UUID>> productIdsByBranch = cartItems.stream()
                .collect(Collectors.groupingBy(
                        item -> item.getBranch().getId(),
                        Collectors.mapping(item -> item.getProduct().getId(), Collectors.toList())
                ));
        productIdsByBranch.forEach((branchId, productIds) ->
                stockByBranchAndProduct.put(
                        branchId,
                        branchInventoryRepository
                                .findAllByBranchIdAndProduct_IdIn(branchId, productIds)
                                .stream()
                                .collect(Collectors.toMap(
                                        inventory -> inventory.getProduct().getId(),
                                        BranchInventory::getStockQuantity
                                ))
                )
        );

        for (CartItem item : cartItems) {
            UUID productId = item.getProduct().getId();
            UUID branchId = item.getBranch().getId();
            ProductPrice productPrice = prices.get(productId);
            int stock = stockByBranchAndProduct
                    .getOrDefault(branchId, Map.of())
                    .getOrDefault(productId, 0);
            BigDecimal subtotal = productPrice.price()
                    .multiply(BigDecimal.valueOf(item.getQuantity()));

            responseItems.add(new CartItemResponse(
                    item.getId(),
                    productId,
                    branchId,
                    item.getProduct().getName(),
                    item.getProduct().getImageUrl(),
                    item.getQuantity(),
                    stock,
                    productPrice.basePrice(),
                    productPrice.price(),
                    productPrice.discountPercent(),
                    productPrice.discountStartsAt(),
                    productPrice.discountEndsAt(),
                    subtotal
            ));

            totalAmount = totalAmount.add(subtotal);
        }

        return new CartResponse(
                cart.getId(),
                responseItems,
                responseItems.size(),
                totalAmount
        );
    }

    private Branch validateSellingBranch(UUID branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy chi nhánh"
                ));

        if (branch.getStatus() != BranchStatus.ACTIVE || branch.isWarehouse()) {
            throw new BadRequestException(
                    "Chi nhánh hiện không hoạt động bán hàng"
            );
        }

        return branch;
    }
}
