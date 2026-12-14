# Hướng dẫn tích hợp AI Chat cho Frontend (UrbanMart)

Tài liệu này mô tả đầy đủ hợp đồng API Backend vừa nâng cấp cho hệ thống AI Chat (hỗ trợ **7 nhóm câu hỏi** trên 1 cổng duy nhất, trả về **Rich UI Cards** thống nhất và **lưu lịch sử hội thoại theo phiên** trong PostgreSQL).

> **Lưu ý trước khi chạy Backend local (Bắt buộc):** Sau khi pull code Backend mới nhất, cần áp thêm migration **`V29__chat_history.sql`** vào PostgreSQL (vì dự án bật `ddl-auto=validate`, không chạy `V29` sẽ không khởi động được Backend):
> - **Windows PowerShell** (chạy tại thư mục gốc Backend `UrbanMart`):
>   ```powershell
>   Get-Content db\migrations\V29__chat_history.sql -Raw | docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart
>   ```
> - **Linux / macOS / Git Bash:**
>   ```bash
>   docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart < db/migrations/V29__chat_history.sql
>   ```
> *(File `V29__chat_history.sql` dùng `IF NOT EXISTS` nên chạy lại nhiều lần vẫn an toàn.)*

---

## 1. Tổng quan API

Mọi endpoint dưới đây đều yêu cầu Header `Authorization: Bearer <JWT>` và chỉ dành cho tài khoản có role `CUSTOMER` (role khác trả `403`).

| STT | Method & Endpoint | Trạng thái | Mục đích |
|---|---|---|---|
| 1 | `POST /api/chat/send-message` | **Nâng cấp Response** | Cổng AI trung tâm xử lý cả 7 nhóm câu hỏi, trả Rich UI Cards thống nhất và tự động lưu lịch sử |
| 2 | `GET /api/chat/sessions` | **Mới** | Lấy danh sách tối đa 50 phiên chat gần nhất của user (dùng cho sidebar chuyển phiên / đồng bộ đa thiết bị) |
| 3 | `GET /api/chat/sessions/{sessionId}/messages` | **Mới** | Lấy tối đa 100 tin nhắn gần nhất của 1 phiên (khôi phục cả văn bản lẫn thẻ UI khi F5 / đổi thiết bị) |
| 4 | `POST /api/v1/ai/recipes/suggestions` | **Giữ nguyên** | Giữ nguyên hợp đồng cũ cho màn hình/Quick Prompt gợi ý món ăn chuyên sâu |

> **Breaking change cần chú ý:** Trường `type` trong response của `POST /api/chat/send-message` đã đổi từ bộ cũ (`RECOMMEND_PRODUCTS`, `RECOMMEND_VOUCHERS`, `TEXT_ONLY`) sang **7 giá trị chuẩn mới**:
> `PRODUCT_LIST` | `RECIPE_LIST` | `PRODUCT_COMPARISON` | `VOUCHER_LIST` | `ORDER_STATUS` | `BRANCH_POLICY` | `TEXT`

---

## 2. TypeScript Types (dùng trực tiếp cho FE)

```ts
export type ChatMode = "AI" | "STAFF";

export type ChatResponseType =
  | "PRODUCT_LIST"
  | "RECIPE_LIST"
  | "PRODUCT_COMPARISON"
  | "VOUCHER_LIST"
  | "ORDER_STATUS"
  | "BRANCH_POLICY"
  | "TEXT";

export interface SendChatMessageRequest {
  mode: "AI";
  sessionId: string; // Pattern: [A-Za-z0-9_-]{1,100}, khuyên dùng crypto.randomUUID()
  message: string;   // Tối đa 2000 ký tự
  branchId: string;  // UUID chi nhánh đang chọn
  context?: {
    currentCartTotal?: number; // Tổng tiền giỏ hàng hiện tại (BE vẫn ưu tiên giỏ hàng thật trong DB)
    categoryId?: string;       // UUID danh mục đang xem (nếu có)
  };
}

export interface SuggestedProduct {
  id: string;
  sku: string;
  name: string;
  basePrice: number;
  displayPrice: number;
  imageUrl: string | null;
  unit: string;
  availableQuantity: number;
  inStock: boolean;
  badgeText: string | null; // Ví dụ "Giảm 10%", null nếu không giảm giá
}

export interface SuggestedRecipeIngredient {
  productId: string;
  productName: string;
  imageUrl: string | null;
  price: number;
  unit: string;
  quantity: number;
  isRequired: boolean;
  activeProduct: boolean; // Đã đối chiếu tồn kho thực tế tại branchId
}

export interface SuggestedRecipe {
  recipeId: string;
  name: string;
  category: string;
  description: string | null;
  imageUrl: string | null;
  reason: string;
  ingredients: SuggestedRecipeIngredient[];
}

export interface ComparisonTable {
  headers: string[];  // ["Tiêu chí", "Sản phẩm A", "Sản phẩm B"]
  rows: string[][];   // [["Giá bán", "24.000đ / Lon", "13.500đ / Lon"], ...]
}

export interface SuggestedVoucher {
  id: string;
  code: string;
  title: string;
  discountType: "FIXED" | "PERCENTAGE";
  discountValue: number;
  maxDiscountAmount: number | null;
  minOrderAmount: number;
  endDate: string;          // ISO-8601
  canApply: boolean;
  amountToMinOrder: number; // Số tiền cần mua thêm (0 nếu canApply = true)
  applicableCategoryIds: string[];
}

export interface SuggestedOrder {
  orderId: string;
  orderCode: string;
  status: string;           // PENDING | PROCESSING | SHIPPING | READY_FOR_PICKUP | ...
  statusLabel: string;      // Nhãn tiếng Việt: "Đang giao hàng", "Chờ xác nhận", ...
  totalAmount: number;
  itemCount: number;
  estimatedDelivery: string | null; // "HH:mm dd/MM/yyyy" hoặc null nếu đơn chưa có giờ dự kiến
  createdAt: string;        // ISO-8601
}

export interface ChatMessageResponse {
  messageId: string;
  sessionId: string;
  mode: ChatMode;
  sender: "USER" | "BOT";
  senderName: string;
  type: ChatResponseType;
  replyText: string; // Hỗ trợ Markdown (**in đậm**, - gạch đầu dòng, \n xuống dòng)
  suggestedProducts: SuggestedProduct[];
  suggestedRecipes: SuggestedRecipe[];
  comparisonTable: ComparisonTable | null;
  suggestedVouchers: SuggestedVoucher[];
  suggestedOrders: SuggestedOrder[];
  quickReplies: string[];
  timestamp: string; // ISO-8601 (OffsetDateTime), FE tự format sang "HH:mm"
}

export interface ChatSessionSummaryResponse {
  sessionId: string;
  branchId: string;
  title: string;     // Tự cắt gọn từ tin nhắn đầu tiên của phiên
  createdAt: string; // ISO-8601
  updatedAt: string; // ISO-8601
}
```

