package com.haui.UrbanMart;

import com.haui.UrbanMart.repository.OrderItemRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.entity.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class UrbanMartApplicationTests {

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private OrderItemRepository orderItemRepository;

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

}
