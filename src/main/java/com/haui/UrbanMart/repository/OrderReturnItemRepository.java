package com.haui.UrbanMart.repository;

import com.haui.UrbanMart.entity.OrderReturnItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrderReturnItemRepository extends JpaRepository<OrderReturnItem, UUID> {
    List<OrderReturnItem> findAllByOrderReturn_IdOrderByIdAsc(UUID orderReturnId);

    List<OrderReturnItem> findAllByOrderReturn_Order_Id(UUID orderId);
}