---

## 3. Chi tiết từng Endpoint

### 3.1. `POST /api/chat/send-message`

- **Lưu ý trong `aiService.ts`:** Nếu FE đã khai báo `context?: { currentCartTotal, categoryId }`, nhớ truyền `context` vào request body (BE dùng làm fallback khi giỏ hàng DB rỗng, còn khi khách có hàng trong giỏ DB hoặc nêu số tiền trực tiếp trong câu chat như `"đơn 180k"` thì BE tự tính chính xác).
- **Quy ước dữ liệu đầu ra:**
  - Mọi mảng không dùng trong lượt trả lời luôn là mảng rỗng `[]` (không bao giờ `null`).
  - `comparisonTable` là `null` khi không phải so sánh.
  - `replyText` có thể chứa Markdown nhẹ (`**in đậm**`, `- danh sách`, `\n`) — FE nên render bằng Markdown renderer (tắt raw HTML để tránh XSS).
  - `timestamp` là chuỗi ISO-8601 UTC (`2026-12-11T16:00:00Z`), FE format theo múi giờ người dùng (ví dụ `HH:mm`).

### 3.2. `GET /api/chat/sessions`

Trả về danh sách các phiên chat của user hiện tại, sắp xếp theo `updatedAt` mới nhất (tối đa 50 phiên):

```json
{
  "status": "success",
  "message": "Lấy danh sách phiên chat thành công",
  "data": [
    {
      "sessionId": "session-uuid-456",
      "branchId": "branch-uuid-123",
      "title": "Tìm giúp mình các loại bia dưới 25.000đ/lon",
      "createdAt": "2026-12-11T15:30:00Z",
      "updatedAt": "2026-12-11T16:00:00Z"
    }
  ]
}
```

### 3.3. `GET /api/chat/sessions/{sessionId}/messages`

Khôi phục toàn bộ lịch sử tin nhắn (`USER` và `BOT`) của một phiên theo thứ tự thời gian tăng dần (tối đa 100 tin nhắn gần nhất):
- Tin nhắn `BOT` trả lại **đầy đủ các thẻ UI** đã lưu (`suggestedProducts`, `suggestedRecipes`, `comparisonTable`, `suggestedVouchers`, `suggestedOrders`, `quickReplies`).
- Tin nhắn `USER` có `sender: "USER"`, `senderName: "Bạn"`, `type: "TEXT"`, các mảng thẻ là `[]`.
- Nếu `sessionId` chưa từng gửi tin nhắn (phiên vừa tạo mới) → trả **`200` với `data: []`** (không trả 404).
- Nếu `sessionId` thuộc về khách hàng khác → trả **`403 Forbidden`**.
- Nếu `sessionId` không khớp `[A-Za-z0-9_-]{1,100}` → trả **`400 Bad Request`**.

---

## 4. Quy tắc render Rich UI Cards theo `type`

FE chỉ cần 1 component tin nhắn duy nhất, đọc `message.type` (và kiểm tra mảng không rỗng) để render thẻ tương ứng:

