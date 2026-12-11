# Spec: `chat-recipes-orders-policy` — Xử lý Nhóm 2, 3, 7 trong Chat AI — V1

Module id: `chat-recipes-orders-policy` (theo [capability-map.md](capability-map.md))
Phụ thuộc: `chat-core` (`implemented`)
Trạng thái: implemented (đã xác minh bằng 140/140 test xanh qua `.\mvnw.cmd test`, gồm `UrbanMartApplicationTests`)

## Objective

Hoàn thiện 3 nhóm câu hỏi còn lại trong `POST /api/chat/send-message` dựa trên dữ liệu thật của hệ thống:
1. **Nhóm 2 (`RECIPE_SUGGESTION`):** Gợi ý món ăn & combo nguyên liệu bằng RAG (`RecipeAiSuggestionService`), ánh xạ sang `suggestedRecipes` (`productName`, `price`, `isRequired`, `activeProduct`) và đối chiếu tồn kho khả dụng tại `branchId` (kèm báo rõ nếu có nguyên liệu đang hết hàng hoặc ước tính tổng chi phí theo ngân sách nếu khách nêu ngân sách như `"150k"`).
2. **Nhóm 3 (`HEALTH_ALLERGY`):** Tư vấn theo sức khỏe, ăn kiêng & dị ứng dựa trên điều kiện khách nêu trong tin nhắn (hoặc lịch sử gần nhất) kết hợp `food_tags` trên `Product` và mô tả sản phẩm:
   - Nếu khách hỏi **món ăn / thực đơn** (ví dụ *"Tôi bị dị ứng hải sản, gợi ý giúp món ăn an toàn"*, *"Gợi ý thực đơn ăn chay"*) → gọi RAG công thức rồi **loại bỏ mọi công thức có nguyên liệu chứa tag/từ khóa dị ứng** (như `HAI_SAN`, hoặc thịt/cá với ăn chay) → trả `RECIPE_LIST`.
   - Nếu khách hỏi **sản phẩm** (ví dụ *"Tìm thực phẩm eat clean ít calo"*, *"sữa không đường cho người tiểu đường"*) → lọc sản phẩm còn hàng tại `branchId` khớp từ khóa/mô tả và loại bỏ sản phẩm có `food_tags` xung đột → trả `PRODUCT_LIST`.
   - Luôn kèm lưu ý ngắn về dị ứng/sức khỏe khi hệ thống không có đủ thông tin dinh dưỡng chi tiết (không tự bịa chỉ số calo/đường).
3. **Nhóm 7 (`ORDER_LOOKUP` & `BRANCH_POLICY`):**
   - **7a (`ORDER_LOOKUP`):** Tra cứu đơn hàng của **chính khách hàng hiện tại** (`customerId`) — theo mã đơn `UM-...` nếu khách nêu trong câu hỏi, hoặc tối đa 3 đơn gần nhất qua `OrderRepository.findAllByCustomer_IdOrderByCreatedAtDesc`. Trả `type = ORDER_STATUS` kèm `suggestedOrders` (`orderId`, `orderCode`, `status`, `statusLabel` tiếng Việt, `totalAmount`, `itemCount`, `estimatedDelivery` từ `Order.estimatedDeliveryTime` hoặc `null`, `createdAt`).
   - **7b (`BRANCH_POLICY`):** Trả lời chính sách chi nhánh dựa trên dữ liệu thật của `Branch` (`name`, `address`, `phone`, `openingHours`, `deliveryRadiusKm`), biểu phí giao hàng chuẩn trong `ShippingFeeCalculator` (<= 3km / 10km / 20km / 30km / 40km và các mốc freeship `300.000đ` / `500.000đ`), và quy định đổi trả của hệ thống (`OrderReturn`: hỗ trợ yêu cầu hoàn trả trong vòng 72 giờ kể từ khi giao hàng khi hàng bị lỗi/dập nát). Trả `type = BRANCH_POLICY` với `replyText` Markdown rõ ràng + `quickReplies`.

## Detailed Behavior

