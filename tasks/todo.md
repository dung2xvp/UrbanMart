# Task List: Độ tin cậy và đúng chủ đề của AI — V1

Kế hoạch: `tasks/plan.md` · Spec: `spec/SPEC-ai-optimization.md`
Lệnh (PowerShell): `.\mvnw.cmd test` · một lớp: `.\mvnw.cmd -Dtest=<TênLớp> test` · đầy đủ: `.\mvnw.cmd clean verify` (cần `docker compose up -d` và đã áp migration)
Quy ước: mỗi task viết test lỗi trước (đỏ), sửa cho xanh (xanh), rồi chạy lại toàn bộ test của lớp liên quan.

## Phase 0: Baseline

- [x] **T0: Chạy baseline test**
  - Acceptance: biết chính xác test nào đang xanh/đỏ trước khi sửa.
  - Verify: `docker compose up -d` rồi `.\mvnw.cmd clean verify`; ghi lại số test và test lỗi sẵn có (nếu có).
  - Files: không sửa file.
  - Scope: XS

## Phase 1: Độ tin cậy cốt lõi

- [x] **T1: Client Gemini có timeout (R4a)** — rủi ro cao, làm trước
  - Acceptance:
    - Có một bean `com.google.genai.Client` dựng với `HttpOptions.timeout` lấy từ `app.ai.timeout-ms` (mặc định 15000), dùng cho chat.
    - `GoogleGenAiEmbeddingConnectionDetails` dùng cùng `Client` đó (embedding cũng có timeout).
    - Ứng dụng khởi động, không có hai bean `Client` xung đột.
  - Verify: test mới dựng bean bằng khóa giả và kiểm tra timeout đặt đúng; `.\mvnw.cmd -Dtest=UrbanMartApplicationTests test` (contextLoads) xanh khi có docker; chạy app, gọi `/api/v1/ai/recipes/suggestions` một lần để chắc chắn Gemini vẫn trả lời.
  - Dependencies: T0
  - Files: `config/GeminiConfig.java` (đang rỗng), `application.properties`, `src/test/.../config/GeminiConfigTest.java`
  - Scope: S

- [x] **T2: Gợi ý nhập hàng dự phòng khi AI lỗi (R1)**
  - Acceptance:
    - Khi `chatClient` ném `RuntimeException` bất kỳ (kể cả `JacksonException`, timeout), `getSuggestions` trả danh sách theo công thức với `reason` cố định, số lượng không đổi.
    - `AccessDeniedException` cho chi nhánh khác và gọi rate limit giữ nguyên.
    - Có log cảnh báo (không chứa tên sản phẩm).
  - Verify: `.\mvnw.cmd -Dtest=BranchRestockSuggestionServiceTest test`; thêm test "AI ném lỗi → thứ tự công thức" và "AI ném JacksonException → như trên".
  - Dependencies: T0
  - Files: `service/BranchRestockSuggestionService.java`, `BranchRestockSuggestionServiceTest.java`
  - Scope: XS

- [x] **T3: Nới cổng đồng bộ RAG (R3)**
  - Acceptance:
    - `0 < indexed < active`: vẫn trả gợi ý từ công thức đã có chỉ mục, ghi log cảnh báo kèm hai con số.
    - `active > 0` và `indexed == 0`: vẫn 409 với thông điệp hiện tại.
    - `active == 0`: vẫn trả danh sách rỗng.
  - Verify: `.\mvnw.cmd -Dtest=RecipeAiSuggestionServiceTest test` với 3 test mới (mock `RecipeKnowledgeService`, `RecipeRepository`).
  - Dependencies: T0
  - Files: `service/RecipeAiSuggestionService.java`, `RecipeAiSuggestionServiceTest.java`
  - Scope: XS

### Checkpoint: Sau T1–T3
- [ ] `.\mvnw.cmd clean verify` xanh, không test nào bị xóa hay bỏ qua
- [ ] App khởi động, chat và gợi ý món vẫn gọi được Gemini
- [ ] Review với bạn trước khi sang Phase 2

