# Spec: `chat-core` — Hợp đồng Rich UI Cards & Bộ định tuyến 7 nhóm Intent — V1

Module id: `chat-core` (theo [capability-map.md](capability-map.md))
Trạng thái: implemented (đã xác minh bằng 119/119 test xanh qua `.\mvnw.cmd test`, gồm `UrbanMartApplicationTests`)

## Objective

Xây dựng nền tảng hợp đồng JSON thống nhất và cơ chế định tuyến 7 nhóm câu hỏi (intent) cho cổng chat AI duy nhất `POST /api/chat/send-message`, để:
1. Frontend chỉ cần 1 component tin nhắn duy nhất nhưng render được đúng mọi loại thẻ giao diện (`PRODUCT_LIST`, `RECIPE_LIST`, `PRODUCT_COMPARISON`, `VOUCHER_LIST`, `ORDER_STATUS`, `BRANCH_POLICY`, `TEXT`).
2. Các module sau (`chat-history`, `chat-catalog-commerce`, `chat-recipes-orders-policy`) cắm vào `ChatAssistantService` qua interface rõ ràng mà không phải sửa lại cấu trúc DTO hay phá vỡ luồng chat hiện tại.
3. Giữ nguyên mọi cơ chế an toàn từ V1 (`SPEC-ai-optimization.md`): xác thực `CUSTOMER`, rate limit, lọc ID AI trả về theo tập ứng viên backend, timeout & logging metadata.

## Boundary Contract (Hợp đồng JSON đầu ra cho Frontend & các module phụ thuộc)

### 1. Enum `ChatResponseType` (trường `type` trong `ChatMessageResponse`)
Thay thế hoàn toàn bộ cũ (`RECOMMEND_PRODUCTS`, `RECOMMEND_VOUCHERS`, `TEXT_ONLY`) bằng 7 giá trị chuẩn:
- `PRODUCT_LIST`
- `RECIPE_LIST`
- `PRODUCT_COMPARISON`
- `VOUCHER_LIST`
- `ORDER_STATUS`
- `BRANCH_POLICY`
- `TEXT`

### 2. Cấu trúc `ChatMessageResponse` (`POST /api/chat/send-message`)
Các mảng không dùng trong lượt trả lời phải trả danh sách rỗng `[]` (không trả `null`); `comparisonTable` là `null` khi không phải so sánh.

```json
{
  "status": "success",
  "message": "Phản hồi từ AI thành công",
  "data": {
    "messageId": "uuid",
    "sessionId": "session-id",
    "mode": "AI",
    "sender": "BOT",
    "senderName": "Trợ lý AI UrbanMart",
    "type": "PRODUCT_LIST | RECIPE_LIST | PRODUCT_COMPARISON | VOUCHER_LIST | ORDER_STATUS | BRANCH_POLICY | TEXT",
    "replyText": "Câu trả lời ngắn gọn (hỗ trợ Markdown)",
    "suggestedProducts": [
      {
        "id": "uuid",
        "sku": "BIA-333",
        "name": "Bia 333 Export lon 330ml",
        "basePrice": 15000,
        "displayPrice": 13500,
        "imageUrl": "https://...",
        "unit": "Lon",
        "availableQuantity": 48,
        "inStock": true,
        "badgeText": "Giảm 10%"
      }
    ],
    "suggestedRecipes": [
      {
        "recipeId": "uuid",
        "name": "Bò kho truyền thống",
        "category": "Món chính",
        "description": "...",
        "imageUrl": "https://...",
        "reason": "...",
        "ingredients": [
          {
            "productId": "uuid",
            "productName": "Bắp bò Úc khay 500g",
            "imageUrl": "https://...",
            "price": 125000,
            "unit": "Khay",
            "quantity": 1,
            "isRequired": true,
            "activeProduct": true
          }
        ]
      }
    ],
    "comparisonTable": {
      "headers": ["Tiêu chí", "Sản phẩm A", "Sản phẩm B"],
      "rows": [["Giá bán", "24.000đ / Lon", "13.500đ / Lon"]]
    },
    "suggestedVouchers": [
      {
        "id": "uuid",
        "code": "URBAN30K",
        "title": "Giảm 30.000đ cho đơn từ 200.000đ",
        "discountType": "FIXED",
        "discountValue": 30000,
        "maxDiscountAmount": 30000,
        "minOrderAmount": 200000,
        "endDate": "2026-12-31T23:59:59Z",
        "canApply": false,
        "amountToMinOrder": 20000,
        "applicableCategoryIds": []
      }
    ],
    "suggestedOrders": [
      {
        "orderId": "uuid",
        "orderCode": "UM-20261211-089",
        "status": "DELIVERING",
        "statusLabel": "Đang giao hàng",
        "totalAmount": 245000,
        "itemCount": 4,
        "estimatedDelivery": null,
        "createdAt": "2026-12-11T15:40:00Z"
      }
    ],
    "quickReplies": ["Gợi ý sản phẩm khác"],
    "timestamp": "2026-12-11T16:00:00Z"
  }
}
```

