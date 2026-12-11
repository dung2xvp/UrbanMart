# Spec: Độ tin cậy của các tính năng AI (UrbanMart) — V1

Trạng thái: implemented (đã cài đặt và xác minh bằng 108 unit test; chờ kiểm tra thủ công với `GEMINI_API_KEY` thật).

## Objective

Làm cho 3 tính năng AI hiện có (chat tư vấn, gợi ý món ăn RAG, gợi ý nhập hàng) **không hỏng cả tính năng chỉ vì Gemini lỗi, chậm hoặc dữ liệu chỉ mục lệch**, để demo và bảo vệ đồ án ổn định. Người dùng: khách hàng (chat, gợi ý món), tài khoản chi nhánh (gợi ý nhập hàng), admin (quản lý công thức).

V1 gồm 5 thay đổi: R1–R4 từ phân tích hiện trạng, R5 là lỗi bạn báo khi test (chat gợi ý lẫn sản phẩm không liên quan):

| # | Thay đổi | Vấn đề hiện tại |
|---|---|---|
| R1 | Gợi ý nhập hàng có phương án dự phòng khi AI lỗi | `BranchRestockSuggestionService.rankWithGemini` chỉ bắt `JacksonException`; lỗi mạng/hết hạn mức trả 500 dù thứ tự đã tính được bằng công thức |
| R2 | Lập chỉ mục embedding công thức **sau khi commit** | `RecipeService.create/update` (`@Transactional`) gọi API embedding bên trong transaction; Gemini lỗi thì không lưu được công thức |
| R3 | Nới cổng đồng bộ RAG | `RecipeAiSuggestionService.suggest` ném 409 nếu `indexed != active`; thiếu 1 công thức là cả tính năng ngừng với mọi khách |
| R4 | Timeout cho Gemini và log số liệu mỗi lần gọi | Chưa thấy cấu hình timeout; không biết độ trễ, token, tỉ lệ rơi vào nhánh dự phòng |
| R5 | Chat chỉ gợi ý sản phẩm đúng chủ đề khách hỏi | Hai nguyên nhân gốc, xem mục "R5 — Nguyên nhân gốc" bên dưới |

### R5 — Nguyên nhân gốc (đọc từ code, chưa tái hiện bằng câu hỏi thật của bạn)

Trong `ChatAssistantService`:

1. **Khớp từ khóa quá rộng.** `extractDirectProductSearchTerms` bỏ dấu và tách thành từng từ riêng lẻ (tối đa 3). Mỗi từ được tìm riêng bằng `LIKE '%từ%'` không phân biệt dấu trên tên, SKU, mô tả, danh mục và thương hiệu (`BranchInventorySearchRepositoryImpl`), rồi lấy **hợp** các kết quả (OR). `selectDirectProductMatches` lại dùng `contains` trên toàn bộ văn bản, `anyMatch` theo từng từ. Ví dụ "bò" thành `bo` khớp cả "bột", "combo", "bơ", "bỏng"; các từ ngắn như `ca`, `ga`, `mi` khớp lẫn lộn tương tự. Kết quả bị cắt về 30 sản phẩm **sắp theo tên A–Z, không theo độ liên quan**, rồi lấy 5 đầu. Khi có khớp từ khóa, `generateReply` trả `createCatalogFallback` nên Gemini **không được gọi** để lọc lại.
2. **Không có từ khóa dùng được thì lấy 30 sản phẩm đầu bảng chữ cái.** Nếu câu hỏi chỉ còn stop-word (ví dụ "gợi ý sản phẩm cho tôi"), `queries` là `[null]`, `productService.getProducts` trả 30 sản phẩm đầu của chi nhánh theo tên A–Z, và Gemini bị bắt chọn trong nhóm đó, dẫn tới gợi ý không liên quan.

Chưa tái hiện bằng dữ liệu thật; cần các câu hỏi bạn đã thử (xem Open Questions).

## Assumptions