### 1. Nhóm 2 — `RECIPE_SUGGESTION`
- Gọi `recipeAiSuggestionService.suggest(query)` (bắt `ConflictException` / `RuntimeException` để không văng 500 — fallback trả thông báo thân thiện `TEXT` nếu kho công thức chưa đồng bộ hoặc AI tạm lỗi).
- Với các `productId` trong danh sách nguyên liệu của công thức trả về, tra tồn kho khả dụng tại `branchId` (`BranchInventoryRepository.findAllByBranchIdAndProduct_IdIn`).
- Ánh xạ sang `ChatMessageResponse.SuggestedRecipe` và `SuggestedRecipeIngredient` (`productName`, `price`, `isRequired`, `activeProduct = ingredient.activeProduct() && availableQuantity > 0`).
- Nếu khách có nêu ngân sách (`ChatPriceParser.extractSingleAmount`), tính tổng ước tính các nguyên liệu bắt buộc (`price * quantity`) và ưu tiên các công thức phù hợp ngân sách trong phần tóm tắt `replyText`.
- Đầu ra: `type = RECIPE_LIST` (hoặc `TEXT` nếu không có công thức phù hợp), `suggestedRecipes` tối đa 3 công thức, `quickReplies` điều hướng (ví dụ `"Xem mã giảm giá cho đơn này"`, `"Gợi ý món khác"`).

### 2. Nhóm 3 — `HEALTH_ALLERGY`
- Quét cả câu hiện tại và các tin nhắn `USER` gần nhất trong `recentHistory` để nhận diện hạn chế ăn uống/dị ứng:
  - Dị ứng hải sản (`di ung hai san`, `tom`, `cua`, `ca`) → loại `food_tags` chứa `HAI_SAN` / `TOM` / `CUA` / `CA` và từ khóa tương ứng trong tên nguyên liệu/sản phẩm.
  - Ăn chay (`an chay`, `ngay ram`) → loại `food_tags`/từ khóa thịt/cá/hải sản (`THIT`, `HAI_SAN`, `bo`, `heo`, `ga`, `tom`, `ca`, `muc`, `cua`).
  - Ít đường / tiểu đường / eat clean / ít calo → lọc sản phẩm khớp mô tả/tên (`khong duong`, `it duong`, `eat clean`, `huu co`, `rau`, `yen mach`, `hat`, `uc ga`...) và nhắc rõ kiểm tra bao bì nếu thiếu bảng dinh dưỡng chi tiết.
- Nếu câu hỏi nghiêng về **món ăn / thực đơn** → dùng luồng RAG công thức + lọc loại bỏ công thức chứa nguyên liệu vi phạm → `RECIPE_LIST`.
- Nếu câu hỏi nghiêng về **sản phẩm / thực phẩm / bánh kẹo / sữa** → dùng `ProductService.getProducts` + lọc `food_tags` / tồn kho → `PRODUCT_LIST`.

### 3. Nhóm 7a — `ORDER_LOOKUP`
- Nếu tin nhắn có mã đơn `UM-...` (regex `\bUM-\d{6,}-\d+\b`, không phân biệt hoa thường): tìm chính xác đơn đó **thuộc `customerId`** (`findByOrderCodeIgnoreCaseAndCustomer_Id`). Nếu không tìm thấy → trả `TEXT` *"Mình không tìm thấy đơn hàng có mã ... trong tài khoản của bạn"*.
- Nếu không nêu mã đơn: lấy tối đa 3 đơn gần nhất của `customerId` (`findAllByCustomer_IdOrderByCreatedAtDesc(customerId, PageRequest.of(0, 3))`).
- Đếm `itemCount` thực tế từ `OrderItemRepository` (tổng số dòng/số lượng món trong đơn).
- Ánh xạ `OrderStatus` sang `statusLabel` tiếng Việt đầy đủ cho cả 9 trạng thái:
  - `PENDING` → `"Chờ xác nhận"`
  - `PROCESSING` → `"Đang chuẩn bị hàng"`
  - `SHIPPING` → `"Đang giao hàng"`
  - `READY_FOR_PICKUP` → `"Sẵn sàng nhận tại cửa hàng"`
  - `DELIVERY_FAILED` → `"Giao hàng thất bại"`
  - `DELIVERED_PENDING_CONFIRMATION` → `"Đã giao - Chờ xác nhận"`
  - `RETURNED` → `"Đã hoàn trả"`
  - `COMPLETED` → `"Hoàn thành"`
  - `CANCELLED` → `"Đã hủy"`
