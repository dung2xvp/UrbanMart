package com.haui.UrbanMart.dto.response;

import java.util.List;
import java.util.UUID;

public record OrderReviewStatusResponse(
        UUID orderId,
        boolean orderReviewed,
        boolean canReviewOrder,
        boolean allItemsReviewed,
        List<Item> items
) {
    public record Item(
            UUID productId,
            boolean reviewed,
            boolean canReview
    ) {
    }
}
