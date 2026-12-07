package com.haui.UrbanMart.service;

import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.OrderStatus;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.entity.UserRole;
import com.haui.UrbanMart.entity.UserStatus;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.OrderRepository;
import com.haui.UrbanMart.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceTest {

    @Test
    void cannotDeactivateBranchUserWithOrdersRequiringAction() {
        UUID userId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        User user = new User();
        user.setRole(UserRole.BRANCH);
        user.setStatus(UserStatus.ACTIVE);
        Branch branch = new Branch();
        branch.setId(branchId);

        UserRepository userRepository = mock(UserRepository.class);
        BranchRepository branchRepository = mock(BranchRepository.class);
        OrderRepository orderRepository = mock(OrderRepository.class);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(branchRepository.findByAccount_Id(userId)).thenReturn(Optional.of(branch));
        when(orderRepository.existsByBranch_IdAndStatusIn(
                eq(branchId),
                eq(ordersRequiringAction())
        )).thenReturn(true);

        AdminUserService service = service(userRepository, branchRepository, orderRepository);

        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> service.deactivateUser(userId, UUID.randomUUID())
        );

        assertEquals("Đang có đơn hàng tại chi nhánh, không thể tạm khóa", exception.getMessage());
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        verify(userRepository, never()).save(user);
        verify(branchRepository, never()).save(branch);
    }

    private AdminUserService service(
            UserRepository userRepository,
            BranchRepository branchRepository,
            OrderRepository orderRepository
    ) {
        return new AdminUserService(
                userRepository,
                branchRepository,
                orderRepository,
                mock(PasswordEncoder.class)
        );
    }

    private Set<OrderStatus> ordersRequiringAction() {
        return Set.of(
                OrderStatus.PENDING,
                OrderStatus.PROCESSING,
                OrderStatus.SHIPPING,
                OrderStatus.READY_FOR_PICKUP,
                OrderStatus.DELIVERY_FAILED,
                OrderStatus.DELIVERED_PENDING_CONFIRMATION
        );
    }
}