## Phase 2: Lập chỉ mục và quan sát

- [x] **T4: Lập chỉ mục công thức sau commit (R2)**
  - Acceptance:
    - `RecipeService.create/update` phát sự kiện thay vì gọi `indexRecipe` trực tiếp; `deactivate` vẫn xóa embedding trực tiếp.
    - Listener `@TransactionalEventListener(AFTER_COMMIT)` + `@Transactional(propagation = REQUIRES_NEW)`, nạp công thức bằng `findWithIngredientsById`, bắt mọi lỗi và chỉ log `recipeId`.
    - Công thức vẫn được lưu khi `EmbeddingModel` ném lỗi; response của `create/update` không đổi.
  - Verify: test listener (embedding lỗi không lan ra ngoài); test `RecipeService` (create vẫn thành công khi listener lỗi); chạy app thật: tạo công thức rồi kiểm tra có hàng trong `recipe_embeddings`.
  - Dependencies: T0 (hưởng lợi từ T1)
  - Files: `event/RecipeIndexRequestedEvent.java` (mới), `service/RecipeIndexListener.java` (mới), `service/RecipeService.java`, `RecipeIndexListenerTest.java` (mới)
  - Scope: M

- [x] **T5: Advisor ghi log mỗi lần gọi chat (R4b)**
  - Acceptance:
    - Một `CallAdvisor` ghi đúng 1 dòng log mỗi lần gọi: tính năng (tham số `ai.feature`), model, độ trễ (ms), token vào/ra nếu có, kết quả `ok`/`error`.
    - Không log prompt, câu hỏi hay tên sản phẩm.
    - Gắn toàn cục qua `ChatClientCustomizer`; các test hiện có dùng mock `ChatClient.Builder` vẫn xanh.
  - Verify: test dựng `ChatClient` với `ChatModel` giả và advisor, kiểm tra dòng log và chữ ký không chứa nội dung; `.\mvnw.cmd test`.
  - Dependencies: T1
  - Files: `service/AiCallLoggingAdvisor.java` (mới), `config/GeminiConfig.java`, `AiCallLoggingAdvisorTest.java` (mới)
  - Scope: S

- [x] **T6: Gắn tên tính năng và log embedding (R4c)**
  - Acceptance:
    - 4 điểm gọi chat truyền `ai.feature` đúng (`chat` x2, `recipe`, `restock`).
    - `RecipeKnowledgeService` log độ trễ mỗi lần gọi embedding (tính năng `embedding`), không log nội dung.
  - Verify: `.\mvnw.cmd test`; chạy app, gọi từng tính năng một lần và đọc log.
  - Dependencies: T5
  - Files: `service/ChatAssistantService.java`, `service/RecipeAiSuggestionService.java`, `service/BranchRestockSuggestionService.java`, `service/RecipeKnowledgeService.java`
  - Scope: S (4 file, thay đổi mỗi chỗ vài dòng)

### Checkpoint: Sau T4–T6
- [ ] `.\mvnw.cmd clean verify` xanh
- [ ] Tạo công thức khi tắt mạng/đặt khóa sai: công thức vẫn lưu, có log lỗi
- [ ] Mỗi tính năng ghi đúng một dòng log
- [ ] Review với bạn trước khi sang Phase 3

## Phase 3: Gợi ý sản phẩm đúng chủ đề (R5)

Tất cả sửa trong `ChatAssistantService` và `ChatAssistantServiceTest`; các test hiện có (từ khóa không dấu, khớp qua mô tả/thương hiệu) giữ nguyên.