1. V1 chỉ sửa backend `UrbanMart`; không đổi frontend.
2. Giữ nguyên hợp đồng API hiện có (đường dẫn, request, các trường response). Không thêm cột/bảng DB.
3. Chỉ dùng Gemini qua Spring AI 2.0.2 như hiện tại; không đổi model.
4. Các mục chất lượng câu trả lời nâng cao (lịch sử chat, tìm sản phẩm bằng embedding) **không** thuộc V1; R5 chỉ là sửa lỗi lẫn lộn bằng quy tắc khớp từ khóa chặt hơn, không thêm embedding.
5. Tiêu chí "ổn định khi demo" quan trọng hơn tối ưu chi phí.

## Tech Stack

Java 21, Spring Boot 4.1.1, Spring AI 2.0.2 (`spring-ai-starter-model-google-genai` và `-embedding`), PostgreSQL 16 + pgvector, Redis 7, JUnit 5 + Mockito (đã có trong `spring-boot-starter-*-test`).

## Commands

```
Build + test: ./mvnw clean verify
Chỉ test:     ./mvnw test
Một lớp test: ./mvnw -Dtest=BranchRestockSuggestionServiceTest test
Chạy app:     ./mvnw spring-boot:run   (cần docker compose up -d; GEMINI_API_KEY trong môi trường)
```

(Windows PowerShell: dùng `.\mvnw.cmd`.)

## Project Structure

```
src/main/java/com/haui/UrbanMart/service/     → BranchRestockSuggestionService, RecipeAiSuggestionService, RecipeKnowledgeService, RecipeService
src/main/java/com/haui/UrbanMart/event/       → sự kiện nội bộ (đã có BranchOrderCreatedEvent)
src/main/java/com/haui/UrbanMart/exception/   → GlobalExceptionHandler, AiResponseException (→ 502)
src/main/resources/application.properties     → cấu hình Spring AI
src/test/java/com/haui/UrbanMart/service/     → test hiện có: BranchRestockSuggestionServiceTest, RecipeAiSuggestionServiceTest, RecipeKnowledgeServiceTest
spec/                                         → spec này
```

## Code Style

Theo mã hiện có: constructor injection (`@RequiredArgsConstructor` hoặc constructor tay khi cần `ChatClient.Builder`), phương thức tĩnh package-private để dễ test, hằng số `MAX_*` ở đầu lớp, câu thông báo lỗi tiếng Việt.

```java
// mẫu hiện có: lọc kết quả AI về tập ứng viên của backend
static List<UUID> filterModelIds(List<UUID> modelIds, Set<UUID> candidateIds, int max) { ... }
```

Quy ước mới: không log nội dung prompt hay câu hỏi của khách; chỉ log metadata (tính năng, độ trễ, token, kết quả).

## Testing Strategy

- Unit test JUnit 5 + Mockito, đặt cạnh test hiện có, chạy bằng `./mvnw test`.
- Không gọi Gemini thật trong test; mock `ChatClient`/`EmbeddingModel`.
- Mỗi thay đổi có ít nhất một test cho nhánh lỗi (TDD: viết test đỏ trước).
- Không đặt ngưỡng coverage mới; yêu cầu: test cũ vẫn xanh.

## Boundaries

- Always: giữ nguyên hợp đồng API; lọc ID do AI trả về về tập ứng viên của backend; chạy `./mvnw test` trước khi coi là xong; không log prompt/nội dung khách.
- Ask first: thêm dependency mới; thêm trường vào DTO response; thêm migration DB; đổi tên/đổi giá trị mặc định của rate limit; sửa `BranchInventorySearchRepositoryImpl` hoặc `ProductService.getProducts` (dùng chung cho tìm kiếm trên website, R5 phải sửa ở phía chat).
- Never: bỏ hoặc nới các bước lọc ID của AI; xóa/bỏ qua test đang có; commit khóa API hoặc mật khẩu; cho AI quyết định số lượng nhập hàng.

