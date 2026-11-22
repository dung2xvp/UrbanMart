package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.request.BranchInventoryLotRequest;
import com.haui.UrbanMart.dto.request.CreateStockRequestRequest;
import com.haui.UrbanMart.dto.request.StockRequestApprovalRequest;
import com.haui.UrbanMart.dto.request.StockRequestClosureRequest;
import com.haui.UrbanMart.dto.request.StockRequestRejectionRequest;
import com.haui.UrbanMart.dto.response.BranchInventoryLotResponse;
import com.haui.UrbanMart.dto.response.PageResponse;
import com.haui.UrbanMart.dto.response.StockRequestResponse;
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
import com.haui.UrbanMart.exception.ResourceNotFoundException;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.ProductRepository;
import com.haui.UrbanMart.repository.StockRequestItemRepository;
import com.haui.UrbanMart.repository.StockRequestRepository;
import com.haui.UrbanMart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StockRequestService {

    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final StockRequestRepository stockRequestRepository;
    private final StockRequestItemRepository stockRequestItemRepository;
    private final BranchInventoryService branchInventoryService;

    @Transactional
    public StockRequestResponse createForBranch(
            UUID branchId,
            UUID accountId,
            CreateStockRequestRequest request
    ) {
        Branch branch = findBranchForAccount(branchId, accountId);
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            throw new BadRequestException("Không thể gửi yêu cầu cho chi nhánh ngừng hoạt động");
        }

        Set<UUID> productIds = request.items().stream()
                .map(item -> item.productId())
                .collect(Collectors.toSet());
        if (productIds.size() != request.items().size()) {
            throw new BadRequestException("Mỗi sản phẩm chỉ được xuất hiện một lần trong yêu cầu");
        }

        StockRequest stockRequest = new StockRequest();
        stockRequest.setBranch(branch);
        stockRequest.setRequestedBy(branch.getAccount());
        stockRequest.setReason(request.reason().trim());
        stockRequest.setStatus(StockRequestStatus.PENDING);

        for (var requestedItem : request.items()) {
            Product product = productRepository.findById(requestedItem.productId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy sản phẩm trong yêu cầu"
                    ));
            if (product.getStatus() != ProductStatus.ACTIVE) {
                throw new BadRequestException(
                        "Chỉ được yêu cầu sản phẩm đang kinh doanh"
                );
            }
            StockRequestItem item = new StockRequestItem();
            item.setStockRequest(stockRequest);
            item.setProduct(product);
            item.setRequestedQuantity(requestedItem.quantity());
            stockRequest.getItems().add(item);
        }

        stockRequestRepository.save(stockRequest);
        return toResponse(stockRequest, stockRequest.getItems());
    }

    @Transactional(readOnly = true)
    public PageResponse<StockRequestResponse> getBranchRequests(
            UUID branchId,
            UUID accountId,
            Pageable pageable
    ) {
        Branch branch = findBranchForAccount(branchId, accountId);
        Page<StockRequestResponse> page = stockRequestRepository
                .findAllByBranch_Id(branch.getId(), pageable)
                .map(request -> toResponse(
                        request,
                        stockRequestItemRepository.findAllByStockRequest_Id(request.getId())
                ));
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public StockRequestResponse getBranchRequest(
            UUID branchId,
            UUID accountId,
            UUID requestId
    ) {
        Branch branch = findBranchForAccount(branchId, accountId);
        StockRequest request = stockRequestRepository
                .findByIdAndBranch_Id(requestId, branch.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy yêu cầu nhập hàng"
                ));
        return toResponse(
                request,
                stockRequestItemRepository.findAllByStockRequest_Id(request.getId())
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<StockRequestResponse> getAdminRequests(
            StockRequestStatus status,
            Pageable pageable
    ) {
        Page<StockRequestResponse> page = stockRequestRepository.findAllForAdmin(status, pageable)
                .map(request -> toResponse(
                        request,
                        stockRequestItemRepository.findAllByStockRequest_Id(request.getId())
                ));
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public StockRequestResponse getAdminRequest(UUID requestId) {
        StockRequest request = stockRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy yêu cầu nhập hàng"
                ));
        return toResponse(
                request,
                stockRequestItemRepository.findAllByStockRequest_Id(request.getId())
        );
    }

    @Transactional
    public StockRequestResponse approve(
            UUID requestId,
            UUID adminId,
            StockRequestApprovalRequest decision
    ) {
        StockRequest request = findRequestForUpdate(requestId);
        requirePending(request);
        List<StockRequestItem> items =
                stockRequestItemRepository.findAllByStockRequest_Id(requestId);
        if (decision.items() == null || decision.items().size() != items.size()) {
            throw new BadRequestException(
                    "Phải cung cấp số lượng duyệt cho tất cả sản phẩm trong yêu cầu"
            );
        }

        Map<UUID, StockRequestItem> itemsById = items.stream()
                .collect(Collectors.toMap(StockRequestItem::getId, Function.identity()));
        Set<UUID> seenIds = new HashSet<>();
        long totalApproved = 0;
        for (var approval : decision.items()) {
            if (!seenIds.add(approval.itemId())) {
                throw new BadRequestException("Dòng sản phẩm bị lặp trong quyết định duyệt");
            }
            StockRequestItem item = itemsById.get(approval.itemId());
            if (item == null) {
                throw new BadRequestException(
                        "Dòng sản phẩm không thuộc yêu cầu đang được duyệt"
                );
            }
            if (approval.approvedQuantity() > item.getRequestedQuantity()) {
                throw new BadRequestException(
                        "Số lượng duyệt không được vượt quá số lượng yêu cầu"
                );
            }
            item.setApprovedQuantity(approval.approvedQuantity());
            totalApproved += approval.approvedQuantity();
        }
        if (totalApproved == 0) {
            throw new BadRequestException("Phải duyệt số lượng lớn hơn 0");
        }

        User admin = findUser(adminId);
        request.setStatus(StockRequestStatus.APPROVED);
        request.setAdminNote(normalizeNote(decision.note()));
        request.setReviewedBy(admin);
        request.setReviewedAt(OffsetDateTime.now());
        stockRequestItemRepository.saveAll(items);
        return toResponse(request, items);
    }

    @Transactional
    public StockRequestResponse reject(
            UUID requestId,
            UUID adminId,
            StockRequestRejectionRequest decision
    ) {
        StockRequest request = findRequestForUpdate(requestId);
        requirePending(request);
        request.setStatus(StockRequestStatus.REJECTED);
        request.setAdminNote(decision.note().trim());
        request.setReviewedBy(findUser(adminId));
        request.setReviewedAt(OffsetDateTime.now());
        return toResponse(
                request,
                stockRequestItemRepository.findAllByStockRequest_Id(requestId)
        );
    }

    @Transactional
    public StockRequestResponse close(
            UUID requestId,
            UUID adminId,
            StockRequestClosureRequest decision
    ) {
        StockRequest request = findRequestForUpdate(requestId);
        if (request.getStatus() != StockRequestStatus.APPROVED
                && request.getStatus() != StockRequestStatus.PARTIALLY_RECEIVED) {
            throw new ConflictException(
                    "Chỉ có thể đóng yêu cầu đã duyệt nhưng chưa nhận đủ hàng"
            );
        }
        request.setStatus(StockRequestStatus.CLOSED);
        request.setCloseNote(decision.note().trim());
        request.setClosedBy(findUser(adminId));
        request.setClosedAt(OffsetDateTime.now());
        return toResponse(
                request,
                stockRequestItemRepository.findAllByStockRequest_Id(requestId)
        );
    }

    @Transactional
    public StockRequestResponse cancel(UUID branchId, UUID accountId, UUID requestId) {
        Branch branch = findBranchForAccount(branchId, accountId);
        StockRequest request = findRequestForUpdate(requestId);
        if (!request.getBranch().getId().equals(branch.getId())) {
            throw new ResourceNotFoundException("Không tìm thấy yêu cầu nhập hàng");
        }
        requirePending(request);
        request.setStatus(StockRequestStatus.CANCELLED);
        return toResponse(
                request,
                stockRequestItemRepository.findAllByStockRequest_Id(requestId)
        );
    }

    @Transactional
    public BranchInventoryLotResponse receive(
            UUID branchId,
            UUID accountId,
            BranchInventoryLotRequest receipt
    ) {
        Branch branch = findBranchForAccount(branchId, accountId);
        StockRequestItem itemReference = stockRequestItemRepository.findById(
                        receipt.stockRequestItemId()
                )
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy dòng yêu cầu nhập hàng"
                ));
        UUID requestId = itemReference.getStockRequest().getId();
        StockRequest request = findRequestForUpdate(requestId);
        if (!request.getBranch().getId().equals(branch.getId())) {
            throw new ResourceNotFoundException("Không tìm thấy dòng yêu cầu nhập hàng");
        }
        StockRequestItem item = stockRequestItemRepository
                .findForUpdateByIdAndRequestId(receipt.stockRequestItemId(), requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy dòng yêu cầu nhập hàng"
                ));

        if (request.getStatus() != StockRequestStatus.APPROVED
                && request.getStatus() != StockRequestStatus.PARTIALLY_RECEIVED) {
            throw new ConflictException(
                    "Chỉ yêu cầu đã được duyệt mới có thể ghi nhận nhận hàng"
            );
        }
        if (!item.getProduct().getId().equals(receipt.productId())) {
            throw new BadRequestException(
                    "Sản phẩm nhập không khớp với dòng yêu cầu đã duyệt"
            );
        }
        int remaining = item.getApprovedQuantity() - item.getReceivedQuantity();
        if (receipt.quantity() > remaining) {
            throw new BadRequestException(
                    "Số lượng nhận vượt quá số lượng còn được duyệt"
            );
        }

        BranchInventoryLotResponse lot = branchInventoryService.receiveOwnLotForRequest(
                branchId, accountId, receipt, item
        );
        item.setReceivedQuantity(item.getReceivedQuantity() + receipt.quantity());
        stockRequestItemRepository.save(item);

        List<StockRequestItem> allItems =
                stockRequestItemRepository.findAllByStockRequest_Id(requestId);
        boolean fullyReceived = allItems.stream()
                .allMatch(line -> line.getReceivedQuantity() >= line.getApprovedQuantity());
        boolean hasReceived = allItems.stream()
                .anyMatch(line -> line.getReceivedQuantity() > 0);
        request.setStatus(fullyReceived
                ? StockRequestStatus.COMPLETED
                : hasReceived
                        ? StockRequestStatus.PARTIALLY_RECEIVED
                        : StockRequestStatus.APPROVED);
        return lot;
    }

    private StockRequest findRequestForUpdate(UUID requestId) {
        return stockRequestRepository.findForUpdateById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy yêu cầu nhập hàng"
                ));
    }

    private void requirePending(StockRequest request) {
        if (request.getStatus() != StockRequestStatus.PENDING) {
            throw new ConflictException("Yêu cầu không còn ở trạng thái chờ xử lý");
        }
    }

    private Branch findBranchForAccount(UUID branchId, UUID accountId) {
        Branch branch = branchRepository.findByAccount_Id(accountId)
                .orElseThrow(() -> new AccessDeniedException(
                        "Tài khoản không được gắn với chi nhánh"
                ));
        if (!branch.getId().equals(branchId)) {
            throw new AccessDeniedException(
                    "Chỉ được thao tác yêu cầu nhập hàng của chi nhánh mình"
            );
        }
        return branch;
    }

    private User findUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy tài khoản thực hiện"
                ));
    }

    private String normalizeNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private StockRequestResponse toResponse(
            StockRequest request,
            List<StockRequestItem> items
    ) {
        List<StockRequestResponse.Item> itemResponses = items.stream()
                .map(item -> new StockRequestResponse.Item(
                        item.getId(),
                        item.getProduct().getId(),
                        item.getProduct().getSku(),
                        item.getProduct().getName(),
                        item.getProduct().getUnit(),
                        item.getRequestedQuantity(),
                        item.getApprovedQuantity(),
                        item.getReceivedQuantity(),
                        item.getApprovedQuantity() - item.getReceivedQuantity()
                ))
                .toList();
        User reviewer = request.getReviewedBy();
        User closer = request.getClosedBy();
        return new StockRequestResponse(
                request.getId(),
                request.getBranch().getId(),
                request.getBranch().getName(),
                request.getRequestedBy().getId(),
                request.getRequestedBy().getFullName(),
                request.getStatus(),
                request.getReason(),
                request.getAdminNote(),
                reviewer == null ? null : reviewer.getId(),
                reviewer == null ? null : reviewer.getFullName(),
                request.getReviewedAt(),
                request.getCloseNote(),
                closer == null ? null : closer.getId(),
                closer == null ? null : closer.getFullName(),
                request.getClosedAt(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                itemResponses
        );
    }
}