### 3. Quy tắc tính `badgeText` trên `SuggestedProduct`
- Khi `basePrice > 0` và `displayPrice != null` và `displayPrice < basePrice`: tính phần trăm giảm làm tròn số nguyên, định dạng `"Giảm X%"` (nếu làm tròn thành `0%` hoặc không giảm thì trả `null`).
- Khi không giảm giá: trả `null`.

### 4. Enum `ChatIntent` & Boundary nội bộ cho các module sau
Định nghĩa 8 giá trị intent:
1. `PRODUCT_SEARCH` (Nhóm 1: Tìm kiếm & lọc SP)
2. `RECIPE_SUGGESTION` (Nhóm 2: Gợi ý món ăn & combo nguyên liệu)
3. `HEALTH_ALLERGY` (Nhóm 3: Sức khỏe, ăn kiêng, dị ứng)
4. `PRODUCT_COMPARISON` (Nhóm 4: So sánh 2+ SP & gợi ý thay thế khi hết hàng)
5. `PRODUCT_DETAIL` (Nhóm 5: Hỏi đáp chi tiết SP — nguồn gốc, bảo quản, hạn dùng)
6. `PROMOTION_VOUCHER` (Nhóm 6: Săn khuyến mãi, voucher, tối ưu giỏ hàng)
7. `ORDER_LOOKUP` (Nhóm 7a: Tra cứu trạng thái đơn hàng)
8. `BRANCH_POLICY` (Nhóm 7b: Giờ mở cửa, phí ship, đổi trả chi nhánh)
9. `GENERAL` (Hỏi đáp chung / chào hỏi → `TEXT`)

Boundary nội bộ:
- `ChatIntentClassifier`: phân loại câu hỏi (+ ngữ cảnh hội thoại gần nhất nếu có) sang `ChatIntent` (ưu tiên rule nhẹ cho các mẫu rõ ràng như mã đơn hàng / từ khóa so sánh / từ khóa voucher, fallback sang Gemini structured output khi cần; nếu Gemini lỗi thì rơi về `GENERAL` / luồng mặc định chứ không văng 500).
- `ChatIntentHandler` (interface): các module `chat-catalog-commerce` và `chat-recipes-orders-policy` implement để xử lý từng `ChatIntent` cụ thể; trả về kết quả có cấu trúc (`ChatTurnResult`) gồm `ChatResponseType`, `replyText`, các danh sách thẻ, và `quickReplies` theo ngữ cảnh.
- `ChatHistoryPort` (interface hoặc optional bean): điểm mở rộng để `chat-history` cung cấp các tin nhắn gần nhất và lưu lượt chat (user + bot) mà `chat-core` không cần phụ thuộc ngược vào `chat-history`.

## Tech Stack

Java 21, Spring Boot 4.1.1, Spring AI 2.0.2 (`spring-ai-starter-model-google-genai`), Jackson (`tools.jackson.databind`), JUnit 5 + Mockito.

## Commands

```powershell
Build + test: .\mvnw.cmd clean verify
Chỉ test:     .\mvnw.cmd test
Test chat:    .\mvnw.cmd -Dtest=ChatAssistantServiceTest,ChatIntentClassifierTest test
Chạy app:     .\mvnw.cmd spring-boot:run
```

## Project Structure

```
src/main/java/com/haui/UrbanMart/dto/response/ChatMessageResponse.java   → DTO Rich UI Cards thống nhất
src/main/java/com/haui/UrbanMart/dto/ChatResponseType.java               → Enum 7 giá trị type
src/main/java/com/haui/UrbanMart/service/chat/                           → ChatIntent, ChatIntentClassifier, ChatIntentHandler, ChatTurnResult, ChatHistoryPort
src/main/java/com/haui/UrbanMart/service/ChatAssistantService.java       → Điều phối trung tâm gọi classifier, handler và fallback mặc định
src/test/java/com/haui/UrbanMart/service/                                → Unit test cho ChatAssistantService và ChatIntentClassifier
```

## Code Style

Theo quy ước hiện có trong dự án:
- Java `record` cho DTO và kết quả nội bộ, constructor injection, hằng số `MAX_*` ở đầu lớp, phương thức tĩnh package-private để dễ test.
- Không log nội dung câu hỏi khách hàng hay prompt; chỉ log metadata (`feature`, `intent`, độ trễ, kết quả).
- Các mảng trong `ChatMessageResponse` luôn non-null (`List.of()` khi rỗng) bằng compact constructor hoặc helper chuẩn hóa.

```java
// Mẫu chuẩn hóa non-null list trong record
public ChatMessageResponse {
    suggestedProducts = suggestedProducts == null ? List.of() : List.copyOf(suggestedProducts);
    suggestedRecipes = suggestedRecipes == null ? List.of() : List.copyOf(suggestedRecipes);
    suggestedVouchers = suggestedVouchers == null ? List.of() : List.copyOf(suggestedVouchers);
    suggestedOrders = suggestedOrders == null ? List.of() : List.copyOf(suggestedOrders);
    quickReplies = quickReplies == null ? List.of() : List.copyOf(quickReplies);
}
```

