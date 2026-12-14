# Báo cáo Kiểm thử & Các Vấn đề Cần Chỉnh sửa — UrbanMart

> **Ngày kiểm thử:** 2026-12-14  
> **Môi trường:** Frontend `http://localhost:3000` (`Next.js 16.3.5`) ↔ Backend Ngrok `https://secure-logically-shepherd.ngrok-free.app`  
> **Kiểm thử tự động Backend:** `144/144` test pass (`.\mvnw.cmd test`, gồm `SecurityConfigCorsTest` và 4 test mới cho công thức & AI Chat).

---

## 1. Tổng hợp kết quả đạt được qua Ngrok
- **Kết nối Ngrok & CORS:** Đã sửa xong lỗi P0 (`ERR_NGROK_6024`). Toàn bộ API `GET`/`POST`/`PATCH` từ `http://localhost:3000` sang `https://secure-logically-shepherd.ngrok-free.app` trả **HTTP `200` JSON**, không còn lỗi CORS.
- **Luồng Guest:** Trang chủ responsive tốt trên Desktop (`1440px`) & Mobile (`375px`), `/products` (846 sản phẩm), tìm kiếm (`"bò"` → 398 kết quả), chi tiết sản phẩm đều hoạt động ổn định.
- **Luồng Customer (`0984476105`) & Đặt đơn COD:**
  - Thêm 2 sản phẩm vào giỏ, tự động áp dụng voucher `KHUYENMAI40K` (`-40.000 đ`), đặt thành công đơn COD **`#UM6187F742F6F54491811ED52442D7F0`** (`120.000 đ`, gồm `20.000 đ` ship) tại `UrbanMart Cầu Giấy`.
  - Đơn hàng và thông báo hiển thị đầy đủ tại `/account/orders` và `/account/notifications`; các trang `/account`, `/account/wish_list`, `/account/address` đều HTTP `200`.
- **Luồng Branch (`0900000099` — `UrbanMart Cau Giay`):** `/store`, `/store/orders`, `/store/inventory` (335 SP), `/store/import-requests` (tính năng **Gợi ý nhập hàng AI** hoạt động qua ngrok, đề xuất `SP008` — *Ca loc* `+2 kg`), `/store/reviews` đều HTTP `200`.
- **Luồng Admin (`0900000000`):** 11/12 trang quản trị (`/admin/dashboard`, `/products`, `/categories`, `/stores`, `/accounts`, `/inventory`, `/promotions`, `/vouchers`, `/incompatibilities`, `/replenishment`, `/refund`, `/reviews`) đều HTTP `200`.

---

## 2. Các vấn đề còn tồn đọng & Lỗi cần chỉnh sửa

### Mức độ P0 — Đã sửa & xác minh
1. ~~**Ngrok Browser Warning (`ERR_NGROK_6024`) & CORS**~~ → **ĐÃ SỬA:**
   - Đã thêm `"ngrok-skip-browser-warning"` vào `SecurityConfig.java` (`setAllowedHeaders`) kèm unit test `SecurityConfigCorsTest` và thêm header `"ngrok-skip-browser-warning": "true"` vào `axiosClient.ts` (FE).

---

### Mức độ P1 — Lỗi chức năng & API cần sửa