## Success Criteria

**R1 — Restock dự phòng**
- Khi `chatClient` ném bất kỳ `RuntimeException` nào (timeout, lỗi mạng, hết hạn mức), `getSuggestions` vẫn trả 200 với danh sách đúng thứ tự công thức (`suggestedQuantity` giảm dần, rồi `soldLast30Days`, rồi tên) và `reason` lấy từ `deterministicReason`.
- Số lượng đề nghị không đổi so với khi AI hoạt động bình thường.
- Quyền truy cập và rate limit hiện có không đổi (người không phải chủ chi nhánh vẫn bị `AccessDeniedException`).
- Có test: AI ném lỗi → kết quả khớp thứ tự công thức; AI ném `JacksonException` → như trên.

**R2 — Lập chỉ mục sau commit**
- `RecipeService.create/update` lưu công thức thành công ngay cả khi `EmbeddingModel` ném lỗi; lỗi chỉ được log (kèm `recipeId`, không kèm nội dung).
- Việc gọi `indexRecipe` chỉ chạy sau khi transaction ghi công thức đã commit.
- Công thức chưa lập được chỉ mục được phục hồi bằng endpoint admin `reindex` hiện có.
- `deactivate` vẫn xóa embedding như hiện nay.
- Có test: embedding lỗi → công thức vẫn lưu; hợp đồng response của `create/update` không đổi.

**R3 — Cổng đồng bộ RAG**
- Khi `0 < indexed < active`: `suggest` vẫn trả gợi ý từ các công thức đã có chỉ mục và ghi log cảnh báo kèm hai con số.
- Khi `active > 0` và `indexed == 0`: giữ hành vi 409 hiện tại với thông điệp hiện có.
- Khi `active == 0`: giữ nguyên, trả danh sách rỗng.
- Có test cho ba trường hợp trên.

**R4 — Timeout và log**
- Gọi chat và gọi embedding đều có giới hạn thời gian cụ thể (đề xuất 15 giây; cấu hình được qua `application.properties`); vượt giới hạn thì rơi vào cùng đường xử lý lỗi như R1/R3 hoặc `AiResponseException` (502) tùy tính năng.
- Mỗi lần gọi Gemini ghi đúng 1 dòng log: tính năng (`chat`/`recipe`/`restock`/`embedding`), model, độ trễ (ms), số token vào/ra nếu SDK cung cấp, kết quả (`ok`/`fallback`/`error`).
- Không có prompt, câu hỏi của khách hay tên sản phẩm trong dòng log đó.

**R5 — Gợi ý đúng chủ đề (chỉ sửa trong `ChatAssistantService`)**
- **Đề xuất sửa sau khi đọc test hiện có (chờ duyệt):** khớp **theo từ nguyên vẹn** (không khớp một phần trong từ khác) trên toàn bộ văn bản tìm kiếm (tên, SKU, mô tả, danh mục, thương hiệu), nhưng **xếp hạng theo trường**: khớp trong tên xếp trước khớp ở trường khác. Sản phẩm chỉ khớp một phần của từ bị loại. Lý do: `ChatAssistantServiceTest.directSearchCanMatchBrandOrDescriptionWhenNameOmitsKeyword` đang cố ý yêu cầu khớp qua mô tả/thương hiệu (bản trước của spec đòi loại mô tả/thương hiệu sẽ phải xóa test này).
- Từ khóa trả về từ `extractDirectProductSearchTerms` giữ nguyên dạng không dấu (các test hiện có đang kiểm tra điều này). Để phân biệt "bò" với "bơ", thêm bước ưu tiên khớp **có dấu** trước, chỉ dùng khớp không dấu khi không có sản phẩm nào khớp có dấu.
- Với câu hỏi nhiều từ khóa: sản phẩm khớp nhiều từ hơn xếp trước; sau đó mới đến trường khớp, rồi theo tên. Số sản phẩm gợi ý tối đa vẫn là 5.
- Vì SQL vẫn khớp một phần và sắp A–Z, lấy 30 dòng đầu có thể đẩy sản phẩm đúng ra khỏi nhóm ứng viên: tăng số dòng lấy về cho mỗi từ khóa (dự kiến 100), lọc và xếp hạng trong bộ nhớ rồi mới cắt còn 30.
- Hết dùng "30 sản phẩm đầu bảng chữ cái" làm ứng viên: nếu không có từ khóa dùng được và không có `categoryId`, thử `extractSemanticSearchTerms` (đã có); vẫn không ra thì không gợi ý sản phẩm, trả `TEXT_ONLY` kèm câu mời khách nói rõ nhu cầu.
- Có test hồi quy (không gọi Gemini): "bò" không khớp "bột"/"combo"/"bơ"; câu chỉ có stop-word không sinh danh sách ứng viên; câu nhiều từ khóa xếp sản phẩm khớp nhiều từ lên trước; các test `ChatAssistantServiceTest` hiện có vẫn xanh (hoặc được sửa có chủ đích, ghi rõ lý do).
- Chạy lại các câu hỏi bạn đã thử và danh sách gợi ý không còn sản phẩm khác chủ đề.