## Testing Strategy

- JUnit 5 + Mockito, không gọi Gemini thật trong unit test.
- Cập nhật `ChatAssistantServiceTest` hiện có theo 7 giá trị `type` mới và trường mới của `ChatMessageResponse` (không xóa test cũ, chỉ cập nhật assertion `type` và thêm test mới).
- Viết unit test riêng cho:
  - Chuẩn hóa non-null list & tính `badgeText` trên `SuggestedProduct`.
  - `ChatIntentClassifier`: kiểm tra nhận diện đúng các nhóm intent (rule-based + mock Gemini + fallback khi Gemini lỗi).
  - Điều phối handler trong `ChatAssistantService`: khi có handler đăng ký cho intent → gọi handler đó; khi chưa có handler → rơi về luồng tìm sản phẩm/voucher mặc định không lỗi.

## Boundaries

- **Always:** Giữ nguyên đường dẫn `POST /api/chat/send-message` và `POST /api/v1/ai/recipes/suggestions`; giữ kiểm tra `CUSTOMER`, `ChatMode.STAFF`, attachment limit, rate limit; lọc mọi ID do AI trả về theo tập ứng viên backend; chạy `.\mvnw.cmd test` xanh trước khi hoàn tất.
- **Ask first:** Đổi tên bất kỳ trường JSON nào khác với hợp đồng ở mục Boundary Contract; thêm dependency mới; thêm migration DB (migration chỉ thuộc `chat-history`).
- **Never:** Trả `null` cho các mảng `suggested*`/`quickReplies`; xóa hoặc tắt test đang có; log prompt/câu hỏi khách hàng; phá vỡ hoạt động của `POST /api/chat/send-message` khi các module sau chưa triển khai.

## Success Criteria

1. `ChatMessageResponse` serialize ra đúng JSON contract ở mục Boundary Contract, với đủ các trường: `messageId`, `sessionId`, `mode`, `sender`, `senderName`, `type`, `replyText`, `suggestedProducts` (có `badgeText`), `suggestedRecipes`, `comparisonTable`, `suggestedVouchers`, `suggestedOrders`, `quickReplies`, `timestamp` (`OffsetDateTime`).
2. `type` chỉ trả một trong 7 giá trị `ChatResponseType` (`PRODUCT_LIST`, `RECIPE_LIST`, `PRODUCT_COMPARISON`, `VOUCHER_LIST`, `ORDER_STATUS`, `BRANCH_POLICY`, `TEXT`); không còn trả `RECOMMEND_PRODUCTS`, `RECOMMEND_VOUCHERS`, `TEXT_ONLY`.
3. `badgeText` trả `"Giảm X%"` khi `displayPrice < basePrice` và `null` khi không giảm giá.
4. `ChatIntentClassifier` phân loại được các câu hỏi mẫu đại diện cho cả 7 nhóm intent; khi Gemini lỗi/timeout không văng 500 mà rơi về intent an toàn.
5. `ChatAssistantService` hỗ trợ đăng ký `ChatIntentHandler` theo `ChatIntent` và gọi `ChatHistoryPort` (khi có bean) trước/sau khi tạo phản hồi; khi chưa có handler chuyên biệt vẫn hoạt động ổn định với luồng tìm sản phẩm/voucher mặc định.
6. `.\mvnw.cmd test` xanh toàn bộ, bao gồm test mới cho `ChatMessageResponse`, `ChatIntentClassifier`, và luồng điều phối trong `ChatAssistantService`.

## Out of Scope (Deferred)

- Lưu lịch sử chat vào PostgreSQL và API `GET /api/chat/sessions/{sessionId}/messages` → thuộc module `chat-history`.
- Logic lọc giá/thương hiệu, so sánh bảng 2+ SP, gợi ý thay thế khi hết hàng, hỏi đáp chi tiết SP, săn khuyến mãi/freeship → thuộc module `chat-catalog-commerce`.
- Gợi ý món ăn RAG trả `suggestedRecipes` kèm tồn kho, lọc dị ứng theo `food_tags`, tra cứu đơn hàng & chính sách chi nhánh → thuộc module `chat-recipes-orders-policy`.
- Hỗ trợ chat với nhân viên (`ChatMode.STAFF`) hoặc tệp đính kèm (`attachments`) → giữ hành vi hiện tại (`501` / `400`).

## Open Questions

Đã chốt toàn bộ theo file yêu cầu:
1. `SuggestedRecipeIngredient` giữ đúng tên trường `productName`, `price`, `isRequired` như file PDF (API riêng `POST /api/v1/ai/recipes/suggestions` giữ nguyên không đổi).
2. `replyText` cho phép Markdown (in đậm, gạch đầu dòng, giữ ký tự xuống dòng `\n`, chỉ lọc các ký tự điều khiển nguy hiểm khác).
