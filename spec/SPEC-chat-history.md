# Spec: `chat-history` — Lưu phiên chat & Lịch sử hội thoại DB — V1

Module id: `chat-history` (theo [capability-map.md](capability-map.md))
Phụ thuộc: `chat-core` (`implemented`)
Trạng thái: implemented (đã xác minh bằng 123/123 test xanh qua `.\mvnw.cmd test`, gồm `UrbanMartApplicationTests` kiểm tra `ddl-auto=validate` với `V29`)

## Objective

Lưu trữ phiên trò chuyện (`sessionId`) và toàn bộ lịch sử tin nhắn (bao gồm payload thẻ giao diện Rich UI Cards) vào PostgreSQL để:
1. Khách hàng tải lại trang (F5) hoặc đổi thiết bị vẫn khôi phục nguyên vẹn đoạn chat và các thẻ sản phẩm / công thức / bảng so sánh / voucher / đơn hàng qua `GET /api/chat/sessions/{sessionId}/messages`.
2. Frontend có thể liệt kê các phiên chat trước đó của khách để chuyển đổi qua lại (`GET /api/chat/sessions`).
3. `ChatAssistantService` tự động đọc các lượt hội thoại gần nhất của phiên (qua `ChatHistoryPort` đã khai báo ở `chat-core`) để AI hiểu ngữ cảnh nối tiếp.
4. Cô lập tuyệt đối dữ liệu giữa các khách hàng: khách A không bao giờ đọc hoặc ghi đè được `sessionId` thuộc về khách B.

## Database Schema (`db/migrations/V29__chat_history.sql`)

```sql
CREATE TABLE chat_sessions (
    session_id  VARCHAR(100) PRIMARY KEY,
    customer_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    branch_id   UUID NOT NULL REFERENCES branches(id),
    title       VARCHAR(120) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chat_sessions_customer_updated
    ON chat_sessions(customer_id, updated_at DESC);

CREATE TABLE chat_messages (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id   VARCHAR(100) NOT NULL REFERENCES chat_sessions(session_id) ON DELETE CASCADE,
    sender       VARCHAR(10) NOT NULL CHECK (sender IN ('USER', 'BOT')),
    sender_name  VARCHAR(100) NOT NULL,
    type         VARCHAR(30) NOT NULL,
    reply_text   TEXT NOT NULL,
    payload_json JSONB,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_chat_messages_session_created
    ON chat_messages(session_id, created_at ASC);
```

- `payload_json` (chỉ có ở tin nhắn `BOT`, `NULL` ở `USER`) lưu JSON gồm `suggestedProducts`, `suggestedRecipes`, `comparisonTable`, `suggestedVouchers`, `suggestedOrders`, `quickReplies`.

## API Contract

### 1. `GET /api/chat/sessions/{sessionId}/messages`
- **Auth:** `@PreAuthorize("isAuthenticated()")`, chỉ `UserRole.CUSTOMER` (role khác → `403`).
- **Validation:** `sessionId` khớp `[A-Za-z0-9_-]{1,100}` (sai → `400`).
- **Quyền sở hữu phiên:**
  - Nếu `sessionId` chưa tồn tại trong DB → trả `200` với `data: []` (để FE mở phiên mới và gọi load lịch sử không bị 404).
  - Nếu `sessionId` tồn tại nhưng `customer_id != currentUser.getId()` → ném `AccessDeniedException` (`403`).
- **Response:** `ApiResponse<List<ChatMessageResponse>>` sắp xếp theo `created_at ASC` (tối đa 100 tin nhắn gần nhất của phiên):
  - Tin nhắn `USER`: `sender = "USER"`, `senderName = "Bạn"`, `type = TEXT`, `replyText = <nội dung khách hỏi>`, các mảng thẻ rỗng `[]`, `comparisonTable = null`.
  - Tin nhắn `BOT`: khôi phục đầy đủ `type`, `replyText` và toàn bộ thẻ UI từ `payload_json`.

### 2. `GET /api/chat/sessions`
- **Auth:** `@PreAuthorize("isAuthenticated()")`, chỉ `UserRole.CUSTOMER` (role khác → `403`).
- **Response:** `ApiResponse<List<ChatSessionSummaryResponse>>` (tối đa 50 phiên mới nhất của `currentUser`, sắp xếp `updated_at DESC`):
  ```json
  {
    "sessionId": "session-uuid-456",
    "branchId": "branch-uuid",
    "title": "Tìm giúp mình các loại bia dưới 25.000đ/lon",
    "createdAt": "2026-12-11T15:30:00Z",
    "updatedAt": "2026-12-11T16:00:00Z"
  }
  ```

### 3. Tích hợp vào `POST /api/chat/send-message` (qua `ChatHistoryPort`)
- `ChatHistoryService` implement `ChatHistoryPort` (Spring tự inject vào `Optional<ChatHistoryPort>` của `ChatAssistantService`).
- `loadRecent(customerId, sessionId, limit)`: kiểm tra chủ sở hữu phiên (403 nếu thuộc khách khác); lấy `limit` tin nhắn mới nhất rồi đảo lại theo thứ tự cũ → mới.
- `recordTurn(customerId, branchId, sessionId, userMessage, botResponse)`:
  - Tạo `chat_sessions` nếu chưa tồn tại (`title` cắt gọn từ `userMessage`, tối đa 100 ký tự).
  - Kiểm tra chủ sở hữu phiên (403 nếu thuộc khách khác).
  - Lưu 1 dòng `USER` (thời điểm trước 1ms hoặc thứ tự tạo đảm bảo `USER` đứng trước `BOT`) và 1 dòng `BOT` (kèm `payload_json`), cập nhật `chat_sessions.updated_at`.

