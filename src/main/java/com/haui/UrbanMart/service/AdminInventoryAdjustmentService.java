package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.InventoryDecreaseResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.InventoryMovementType;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.InventoryMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminInventoryAdjustmentService {

    private final InventoryMovementRepository inventoryMovementRepository;

    @Transactional(readOnly = true)
    public PageResponse<InventoryDecreaseResponse> getDecreases(
            UUID branchId,
            UUID productId,
            String reason,
            OffsetDateTime from,
            OffsetDateTime to,
            Pageable pageable
    ) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException(
                    "Thời gian bắt đầu không được sau thời gian kết thúc"
            );
        }

        String normalizedReason = reason == null || reason.isBlank()
                ? null
                : reason.trim();
        Page<InventoryDecreaseResponse> results = inventoryMovementRepository.findDecreases(
                InventoryMovementType.ADJUSTMENT,
                branchId,
                productId,
                normalizedReason,
                from,
                to,
                pageable
        ).map(InventoryDecreaseResponse::from);
        return PageResponse.from(results);
    }
}