- `estimatedDelivery`: format từ `order.getEstimatedDeliveryTime()` theo giờ Việt Nam (`HH:mm dd/MM/yyyy`) nếu khác `null`, ngược lại trả `null`.
- Đầu ra: `type = ORDER_STATUS` (hoặc `TEXT` nếu khách chưa có đơn nào), `suggestedOrders`.

### 4. Nhóm 7b — `BRANCH_POLICY`
- Đọc thông tin `Branch` từ `BranchRepository.findById(request.branchId())`.
- Tổng hợp `replyText` dạng Markdown rõ ràng, chỉ dùng số liệu thật từ hệ thống:
  - **Giờ mở cửa & thông tin chi nhánh:** tên, địa chỉ, SĐT, bảng `openingHours` (hoặc ghi rõ chưa cập nhật nếu `openingHours` rỗng), bán kính giao hàng (`deliveryRadiusKm`, mặc định 40 km).
  - **Biểu phí giao hàng (theo `ShippingFeeCalculator`):**
    - Đơn < 300.000đ: `10.000đ` (≤ 3km), `20.000đ` (≤ 10km), `30.000đ` (≤ 20km), `40.000đ` (≤ 40km).
    - Đơn 300.000đ – 500.000đ: **Miễn phí** (≤ 3km), `10.000đ` (≤ 10km), `15.000đ` (≤ 20km), `20.000đ` (≤ 40km).
    - Đơn > 500.000đ: **Miễn phí** (≤ 30km), `20.000đ` (30–40km).
  - **Chính sách đổi trả:** Khi hàng giao bị dập nát, hư hỏng hoặc sai sản phẩm, khách hàng gửi yêu cầu đổi/trả ngay trong chi tiết đơn hàng trong vòng **72 giờ** kể từ khi nhận hàng (trước khi đơn tự động hoàn tất) kèm hình ảnh/lý do để chi nhánh và quản trị viên xử lý hoàn tiền.
- Đầu ra: `type = BRANCH_POLICY`, `quickReplies` (ví dụ `"Kiểm tra đơn hàng gần nhất"`, `"Xem mã giảm giá đang áp dụng"`).

## Tech Stack

Java 21, Spring Boot 4.1.1, Spring AI 2.0.2, `RecipeAiSuggestionService`, `ProductRepository` (đọc `foodTags`), `BranchInventoryRepository`, `OrderRepository`, `OrderItemRepository`, `BranchRepository`, JUnit 5 + Mockito.

## Commands

```powershell
Test module 4: .\mvnw.cmd -Dtest=RecipeHealthChatHandlerTest,OrderPolicyChatHandlerTest test
Toàn bộ test:  .\mvnw.cmd test
```

## Project Structure

```
src/main/java/com/haui/UrbanMart/repository/OrderRepository.java                    → Thêm findByOrderCodeIgnoreCaseAndCustomer_Id
src/main/java/com/haui/UrbanMart/repository/OrderItemRepository.java                → Thêm truy vấn đếm số lượng item theo danh sách orderId (nếu chưa có)
src/main/java/com/haui/UrbanMart/service/chat/RecipeHealthChatHandler.java          → ChatIntentHandler cho RECIPE_SUGGESTION, HEALTH_ALLERGY
src/main/java/com/haui/UrbanMart/service/chat/OrderPolicyChatHandler.java           → ChatIntentHandler cho ORDER_LOOKUP, BRANCH_POLICY
src/test/java/com/haui/UrbanMart/service/chat/RecipeHealthChatHandlerTest.java      → Unit test Nhóm 2 & 3
src/test/java/com/haui/UrbanMart/service/chat/OrderPolicyChatHandlerTest.java       → Unit test Nhóm 7a & 7b
```

