package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.InventoryDecreaseResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.entity.InventoryMovement;
import com.haui.UrbanMart.entity.InventoryMovementType;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.InventoryMovementRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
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
        Specification<InventoryMovement> specification = buildDecreaseSpecification(
                branchId,
                productId,
                normalizedReason,
                from,
                to
        );
        Page<InventoryDecreaseResponse> results = inventoryMovementRepository
                .findAll(specification, pageable)
                .map(InventoryDecreaseResponse::from);
        return PageResponse.from(results);
    }

    private Specification<InventoryMovement> buildDecreaseSpecification(
            UUID branchId,
            UUID productId,
            String reason,
            OffsetDateTime from,
            OffsetDateTime to
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(
                    root.get("movementType"),
                    InventoryMovementType.ADJUSTMENT
            ));
            predicates.add(criteriaBuilder.lessThan(root.get("onHandDelta"), 0));
            if (branchId != null) {
                predicates.add(criteriaBuilder.equal(root.get("branch").get("id"), branchId));
            }
            if (productId != null) {
                predicates.add(criteriaBuilder.equal(root.get("product").get("id"), productId));
            }
            if (reason != null) {
                predicates.add(criteriaBuilder.equal(root.get("reason"), reason));
            }
            if (from != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }
}
