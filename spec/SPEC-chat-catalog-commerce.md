# Spec: `chat-catalog-commerce` — Xử lý Nhóm 1, 4, 5, 6 trong Chat AI — V1

Module id: `chat-catalog-commerce` (theo [capability-map.md](capability-map.md))
Phụ thuộc: `chat-core` (`implemented`)
Trạng thái: implemented (đã xác minh bằng 133/133 test xanh qua `.\mvnw.cmd test`, gồm `UrbanMartApplicationTests`)

## Objective

Cài đặt các `ChatIntentHandler` chuyên biệt dựa trên dữ liệu thật trong PostgreSQL (không tự bịa giá, tồn kho, thuộc tính hay mã giảm giá) cho 4 nhóm câu hỏi thương mại cốt lõi trong `POST /api/chat/send-message`:
1. **Nhóm 1 (`PRODUCT_SEARCH`):** Tìm kiếm và lọc sản phẩm theo từ khóa, thương hiệu, danh mục, khoảng giá (`dưới 25k`, `từ 50k đến 100k`, `trên 100k`) và trạng thái còn hàng tại `branchId`.
2. **Nhóm 4 (`PRODUCT_COMPARISON`):** So sánh 2–3 sản phẩm dưới dạng `comparisonTable` (kèm `suggestedProducts`), và gợi ý sản phẩm thay thế **cùng danh mục đang còn hàng** khi sản phẩm khách hỏi bị hết hàng tại chi nhánh.
3. **Nhóm 5 (`PRODUCT_DETAIL`):** Hỏi đáp chi tiết sản phẩm (hàng tươi trong ngày `dailyFresh`, xuất xứ, quy cách, bảo quản từ `description`), nói rõ nếu DB chưa có thông tin thay vì suy đoán.
4. **Nhóm 6 (`PROMOTION_VOUCHER`):** Tìm mặt hàng đang giảm giá (`discountPercent > 0`, lọc `dailyFresh` khi hỏi đồ tươi sống), liệt kê voucher phù hợp với `canApply` / `amountToMinOrder`, và tính số tiền cần mua thêm để đạt mốc freeship theo quy tắc của `ShippingFeeCalculator`.

## Detailed Behavior

### 1. Nhóm 1 — `PRODUCT_SEARCH`
- Trích xuất khoảng giá tiếng Việt (`minPrice`, `maxPrice`) bằng parser tất định: hỗ trợ `k` / `nghìn` / `ngàn` / `đ` / `vnd` (ví dụ `"dưới 25.000đ/lon"` → `maxPrice = 25000`, `"từ 50k đến 100k"` → `50000..100000`, `"trên 200k"` → `minPrice = 200000`).
- Trích xuất từ khóa tìm kiếm (bỏ phần cụm giá và stop-word), gọi `productService.getProducts(branchId, query, categoryId, true, null, minPrice, maxPrice, true, ...)` rồi lọc tồn kho khả dụng (`stockQuantity - reservedQuantity > 0`) và xếp hạng khớp từ nguyên vẹn ưu tiên có dấu.
- Gọi Gemini tóm tắt câu trả lời ngắn gọn dựa trên ứng viên (fallback deterministic nếu Gemini lỗi).
- Đầu ra: `type = PRODUCT_LIST` (hoặc `TEXT` nếu không có sản phẩm khớp), `suggestedProducts` tối đa 5 sản phẩm kèm `badgeText`.

### 2. Nhóm 4 — `PRODUCT_COMPARISON`
- **Nhánh thay thế khi hết hàng** (khi câu hỏi có dấu hiệu hết hàng / thay thế như `"hết ... thay thế"`, `"dùng ... thay"`):
  - Tìm sản phẩm gốc không giới hạn `inStock` (`inStock = null`) để lấy `categoryId`.
  - Truy vấn sản phẩm **cùng `categoryId`** có `inStock = true` tại `branchId`, loại bỏ sản phẩm gốc, lấy tối đa 5 ứng viên còn hàng.
  - Trả `type = PRODUCT_LIST` (hoặc `PRODUCT_COMPARISON` nếu có >= 2 ứng viên kèm bảng so sánh) với `suggestedProducts` toàn bộ đều `inStock = true`.
- **Nhánh so sánh 2+ sản phẩm:**
  - Tách các vế sản phẩm theo từ nối (`"và"`, `"với"`, `"hay"`, `"so với"`, `","`) để tìm đúng ứng viên cho từng sản phẩm (tối đa 3 sản phẩm).
  - Xây dựng `comparisonTable`:
    - `headers`: `["Tiêu chí", <Tên SP 1>, <Tên SP 2>, ...]`
    - `rows`: các dòng chuẩn từ DB (`Giá bán`, `Thương hiệu`, `Đơn vị`, `Tình trạng`, `Hàng tươi trong ngày`) + bổ sung tiêu chí từ `description` do Gemini trích xuất (nếu Gemini lỗi thì dùng nguyên bảng deterministic từ DB, không văng 500).
  - Đầu ra: `type = PRODUCT_COMPARISON` (khi có >= 2 sản phẩm để so sánh), kèm `suggestedProducts` tương ứng để khách bấm **Thêm vào giỏ** ngay.