## Code Style

- Không sửa đổi hợp đồng của `POST /api/v1/ai/recipes/suggestions` hay `RecipeAiSuggestionService.suggest`.
- Cô lập tuyệt đối dữ liệu đơn hàng theo `customerId` ở tầng query DB (không bao giờ trả đơn của khách khác).
- Không log câu hỏi khách hàng hay dữ liệu đơn hàng cá nhân.

## Testing Strategy

- Unit test JUnit 5 + Mockito:
  - `RecipeHealthChatHandlerTest`: gợi ý công thức ánh xạ đúng `SuggestedRecipe` (`productName`, `price`, `isRequired`, `activeProduct` đối chiếu tồn kho chi nhánh); fallback `TEXT` khi `RecipeAiSuggestionService` ném `ConflictException`; lọc dị ứng hải sản loại công thức có nguyên liệu gắn tag `HAI_SAN`; câu hỏi ăn kiêng/tiểu đường trả `PRODUCT_LIST` kèm lưu ý an toàn.
  - `OrderPolicyChatHandlerTest`: tra cứu đơn gần nhất & theo mã `UM-...` đúng `customerId`, ánh xạ đúng `statusLabel`, `itemCount`, `estimatedDelivery` (có giá trị và `null`); trả `BRANCH_POLICY` với `openingHours`, biểu phí ship chuẩn và chính sách đổi trả 72 giờ.

## Boundaries

- **Always:** Giữ nguyên `POST /api/v1/ai/recipes/suggestions`; chỉ truy vấn đơn hàng thuộc `customerId`; giữ nguyên schema `User`/`Product`/`Order`; chạy `.\mvnw.cmd test` xanh toàn bộ.
- **Ask first:** Thêm dependency mới; thay đổi biểu phí ship trong `ShippingFeeCalculator`; thay đổi `ChatMessageResponse`.
- **Never:** Trả đơn hàng của khách khác; gợi ý công thức chứa nguyên liệu vi phạm dị ứng khách vừa nêu; xóa test cũ; log dữ liệu cá nhân/prompt.

## Success Criteria

1. Câu hỏi Nhóm 2 trả `RECIPE_LIST` với `suggestedRecipes` đầy đủ `ingredients` (`productName`, `price`, `isRequired`, `activeProduct` phản ánh tồn kho thật tại `branchId`), không văng 500 nếu RAG lỗi/chưa đồng bộ.
2. Câu hỏi Nhóm 3 lọc bỏ công thức/sản phẩm chứa `food_tags` hoặc từ khóa xung đột với dị ứng/ăn chay khách nêu, trả `RECIPE_LIST` hoặc `PRODUCT_LIST` phù hợp.
3. Câu hỏi Nhóm 7a trả `ORDER_STATUS` với `suggestedOrders` chỉ thuộc `customerId`, đúng `statusLabel`, `itemCount`, `estimatedDelivery` từ DB (hoặc `null`).
4. Câu hỏi Nhóm 7b trả `BRANCH_POLICY` có Markdown rõ ràng từ `Branch.openingHours`, biểu phí `ShippingFeeCalculator`, và chính sách đổi trả 72h.
5. `.\mvnw.cmd test` xanh 100%.

## Out of Scope (Deferred)

- Hồ sơ dị ứng lưu cố định trên bảng `users` (`user_allergies`) → V2.
- Tính phí ship chính xác tới địa chỉ cụ thể bằng geocoding địa chỉ văn bản (như *"Cầu Giấy"* → lat/lng) → V2 (V1 trả biểu phí theo mốc km + bán kính phục vụ của chi nhánh).

## Open Questions

Không có câu hỏi mở mới (đã xác nhận tận dụng cột `estimated_delivery_time` có sẵn trên `Order` — trả `null` nếu đơn chưa có thời gian dự kiến).