2. ~~**HTTP 500 tại trang Quản lý Công thức Admin (`/admin/recipes`)**~~ → **ĐÃ SỬA & XÁC MINH QUA NGROK:**
   - Đã xóa 3 bản ghi `recipe_ingredients` mồ côi trong DB, bổ sung `@NotFound(action = NotFoundAction.IGNORE)` ở [RecipeIngredient.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/entity/RecipeIngredient.java#L43-L45), và lọc bỏ nguyên liệu thiếu sản phẩm trong [RecipeService.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/service/RecipeService.java#L397-L401) & [RecipeAiSuggestionService.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/service/RecipeAiSuggestionService.java#L157-L161).
   - Xác minh trên Chrome qua ngrok: tất cả 7 công thức trang 1 (gồm `27253529-...` và `e526d6f5-...`) đều trả **HTTP `200`**, **0 toast lỗi**.

3. **AI Chat — 3 vấn đề về định tuyến Intent & RAG:**
   - ~~**Intent 3 (Gợi ý công thức):**~~ **ĐÃ SỬA & XÁC MINH QUA NGROK** — *"Gợi ý công thức món ăn từ thịt bò"* trả đúng **`RECIPE_LIST`** (*Lẩu sườn bò chua cay* kèm 4 nguyên liệu & nút thêm vào giỏ).
   - ~~**Intent 2 (So sánh sản phẩm):**~~ **ĐÃ SỬA & XÁC MINH QUA NGROK** — *"So sánh các sản phẩm này"* đọc `recentHistory` trong [CatalogCommerceChatHandler.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/service/chat/CatalogCommerceChatHandler.java#L220-L227) và trả đúng bảng **`PRODUCT_COMPARISON`**.
   - ~~**Intent 7 (Chào hỏi / TEXT):**~~ **ĐÃ SỬA BE (144/144 test pass, chờ restart ngrok để verify UI):** Đã sửa [ChatIntentClassifier.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/service/chat/ChatIntentClassifier.java#L70-L79) (`\ban gi\b` + rule `GENERAL`) và bổ sung xử lý riêng `ChatIntent.GENERAL` trong [ChatAssistantService.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/service/ChatAssistantService.java#L193-L216) để trả về câu chào/hướng dẫn `ChatResponseType.TEXT`.
   - **Rate limit (HTTP `429`):** Gửi tin nhắn liên tiếp nhanh bị chặn `429` (giữ nguyên cơ chế bảo vệ).

4. **Đường dẫn `/recipes` trên Frontend trả về `404 Not Found`**
   - **Triệu chứng:** Không có mục công thức trên menu/footer; truy cập trực tiếp `http://localhost:3000/recipes` báo `404`.
   - **Cách sửa:** Tạo trang `/recipes` trên FE hoặc gỡ tham chiếu nếu chưa triển khai.

5. **HTTP 403 `/api/v1/notifications/unread-count` khi Admin vào trang chủ `/`**
   - **Triệu chứng:** Khi đang đăng nhập `ADMIN` và vào `/`, trước khi redirect về `/admin/dashboard`, FE gọi API trên 4 lần và bị `403 Forbidden`, hiện toast `"Bạn không có quyền thực hiện thao tác này!"`.
   - **Cách sửa:** Kiểm tra `user.role` ở FE trước khi gọi API thông báo của Customer.

6. **Google Sign-In bị chặn origin trên `http://localhost:3000/auth/login`**
   - **Triệu chứng:** `[GSI_LOGGER]: The given origin is not allowed for the given client ID` (`accounts.google.com/gsi/button` trả `403`).
   - **Cách sửa:** Thêm `http://localhost:3000` vào **Authorized JavaScript origins** trên Google Cloud Console.

---

### Mức độ P2 — Giao diện Mobile, Dữ liệu & Tính năng giữ chỗ

7. **Sidebar mặc định mở trên Mobile (`375px`) ở `/store` và `/admin/dashboard`**
   - **Triệu chứng:** Khi mở `/store` hoặc `/admin/dashboard` ở kích thước Mobile `375px`, thanh sidebar bên trái mặc định mở sẵn và đè lên nửa trái nội dung chính (người dùng phải bấm nút `X` để đóng).
   - **Cách sửa:** Mặc định thu gọn sidebar (`isOpen = false`) khi viewport `< 768px` (`md`).

8. **Chat nhân viên chi nhánh (`/store/chats` & tab `Nhân viên Chi nhánh`) chưa khả dụng**
   - **Triệu chứng:** Hiển thị màn hình giữ chỗ *"Tính năng đang phát triển"*; chưa có kết nối WebSocket chủ động trên các trang Customer/Branch khi test.

9. **Dữ liệu Database còn trùng lặp & dữ liệu test tạm**
   - **Chi nhánh trùng tên có dấu / không dấu:** Có cả `UrbanMart Cầu Giấy` (6.384 SP) & `UrbanMart Cau Giay` (335 SP); `UrbanMart Hà Đông` (410 SP) & `UrbanMart Ha Dong` (400 SP).
   - **3 danh mục con không dấu (`Cam, buoi, quyt`, `Cu`, `Rau nem, rau thom`):** Nên đổi sang tiếng Việt có dấu.
   - **Dữ liệu test phát sinh:** Đơn COD test `#UM6187F742F6F54491811ED52442D7F0` (`120.000 đ`) và tài khoản Branch test `0900000099` (`UrbanMart Cau Giay`) — nên dọn nếu cần DB sạch trước khi nộp.

10. **Cảnh báo nhỏ trên Console Frontend**
    - Next.js `<Image>` thiếu prop `sizes` khi dùng `fill` trên product card, `/images/Banner1.jpeg`, `/images/Logo.jpeg`.
    - Một số `<input>` thiếu `id` hoặc `name` (cảnh báo Accessibility).
# Báo cáo Kiểm thử Toàn diện & Các Vấn đề Tồn đọng — UrbanMart

> **Ngày kiểm thử:** 2026-12-14 (Chạy mới hoàn toàn từ đầu sau khi sửa & restart Backend)  
> **Môi trường:** Frontend `http://localhost:3000` (`Next.js 16.3.5`) ↔ Backend Ngrok `https://secure-logically-shepherd.ngrok-free.app`  
> **Bộ test tự động Backend:** `144/144` test pass (`.\mvnw.cmd test`, 0 failures, 0 errors, 0 skipped).

---

## 1. Tổng hợp kết quả kiểm thử E2E trên Chrome

| Nhóm luồng | Phạm vi đã test | Trạng thái | Ghi chú |
|---|---|---|---|
| **Ngrok & CORS** | Kết nối API từ `http://localhost:3000` sang `secure-logically-shepherd.ngrok-free.app` | **PASS** | 0 lỗi CORS, 0 trang chặn `ERR_NGROK_6024`, toàn bộ API trả HTTP `200` JSON. |
| **Guest** | `/`, `/products` (846 SP), tìm kiếm `"bò"` (398 SP), chi tiết sản phẩm, Desktop `1440px` & Mobile `375px` | **PASS** | Layout sạch, không tràn ngang; riêng `/recipes` trả `404`. |
| **Customer** (`0984476105`) | Đăng nhập, chọn `UrbanMart Cầu Giấy`, `/cart`, `/checkout` (COD/VNPAY-QR), `/account`, `/account/orders`, `/account/wish_list`, `/account/address`, `/account/notifications` | **PASS** | Toàn bộ HTTP `200`, 0 lỗi console; thấy đơn COD `#UM6187F742F6F54491811ED52442D7F0` (`120.000 đ`). |
| **Trợ lý AI (7/7 Intent)** | 1) Chào hỏi `TEXT`, 2) Tìm SP `PRODUCT_LIST`, 3) So sánh `PRODUCT_COMPARISON`, 4) Công thức `RECIPE_LIST`, 5) Voucher `VOUCHER_LIST`/`TEXT`, 6) Trạng thái đơn `ORDER_STATUS`, 7) Chính sách chi nhánh `BRANCH_POLICY` | **PASS (7/7)** | Tất cả trả đúng loại thẻ UI & dữ liệu thật; có 1 lần chạm rate-limit `429` khi gửi quá nhanh và pass khi thử lại. |
| **Branch** (`0900000099`) | `/store`, `/store/orders`, `/store/inventory` (335 SP), `/store/import-requests` + **Gợi ý nhập hàng AI** (`SP008 Ca loc +2 kg`), `/store/reviews`, `/store/chats` | **PASS** | Toàn bộ API HTTP `200`, 0 lỗi console. |
| **Admin** (`0900000000`) | `/admin/dashboard`, `/admin/recipes` (27 công thức), `/admin/products`, `/admin/categories`, `/admin/stores`, `/admin/accounts`, `/admin/inventory`, `/admin/promotions`, `/admin/vouchers`, `/admin/incompatibilities`, `/admin/replenishment`, `/admin/refund`, `/admin/reviews` | **PASS** | Toàn bộ 13 trang Admin trả HTTP `200`, 0 lỗi console, 0 toast lỗi (lỗi `500` ở `/admin/recipes` đã được khắc phục hoàn toàn). |