### 3. Nhóm 5 — `PRODUCT_DETAIL`
- Tìm sản phẩm khớp tên/từ khóa tại `branchId` (với `inStock = null` để vẫn trả lời được thông tin sản phẩm kể cả khi hết hàng; vẫn gắn đúng `availableQuantity` và `inStock` thực tế).
- Cung cấp ngữ cảnh cho Gemini gồm `name`, `brandName`, `categoryName`, `unit`, `basePrice`, `displayPrice`, `dailyFresh`, `description`, `inStock`, `availableQuantity`.
- Prompt bắt buộc: chỉ khẳng định theo `dailyFresh` và `description`; nếu câu hỏi hỏi về xuất xứ, hạn sử dụng hay số ngày bảo quản mà không có trong `description`, phải trả lời rõ hệ thống hiện chưa có thông tin chi tiết này.
- Đầu ra: `type = PRODUCT_LIST` (kèm tối đa 3 sản phẩm khớp trong `suggestedProducts`), hoặc `TEXT` nếu không tìm thấy sản phẩm.

### 4. Nhóm 6 — `PROMOTION_VOUCHER`
- **Nhánh sản phẩm đang giảm giá** (khi câu hỏi hỏi *"mặt hàng ... đang giảm giá"*, *"đồ tươi sống giảm giá"* và không hỏi mã voucher/freeship):
  - Lấy sản phẩm còn hàng tại `branchId` có `discountPercent != null && discountPercent > 0` (lọc thêm `dailyFresh == true` nếu câu hỏi có *"tươi sống"* / *"tươi"*).
  - Trả `type = PRODUCT_LIST`, `suggestedProducts` tối đa 5 sản phẩm có `badgeText` `"Giảm X%"`.
- **Nhánh Voucher & Tối ưu giỏ hàng / Freeship:**
  - Xác định `effectiveCartTotal`:
    1. Nếu khách nêu rõ số tiền trong câu chat (ví dụ `"180k"`, `"180.000đ"`) → dùng số đó để tư vấn giả định.
    2. Ngược lại dùng `verifiedCartTotal` từ `orderService.getCartVoucherContext(customerId, branchId)`.
    3. Nếu giỏ DB bằng `0` và `request.context().currentCartTotal()` > 0 → dùng `currentCartTotal`.
  - Tải voucher công khai qua `voucherService.getPublicVouchers(...)`, tính `canApply` và `amountToMinOrder = max(0, minOrderAmount - effectiveCartTotal)` (khi tư vấn theo số tiền giả định trong câu chat thì kiểm tra theo `minOrderAmount` với lưu ý áp dụng điều kiện đơn hàng thực tế).
  - Tính mốc freeship từ hằng số của `ShippingFeeCalculator`: đơn từ `300.000đ` freeship trong bán kính <= 3km, đơn trên `500.000đ` freeship trong bán kính <= 30km; tính đúng số tiền còn thiếu để đưa vào ngữ cảnh `replyText`.
  - Đầu ra: `type = VOUCHER_LIST` (hoặc `TEXT` nếu không có voucher khả dụng), `suggestedVouchers` tối đa 5 voucher, `quickReplies` động (ví dụ `"Gợi ý sản phẩm thêm 20.000đ để dùng mã"` khi có voucher gần đạt mốc).

## Tech Stack

Java 21, Spring Boot 4.1.1, Spring AI 2.0.2, `ProductService`, `BranchInventoryRepository`, `VoucherService`, `OrderService`, `ShippingFeeCalculator`, JUnit 5 + Mockito.

## Commands

```powershell
Test module 3: .\mvnw.cmd -Dtest=ChatPriceParserTest,CatalogCommerceChatHandlerTest test
Toàn bộ test:  .\mvnw.cmd test
```

## Project Structure

```
src/main/java/com/haui/UrbanMart/service/chat/ChatPriceParser.java                  → Parser khoảng giá & số tiền tiếng Việt (25k, 180.000đ, từ..đến..)
src/main/java/com/haui/UrbanMart/service/chat/CatalogCommerceChatHandler.java       → ChatIntentHandler cho PRODUCT_SEARCH, PRODUCT_COMPARISON, PRODUCT_DETAIL
src/main/java/com/haui/UrbanMart/service/chat/PromotionVoucherChatHandler.java      → ChatIntentHandler cho PROMOTION_VOUCHER (SP giảm giá, voucher, freeship)
src/test/java/com/haui/UrbanMart/service/chat/ChatPriceParserTest.java              → Unit test parser giá/tiền
src/test/java/com/haui/UrbanMart/service/chat/CatalogCommerceChatHandlerTest.java   → Unit test Nhóm 1, 4, 5
src/test/java/com/haui/UrbanMart/service/chat/PromotionVoucherChatHandlerTest.java  → Unit test Nhóm 6
```

