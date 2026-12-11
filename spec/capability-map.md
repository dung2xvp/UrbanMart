# Capability Map: AI Chat Multi-Intent & Rich UI Cards (UrbanMart Backend)

Trạng thái: implemented (4/4 module đã hoàn tất và xác minh bằng 140/140 test xanh qua `.\mvnw.cmd test`)

| Module id | Responsibility | Depends on |
|---|---|---|
| `chat-core` | Nâng cấp hợp đồng `ChatMessageResponse` (Rich UI Cards thống nhất + `type` 7 giá trị mới + `badgeText`), chuẩn hóa bộ phân loại & định tuyến 7 nhóm intent (`ChatIntent`, handler boundary) trong `POST /api/chat/send-message` | — |
| `chat-history` | Migration DB (`V29`) lưu phiên chat & lịch sử tin nhắn (kèm payload thẻ UI), bổ sung API `GET /api/chat/sessions/{sessionId}/messages`, nạp ngữ cảnh các lượt hội thoại gần nhất vào `ChatAssistantService` | `chat-core` |
| `chat-catalog-commerce` | Handler truy xuất dữ liệu thật cho Nhóm 1 (tìm/lọc theo giá, thương hiệu, danh mục, còn hàng), Nhóm 4 (`comparisonTable` 2+ SP & gợi ý thay thế cùng danh mục khi hết hàng), Nhóm 5 (hỏi đáp chi tiết/nguồn gốc/bảo quản từ `description` & `dailyFresh`), Nhóm 6 (SP giảm giá, voucher, `amountToMinOrder`, mốc freeship) | `chat-core` |
| `chat-recipes-orders-policy` | Handler truy xuất dữ liệu thật cho Nhóm 2 & 3 (gợi ý món ăn RAG trả `suggestedRecipes` đối chiếu tồn kho chi nhánh + lọc dị ứng/ăn kiêng qua `food_tags`), Nhóm 7 (tra cứu đơn hàng khách trả `suggestedOrders` + giờ mở cửa chi nhánh, phí ship theo `ShippingFeeCalculator`, chính sách đổi trả) | `chat-core` |

**Build order:** `chat-core` → `chat-history`, `chat-catalog-commerce`, `chat-recipes-orders-policy`

## Global Decisions (Approved)

- **Phạm vi:** Chỉ Backend (`UrbanMart`); Frontend do người khác triển khai theo JSON contract của Backend.
- **Response `type`:** Chuyển thẳng sang 7 giá trị `PRODUCT_LIST | RECIPE_LIST | PRODUCT_COMPARISON | VOUCHER_LIST | ORDER_STATUS | BRANCH_POLICY | TEXT`.
- **Trường `timestamp`:** Giữ `OffsetDateTime` (ISO-8601) để Frontend tự format hiển thị.
- **Schema `User` / `Product`:** Giữ nguyên (không thêm bảng hồ sơ dị ứng user hay cột xuất xứ/dinh dưỡng mới); AI chỉ dựa vào `food_tags`, `description`, `dailyFresh` và phải nói rõ khi hệ thống chưa có dữ liệu.
- **Trường `estimatedDelivery` trong `suggestedOrders`:** Trả `null` vì bảng `orders` chưa có cột này (không bịa giờ giao).
- **Endpoint giữ nguyên:** `POST /api/v1/ai/recipes/suggestions` giữ nguyên hợp đồng hiện tại.
