# Tasks: `chat-recipes-orders-policy`

Source spec: `spec/SPEC-chat-recipes-orders-policy.md`
Plan: `tasks/plan.md`

## Task 1: Bổ sung query đơn hàng & cài đặt `OrderPolicyChatHandler` (Nhóm 7a, 7b)

**Description:** Thêm `findByOrderCodeIgnoreCaseAndCustomer_Id` vào `OrderRepository` và `countByOrder_Id` vào `OrderItemRepository`; cài đặt `OrderPolicyChatHandler` xử lý `ORDER_LOOKUP` (tra theo mã `UM-...` hoặc 3 đơn gần nhất của `customerId`, ánh xạ 9 `statusLabel`, `itemCount`, `estimatedDelivery`) và `BRANCH_POLICY` (giờ mở cửa từ `Branch`, biểu phí ship `ShippingFeeCalculator`, đổi trả 72h), kèm `OrderPolicyChatHandlerTest`.

**Acceptance criteria:**
- [ ] `ORDER_LOOKUP` chỉ truy vấn đơn thuộc `customerId`, ánh xạ đúng `statusLabel` cho mọi `OrderStatus`, format `estimatedDelivery` hoặc trả `null`.
- [ ] `BRANCH_POLICY` hiển thị đúng `openingHours` của chi nhánh, biểu phí ship `300k`/`500k` theo km, và chính sách đổi trả 72 giờ dưới dạng Markdown.
- [ ] Có unit test cho tra cứu mã đơn, tra cứu 3 đơn gần nhất, không có đơn, và chính sách chi nhánh.

**Verification:**
- [ ] Tests pass: `.\mvnw.cmd -Dtest=OrderPolicyChatHandlerTest test`

**Dependencies:** None

**Files likely touched:**
- `src/main/java/com/haui/UrbanMart/repository/OrderRepository.java`
- `src/main/java/com/haui/UrbanMart/repository/OrderItemRepository.java`
- `src/main/java/com/haui/UrbanMart/service/chat/OrderPolicyChatHandler.java`
- `src/test/java/com/haui/UrbanMart/service/chat/OrderPolicyChatHandlerTest.java`

**Estimated scope:** Medium (4 files)

---

## Task 2: Cài đặt `RecipeHealthChatHandler` (Nhóm 2 & 3) & unit test

**Description:** Tạo `RecipeHealthChatHandler` implement `ChatIntentHandler` cho `RECIPE_SUGGESTION` và `HEALTH_ALLERGY`: gọi `RecipeAiSuggestionService.suggest(...)` (có fallback khi `ConflictException`/lỗi AI), đối chiếu tồn kho chi nhánh và `foodTags` qua `ProductRepository.findWithFoodTagsByIdIn`, lọc dị ứng/ăn chay (đọc cả `recentHistory`), hỗ trợ cả nhánh `RECIPE_LIST` (món ăn/thực đơn) và `PRODUCT_LIST` (sản phẩm eat clean/tiểu đường/ít đường), kèm `RecipeHealthChatHandlerTest`.

**Acceptance criteria:**
- [ ] `RECIPE_SUGGESTION` ánh xạ đúng `SuggestedRecipe` (`productName`, `price`, `isRequired`, `activeProduct` theo tồn kho chi nhánh) và không văng 500 khi RAG lỗi.
- [ ] `HEALTH_ALLERGY` lọc bỏ công thức có nguyên liệu chứa `food_tags`/từ khóa vi phạm dị ứng (ví dụ `HAI_SAN`) hoặc ăn chay, trả `RECIPE_LIST` khi hỏi món ăn và `PRODUCT_LIST` khi hỏi sản phẩm ăn kiêng/ít đường.
- [ ] Có unit test cho cả Nhóm 2, nhánh fallback RAG lỗi, lọc dị ứng hải sản và lọc sản phẩm ít đường/eat clean.

**Verification:**
- [ ] Tests pass: `.\mvnw.cmd -Dtest=RecipeHealthChatHandlerTest test`

**Dependencies:** None

**Files likely touched:**
- `src/main/java/com/haui/UrbanMart/service/chat/RecipeHealthChatHandler.java`
- `src/test/java/com/haui/UrbanMart/service/chat/RecipeHealthChatHandlerTest.java`

**Estimated scope:** Small (2 files)

---

## Checkpoint: After Tasks 1–2

- [x] Toàn bộ test xanh: `.\mvnw.cmd test` (140/140)
- [x] Cập nhật trạng thái `spec/SPEC-chat-recipes-orders-policy.md` → `implemented`