---

## 2. Các vấn đề còn tồn đọng (Frontend / Cấu hình / Dữ liệu)

*(Hiện tại không còn lỗi P0 hay lỗi HTTP 500 ở Backend trong toàn bộ các luồng đã kiểm thử).*

### Mức độ P1 — Cần xử lý trước khi demo chính thức
1. **Route `/recipes` trên Frontend trả `404 Not Found`**
   - **Vị trí:** `http://localhost:3000/recipes` (FE chưa có trang danh sách công thức nấu ăn riêng và chưa gắn link trên menu/footer; công thức hiện chỉ truy cập qua Trợ lý AI hoặc `/admin/recipes`).
2. **Google Sign-In bị chặn origin trên `/auth/login`**
   - **Triệu chứng:** Console báo `[GSI_LOGGER]: The given origin is not allowed for the given client ID.` (`accounts.google.com/gsi/button` trả `403`).
   - **Cách sửa:** Thêm `http://localhost:3000` (và domain deploy nếu có) vào **Authorized JavaScript origins** trên Google Cloud Console.

### Mức độ P2 — Tối ưu hiệu năng, Giao diện Mobile & Dữ liệu
3. **Hiệu năng trang `/admin/promotions` (Fan-out ~259 request khi mở trang)**
   - **Triệu chứng:** Khi mở `/admin/promotions`, Frontend gửi hàng loạt request cho từng danh mục (~259 request), dễ gây chậm khi chạy qua mạng/ngrok.
   - **Cách sửa:** Gom dữ liệu khuyến mãi theo danh mục ở 1 API tổng hợp hoặc tải lười (lazy load) khi mở từng danh mục.
