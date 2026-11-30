package com.haui.UrbanMart.service;

import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.InventoryMovement;
import com.haui.UrbanMart.entity.InventoryMovementType;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.repository.InventoryMovementRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminInventoryAdjustmentServiceTest {

    @Test
    void returnsPaginatedDecreaseDetailsAndNormalizesReasonFilter() {
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID movementId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-11-30T10:15:30+07:00");
        OffsetDateTime from = createdAt.minusDays(1);
        OffsetDateTime to = createdAt.plusDays(1);
        PageRequest pageable = PageRequest.of(
                1,
                5,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        Branch branch = new Branch();
        branch.setId(branchId);
        branch.setName("Chi nhánh Hà Nội");
        Product product = new Product();
        product.setId(productId);
        product.setSku("SKU-001");
        product.setName("Sản phẩm kiểm thử");
        product.setUnit("hộp");
        User actor = new User();
        actor.setId(actorId);
        actor.setFullName("Nhân viên chi nhánh");
        InventoryMovement movement = new InventoryMovement();
        movement.setId(movementId);
        movement.setBranch(branch);
        movement.setProduct(product);
        movement.setPerformedBy(actor);
        movement.setOnHandDelta(-3);
        movement.setReason("EXPIRED");
        movement.setCreatedAt(createdAt);

        InventoryMovementRepository repository = mock(InventoryMovementRepository.class);
        when(repository.findDecreases(
                InventoryMovementType.ADJUSTMENT,
                branchId,
                productId,
                "EXPIRED",
                from,
                to,
                pageable
        )).thenReturn(new PageImpl<>(List.of(movement), pageable, 6));

        var result = new AdminInventoryAdjustmentService(repository).getDecreases(
                branchId,
                productId,
                " EXPIRED ",
                from,
                to,
                pageable
        );

        assertEquals(1, result.content().size());
        assertEquals(1, result.page());
        assertEquals(5, result.size());
        assertEquals(6, result.totalElements());
        assertEquals(2, result.totalPages());
        assertEquals(movementId, result.content().getFirst().movementId());
        assertEquals(branchId, result.content().getFirst().branchId());
        assertEquals("Chi nhánh Hà Nội", result.content().getFirst().branchName());
        assertEquals(productId, result.content().getFirst().productId());
        assertEquals("SKU-001", result.content().getFirst().productSku());
        assertEquals("Sản phẩm kiểm thử", result.content().getFirst().productName());
        assertEquals("hộp", result.content().getFirst().productUnit());
        assertEquals(3, result.content().getFirst().quantityReduced());
        assertEquals("EXPIRED", result.content().getFirst().reason());
        assertEquals(actorId, result.content().getFirst().performedById());
        assertEquals("Nhân viên chi nhánh", result.content().getFirst().performedByName());
        assertEquals(createdAt, result.content().getFirst().createdAt());
        verify(repository).findDecreases(
                InventoryMovementType.ADJUSTMENT,
                branchId,
                productId,
                "EXPIRED",
                from,
                to,
                pageable
        );
    }

    @Test
    void rejectsTimeRangeWithStartAfterEndBeforeQueryingRepository() {
        InventoryMovementRepository repository = mock(InventoryMovementRepository.class);
        OffsetDateTime from = OffsetDateTime.parse("2026-12-02T00:00:00Z");
        OffsetDateTime to = from.minusDays(1);

        assertThrows(
                BadRequestException.class,
                () -> new AdminInventoryAdjustmentService(repository).getDecreases(
                        null,
                        null,
                        null,
                        from,
                        to,
                        PageRequest.of(0, 20)
                )
        );

        verifyNoInteractions(repository);
    }
}