- [x] **T7: Chỉ nhận khớp theo từ nguyên vẹn, lấy nhiều ứng viên hơn**
  - Acceptance:
    - `selectDirectProductMatches` khớp theo ranh giới từ trên văn bản đã bỏ dấu: `bo` khớp "thịt bò", không khớp "bột", "combo".
    - `searchProductCatalog` lấy nhiều dòng hơn mỗi từ khóa (ước 100), lọc theo từ nguyên vẹn trong bộ nhớ, sau đó cắt còn 30 ứng viên.
    - Sản phẩm chỉ khớp một phần từ bị loại khỏi ứng viên; nếu không còn sản phẩm nào, nhánh tách từ khóa bằng Gemini (đã có) vẫn chạy.
    - Các test hiện có (`directFallbackSelectsOnlyProductsMatchingSearchTerms`, `directSearchCanMatchBrandOrDescription...`, `directSearchIsAccentInsensitive...`) vẫn xanh.
  - Verify: `.\mvnw.cmd -Dtest=ChatAssistantServiceTest test` với test mới: "bo" không khớp "bột"/"combo", khớp "thịt bò".
  - Dependencies: T0
  - Files: `service/ChatAssistantService.java`, `ChatAssistantServiceTest.java`
  - Scope: S

- [x] **T8: Xếp hạng theo số từ khớp và trường**
  - Acceptance:
    - Điểm = số từ khớp trong **tên** (trọng số cao) + số từ khớp trong phần văn bản còn lại; sắp theo điểm giảm dần rồi theo tên.
    - Danh sách 5 sản phẩm chọn trực tiếp và danh sách ứng viên đưa cho Gemini đều theo thứ tự này, thay vì A–Z.
  - Verify: test: hai sản phẩm, một khớp 2/2 từ trong tên, một khớp 1 từ trong mô tả; kết quả xếp đúng thứ tự.
  - Dependencies: T7
  - Files: `service/ChatAssistantService.java`, `ChatAssistantServiceTest.java`
  - Scope: S

- [x] **T9: Bỏ nhóm "30 sản phẩm đầu A–Z"**
  - Acceptance:
    - Khi không có từ khóa trực tiếp và không có `categoryId`: gọi `extractSemanticSearchTerms`; nếu vẫn rỗng thì không có sản phẩm ứng viên (không còn truy vấn `null`).
    - Khi có `categoryId` mà không có từ khóa: giữ hành vi hiện tại (khách đã chọn danh mục).
    - `SYSTEM_PROMPT` bổ sung câu dặn: nếu không có sản phẩm ứng viên, mời khách nói rõ món/loại hàng.
  - Verify: test: câu chỉ có stop-word, không danh mục → danh sách ứng viên rỗng; `.\mvnw.cmd -Dtest=ChatAssistantServiceTest test`.
  - Dependencies: T8
  - Files: `service/ChatAssistantService.java`, `ChatAssistantServiceTest.java`
  - Scope: S

- [x] **T10: Ưu tiên khớp có dấu (bò ≠ bơ)**
  - Acceptance:
    - Thêm hàm riêng lấy từ khóa giữ dấu (không đổi kết quả của `extractDirectProductSearchTerms`).
    - Khớp có dấu được thử trước; chỉ khi không có sản phẩm nào khớp có dấu mới dùng khớp không dấu.
    - Câu "thịt bò" không trả "bơ".
  - Verify: test mới "bò" không khớp "bơ" khi catalog có cả hai, và các test cũ vẫn xanh.
  - Dependencies: T9
  - Files: `service/ChatAssistantService.java`, `ChatAssistantServiceTest.java`
  - Scope: S

### Checkpoint: Hoàn tất
- [ ] `.\mvnw.cmd clean verify` xanh, không test nào bị xóa/bỏ qua
- [ ] Chạy lại 2–3 câu hỏi bạn đã thử: danh sách gợi ý không còn sản phẩm khác chủ đề
- [ ] Mọi tiêu chí trong `spec/SPEC-ai-optimization.md` đã đạt
- [ ] Cập nhật spec: đánh dấu đã làm, ghi lại phần Deferred vẫn còn
- [ ] Review với bạn trước khi kết thúc