## Tech Stack

Java 21, Spring Boot 4.1.1, Spring Data JPA + Hibernate (`ddl-auto=validate`), PostgreSQL 16 (`JSONB` qua `@JdbcTypeCode(SqlTypes.JSON)`), Jackson (`tools.jackson.databind`), JUnit 5 + Mockito.

## Commands

```powershell
Áp migration DB local: Get-Content db\migrations\V29__chat_history.sql -Raw | docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart
Chỉ test history:      .\mvnw.cmd -Dtest=ChatHistoryServiceTest,ChatControllerTest test
Toàn bộ test:          .\mvnw.cmd test
```

## Project Structure

```
db/migrations/V29__chat_history.sql                                        → Migration tạo chat_sessions & chat_messages
src/main/java/com/haui/UrbanMart/entity/ChatSession.java                   → Entity chat_sessions
src/main/java/com/haui/UrbanMart/entity/ChatMessage.java                   → Entity chat_messages (JSONB payload)
src/main/java/com/haui/UrbanMart/repository/ChatSessionRepository.java     → Truy vấn phiên theo customerId
src/main/java/com/haui/UrbanMart/repository/ChatMessageRepository.java     → Truy vấn tin nhắn theo sessionId
src/main/java/com/haui/UrbanMart/dto/response/ChatSessionSummaryResponse.java → DTO danh sách phiên
src/main/java/com/haui/UrbanMart/service/chat/ChatHistoryService.java      → Implement ChatHistoryPort + query API
src/main/java/com/haui/UrbanMart/controller/ChatController.java            → Thêm 2 endpoint GET lịch sử/phiên
src/test/java/com/haui/UrbanMart/service/chat/ChatHistoryServiceTest.java  → Unit test cô lập chủ sở hữu, lưu/đọc thẻ UI
```

## Code Style

- Dùng `@JdbcTypeCode(SqlTypes.JSON)` giống [Branch.java](file:///c:/Users/dung2/Documents/DACN/SourceBE/UrbanMart/src/main/java/com/haui/UrbanMart/entity/Branch.java#L57-L59) để map cột `JSONB` sang record `ChatMessagePayload` (hoặc `String`/DTO).
- Không log nội dung `userMessage` hay `replyText`; chỉ log `sessionId`/lỗi kỹ thuật nếu cần.
- Giữ `@Transactional` rõ ràng: `recordTurn` ghi `session` + 2 `message` trong 1 transaction; các hàm đọc dùng `@Transactional(readOnly = true)`.

## Testing Strategy

- Unit test JUnit 5 + Mockito trong `ChatHistoryServiceTest`:
  - Tạo phiên mới khi `sessionId` chưa tồn tại, rút gọn `title` hợp lệ.
  - Từ chối `403 AccessDeniedException` khi khách B gọi `loadRecent`, `recordTurn`, hoặc `getSessionMessages` trên `sessionId` của khách A.
  - Khôi phục đầy đủ `suggestedProducts`, `suggestedRecipes`, `comparisonTable`, `suggestedVouchers`, `suggestedOrders`, `quickReplies` từ `payload_json`.
  - Trả danh sách rỗng `[]` khi `getSessionMessages` gọi trên `sessionId` chưa tồn tại.
  - `loadRecent` trả đúng thứ tự cũ → mới.
- Chạy `UrbanMartApplicationTests` sau khi áp `V29__chat_history.sql` lên PostgreSQL local để xác minh Hibernate `ddl-auto=validate` khớp 100% schema.

## Boundaries

- **Always:** Kiểm tra quyền sở hữu `customerId` ở mọi thao tác đọc/ghi phiên; giữ nguyên hợp đồng `POST /api/chat/send-message`; chạy `.\mvnw.cmd test` xanh (bao gồm `ddl-auto=validate`).
- **Ask first:** Thêm endpoint xóa/đổi tên phiên; thêm phân trang cursor phức tạp; thay đổi `ChatMessageResponse` đã chốt ở `chat-core`.
- **Never:** Cho phép user đọc/ghi phiên của user khác; xóa test cũ; log nội dung tin nhắn khách hàng.

## Success Criteria

1. Migration `db/migrations/V29__chat_history.sql` áp sạch lên PostgreSQL và `UrbanMartApplicationTests` (`ddl-auto=validate`) xanh.
2. Gửi tin nhắn qua `POST /api/chat/send-message` tự động lưu phiên + cặp tin nhắn `USER`/`BOT` (kèm payload thẻ UI) vào DB.
3. `GET /api/chat/sessions/{sessionId}/messages` trả lịch sử đúng thứ tự thời gian, khôi phục nguyên vẹn thẻ UI, trả `[]` nếu phiên chưa tồn tại, và trả `403` nếu phiên thuộc khách hàng khác.
4. `GET /api/chat/sessions` trả danh sách các phiên của chính khách hàng hiện tại sắp xếp theo `updatedAt` mới nhất.
5. `.\mvnw.cmd test` xanh toàn bộ (bao gồm `ChatHistoryServiceTest`).

## Out of Scope (Deferred)

- Xóa phiên chat (`DELETE /api/chat/sessions/{sessionId}`) và đổi tên phiên thủ công → V2.
- TTL / dọn dẹp phiên chat cũ tự động theo lịch → V2.
- Lưu tệp đính kèm hình ảnh trong lịch sử chat → V2.

## Open Questions

Đã chốt toàn bộ:
1. Giữ cả 2 endpoint `GET /api/chat/sessions/{sessionId}/messages` và `GET /api/chat/sessions`.
2. `GET /api/chat/sessions/{sessionId}/messages` trả `200` kèm `data: []` khi `sessionId` chưa tồn tại trong DB.
