package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.InventoryMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface InventoryMovementRepository
        extends JpaRepository<InventoryMovement, UUID>,
        JpaSpecificationExecutor<InventoryMovement> {

    @Override
    @EntityGraph(attributePaths = {"branch", "product", "performedBy"})
    Page<InventoryMovement> findAll(Specification<InventoryMovement> spec, Pageable pageable);

    List<InventoryMovement> findAllByOrder_IdOrderByCreatedAtAsc(UUID orderId);
}