| `type` | Nhóm câu hỏi | Dữ liệu chính | Gợi ý hiển thị UI |
|---|---|---|---|
| `PRODUCT_LIST` | Nhóm 1 (Tìm/lọc giá), Nhóm 3 (Eat clean/tiểu đường), Nhóm 4 (SP thay thế khi hết hàng), Nhóm 5 (Chi tiết SP), Nhóm 6 (SP đang giảm giá) | `replyText` + `suggestedProducts` | Danh sách thẻ SP kèm giá, `badgeText` (nếu khác `null`), trạng thái `inStock` và nút **Thêm vào giỏ** (disable nếu `inStock === false`) |
| `RECIPE_LIST` | Nhóm 2 (Gợi ý món & combo), Nhóm 3 (Món ăn an toàn dị ứng / ăn chay) | `replyText` + `suggestedRecipes` | Tái sử dụng `<RecipeSuggestionCards />` (hiển thị danh sách `ingredients`, đánh dấu nguyên liệu `activeProduct === false` đang tạm hết tại chi nhánh, nút **Thêm tất cả nguyên liệu vào giỏ**) |
| `PRODUCT_COMPARISON` | Nhóm 4 (So sánh 2–3 sản phẩm) | `replyText` + `comparisonTable` + `suggestedProducts` | Render bảng so sánh mini từ `comparisonTable.headers` / `rows`, kèm các thẻ `suggestedProducts` bên dưới để khách bấm **Thêm vào giỏ** |
| `VOUCHER_LIST` | Nhóm 6 (Voucher & tối ưu giỏ hàng / freeship) | `replyText` + `suggestedVouchers` | Thẻ voucher: nếu `canApply === true` → nút **Lấy mã / Áp dụng**; nếu `canApply === false` → hiện `"Mua thêm <amountToMinOrder>đ để áp dụng"` |
| `ORDER_STATUS` | Nhóm 7a (Tra cứu đơn hàng) | `replyText` + `suggestedOrders` | Thẻ đơn hàng hiển thị `orderCode`, badge màu theo `status` với nhãn `statusLabel`, `totalAmount`, `itemCount`, `estimatedDelivery` (ẩn nếu `null`), bấm vào chuyển tới `/orders/{orderId}` |
| `BRANCH_POLICY` | Nhóm 7b (Giờ mở cửa, phí ship, đổi trả) | `replyText` (Markdown) + `quickReplies` | Bong bóng chat Markdown rõ ràng kèm các nút gợi ý nhanh |
| `TEXT` | Chào hỏi, hỏi đáp chung, hoặc khi không tìm thấy kết quả khớp | `replyText` + `quickReplies` | Bong bóng văn bản thông thường |

> **Quick Replies:** Mọi phản hồi `BOT` đều có `quickReplies` (mảng chuỗi). Khi user bấm vào một chip, FE chỉ cần gửi chính chuỗi đó lên `POST /api/chat/send-message` trong cùng `sessionId`.

---

## 5. Luồng quản lý phiên (`sessionId`) phía Frontend

1. **Khi mở khung chat lần đầu:**
   - Gọi `GET /api/chat/sessions` để nạp danh sách các phiên cũ lên sidebar/dropdown.
   - Chọn phiên mới nhất (hoặc nếu chưa có phiên nào thì sinh `sessionId = crypto.randomUUID()`).
2. **Khi tải lại trang (F5) hoặc bấm chọn 1 phiên cũ trên sidebar:**
   - Lưu `activeSessionId` (state/URL) và gọi `GET /api/chat/sessions/{activeSessionId}/messages` để render lại toàn bộ tin nhắn + thẻ UI.
3. **Khi user bấm "Cuộc trò chuyện mới" (New Chat):**
   - Sinh `sessionId = crypto.randomUUID()`, xóa danh sách tin nhắn đang hiển thị trên UI.
   - Không cần gọi API tạo phiên trước — phiên sẽ tự được Backend tạo ở lần `POST /api/chat/send-message` đầu tiên (sau đó gọi lại `GET /api/chat/sessions` để cập nhật tiêu đề lên sidebar).

---

## 6. Mã lỗi HTTP cần xử lý

| HTTP Status | Nguyên nhân | Gợi ý xử lý UI |
|---|---|---|
| `400` | Request không hợp lệ (`message` rỗng, `sessionId` sai định dạng, gửi `attachments` chưa hỗ trợ) | Hiển thị thông báo lỗi từ `message` |
| `401` | Chưa đăng nhập hoặc JWT hết hạn | Điều hướng đăng nhập / refresh token |
| `403` | Tài khoản không phải `CUSTOMER`, hoặc truy cập `sessionId` của người khác | Thông báo không có quyền; nếu trùng `sessionId` thì tạo `sessionId` mới |
| `429` | Vượt giới hạn tần suất gửi tin nhắn AI (rate limit) | Thông báo khách chờ một lát rồi gửi lại |
| `501` | Gửi `mode: "STAFF"` (chưa hỗ trợ) | Chỉ dùng `mode: "AI"` |
| `502` | Gemini tạm thời không trả phản hồi hợp lệ | Hiển thị nút **Thử lại** |
