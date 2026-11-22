package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.BranchInventoryLotRequest;
import com.haui.UrbanMart.dto.request.CreateStockRequestRequest;
import com.haui.UrbanMart.dto.request.StockRequestApprovalItemRequest;
import com.haui.UrbanMart.dto.request.StockRequestApprovalRequest;
import com.haui.UrbanMart.dto.request.StockRequestClosureRequest;
import com.haui.UrbanMart.dto.request.StockRequestItemWriteRequest;
import com.haui.UrbanMart.dto.response.BranchInventoryLotResponse;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.entity.BranchStatus;
import com.haui.UrbanMart.entity.Product;
import com.haui.UrbanMart.entity.ProductStatus;
import com.haui.UrbanMart.entity.StockRequest;
import com.haui.UrbanMart.entity.StockRequestItem;
import com.haui.UrbanMart.entity.StockRequestStatus;
import com.haui.UrbanMart.entity.User;
import com.haui.UrbanMart.exception.BadRequestException;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.ProductRepository;
import com.haui.UrbanMart.repository.StockRequestItemRepository;
import com.haui.UrbanMart.repository.StockRequestRepository;
import com.haui.UrbanMart.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockRequestServiceTest {

    private final BranchRepository branchRepository = mock(BranchRepository.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final StockRequestRepository stockRequestRepository =
            mock(StockRequestRepository.class);
    private final StockRequestItemRepository stockRequestItemRepository =
            mock(StockRequestItemRepository.class);
    private final BranchInventoryService branchInventoryService =
            mock(BranchInventoryService.class);

    private StockRequestService service;

    @BeforeEach
    void setUp() {
        service = new StockRequestService(
                branchRepository,
                productRepository,
                userRepository,
                stockRequestRepository,
                stockRequestItemRepository,
                branchInventoryService
        );
    }

    @Test
    void branchCanCreatePendingRequestForActiveProducts() {
        Branch branch = request(StockRequestStatus.PENDING).getBranch();
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setName("Product A");
        product.setStatus(ProductStatus.ACTIVE);
        when(branchRepository.findByAccount_Id(branch.getAccount().getId()))
                .thenReturn(Optional.of(branch));
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(stockRequestRepository.save(any(StockRequest.class))).thenAnswer(invocation -> {
            StockRequest saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var result = service.createForBranch(
                branch.getId(),
                branch.getAccount().getId(),
                new CreateStockRequestRequest(
                        "  Cần bổ sung  ",
                        List.of(new StockRequestItemWriteRequest(product.getId(), 4))
                )
        );

        assertEquals(StockRequestStatus.PENDING, result.status());
        assertEquals("Cần bổ sung", result.reason());
        assertEquals(4, result.items().getFirst().requestedQuantity());
        verify(stockRequestRepository).save(any(StockRequest.class));
    }

    @Test
    void approvalCannotExceedRequestedQuantity() {
        StockRequest request = request(StockRequestStatus.PENDING);
        StockRequestItem item = item(request, 5, 0, 0);
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findAllByStockRequest_Id(request.getId()))
                .thenReturn(List.of(item));

        assertThrows(BadRequestException.class, () -> service.approve(
                request.getId(),
                UUID.randomUUID(),
                new StockRequestApprovalRequest(
                        null,
                        List.of(new StockRequestApprovalItemRequest(item.getId(), 6))
                )
        ));
        verify(userRepository, never()).findById(any());
    }

    @Test
    void approvalRecordsAdminAndApprovedQuantity() {
        StockRequest request = request(StockRequestStatus.PENDING);
        StockRequestItem item = item(request, 5, 0, 0);
        User admin = user("Admin");
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findAllByStockRequest_Id(request.getId()))
                .thenReturn(List.of(item));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        var result = service.approve(
                request.getId(),
                admin.getId(),
                new StockRequestApprovalRequest(
                        "  Duyệt một phần  ",
                        List.of(new StockRequestApprovalItemRequest(item.getId(), 3))
                )
        );

        assertEquals(StockRequestStatus.APPROVED, result.status());
        assertEquals(3, result.items().getFirst().approvedQuantity());
        assertEquals("Duyệt một phần", request.getAdminNote());
        assertEquals(admin, request.getReviewedBy());
        verify(stockRequestItemRepository).saveAll(List.of(item));
    }

    @Test
    void receiptUpdatesInventoryAndCompletesRequestOnlyWhenFullyReceived() {
        StockRequest request = request(StockRequestStatus.APPROVED);
        StockRequestItem item = item(request, 5, 3, 0);
        Branch branch = request.getBranch();
        when(branchRepository.findByAccount_Id(branch.getAccount().getId()))
                .thenReturn(Optional.of(branch));
        when(stockRequestItemRepository.findById(item.getId()))
                .thenReturn(Optional.of(item));
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findForUpdateByIdAndRequestId(
                item.getId(), request.getId()
        )).thenReturn(Optional.of(item));
        when(branchInventoryService.receiveOwnLotForRequest(
                branch.getId(),
                branch.getAccount().getId(),
                receipt(item, 3),
                item
        )).thenReturn(new BranchInventoryLotResponse(
                UUID.randomUUID(), item.getProduct().getId(),
                item.getProduct().getName(), 3, LocalDate.now(), null
        ));
        when(stockRequestItemRepository.findAllByStockRequest_Id(request.getId()))
                .thenReturn(List.of(item));

        service.receive(
                branch.getId(),
                branch.getAccount().getId(),
                receipt(item, 3)
        );

        assertEquals(3, item.getReceivedQuantity());
        assertEquals(StockRequestStatus.COMPLETED, request.getStatus());
        verify(branchInventoryService).receiveOwnLotForRequest(
                branch.getId(),
                branch.getAccount().getId(),
                receipt(item, 3),
                item
        );
        verify(stockRequestItemRepository).save(item);
    }

    @Test
    void receiptCannotExceedApprovedRemainder() {
        StockRequest request = request(StockRequestStatus.APPROVED);
        StockRequestItem item = item(request, 5, 3, 2);
        Branch branch = request.getBranch();
        when(branchRepository.findByAccount_Id(branch.getAccount().getId()))
                .thenReturn(Optional.of(branch));
        when(stockRequestItemRepository.findById(item.getId()))
                .thenReturn(Optional.of(item));
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findForUpdateByIdAndRequestId(
                item.getId(), request.getId()
        )).thenReturn(Optional.of(item));

        assertThrows( BadRequestException.class, () -> service.receive(
                branch.getId(),
                branch.getAccount().getId(),
                receipt(item, 2)
        ));
        assertEquals(2, item.getReceivedQuantity());
        verify(branchInventoryService, never()).receiveOwnLotForRequest(
                any(), any(), any(), any()
        );
    }

    @Test
    void partialReceiptKeepsRequestOpenUntilApprovedQuantityIsReceived() {
        StockRequest request = request(StockRequestStatus.APPROVED);
        StockRequestItem item = item(request, 5, 5, 0);
        Branch branch = request.getBranch();
        when(branchRepository.findByAccount_Id(branch.getAccount().getId()))
                .thenReturn(Optional.of(branch));
        when(stockRequestItemRepository.findById(item.getId()))
                .thenReturn(Optional.of(item));
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findForUpdateByIdAndRequestId(
                item.getId(), request.getId()
        )).thenReturn(Optional.of(item));
        when(branchInventoryService.receiveOwnLotForRequest(
                eq(branch.getId()),
                eq(branch.getAccount().getId()),
                eq(receipt(item, 2)),
                eq(item)
        )).thenReturn(new BranchInventoryLotResponse(
                UUID.randomUUID(), item.getProduct().getId(),
                item.getProduct().getName(), 2, LocalDate.now(), null
        ));
        when(stockRequestItemRepository.findAllByStockRequest_Id(request.getId()))
                .thenReturn(List.of(item));

        service.receive(branch.getId(), branch.getAccount().getId(), receipt(item, 2));

        assertEquals(2, item.getReceivedQuantity());
        assertEquals(StockRequestStatus.PARTIALLY_RECEIVED, request.getStatus());
    }

    @Test
    void rejectedRequestCannotReceiveStock() {
        StockRequest request = request(StockRequestStatus.REJECTED);
        StockRequestItem item = item(request, 5, 5, 0);
        Branch branch = request.getBranch();
        when(branchRepository.findByAccount_Id(branch.getAccount().getId()))
                .thenReturn(Optional.of(branch));
        when(stockRequestItemRepository.findById(item.getId()))
                .thenReturn(Optional.of(item));
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(stockRequestItemRepository.findForUpdateByIdAndRequestId(
                item.getId(), request.getId()
        )).thenReturn(Optional.of(item));

        assertThrows(ConflictException.class, () -> service.receive(
                branch.getId(),
                branch.getAccount().getId(),
                receipt(item, 1)
        ));
        verify(branchInventoryService, never()).receiveOwnLotForRequest(
                any(), any(), any(), any()
        );
    }

    @Test
    void adminCanClosePartiallyReceivedRequestWithReason() {
        StockRequest request = request(StockRequestStatus.PARTIALLY_RECEIVED);
        StockRequestItem item = item(request, 5, 5, 2);
        User admin = user("Admin");
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(stockRequestItemRepository.findAllByStockRequest_Id(request.getId()))
                .thenReturn(List.of(item));

        var result = service.close(
                request.getId(),
                admin.getId(),
                new StockRequestClosureRequest("Nhà cung cấp giao thiếu")
        );

        assertEquals(StockRequestStatus.CLOSED, result.status());
        assertEquals(2, result.items().getFirst().receivedQuantity());
        assertEquals("Nhà cung cấp giao thiếu", result.closeNote());
        assertEquals(admin.getId(), result.closedById());
    }

    @Test
    void approvalCannotBeRepeatedAfterReview() {
        StockRequest request = request(StockRequestStatus.APPROVED);
        when(stockRequestRepository.findForUpdateById(request.getId()))
                .thenReturn(Optional.of(request));
        assertThrows(ConflictException.class, () -> service.approve(
                request.getId(),
                UUID.randomUUID(),
                new StockRequestApprovalRequest(null, List.of())
        ));
        verify(stockRequestItemRepository, never())
                .findAllByStockRequest_Id(request.getId());
    }

    private StockRequest request(StockRequestStatus status) {
        Branch branch = new Branch();
        branch.setId(UUID.randomUUID());
        branch.setName("Branch A");
        branch.setStatus(BranchStatus.ACTIVE);
        branch.setAccount(user("Branch account"));

        StockRequest request = new StockRequest();
        request.setId(UUID.randomUUID());
        request.setBranch(branch);
        request.setRequestedBy(branch.getAccount());
        request.setStatus(status);
        request.setReason("Restock");
        return request;
    }

    private StockRequestItem item(
            StockRequest request,
            int requested,
            int approved,
            int received
    ) {
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setName("Product A");
        product.setSku("SKU-1");
        product.setStatus(ProductStatus.ACTIVE);
        StockRequestItem item = new StockRequestItem();
        item.setId(UUID.randomUUID());
        item.setStockRequest(request);
        item.setProduct(product);
        item.setRequestedQuantity(requested);
        item.setApprovedQuantity(approved);
        item.setReceivedQuantity(received);
        return item;
    }

    private User user(String name) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName(name);
        return user;
    }

    private BranchInventoryLotRequest receipt(StockRequestItem item, int quantity) {
        return new BranchInventoryLotRequest(
                item.getProduct().getId(), quantity, item.getId(), LocalDate.now()
        );
    }
}
