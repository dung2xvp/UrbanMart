# Implementation Plan: Độ tin cậy và đúng chủ đề của AI (UrbanMart) — V1

Source spec: `spec/SPEC-ai-optimization.md` (R1–R5)
Task list: `tasks/todo.md`

## Overview

Bốn thay đổi độ tin cậy (R1–R4) và một sửa lỗi gợi ý sản phẩm lẫn lộn (R5), toàn bộ ở backend. Không đổi API, không thêm migration, không thêm dependency.

## Kết quả điều tra khi lập kế hoạch (đã kiểm tra, không đoán)

| Điều tra | Kết quả | Ảnh hưởng tới kế hoạch |
|---|---|---|
| Timeout của Spring AI 2.0.2 | **Không có** thuộc tính `timeout` cho `spring.ai.google.genai` (chỉ có api-key, credentials-uri, project-id, location, model, ...). SDK `google-genai 1.65.0` có `HttpOptions.timeout` (ms). Chat tạo bean `Client googleGenAiClient` (có `@ConditionalOnMissingBean`); embedding có `GoogleGenAiEmbeddingConnectionDetails.Builder.genAiClient(Client)` | R4: tự định nghĩa một `Client` có `HttpOptions.timeout` dùng chung cho chat và embedding, trong `GeminiConfig.java` (hiện là file rỗng) |
| Đọc token | `.entity(...)` không trả metadata. `ChatClientCustomizer` và `CallAdvisor` có trong `spring-ai-client-chat 2.0.2` | R4: một `CallAdvisor` gắn qua `ChatClientCustomizer` toàn cục; service không phải đổi cách gọi, test hiện dùng mock `ChatClient.Builder` không bị ảnh hưởng |
| Test hiện có ràng buộc R5 | `ChatAssistantServiceTest` kiểm tra từ khóa **không dấu** (`sua`, `lau`, `thai`) và việc khớp qua **mô tả/thương hiệu** | Spec R5 đã sửa: giữ từ khóa không dấu, khớp theo từ nguyên vẹn, xếp hạng theo trường thay vì loại mô tả/thương hiệu. Không phải xóa test nào |
| Gọi API sau commit | `RecipeKnowledgeService.indexRecipe` là `@Transactional`. Listener `AFTER_COMMIT` cần `@Transactional(propagation = REQUIRES_NEW)`, nếu không việc ghi embedding có thể không được commit | R2: listener dùng `REQUIRES_NEW`; mẫu có sẵn ở `NotificationRealtimeListener` |
| Chạy test | `UrbanMartApplicationTests` là `@SpringBootTest` chạy trên Postgres thật; `./mvnw clean verify` cần `docker compose up -d` và đã áp migration | Chạy baseline trước khi sửa; dùng `contextLoads` để kiểm tra bean `Client` ghi đè không gây xung đột |

## Architecture Decisions

- **Dự phòng nằm trong service, không đổi DTO** (R1): bắt `RuntimeException` ở `rankWithGemini` và gọi lại `applyAiRanking(candidates, List.of())` đã có sẵn lý do cố định.
- **Một `Client` Gemini dùng chung có timeout** (R4): ghi đè bean thay vì bọc từng lệnh gọi bằng thread/future, để timeout áp dụng ở tầng HTTP.
- **Log bằng advisor** (R4): gắn qua `ChatClientCustomizer`; tên tính năng truyền bằng tham số advisor `ai.feature` đặt tại điểm gọi. Embedding không qua advisor nên log thời gian ngay trong `RecipeKnowledgeService`.
- **Lập chỉ mục sau commit bằng sự kiện** (R2): theo mẫu `BranchOrderCreatedEvent` + `@TransactionalEventListener(AFTER_COMMIT)`. Vẫn chạy đồng bộ trong request admin (bị chặn bởi timeout R4), chuyển bất đồng bộ để V2.
- **R5 chỉ sửa trong `ChatAssistantService`** (spec: sửa `BranchInventorySearchRepositoryImpl`/`ProductService` thuộc "Ask first" vì website dùng chung): lấy nhiều ứng viên hơn từ SQL, lọc theo từ nguyên vẹn và xếp hạng ở bộ nhớ.

## Dependency Graph

```
Baseline xanh (docker + test)
   │
   ├── T1 Client có timeout (GeminiConfig) ──► T5 Advisor log ──► T6 Gắn tên tính năng
   │
   ├── T2 R1 Restock dự phòng        (độc lập)
   ├── T3 R3 Nới cổng RAG            (độc lập)
   ├── T4 R2 Lập chỉ mục sau commit  (độc lập; hưởng lợi từ T1)
   │
   └── T7 R5 lọc từ nguyên vẹn ──► T8 R5 xếp hạng ──► T9 R5 hết pool A–Z ──► T10 R5 ưu tiên có dấu
```