4. **Sidebar mặc định mở trên Mobile (`375px`) ở `/store` và `/admin/dashboard`**
   - **Triệu chứng:** Ở màn hình `375x812`, thanh sidebar bên trái mặc định mở sẵn và đè lên nửa trái nội dung (người dùng phải bấm `X` để đóng).
   - **Cách sửa:** Mặc định thu gọn sidebar (`isOpen = false`) khi viewport `< 768px`.
5. **Chat nhân viên chi nhánh (`/store/chats` & tab `Nhân viên Chi nhánh`)**
   - **Triệu chứng:** Trang hiển thị *"Tính năng đang phát triển"* và chưa mở kết nối WebSocket trên trang giữ chỗ này.
6. **Dọn dữ liệu Database trước khi đóng gói/nộp**
   - **Chi nhánh trùng tên có dấu / không dấu:** Còn cặp `UrbanMart Cầu Giấy` & `UrbanMart Cau Giay`, `UrbanMart Hà Đông` & `UrbanMart Ha Dong`.
   - **3 danh mục con không dấu (`Cam, buoi, quyt`, `Cu`, `Rau nem, rau thom`):** Nên chuẩn hóa tên tiếng Việt có dấu.
   - **Dữ liệu test phát sinh:** Tài khoản Branch test `0900000099` và đơn COD test `#UM6187F742F6F54491811ED52442D7F0` (`120.000 đ`).
7. **Cảnh báo nhỏ trên Console Frontend**
   - Next.js `<Image>` thiếu prop `sizes` khi dùng `fill` trên product card, `/images/Banner1.jpeg`, `/images/Logo.jpeg`.
   - Một số `<input>` form thiếu `id` hoặc `name` (cảnh báo Accessibility).

