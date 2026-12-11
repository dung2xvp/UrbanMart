# Implementation Plan: `chat-recipes-orders-policy` — Xử lý Nhóm 2, 3, 7 trong Chat AI

Source spec: `spec/SPEC-chat-recipes-orders-policy.md` (module `chat-recipes-orders-policy` trong `spec/capability-map.md`)
Task list: `tasks/todo.md`

## Overview

Hoàn thiện 3 nhóm câu hỏi cuối cùng của chatbot AI bằng 2 `ChatIntentHandler` mới (`RecipeHealthChatHandler` cho Nhóm 2 & 3; `OrderPolicyChatHandler` cho Nhóm 7a & 7b) và bổ sung 2 phương thức truy vấn nhỏ ở `OrderRepository` / `OrderItemRepository`. Không thay đổi DB schema hay hợp đồng `POST /api/v1/ai/recipes/suggestions`.

## Architecture Decisions

- **Tái sử dụng RAG & `food_tags` có sẵn:** `RecipeHealthChatHandler` gọi `RecipeAiSuggestionService.suggest(...)` (bắt `ConflictException`/`RuntimeException` để không trả 500), tra tồn kho chi nhánh qua `BranchInventoryRepository.findAllByBranchIdAndProduct_IdIn`, và tải `foodTags` một lần qua `ProductRepository.findWithFoodTagsByIdIn` để lọc dị ứng/ăn chay.
- **Nhớ điều kiện dị ứng từ lịch sử gần nhất:** Quét cả tin nhắn hiện tại và các tin nhắn `USER` gần nhất trong `ChatIntentContext.recentHistory()` (nếu câu trước khách đã nói *"Tôi bị dị ứng hải sản"* thì câu sau *"Tối nay nấu gì?"* vẫn được lọc an toàn).
- **Cô lập đơn hàng ngay tại query DB:** `OrderRepository.findByOrderCodeIgnoreCaseAndCustomer_Id` và `findAllByCustomer_IdOrderByCreatedAtDesc` luôn ràng buộc `customerId`, đảm bảo không lộ đơn của khách khác.
- **Đếm số món trong đơn & format giờ dự kiến:** Dùng `OrderItemRepository.countByOrder_Id(orderId)` (hoặc tổng `quantity`), và format `Order.estimatedDeliveryTime` theo múi giờ `Asia/Ho_Chi_Minh` (`HH:mm dd/MM/yyyy`), trả `null` nếu chưa có.
- **Chính sách chi nhánh hoàn toàn từ dữ liệu thật:** Đọc `Branch.openingHours` + `deliveryRadiusKm` từ `BranchRepository`, kết hợp bảng phí ship thật của `ShippingFeeCalculator` và quy định đổi trả 72 giờ.

## Dependency Graph

```
Task 1: Thêm query nhỏ ở OrderRepository & OrderItemRepository + cài đặt OrderPolicyChatHandler (Nhóm 7a, 7b) + OrderPolicyChatHandlerTest
    │
    └──► Task 2: Cài đặt RecipeHealthChatHandler (Nhóm 2, 3) + RecipeHealthChatHandlerTest
             │
             └──► Task 3: Checkpoint — .\mvnw.cmd test xanh toàn bộ + cập nhật SPEC & capability-map
```

## Risks & Mitigations

- **Kho công thức chưa reindex hoặc Gemini lỗi khi hỏi Nhóm 2/3:** Bắt `ConflictException` và `RuntimeException`, trả `ChatResponseType.TEXT` thân thiện thay vì 500.
- **`Order.estimatedDeliveryTime` bị null ở nhiều đơn cũ:** Kiểm tra null cẩn thận trước khi format, giữ `null` đúng như hợp đồng đã chốt.