## Code Style

- Mỗi handler implement `ChatIntentHandler` (được Spring tự động inject vào `ChatAssistantService`), không sửa đổi `ProductService` hay `BranchInventorySearchRepositoryImpl`.
- Tách parser giá (`ChatPriceParser`) thành lớp tiện ích tĩnh thuần (pure functions) dễ unit test.
- Mọi nhánh gọi Gemini đều có fallback deterministic (không văng 500 khi Gemini timeout/lỗi JSON), không log câu hỏi khách hàng.

## Testing Strategy

- Unit test JUnit 5 + Mockito, không gọi Gemini thật:
  - `ChatPriceParserTest`: `"dưới 25.000đ/lon"`, `"dưới 25k"`, `"từ 50k đến 100k"`, `"trên 200k"`, `"đơn hàng 180k"`.
  - `CatalogCommerceChatHandlerTest`: lọc theo giá `maxPrice`; so sánh 2 SP tạo đúng `ComparisonTable` (cả nhánh AI và nhánh fallback khi AI lỗi); gợi ý thay thế cùng `categoryId` khi SP gốc hết hàng; hỏi đáp chi tiết SP dựa vào `dailyFresh`/`description` và từ chối bịa khi thiếu thông tin.
  - `PromotionVoucherChatHandlerTest`: lọc SP tươi sống đang giảm giá (`discountPercent > 0`, `dailyFresh = true`); tính `amountToMinOrder` từ số tiền trong câu chat (`180k` vs mốc `200k` → thiếu `20k` + quickReply gợi ý mua thêm); tính số tiền còn thiếu cho mốc freeship `300k`/`500k`.

## Boundaries

- **Always:** Không sửa `ProductService.getProducts` / `BranchInventorySearchRepositoryImpl` (dùng chung toàn website); chỉ trả `SuggestedProduct` / `SuggestedVoucher` từ dữ liệu thật của DB; chạy `.\mvnw.cmd test` xanh toàn bộ.
- **Ask first:** Thêm dependency mới; thay đổi DTO `ChatMessageResponse` đã chốt ở `chat-core`; thêm cột mới vào bảng `products` hoặc `promotions`.
- **Never:** Để AI tự bịa giá, tồn kho, xuất xứ, hạn dùng hoặc mã voucher không có trong DB; xóa/bỏ qua test cũ; log prompt/câu hỏi khách hàng.

## Success Criteria

1. Câu hỏi lọc giá (ví dụ *"Tìm giúp mình các loại bia dưới 25.000đ/lon"*) truyền đúng `maxPrice = 25000` vào `ProductService.getProducts` và trả `PRODUCT_LIST` kèm `badgeText`.
2. Câu hỏi so sánh 2 SP trả `PRODUCT_COMPARISON` với `comparisonTable` hợp lệ (>= 2 cột SP) và `suggestedProducts` tương ứng, hoạt động cả khi Gemini lỗi.
3. Câu hỏi thay thế khi hết hàng tìm đúng `categoryId` của SP hết hàng và trả về các SP cùng danh mục đang `inStock = true`.
4. Câu hỏi chi tiết SP trả lời dựa trên `dailyFresh`/`description`, kèm `suggestedProducts`, không bịa thông tin thiếu.
5. Câu hỏi khuyến mãi / voucher / freeship trả đúng `PRODUCT_LIST` (khi hỏi SP đang giảm giá) hoặc `VOUCHER_LIST` (khi hỏi voucher/freeship) với `canApply`, `amountToMinOrder` chính xác theo số tiền khách nêu hoặc giỏ hàng thật.
6. `.\mvnw.cmd test` xanh 100%.

## Out of Scope (Deferred)

- Nhóm 2 (Gợi ý món ăn RAG), Nhóm 3 (Dị ứng/sức khỏe theo `food_tags`), Nhóm 7 (Tra cứu đơn hàng & Chính sách chi nhánh) → thuộc module 4 (`chat-recipes-orders-policy`).
- Tìm sản phẩm bằng vector embedding (`product_embeddings`) → V2.

## Open Questions

Không có câu hỏi mở mới (các chốt về schema `Product`, hợp đồng JSON và xử lý `effectiveCartTotal` đã thống nhất ở các bước trước).
