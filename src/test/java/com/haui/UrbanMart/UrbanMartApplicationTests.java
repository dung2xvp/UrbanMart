package com.haui.UrbanMart;

import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.service.AdminInventoryAdjustmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class UrbanMartApplicationTests {

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private OrderItemRepository orderItemRepository;

	@Autowired
	private AdminInventoryAdjustmentService adminInventoryAdjustmentService;

	@Test
	void contextLoads() {
	}

	@Test
	void dashboardRepositoryQueriesRunAgainstPostgres() {
		UUID branchId = UUID.randomUUID();
		OffsetDateTime start = OffsetDateTime.parse("2026-01-01T00:00:00Z");
		OffsetDateTime end = start.plusDays(1);

		assertEquals(0, orderRepository.sumCompletedRevenue(
				branchId, OrderStatus.COMPLETED, start, end
		).signum());
		assertEquals(0L, orderRepository.countByBranch_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
				branchId, start, end
		));
		assertEquals(0L, orderRepository.getDailyOrderStatistics(
				branchId, OrderStatus.COMPLETED, OrderStatus.CANCELLED, start, end
		).getTotalOrders());
		assertTrue(orderItemRepository.findHourlyRevenue(branchId, start, end).isEmpty());
		assertTrue(orderItemRepository.findTopSellingProducts(
				branchId, start, end, 5
		).isEmpty());
	}

	@Test
	void branchOrdersQueryAcceptsNullFiltersOnPostgres() {
		assertTrue(orderRepository.findBranchOrders(
				UUID.randomUUID(), null, null, null, PageRequest.of(0, 20)
		).isEmpty());
	}

	@Test
	void inventoryDecreasesQueryAcceptsNullAndPopulatedFiltersOnPostgres() {
		PageRequest pageable = PageRequest.of(
				0,
				20,
				Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
		);
		OffsetDateTime start = OffsetDateTime.parse("2026-01-01T00:00:00Z");
		OffsetDateTime end = start.plusDays(1);

		assertNotNull(adminInventoryAdjustmentService.getDecreases(
				null, null, null, null, null, pageable
		));
		assertNotNull(adminInventoryAdjustmentService.getDecreases(
				null, null, null, start, null, pageable
		));
		assertNotNull(adminInventoryAdjustmentService.getDecreases(
				null, null, null, null, end, pageable
		));
		assertTrue(adminInventoryAdjustmentService.getDecreases(
				UUID.randomUUID(), UUID.randomUUID(), "EXPIRED", start, end, pageable
		).content().isEmpty());
	}

}