**Chung**
- `./mvnw clean verify` xanh; không test nào bị xóa hoặc bị bỏ qua.

## Out of Scope (Deferred)

- Lịch sử hội thoại cho chat (Redis theo `sessionId`) — thuộc nhóm chất lượng, để V2.
- Tìm sản phẩm bằng embedding (`product_embeddings`) trong chat — cần migration và đánh chỉ mục, để V2.
- Cache embedding câu hỏi và kết quả gợi ý trong Redis — chỉ có lợi khi có lượng truy cập thật.
- Rate limit cửa sổ trượt, giới hạn theo ngày/chi phí — chưa có số liệu sử dụng để chọn ngưỡng.
- Gắn tồn kho chi nhánh vào gợi ý món ăn — frontend đã có `getIngredientsForBranch`.
- Chỉ mục HNSW cho `recipe_embeddings` — chưa cần ở quy mô vài trăm công thức.
- Dọn file rỗng (`GeminiConfig`, `GeminiProperties`, `GeminiClient`, `ChatResponse`), xóa `TestAiController`, đưa mật khẩu SMTP ra khỏi `application.properties` — nên làm riêng một spec nhỏ.

## Open Questions

1. **R1:** có thêm cờ `aiRanked` (true/false) vào `BranchRestockSuggestionResponse` để frontend biết đang dùng danh sách dự phòng không? Mặc định V1: không thêm (đổi DTO cần bạn đồng ý).
2. **R2:** nếu cập nhật công thức mà việc lập chỉ mục lại thất bại thì embedding cũ vẫn còn (nội dung cũ) cho tới khi admin reindex. Chấp nhận hay cần job thử lại tự động?
3. **R4:** cơ chế đặt timeout và đọc số token phụ thuộc Spring AI 2.0.2 (thuộc tính cấu hình hoặc advisor). Sẽ xác minh với tài liệu chính thức ở bước Plan; nếu SDK không cung cấp token, log bỏ trường đó.
4. Mục tiêu bạn chọn gồm cả "chất lượng câu trả lời AI". R5 đã kéo phần lẫn lộn vào V1. Có muốn kéo thêm "lịch sử hội thoại chat" từ Deferred vào V1 không?
5. **R5:** những câu hỏi nào bạn đã thử mà bị gợi ý nhầm, và kết quả sai là sản phẩm nào? Cần 2–3 ví dụ (kèm chi nhánh) để làm test hồi quy và để xác nhận hai nguyên nhân trên có đúng là nguyên nhân bạn gặp không.
6. **R5:** khi không hiểu khách muốn gì (không từ khóa, không danh mục), bạn muốn hệ thống hỏi lại bằng văn bản như đề xuất, hay vẫn gợi ý sản phẩm bán chạy/đang giảm giá?