Các nhánh T2, T3, T4, R5 độc lập nhau và có thể làm song song nếu có nhiều phiên; trong cùng một phiên làm theo thứ tự trong `tasks/todo.md`. Các task R5 cùng sửa `ChatAssistantService` nên phải tuần tự.

## Task List

Chi tiết từng task (tiêu chí nghiệm thu, cách kiểm tra, file) nằm trong `tasks/todo.md`.

### Phase 0: Baseline
- [ ] T0: Chạy baseline test

### Phase 1: Độ tin cậy cốt lõi
- [ ] T1: Client Gemini có timeout (R4a), rủi ro cao nên làm trước
- [ ] T2: Gợi ý nhập hàng dự phòng khi AI lỗi (R1)
- [ ] T3: Nới cổng đồng bộ RAG (R3)

### Checkpoint: Phase 1

### Phase 2: Lập chỉ mục và quan sát
- [ ] T4: Lập chỉ mục công thức sau commit (R2)
- [ ] T5: Advisor ghi log mỗi lần gọi (R4b)
- [ ] T6: Gắn tên tính năng và log embedding (R4c)

### Checkpoint: Phase 2

### Phase 3: Gợi ý sản phẩm đúng chủ đề (R5)
- [ ] T7: Chỉ nhận khớp từ nguyên vẹn, lấy nhiều ứng viên hơn
- [ ] T8: Xếp hạng theo số từ khớp và trường
- [ ] T9: Bỏ nhóm "30 sản phẩm đầu A–Z"
- [ ] T10: Ưu tiên khớp có dấu (bò ≠ bơ)

### Checkpoint: Hoàn tất (chạy lại các câu hỏi bạn đã thử)

## Risks and Mitigations

| Rủi ro | Ảnh hưởng | Cách giảm |
|---|---|---|
| Ghi đè bean `Client` làm app không khởi động hoặc sinh 2 bean `Client` | Cao | T1 làm đầu tiên; kiểm tra bằng `contextLoads` (cần docker); nếu xung đột, đặt tên bean trùng với bean tự cấu hình hoặc `@Primary` |
| `ChatClientCustomizer` không được áp dụng tự động trong 2.0.2 | Trung bình | T5 có test dựng `ChatClient` thật với `ChatModel` giả để chứng minh advisor chạy; nếu không áp dụng, chuyển sang `defaultAdvisors` ở từng service (test dùng mock builder cần `thenReturn(builder)` cho `defaultAdvisors`) |
| Listener `AFTER_COMMIT` ghi embedding nhưng không commit | Cao | `@Transactional(propagation = REQUIRES_NEW)` trên listener; test kiểm tra hàng xuất hiện trong `recipe_embeddings` sau khi tạo công thức (cần Postgres) |
| Lọc từ nguyên vẹn làm mất kết quả đúng khi SQL chỉ trả 30 dòng A–Z | Trung bình | T7 tăng số dòng lấy cho mỗi từ khóa (ước 100), cần đối chiếu với kích thước danh mục thật |
| Khách gõ không dấu ("thit bo") làm T10 không phân biệt được bò/bơ | Thấp | Chấp nhận: khớp không dấu là hành vi cũ, chỉ ưu tiên có dấu khi khách gõ có dấu |
| Câu hỏi chung chung nay gọi thêm một lần Gemini để tách từ khóa (T9) | Thấp | Đã có rate limit 5/phút; có thể thêm bước chặn câu rõ ràng chỉ hỏi ưu đãi nếu số liệu log (T5) cho thấy tốn |
| Chưa có câu hỏi thật của bạn để xác nhận nguyên nhân R5 | Trung bình | T7–T9 sửa hai nguyên nhân đã tìm thấy trong code; checkpoint cuối chạy lại các câu hỏi bạn đã thử |

## Open Questions (cần bạn trả lời trước hoặc trong lúc làm)

1. Spec R5 đã được sửa so với bản trước (giữ khớp qua mô tả/thương hiệu nhưng xếp thấp hơn) để không phải xóa test hiện có. Bạn đồng ý không?
2. 2–3 câu hỏi bạn đã thử mà bị gợi ý nhầm (kèm chi nhánh và sản phẩm sai) để làm test hồi quy ở T7–T9.
3. Khi không rõ nhu cầu: hỏi lại bằng văn bản (mặc định trong T9) hay gợi ý hàng bán chạy/đang giảm giá?
4. Mặc định đã chọn nếu bạn không phản hồi: R1 không thêm cờ `aiRanked`; R2 chấp nhận embedding cũ tới khi admin reindex; không đưa lịch sử chat vào V1.
