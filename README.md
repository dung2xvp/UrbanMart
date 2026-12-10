# UrbanMart Backend

Web bán thực phẩm đa chi nhánh ứng dụng AI hỗ trợ mua sắm thông minh.

## Yêu cầu hệ thống

Trước khi bắt đầu, cài đặt các phần mềm sau:

| Phần mềm | Phiên bản | Dùng để |
|---|---|---|
| [Docker Desktop](https://www.docker.com/) | mới nhất | Chạy PostgreSQL + Redis + Adminer |
| [JDK](https://adoptium.net/) | 21 | Chạy Spring Boot |
| Maven | 3.9+ (hoặc dùng `./mvnw` có sẵn trong repo, không cần cài riêng) | Build project |
| [Git](https://git-scm.com/) | mới nhất | Clone code |

**Lưu ý quan trọng**: nếu máy bạn đã từng cài PostgreSQL trực tiếp (không qua Docker), nó có thể chiếm sẵn cổng `5432` và gây lỗi kết nối nhầm. Kiểm tra bằng `Get-NetTCPConnection -LocalPort 5432` (PowerShell) — nếu có, tắt service đó (Services → tìm "postgresql-x64-..." → Stop) trước khi qua bước tiếp theo.

## Bước 1 — Clone code

```bash
git clone <đường-dẫn-repo-của-nhóm>
cd UrbanMart
```

## Bước 2 — Khởi động PostgreSQL + Redis bằng Docker

```bash
docker compose up -d
```

Kiểm tra 3 container đã chạy:

```bash
docker ps
```

Phải thấy `urbanmart-db`, `urbanmart-redis`, `urbanmart-adminer` ở trạng thái `Up`. Adminer (giao diện xem DB qua web) chạy ở `http://localhost:8081`.

## Bước 3 — Nạp schema (chạy migration)

Các file migration nằm trong `db/migrations/`, đặt tên `V1`, `V2`... và **phải chạy đúng thứ tự** vì file sau phụ thuộc bảng/kiểu dữ liệu của file trước.

Các migration trong dự án được chạy thủ công bằng `psql`, không tự chạy khi khởi động Spring Boot. Trước khi áp dụng migration, xác định database đã chạy đến phiên bản nào và chỉ chạy các file còn thiếu; không chạy lại file đã áp dụng vì các lệnh `CREATE TABLE` không được thiết kế để chạy lặp.

**Trên macOS/Linux:**
```bash
cd db/migrations
for f in V1__extensions_and_enums.sql V2__users_and_addresses.sql V3__branches_catalog_inventory.sql V4__wishlist_and_cart.sql V5__cart_uniqueness_constraints.sql V6__product_discounts.sql V7__daily_fresh_products.sql V8__product_sku_sequence.sql V9__orders_payments_and_promotions.sql V10__inventory_reservations_and_movements.sql V11__backfill_branch_inventory_products.sql V12__branch_inventory_expiry_lots.sql V13__order_handover_confirmation.sql V14__voucher_details_and_conditions.sql V15__notifications.sql V16__recipes.sql V17__reviews.sql V18__food_incompatibilities.sql V19__fixed_branch_delivery_radius.sql V20__recipe_embeddings.sql V21__customer_order_cancellation.sql V22__customer_shared_carts.sql V23__branch_stock_requests.sql V24__branch_revenue_target.sql V25__order_refund_audit.sql V26__order_returns.sql V27__vnpay_refund_support.sql V28__google_account_identities.sql; do
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1 < "$f" || break
done
```

**Trên Windows (PowerShell)** — `<` không dùng được như Linux, phải dùng `Get-Content`:
```powershell
cd db\migrations
$files = "V1__extensions_and_enums.sql","V2__users_and_addresses.sql","V3__branches_catalog_inventory.sql","V4__wishlist_and_cart.sql","V5__cart_uniqueness_constraints.sql","V6__product_discounts.sql","V7__daily_fresh_products.sql","V8__product_sku_sequence.sql","V9__orders_payments_and_promotions.sql","V10__inventory_reservations_and_movements.sql","V11__backfill_branch_inventory_products.sql","V12__branch_inventory_expiry_lots.sql","V13__order_handover_confirmation.sql","V14__voucher_details_and_conditions.sql","V15__notifications.sql","V16__recipes.sql","V17__reviews.sql","V18__food_incompatibilities.sql","V19__fixed_branch_delivery_radius.sql","V20__recipe_embeddings.sql","V21__customer_order_cancellation.sql","V22__customer_shared_carts.sql","V23__branch_stock_requests.sql","V24__branch_revenue_target.sql","V25__order_refund_audit.sql","V26__order_returns.sql","V27__vnpay_refund_support.sql","V28__google_account_identities.sql"
foreach ($f in $files) {
    Get-Content -Raw $f | docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
    if ($LASTEXITCODE -ne 0) { break }
}
```

Nếu database đã chạy đến V23, áp dụng V24 một lần để bổ sung mục tiêu doanh thu cho chi nhánh:

```powershell
Get-Content -Raw .\db\migrations\V24__branch_revenue_target.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V24, áp dụng V25 một lần để lưu mã đối soát, thời điểm và tài khoản ADMIN xác nhận hoàn tiền:

```powershell
Get-Content -Raw .\db\migrations\V25__order_refund_audit.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V25, áp dụng V26 một lần để tạo dữ liệu yêu cầu trả hàng:

```powershell
Get-Content -Raw .\db\migrations\V26__order_returns.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V26, áp dụng V27 một lần để lưu thời gian giao dịch VNPAY gốc và mã request hoàn:

```powershell
Get-Content -Raw .\db\migrations\V27__vnpay_refund_support.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V27, áp dụng V28 một lần để tạo liên kết danh tính Google và cho phép tài khoản Google không có mật khẩu cục bộ:

```powershell
Get-Content -Raw .\db\migrations\V28__google_account_identities.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V22 và chưa có các bảng `stock_requests`, `stock_request_items` và các cột `stock_request_item_id` trên `branch_inventory_lots`, `inventory_movements`, áp dụng V23 một lần. Nếu migration đã chạy dở hoặc một số đối tượng đã tồn tại, đối chiếu schema trước thay vì chạy lại toàn bộ file:

```powershell
Get-Content -Raw .\db\migrations\V23__branch_stock_requests.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Sau đó khởi động lại ứng dụng. Không chạy lại V23 nếu migration đã được áp dụng.

Nếu database đã chạy đến V18, chỉ áp dụng V19 để chuyển tất cả chi nhánh hiện có sang bán kính cố định 40 km:

```powershell
Get-Content -Raw .\db\migrations\V19__fixed_branch_delivery_radius.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V19, áp dụng V20 để tạo kho embedding cho RAG công thức:

```powershell
Get-Content -Raw .\db\migrations\V20__recipe_embeddings.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy V1–V5, chỉ chạy migration mới:

```powershell
Get-Content -Raw .\db\migrations\V6__product_discounts.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy V1–V6, chỉ chạy migration mới:

```powershell
Get-Content -Raw .\db\migrations\V7__daily_fresh_products.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V8__product_sku_sequence.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy V1–V7 nhưng POST `/api/admin/products` báo `relation "product_sku_seq" does not exist`, chỉ cần chạy V8:

```powershell
Get-Content -Raw .\db\migrations\V8__product_sku_sequence.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Kiểm tra các bảng:

```bash
docker exec -it urbanmart-db psql -U urbanmart_user -d urbanmart -c "\dt"
```

Các bảng chính gồm: `users`, `addresses`, `branches`, `categories`, `brands`, `products`, `branch_inventory`, `inventory_movements`, `wishlists`, `carts`, `cart_items`, `product_discounts`, `orders`, `order_items`, `payments`, `promotions`, `order_promotions`, `promotion_user_usage`, `recipes`, `recipe_ingredients`, `recipe_embeddings`, `order_reviews`, `product_reviews`, `food_tags`, `product_food_tags`, `food_incompatibilities`.

Migration `V5` thêm ràng buộc để mỗi user chỉ có một giỏ hàng trên mỗi chi nhánh và mỗi sản phẩm chỉ xuất hiện một lần trong cùng giỏ hàng. Nếu database đã có dữ liệu trùng, cần xử lý các bản ghi đó trước khi chạy migration.

Migration `V6` tạo bảng `product_discounts`, giới hạn phần trăm và thời gian áp dụng, đồng thời không cho phép các đợt giảm giá của cùng sản phẩm chồng lấn. Migration này cũng bỏ các cột giảm giá cũ khỏi `products`; giá gốc vẫn nằm ở `products.base_price`.

Migration `V7` thêm cột `products.is_daily_fresh`, mặc định `false`, để quản lý nhóm sản phẩm hàng ngày.

Migration `V8` tạo sequence `product_sku_seq` dùng để sinh SKU tự động khi tạo sản phẩm và khởi tạo sequence tiếp nối mã SKU `SP...` hiện có.

Migration `V9` tạo schema đơn hàng, chi tiết đơn, payment attempts và voucher/redemption. Migration `V10` bổ sung số lượng giữ/ngưỡng tồn thấp và sổ lịch sử biến động tồn kho. Migration `V13` bổ sung trạng thái chờ khách xác nhận đã nhận hàng và thời điểm bàn giao. Chỉ chạy V9/V10 sau khi database đã áp dụng V1–V8; nếu đã có migration lịch sử riêng cho các bảng này, cần đối chiếu schema thực tế trước khi áp dụng.
Migration `V14` bổ sung tiêu đề, mô tả và điều kiện danh mục/đơn đầu tiên/ngày đặc biệt cho voucher. Migration `V15` tạo bảng thông báo cùng các index tra cứu theo người dùng, thời gian và trạng thái chưa đọc. Migration `V16` tạo món ăn và nguyên liệu liên kết sản phẩm; `V17` tạo đánh giá đơn hàng/sản phẩm; `V18` tạo tag thực phẩm và quy tắc kỵ nhau.

Nếu database đã chạy đến V12, áp dụng V13 trước khi khởi động phiên bản code này:

```powershell
Get-Content -Raw .\db\migrations\V13__order_handover_confirmation.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V13, áp dụng V14 trước khi khởi động phiên bản code này:

```powershell
Get-Content -Raw .\db\migrations\V14__voucher_details_and_conditions.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V14, áp dụng V15 trước khi khởi động phiên bản code có API thông báo:

```powershell
Get-Content -Raw .\db\migrations\V15__notifications.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu database đã chạy đến V15, áp dụng các migration tuần 9 theo đúng thứ tự trước khi dùng API món ăn, đánh giá và món kỵ nhau:

```powershell
Get-Content -Raw .\db\migrations\V16__recipes.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V17__reviews.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V18__food_incompatibilities.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Sau V18, quản trị viên cần tạo tag thực phẩm, gán tag cho sản phẩm và tạo quy tắc đã được kiểm chứng thì API kiểm tra kỵ nhau mới trả cảnh báo.

Các API quản trị món ăn/quy tắc kỵ nhau và API kiểm tra giỏ hàng yêu cầu JWT đúng vai trò (`ADMIN` hoặc `CUSTOMER`). Sau khi đăng nhập, lấy `accessToken` trong phản hồi và trong Swagger UI bấm **Authorize**, dán giá trị token (không thêm tiền tố `Bearer`, Swagger UI tự thêm) trước khi gọi các API này. Với Postman/client khác, gửi header `Authorization` với giá trị `Bearer` + dấu cách + accessToken. Các API GET công khai `/api/v1/recipes`, `/api/v1/recipes/{id}/ingredients` và `/api/v1/customer/products/{productId}/incompatibilities` không cần token.

**Trạng thái database dev của phiên làm việc hiện tại:** V16–V18 đã được áp dụng. Đã xác nhận các bảng `recipes`, `recipe_ingredients`, `order_reviews`, `product_reviews`, `food_tags`, `product_food_tags` và `food_incompatibilities` tồn tại. Không chạy lại ba migration này trên database đó.

Nếu database đã chạy V1–V6, chạy các migration V7–V10 trước khi dùng code mới:

```powershell
Get-Content -Raw .\db\migrations\V7__daily_fresh_products.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V8__product_sku_sequence.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V9__orders_payments_and_promotions.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
Get-Content -Raw .\db\migrations\V10__inventory_reservations_and_movements.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

## Bước 3.1 — Nạp dữ liệu mẫu (không bắt buộc)

Chạy sau khi đã áp dụng migration V1–V10. Seed mẫu tạo hai tài khoản `BRANCH` (gắn lần lượt với chi nhánh Hà Đông và Cầu Giấy), chi nhánh, danh mục, thương hiệu, sản phẩm, tồn kho, nhóm sản phẩm hàng ngày và các đợt giảm giá đang hiệu lực/sắp diễn ra/đã kết thúc. Chỉ chạy một lần trên database trống vì các mã SKU và tên chi nhánh là duy nhất.

Tài khoản đăng nhập mẫu chỉ dùng cho dev/local:

| Vai trò | Số điện thoại | Mật khẩu |
|---|---|---|
| ADMIN | `0900000000` | `Admin@123` |
| BRANCH — Hà Đông | `0900000001` | `Branch@123` |
| BRANCH — Cầu Giấy | `0900000002` | `Branch@123` |

**Trên macOS/Linux:**
```bash
docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1 < db/seed/seed-sample-data.sql
```

**Trên Windows (PowerShell):**
```powershell
Get-Content -Raw .\db\seed\seed-sample-data.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu đã chạy seed dữ liệu mẫu trước đó hoặc chỉ cần tạo lại tài khoản ADMIN, chạy riêng lệnh sau (có thể chạy lại để đặt lại mật khẩu test):

```powershell
Get-Content -Raw .\db\seed\seed-admin.sql |
  docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1 -1
```

Nếu đã chạy seed trước khi bổ sung tài khoản chi nhánh, **không chạy lại toàn bộ seed** vì các dữ liệu mẫu khác có thể bị trùng. Với database dev/local đã có hai chi nhánh mẫu, chạy đoạn SQL sau để tạo tài khoản (nếu chưa có) và gắn vào chi nhánh hiện tại:

```powershell
@'
BEGIN;

INSERT INTO users (full_name, phone, password_hash, role)
VALUES
    ('UrbanMart Ha Dong', '0900000001', crypt('Branch@123', gen_salt('bf')), 'BRANCH'),
    ('UrbanMart Cau Giay', '0900000002', crypt('Branch@123', gen_salt('bf')), 'BRANCH')
ON CONFLICT (phone) DO NOTHING;

UPDATE branches b
SET account_id = u.id
FROM users u
WHERE (b.name, u.phone) IN (
    ('UrbanMart Ha Dong', '0900000001'),
    ('UrbanMart Cau Giay', '0900000002')
)
AND u.role = 'BRANCH'
AND b.account_id IS NULL;

COMMIT;
'@ | docker exec -i urbanmart-db psql -U urbanmart_user -d urbanmart -v ON_ERROR_STOP=1
```

Đoạn cập nhật chỉ gắn tài khoản cho chi nhánh đang chưa có `account_id`. Nếu số điện thoại mẫu đã được dùng bởi tài khoản không phải `BRANCH`, hoặc chi nhánh đã gắn với tài khoản khác, cần kiểm tra và xử lý dữ liệu đó trước. Có thể xác nhận kết quả bằng:

```sql
SELECT b.name, b.account_id, u.phone, u.role
FROM branches b
LEFT JOIN users u ON u.id = b.account_id
WHERE b.name IN ('UrbanMart Ha Dong', 'UrbanMart Cau Giay');
```

## Bước 4 — Kiểm tra dependency trong `pom.xml`

Ngoài các dependency mặc định lúc tạo project bằng Spring Initializr (Web, Data JPA, PostgreSQL Driver, Security, Validation, Lombok), cần có thêm:

```xml
<!-- JWT -->
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.13.0</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.13.0</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.13.0</version>
    <scope>runtime</scope>
</dependency>

<!-- Redis (OTP, du lieu tam) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

## Bước 5 — Cấu hình `application.properties`

Copy file mẫu và điền thông tin (file thật không đưa lên Git để tránh lộ mật khẩu/secret):

```bash
cp src/main/resources/application-example.properties src/main/resources/application.properties
```

Nội dung mặc định đã khớp với `docker-compose.yml` của repo, thường không cần sửa gì ở môi trường dev local:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/urbanmart
spring.datasource.username=urbanmart_user
spring.datasource.password=urbanmart_password
spring.jpa.hibernate.ddl-auto=validate

spring.data.redis.host=localhost
spring.data.redis.port=6379

jwt.secret=day-la-chuoi-bi-mat-cua-ban-can-du-dai-it-nhat-32-ky-tu-doi-thanh-gia-tri-that
jwt.expiration-ms=86400000
```

**Lưu ý**: `jwt.secret` bắt buộc đủ dài (tối thiểu ~32 ký tự, do dùng thuật toán HS256) — dùng chuỗi ngắn hơn sẽ lỗi `WeakKeyException` lúc khởi động.

## Bước 6 — Chạy ứng dụng

```bash
./mvnw spring-boot:run
```

Hoặc mở project bằng IntelliJ/VS Code rồi Run trực tiếp class `UrbanMartApplication`. Server mặc định chạy ở `http://localhost:8080`.

Swagger UI: `http://localhost:8080/swagger-ui/index.html`

Test nhanh xác nhận chạy đúng:
```bash
curl http://localhost:8080/api/health
```

### Đăng nhập Google (backend)

Tạo OAuth 2.0 **Web client ID** trong Google Cloud Console, cấu hình cùng client ID cho frontend và đặt biến `GOOGLE_CLIENT_ID` ở backend. Frontend gửi **Google ID token** (không phải access token) đến `POST /api/auth/google`:

```json
{ "idToken": "<Google ID token>" }
```

`data.action` có ba giá trị: `LOGIN` trả JWT ứng dụng, `COMPLETE_PROFILE` trả `onboardingToken` ngắn hạn, hoặc `LINK_ACCOUNT` khi email Google thuộc tài khoản UrbanMart đã có. Không tự liên kết tài khoản theo email. Với `LINK_ACCOUNT`, người dùng đăng nhập tài khoản cũ trước rồi gọi `POST /api/auth/google/link` cùng ID token Google và JWT hiện tại.

Với `COMPLETE_PROFILE`, gửi `onboardingToken` và số điện thoại dạng `0xxxxxxxxx` đến `POST /api/auth/google/profile/complete`. Không cần mật khẩu vì Google đã xác thực người dùng; tài khoản đăng nhập Google chỉ lưu danh tính Google và không tạo mật khẩu cục bộ giả. Ngày sinh và giới tính có thể gửi thêm nhưng không bắt buộc (như đăng ký thường). Backend kiểm tra số điện thoại theo định dạng và tính duy nhất. Đây chỉ là thu thập số điện thoại, **không gửi OTP email/SMS và không xác minh quyền sở hữu số điện thoại**. Nếu sau này muốn đăng nhập bằng số điện thoại/mật khẩu, người dùng có thể đặt mật khẩu qua luồng quên mật khẩu. Địa chỉ không bắt buộc ở bước này và có thể thêm sau qua `/api/addresses`.

Hồ sơ sau đăng ký hiện cho phép cập nhật họ tên, email, ngày sinh và giới tính qua `PATCH /api/users/me`; email phải hợp lệ và không được trùng email khác. Số điện thoại hiện không có trong API cập nhật hồ sơ nên không thể đổi qua endpoint đó; số điện thoại đã thu thập cũng chưa được xác minh. Migration V28 phải được áp dụng trước khi chạy phiên bản này trên database đã tồn tại.

## API hiện có (tuần 4–7)

| Nhóm API | Endpoint / chức năng | Trạng thái |
|---|---|---|
| Đăng ký + xác thực OTP | `/api/auth/register`, `/verify-otp`, `/resend-otp` | ✅ Đã code |
| Đăng nhập, quên/đổi mật khẩu | `/api/auth/login`, `/forgot-password`, `/reset-password`, `/change-password` | ✅ Đã code |
| Đăng nhập Google + hoàn tất hồ sơ | `/api/auth/google`, `/google/profile/complete`, `/google/link` | ✅ Đã code |
| Sửa thông tin cá nhân | `/api/users/me` | ✅ Đã code |
| CRUD địa chỉ | `/api/addresses` | ✅ Đã code |
| Chi nhánh gần khách | `/api/branches/nearby` | ✅ Đã code |
| Quản lý chi nhánh (admin) | `/api/admin/branches`, `PUT /api/admin/branches/{branchId}/restore` | ✅ Khôi phục chi nhánh đã đóng sang trạng thái `ACTIVE` |
| Danh mục và thương hiệu | `/api/categories`, `/api/brands` | ✅ Đã code |
| Sản phẩm theo chi nhánh | `/api/products`, `/api/products/{productId}` | ✅ Có phân trang, tìm kiếm, lọc và sắp xếp |
| Gợi ý tìm kiếm sản phẩm | `/api/products/search-suggestions` | ✅ Tìm theo tên hoặc SKU, trả tối đa 3 sản phẩm mặc định |
| Sản phẩm theo danh mục | `/api/products/category/{categoryId}` | ✅ Có thể lấy sản phẩm thuộc danh mục con |
| Sản phẩm theo danh mục (admin) | `/api/admin/products/category/{categoryId}` | ✅ Có phân trang, chỉ lấy danh mục được yêu cầu |
| Tìm kiếm sản phẩm (admin) | `/api/admin/products/search?keyword={keyword}` | ✅ Tìm theo tên hoặc SKU, có phân trang |
| Sản phẩm đang giảm giá | `/api/products/promotions` | ✅ Chỉ trả các đợt giảm đang hiệu lực |
| Sản phẩm hàng ngày | `/api/products/daily-fresh` | ✅ Lọc theo cờ `is_daily_fresh` |
| Danh sách/chi tiết voucher | `/api/vouchers`, `/api/vouchers/{id}` | ✅ Public; danh sách có phân trang và lọc |
| Áp dụng thử voucher | `/api/vouchers/apply` | ✅ CUSTOMER; tính theo giỏ và giá hiện tại |
| Quản lý voucher (admin) | `/api/admin/vouchers` | ✅ Tạo, cập nhật, vô hiệu hóa và lọc |
| CRUD đợt giảm giá (admin) | `/api/admin/product-discounts` | ✅ Chỉ role `ADMIN` |
| Sản phẩm bán chạy theo chi nhánh | `/api/products/best-selling?branchId={branchId}&limit=10` | ✅ Xếp theo số lượng trong đơn đã hoàn tất |
| Dashboard chi nhánh | `/api/v1/branch/dashboard/revenue-today`, `/hourly-revenue`, `/orders-today`, `/top-selling-products` | ✅ Role `BRANCH`; tự lấy chi nhánh từ token, `branchId` nếu truyền phải thuộc tài khoản |
| Yêu thích sản phẩm | `/api/wishlists` | ✅ Đã code |
| Giỏ hàng | `/api/cart` | ✅ Đã code |
| Thông báo khách hàng | `/api/v1/notifications` | ✅ Phân trang, lọc, unread count, đọc/xóa và realtime |

### Dashboard chi nhánh

Các API dashboard trả dữ liệu theo giờ Việt Nam. Doanh thu tính từ đơn `COMPLETED`; doanh thu giờ được nhóm theo giờ tròn và trả đủ 24 khung giờ. `hourly-revenue` nhận `date` dạng `YYYY-MM-DD`; `top-selling-products` nhận `limit=5|10` và `period=TODAY|WEEK|MONTH`. Mục tiêu doanh thu (`targetRevenue`) cấu hình qua tạo/cập nhật chi nhánh quản trị; giá trị mặc định là `0`.

Model đơn hàng hiện chưa lưu kênh tạo đơn, vì vậy `orders-today` tạm tính tất cả đơn là Online (`onlineOrders=totalOrders`, `posOrders=0`).

### Dashboard admin tổng

Các endpoint `/api/admin/dashboard/**` chỉ dành cho role `ADMIN`. Doanh thu/GMV lấy từ đơn `COMPLETED` theo `completed_at`; mặc định các báo cáo dùng tháng hiện tại. Biểu đồ nhận `granularity=DAY|WEEK|MONTH` và tùy chọn `fromDate`, `toDate`, `branchId`. Các API danh mục, top chi nhánh và top sản phẩm nhận `month=YYYY-MM`; top sản phẩm nhận `categoryId=ALL|{UUID}`, `page` (bắt đầu từ 0) và `size=5|10|20|50`.

`targetGmv` là tổng `targetRevenue` của chi nhánh đang hoạt động, không bao gồm kho. Doanh thu danh mục/top sản phẩm tính từ tổng dòng hàng; GMV dùng tổng tiền đơn. Tỷ lệ giao đúng hạn chỉ tính các đơn hoàn tất có `estimated_delivery_time`. `activeUsers` là số tài khoản khách hàng đang ACTIVE; retention là tỷ lệ khách mua ở tháng trước tiếp tục có đơn hoàn tất trong tháng hiện tại. Các tỷ lệ tăng trưởng/retention trả `null` nếu kỳ so sánh không có dữ liệu; tỷ lệ giao đúng hạn trả `null` nếu không có đơn đủ dữ liệu ETA. Hệ thống chưa có dữ liệu hạng thành viên nên `vipMembers` trả `null`. Export nhận `format=PDF|XLSX`, `reportType=SUMMARY|DETAILED`, `period=TODAY|WEEK|MONTH`, cùng `month` và `branchId` tùy chọn.

### Giỏ hàng dùng chung theo khách hàng

Giỏ hàng không còn phụ thuộc một chi nhánh. `GET /api/cart` trả toàn bộ mặt hàng; mỗi mặt hàng có `branchId` riêng. Khi thêm hàng, request vẫn cần `branchId` để xác định chi nhánh kiểm tra tồn kho. Có thể cập nhật `branchId` trên `PATCH /api/cart/items/{itemId}` để chuyển mặt hàng sang chi nhánh khác; nếu giỏ đã có cùng sản phẩm ở chi nhánh đích, số lượng sẽ được gộp và kiểm tra lại tồn kho.

```http
GET    /api/cart
POST   /api/cart/items                    # branchId, productId, quantity
PATCH  /api/cart/items/{itemId}           # quantity; branchId tùy chọn
DELETE /api/cart/items/{itemId}
DELETE /api/cart                           # xóa toàn bộ giỏ hàng
```

Báo giá và tạo đơn vẫn nhận `branchId`, chỉ tính mặt hàng gắn với chi nhánh đó; các mặt hàng của chi nhánh khác được giữ lại sau khi đặt đơn. Migration V22 gộp các giỏ cũ của mỗi khách hàng và giữ nguyên chi nhánh cũ trên từng mặt hàng.

### API danh sách sản phẩm tuần 4

Các API danh sách sản phẩm cần `branchId`; phân trang dùng `page` bắt đầu từ `0` và `size` từ `1` đến `100`. Các endpoint lấy sản phẩm trả `basePrice` (giá gốc), `displayPrice` (giá khách trả), thông tin giảm giá nếu đang có đợt hiệu lực và `dailyFresh` cho biết sản phẩm có thuộc nhóm hàng ngày không.

```http
GET /api/products?branchId={branchId}&page=0&size=20
GET /api/products/search-suggestions?keyword={keyword}&branchId={branchId}&limit=3
GET /api/products/category/{categoryId}?branchId={branchId}&includeDescendants=true&page=0&size=20
GET /api/products/promotions?branchId={branchId}&page=0&size=20
GET /api/products/daily-fresh?branchId={branchId}&page=0&size=20
GET /api/products/best-selling?branchId={branchId}&limit=10
```

API gợi ý tìm kiếm yêu cầu `keyword` và `branchId`, `limit` mặc định là `3` và chấp nhận từ `1` đến `10`. Kết quả chỉ gồm sản phẩm đang kinh doanh tại chi nhánh, cùng tên, ảnh, giá gốc, giá hiện tại, đơn vị và tên danh mục.
API sản phẩm bán chạy yêu cầu `branchId`, `limit` mặc định là `10` và chấp nhận từ `1` đến `100`. Kết quả gồm thông tin sản phẩm tại chi nhánh cùng `quantitySold`, được xếp giảm dần theo số lượng bán trong các đơn đã hoàn tất.

### Voucher

```http
GET    /api/vouchers?keyword={keyword}&isAvailableOnly=true&page=0&size=10
GET    /api/vouchers?branchId={branchId}&page=0&size=10
GET    /api/vouchers/{voucherId}
POST   /api/vouchers/apply
GET    /api/admin/vouchers?keyword={keyword}&isActive=true&page=0&size=20
GET    /api/admin/vouchers/{voucherId}
POST   /api/admin/vouchers
PUT    /api/admin/vouchers/{voucherId}
DELETE /api/admin/vouchers/{voucherId}
```

Request tạo/cập nhật nhận `code`, `title`, `description`, `discountType` (`FIXED` hoặc `PERCENT`), `discountValue`, `maxDiscountAmount`, `minOrderAmount`, `startDate`, `endDate`, `branchId` (tùy chọn), `usageLimit`, `userLimit`, `isActive` và `conditions`. Trong `conditions`, có thể truyền `isFirstOrder`, `applicableCategoryIds` và `specialDaysOfMonth`. Voucher xóa mềm bằng cách chuyển sang không hoạt động để giữ lịch sử đơn hàng.

Khi gọi danh sách voucher kèm `branchId`, khách hàng cần đăng nhập; response thêm `usedByCurrentUser`, `userUsageCount`, `status`, `canApply` và `ineligibilityReasons`, được tính theo giỏ hàng hiện tại tại chi nhánh đó. `status` gồm `AVAILABLE`, `NOT_ELIGIBLE`, `USED` (đã đạt giới hạn lượt dùng cá nhân) và `EXPIRED`; lý do không áp dụng gồm `EMPTY_CART`, `BRANCH_MISMATCH`, `NOT_STARTED`, `EXPIRED`, `MIN_ORDER_VALUE`, `GLOBAL_USAGE_LIMIT_REACHED`, `USER_USAGE_LIMIT_REACHED`, `FIRST_ORDER_ONLY`, `SPECIAL_DAY_ONLY` và `NO_APPLICABLE_PRODUCTS`. Dùng `isAvailableOnly=false` để API trả cả voucher hết hạn, chưa đến ngày bắt đầu hoặc đã hết lượt toàn hệ thống. `usedByCurrentUser` vẫn có thể là `true` trong khi `canApply` là `true` nếu voucher cho phép người dùng dùng nhiều lần và chưa hết lượt. Không truyền `branchId` thì danh sách giữ response công khai hiện tại, các trường trạng thái cá nhân không có giá trị.

`POST /api/vouchers/apply` nhận `code`, `branchId`, `deliveryType` (`DELIVERY` hoặc `PICKUP`) và, với giao hàng, `addressId` hoặc cặp `shippingLat`/`shippingLng`. Backend lấy giỏ hàng và giá hiện tại, không nhận subtotal từ client. Khoảng cách tính theo đường chim bay từ tọa độ chi nhánh; mọi chi nhánh phục vụ tối đa 40 km. Phí giao hàng theo giá trị hàng trước voucher: dưới 300.000đ lần lượt 10.000/20.000/30.000/40.000/40.000đ ở các dải 0–3, >3–10, >10–20, >20–30, >30–40 km; từ 300.000đ đến 500.000đ lần lượt miễn phí/10.000/15.000/20.000/20.000đ; trên 500.000đ miễn phí đến 30 km, 20.000đ ở dải >30–40 km. Đơn tự lấy không tính phí. API chỉ báo giá, không giữ lượt sử dụng. Khi tạo đơn, voucher được kiểm tra lại và lượt dùng được ghi nhận trong cùng transaction. Giá sale áp dụng cho toàn bộ số lượng; voucher tính tiếp trên giá sau sale. Với voucher giới hạn danh mục, khoản giảm chỉ tính trên sản phẩm thuộc danh mục được chọn và các danh mục con; ngưỡng đơn tối thiểu vẫn so với tổng tiền hàng sau sale, trước voucher. Ngày đặc biệt được tính theo múi giờ Việt Nam.

Danh sách chung, theo danh mục, khuyến mãi và hàng ngày hỗ trợ:

| Query param | Ý nghĩa |
|---|---|
| `keyword` | Tìm theo tên hoặc SKU |
| `categoryId` | Lọc theo danh mục trên `/api/products` |
| `includeDescendants` | Mặc định `true`; lấy cả danh mục con |
| `brandIds` | Một hoặc nhiều UUID thương hiệu; lặp tham số để truyền nhiều giá trị |
| `minPrice`, `maxPrice` | Lọc theo `displayPrice` sau khi áp dụng giảm giá |
| `inStock` | `true` chỉ còn hàng, `false` hết hàng |
| `sort` | `name_asc`, `name_desc`, `price_asc`, `price_desc`, `discount_desc`, `newest` |

Sản phẩm được đưa vào nhóm hàng ngày bằng cột `products.is_daily_fresh`. Mặc định cờ là `false`; với dữ liệu mẫu, thịt bò, thịt heo, cá lóc và sữa được đánh dấu. Hiện chưa có API quản trị để bật/tắt cờ này; có thể cập nhật trực tiếp trong DB:

```sql
UPDATE products SET is_daily_fresh = true WHERE sku IN ('SP006', 'SP007', 'SP008');
UPDATE products SET is_daily_fresh = false WHERE sku = 'SP008';
```

API hàng ngày cũng nhận các bộ lọc và sắp xếp ở bảng trên, ví dụ:

```http
GET /api/products/daily-fresh?branchId={branchId}&inStock=true&sort=price_asc&page=0&size=20
```

Ví dụ lọc sản phẩm theo danh mục, thương hiệu, tồn kho và khoảng giá:

```http
GET /api/products/category/{categoryId}?branchId={branchId}&includeDescendants=true&brandIds={brandId}&minPrice=10000&maxPrice=50000&inStock=true&sort=price_asc&page=0&size=20
```

API giảm giá dành cho admin:

```http
GET    /api/admin/product-discounts
GET    /api/admin/product-discounts/{id}
POST   /api/admin/product-discounts
PUT    /api/admin/product-discounts/{id}
DELETE /api/admin/product-discounts/{id}
```

Request tạo/cập nhật gồm `productId`, `discountPercent`, `startsAt`, `endsAt`. Thời gian dùng định dạng ISO-8601 có timezone. Không cho phép mức giảm của cùng sản phẩm chồng lấn thời gian.

### API tồn kho chi nhánh

Admin chỉ có quyền xem tồn kho; tài khoản role `BRANCH` chỉ xem và cập nhật tồn kho của chi nhánh được gắn với tài khoản đó:

```http
GET /api/admin/branches/inventory/summary
GET /api/admin/branches/{branchId}/inventory/by-categories
GET /api/admin/branches/{branchId}/inventory/summary
GET /api/admin/branches/{branchId}/inventory/categories
GET /api/admin/inventory/by-branch?branchId={branchId}&categoryId={categoryId}&keyword={keyword}&page=0&size=20
GET /api/branches/{branchId}/inventory/by-categories
GET /api/branches/{branchId}/inventory/summary
GET /api/branches/{branchId}/inventory/categories
GET /api/branch/inventory/summary?branchId={branchId}
GET /api/branch/inventory/categories?branchId={branchId}
GET /api/branches/{branchId}/inventory/{productId}/lots
POST /api/branches/{branchId}/inventory-requests
GET /api/branches/{branchId}/inventory-requests?page=0&size=20
GET /api/branches/{branchId}/inventory-requests/{requestId}
DELETE /api/branches/{branchId}/inventory-requests/{requestId}
POST /api/branches/{branchId}/inventory/lots
PATCH /api/branches/{branchId}/inventory/lots/{lotId}
PUT /api/branches/{branchId}/inventory
```

API `PUT` nhận `productId`, `stockQuantity` (số tồn mới, bắt buộc thấp hơn tồn hiện tại) và `reason` (`EXPIRED` hoặc `DAMAGED`). Không thể giảm tồn thấp hơn số lượng đang được giữ; các lần giảm được ghi vào lịch sử biến động cùng lý do. API không dùng để nhập/tăng tồn.

Summary chi nhánh trả số SKU, tồn thực tế, tồn khả dụng, tồn đang giữ, số SKU sắp hết (theo `min_stock_level`), hết hàng và SKU có lô hết hạn trong vòng 7 ngày. Báo cáo danh mục tổng hợp các chỉ số tồn kho theo danh mục cấp 1 và cấp 2. Admin tra cứu tồn kho theo chi nhánh có lọc danh mục, từ khóa tên/SKU và phân trang.

Chi nhánh gửi yêu cầu bổ sung bằng `POST /api/branches/{branchId}/inventory-requests` với `reason` và `items` (mỗi dòng có `productId`, `quantity`). Chi nhánh chỉ xem/hủy yêu cầu của mình; chỉ yêu cầu `PENDING` mới được hủy. ADMIN theo dõi/phân trang/lọc trạng thái qua `GET /api/admin/inventory-requests`, xem chi tiết và duyệt hoặc từ chối tại:

```http
PATCH /api/admin/inventory-requests/{requestId}/approve
PATCH /api/admin/inventory-requests/{requestId}/reject
PATCH /api/admin/inventory-requests/{requestId}/close
```

Khi duyệt, ADMIN gửi `items` bao gồm `itemId` và `approvedQuantity` cho từng dòng (có thể duyệt một phần hoặc đặt số lượng một dòng về 0); tổng số lượng được duyệt phải lớn hơn 0 và không vượt yêu cầu. Từ chối yêu cầu cần `note`. Sau khi duyệt, chi nhánh nhận hàng qua luồng nhập lô hiện có `POST /api/branches/{branchId}/inventory/lots`, nhưng phải truyền thêm `stockRequestItemId` cùng `productId`, `quantity` và `expiryDate` (ISO `YYYY-MM-DD`, có thể bỏ trống). Hệ thống chỉ ghi tăng tồn/lô/lịch sử khi yêu cầu đã duyệt, sản phẩm khớp dòng yêu cầu và số nhận không vượt số còn được duyệt. Có thể nhận nhiều đợt; trạng thái yêu cầu là `PARTIALLY_RECEIVED` hoặc `COMPLETED`. Mỗi lô và movement nhập được liên kết với dòng yêu cầu. Migration V23 tạo các bảng yêu cầu và liên kết này. API `GET .../{productId}/lots` trả các lô hiện có; `PATCH .../lots/{lotId}` gán/cập nhật ngày hết hạn của lô cũ chưa có ngày. Hàng xuất/giảm được trừ vào các lô theo hạn dùng gần nhất. Dữ liệu tồn cũ được migration V12 đưa vào lô không có ngày hết hạn; cần cập nhật hạn dùng của các lô này để chỉ số sắp hết hạn chính xác.

Vòng đời yêu cầu: `PENDING` → `APPROVED` → `PARTIALLY_RECEIVED` → `COMPLETED`; ADMIN có thể kết thúc phần còn thiếu bằng `CLOSED`. Yêu cầu chờ có thể bị `REJECTED` bởi ADMIN hoặc `CANCELLED` bởi chi nhánh.

ADMIN có thể đóng yêu cầu đã duyệt nhưng nhận chưa đủ qua `PATCH /api/admin/inventory-requests/{requestId}/close` với `note` bắt buộc. Yêu cầu đã đóng không nhận thêm hàng; số lượng thực nhận đã ghi vẫn được giữ nguyên.

Ví dụ gửi yêu cầu:

```json
{
  "reason": "Bổ sung hàng bán chạy",
  "items": [
    { "productId": "UUID", "quantity": 20 }
  ]
}
```

Ví dụ ADMIN duyệt một phần:

```json
{
  "note": "Duyệt theo nhu cầu tồn kho",
  "items": [
    { "itemId": "UUID", "approvedQuantity": 15 }
  ]
}
```

Ví dụ xác nhận nhận một lô:

```json
{
  "productId": "UUID",
  "stockRequestItemId": "UUID",
  "quantity": 10,
  "expiryDate": "2027-06-30"
}
```

API nhập lô trước đây nay cần `stockRequestItemId`; việc nhập tồn không gắn với yêu cầu đã duyệt sẽ bị từ chối.

Khi tạo sản phẩm hoặc chi nhánh, hệ thống tạo liên kết tồn kho với số lượng ban đầu bằng 0. Migration V11 bổ sung các liên kết còn thiếu cho dữ liệu hiện có; V12 tạo lô không có ngày hết hạn cho tồn kho cũ.

### API đơn hàng của khách hàng

Khách hàng có thể xem lịch sử đơn hàng theo trang và xem chi tiết một đơn của chính mình:

```http
GET   /api/orders?page=0&size=20&group=ALL
GET   /api/orders/{orderId}
PATCH /api/orders/{orderId}/confirm-received
POST  /api/orders/quote
POST  /api/orders
```

Checkout chấp nhận `promotionCode` tùy chọn và chỉ nhận `receiveFrom`/`receiveTo` cho đơn `PICKUP`. Hai thời điểm phải cùng được truyền hoặc cùng bỏ trống; nếu có thì phải nằm trong tương lai và thời gian kết thúc sau thời gian bắt đầu. Đây là giờ khách dự kiến đến nhận, không phải slot được giữ chỗ; bỏ trống nghĩa là nhận sớm nhất. Đơn `DELIVERY` không nhận giờ giao do khách chọn.

Có thể gọi `POST /api/orders/quote` trước khi đặt để xem `subtotal`, `shippingFee`, `discountAmount` và `totalAmount`; `promotionCode` là tùy chọn. Gửi `deliveryType` và, với `DELIVERY`, `addressId` hoặc cặp `shippingLat`/`shippingLng`. API báo giá không giữ lượt voucher. Khi `POST /api/orders`, backend tính lại giá và kiểm tra/ghi nhận lượt voucher nguyên tử trong giao dịch tạo đơn, nên tổng tiền từ báo giá chỉ mang tính tham khảo. Mỗi đơn chỉ áp dụng một voucher. Voucher được hoàn lại lượt nếu chi nhánh hủy đơn trước khi giao/khách đến nhận.

Ví dụ request báo giá:

```json
{
  "branchId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "deliveryType": "DELIVERY",
  "addressId": "4c5b4df4-f213-4c5a-90fb-81ab8e55d813",
  "promotionCode": "WELCOME10"
}
```

Ví dụ request tạo đơn tự lấy có voucher và khung giờ dự kiến:

```json
{
  "clientRequestId": "4c5b4df4-f213-4c5a-90fb-81ab8e55d813",
  "branchId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "deliveryType": "PICKUP",
  "promotionCode": "WELCOME10",
  "receiveFrom": "2026-10-16T10:00:00+07:00",
  "receiveTo": "2026-10-16T11:00:00+07:00",
  "recipientName": "Nguyen Van A",
  "recipientPhone": "0987654321",
  "note": "Gọi trước khi đến"
}
```

Danh sách sắp xếp đơn mới nhất trước và trả về `content`, `page`, `size`, `totalElements`, `totalPages`. `group` không bắt buộc, mặc định là `ALL`; các giá trị hỗ trợ:

| `group` | Các trạng thái |
|---|---|
| `ALL` | Tất cả trạng thái |
| `PENDING` | Chờ xác nhận |
| `PROCESSING` | Đang chuẩn bị hàng |
| `WAITING` | `SHIPPING`, `READY_FOR_PICKUP`, `DELIVERY_FAILED` (đơn giao thất bại có thể được giao lại) |
| `COMPLETED` | `DELIVERED_PENDING_CONFIRMATION`, `COMPLETED` (hiển thị Đã giao / Đã nhận hàng) |
| `CANCELLED` | Đã hủy |
| `RETURNED` | Trả hàng |

Chi tiết trả về trạng thái, chi nhánh, thanh toán, tổng tiền, mặt hàng, `deliveredAt` và `completedAt`. Cả ba endpoint chỉ dùng role `CUSTOMER`; API chi tiết và xác nhận nhận hàng chỉ thao tác trên đơn của khách đang đăng nhập. Khách chỉ xác nhận được khi đơn ở trạng thái `DELIVERED_PENDING_CONFIRMATION`.

### Vòng đời đơn hàng

Nhân viên chi nhánh chỉ thao tác trên đơn thuộc chi nhánh được gán cho tài khoản của mình. Danh sách có thể lọc bằng `status` (giá trị `OrderStatus`) và phân trang:

```http
GET   /api/branches/{branchId}/orders?status=PENDING&page=0&size=20
GET   /api/branches/{branchId}/orders/{orderId}
PATCH /api/branches/{branchId}/orders/{orderId}/confirm
PATCH /api/branches/{branchId}/orders/{orderId}/cancel
PATCH /api/branches/{branchId}/orders/{orderId}/preparation-complete
PATCH /api/branches/{branchId}/orders/{orderId}/handover
PATCH /api/branches/{branchId}/orders/{orderId}/delivery-failed
PATCH /api/branches/{branchId}/orders/{orderId}/retry-delivery
```

Luồng giao tận nơi: `PENDING` → `PROCESSING` → `SHIPPING` → `DELIVERED_PENDING_CONFIRMATION` → `COMPLETED`. Luồng khách tự lấy: `PENDING` → `PROCESSING` → `READY_FOR_PICKUP` → `DELIVERED_PENDING_CONFIRMATION` → `COMPLETED`. Nhân viên xác nhận bàn giao bằng `handover` sau khi giao thành công hoặc khách đã nhận hàng tại chi nhánh; việc này ghi `deliveredAt`. Khách có thể xác nhận nhận hàng bằng endpoint riêng. Nếu khách không xác nhận, hệ thống tự chuyển sang `COMPLETED` sau 72 giờ từ `deliveredAt` (tác vụ kiểm tra chạy mỗi phút). Đơn giao thất bại được ghi lý do và có thể chuyển lại sang `SHIPPING`; trạng thái này chưa khởi động thời hạn tự hoàn tất.

Khách chỉ được hủy khi đơn còn `PENDING`; chi nhánh được hủy khi đơn `PENDING` hoặc `PROCESSING`. Nếu đơn VNPAY đã thanh toán, việc hủy chuyển thanh toán sang `REFUND_PENDING`; IPN báo thành công đến muộn sau khi hủy cũng được ghi nhận là cần hoàn tiền, không làm đơn sống lại. ADMIN xem các khoản cần xử lý tại `GET /api/admin/refunds?page=0&size=20` và xác nhận khoản đã hoàn tại `PATCH /api/admin/refunds/{orderId}/complete` với body `{"refundReference":"Mã giao dịch hoàn tiền/biên nhận"}`. API này chỉ ghi nhận hoàn tiền đã thực hiện bên ngoài ứng dụng; nó không gọi VNPAY và chỉ chuyển sang `REFUNDED` sau khi có giao dịch thanh toán thành công để đối chiếu. Mã tham chiếu, thời điểm và ADMIN xác nhận được lưu trên đơn; gọi lại cùng mã tham chiếu là an toàn.

ADMIN theo dõi các khách tự hủy từ ngưỡng mặc định 3 đơn trong tháng tại `GET /api/admin/orders/cancellation-monitor?month=2026-12&page=0&size=20`. Bỏ `month` để xem tháng hiện tại theo giờ Việt Nam. Kết quả gồm số lượt hủy, số đơn COD và lịch sử các đơn hủy kèm lý do; chỉ các đơn do khách hủy mới được tính. Ngưỡng có thể cấu hình qua `urbanmart.orders.cancellation-warning-threshold`; đây chỉ là cảnh báo để rà soát, không tự động chặn hủy đơn hay đặt hàng.

Khách có thể yêu cầu trả hàng trong vòng 7 ngày từ `deliveredAt`, khi đơn ở trạng thái `DELIVERED_PENDING_CONFIRMATION` hoặc `COMPLETED`. Yêu cầu phải bao gồm chính xác toàn bộ số lượng đã mua của từng sản phẩm được trả; không hỗ trợ trả thiếu hoặc vượt số lượng đã mua. Khách gửi `POST /api/orders/{orderId}/returns` với `reason` và danh sách `items` gồm `orderItemId`, `quantity`; xem yêu cầu của đơn tại `GET /api/orders/{orderId}/returns`. ADMIN quản lý tại `GET /api/admin/returns?status=REQUESTED`, `GET /api/admin/returns/{returnId}`, sau đó duyệt/từ chối bằng `PATCH /api/admin/returns/{returnId}/approve` hoặc `/reject`. Khi hàng được nhận và kiểm tra, ADMIN gọi `/receive` với tất cả `returnItemId`, `receivedQuantity` phải đúng bằng số lượng đã duyệt và `sellableQuantity`; chỉ số lượng đạt điều kiện bán được mới được nhập lại tồn kho. Hệ thống tính tiền hoàn theo giá dòng hàng sau khi phân bổ giảm giá theo tỷ lệ; phí vận chuyển không được hoàn trong MVP. ADMIN gọi `PATCH /api/admin/returns/{returnId}/complete-refund`; với VNPAY backend gửi lệnh `refund` tới `vnpay.api-url`, xác minh chữ ký/kết quả phản hồi và đối chiếu mã đơn, số tiền, loại giao dịch trước khi đánh dấu hoàn tất; với COD ADMIN phải gửi `{"refundReference":"Mã giao dịch chuyển khoản/biên nhận"}` sau khi hoàn thủ công. Cần cấu hình `VNPAY_API_URL` theo môi trường, `VNPAY_API_IP_ADDR` thành IP máy chủ được VNPAY cho phép gọi API, và chạy V27. Nếu API không xác nhận hoàn tiền thành công, yêu cầu vẫn `REFUND_PENDING` và giữ mã yêu cầu VNPAY để tránh gửi trùng; cần đối soát với VNPAY trước khi thử lại. Hàng đã mở/đã sử dụng hoặc hư hỏng do bảo quản sau khi giao không được nhập lại kho; ADMIN xác định tình trạng khi kiểm tra thực tế.

Ví dụ gửi yêu cầu trả toàn bộ số lượng đã mua của sản phẩm và ghi nhận nhận hàng:

```json
{
  "reason": "Sản phẩm bị hư hỏng khi giao",
  "items": [
    { "orderItemId": "00000000-0000-0000-0000-000000000001", "quantity": 2 }
  ]
}
```

```json
{
  "note": "Kiểm tra hàng tại chi nhánh",
  "items": [
    {
      "returnItemId": "00000000-0000-0000-0000-000000000002",
      "receivedQuantity": 2,
      "sellableQuantity": 1
    }
  ]
}
```

Trạng thái yêu cầu trả hàng là `REQUESTED`, `APPROVED`, `REJECTED`, `REFUND_PENDING`, `REFUNDED`. Mỗi dòng yêu cầu phải đúng toàn bộ số lượng đã mua; ADMIN phải nhận đúng toàn bộ số đã duyệt và ghi nhận đủ tất cả dòng hàng trong biên bản. `sellableQuantity` có thể thấp hơn số thực nhận do tình trạng hàng; chỉ phần còn bán được mới nhập kho. Đơn chỉ chuyển sang `RETURNED` sau khi mọi sản phẩm đã mua được nhận trả và hoàn tiền đầy đủ.

Khi khách đặt hàng thành công, backend lưu thông báo `ORDER` cho khách và phát sự kiện đơn mới đến tài khoản `BRANCH` đang gắn với chi nhánh đặt hàng. Khi nhân viên xác nhận, hủy, hoàn tất chuẩn bị, bàn giao, ghi nhận giao thất bại hoặc giao lại, khách nhận được thông báo cập nhật đơn hàng. Sự kiện realtime chỉ được phát sau khi transaction thành công; nếu bỏ lỡ sự kiện, nhân viên tải lại danh sách đơn bằng API `GET /api/branches/{branchId}/orders`.

### API thông báo (tuần 8)

Các API dưới đây yêu cầu access token của role `CUSTOMER`. Danh sách mặc định sắp xếp thông báo mới nhất trước; `page` bắt đầu từ `0`, `size` mặc định `10` và giới hạn tối đa `100`.

```http
GET    /api/v1/notifications?page=0&size=10
GET    /api/v1/notifications?type=ORDER&isRead=false&page=0&size=10
GET    /api/v1/notifications/unread-count
PATCH  /api/v1/notifications/{id}/read
PATCH  /api/v1/notifications/read-all
DELETE /api/v1/notifications/{id}
```

Query params tùy chọn cho danh sách: `type` (`ORDER`, `PROMOTION`, `SYSTEM`, `ENGAGEMENT`) và `isRead` (`true`/`false`). Response danh sách có `data.content`, `page`, `size`, `totalElements`, `totalPages`, `unreadCount`; mỗi thông báo gồm `id`, `title`, `content`, `type`, `isRead`, `imageUrl`, `targetUrl`, `referenceId`, `createdAt`. `imageUrl` và `referenceId` có thể là `null`. API unread count trả `data.unreadCount`. Các API đánh dấu đọc/xóa chỉ tác động thông báo thuộc người dùng hiện tại.

### Realtime thông báo và đơn hàng

Backend dùng WebSocket STOMP tại `/ws` (không bật SockJS). Gửi access token trong header STOMP `CONNECT` (`Authorization: Bearer <access_token>`), sau đó đăng ký destination tương ứng:

| Người nhận | Destination | Nội dung |
|---|---|---|
| Khách hàng | `/user/queue/notifications` | Một `NotificationResponse` mới, không bọc trong `ApiResponse` |
| Tài khoản chi nhánh | `/user/queue/branch-orders` | Tóm tắt đơn mới gồm `orderId`, `orderCode`, `branchId`, `status`, `createdAt` |

Chỉ tài khoản chi nhánh đã xác thực mới được đăng ký kênh đơn mới. Mỗi chi nhánh hiện gắn tối đa một tài khoản `BRANCH`. Frontend dùng `orderId` để tải chi tiết đơn qua API chi nhánh hiện có. WebSocket origin hiện cho phép `http://localhost:3000`; cập nhật cấu hình `WebSocketConfig` nếu frontend dev chạy ở origin khác.

Kiểm thử thủ công:

1. Đăng nhập lấy token khách hàng và token `BRANCH` đã được gắn với một chi nhánh.
2. Kết nối cả hai client tới `ws://localhost:8080/ws`, truyền header STOMP `Authorization`, lần lượt đăng ký các destination ở bảng trên.
3. Từ khách hàng, tạo đơn bằng `POST /api/orders` với body theo `CreateOrderRequest`. Nhân viên chi nhánh tương ứng phải nhận sự kiện tại `/user/queue/branch-orders`; khách nhận notification `ORDER` tại `/user/queue/notifications`.
4. Gọi `GET /api/v1/notifications` và `/unread-count` bằng token khách để xác nhận thông báo đã được lưu. Thử `PATCH .../{id}/read`, `PATCH .../read-all`, `DELETE .../{id}` và bộ lọc `type`/`isRead`.
5. Cập nhật trạng thái đơn bằng API nhân viên; khách phải nhận notification tương ứng. Thử tạo đơn tại chi nhánh khác để xác nhận chỉ tài khoản chi nhánh đó nhận sự kiện.

Nếu WebSocket ngắt kết nối, REST API vẫn là nguồn dữ liệu chính: khách tải lại danh sách thông báo, nhân viên tải lại danh sách đơn chi nhánh.

Sản phẩm đã ngừng kinh doanh có thể được khôi phục riêng, không cần mở quyền sửa `status` trong request cập nhật thông tin sản phẩm:

```http
PATCH /api/admin/products/{productId}/restore
```

Endpoint này chuyển trạng thái sản phẩm về `ACTIVE`; endpoint `DELETE /api/admin/products/{productId}` vẫn chuyển sang `DISCONTINUED`.

Danh sách sản phẩm quản trị có thể lọc theo một danh mục cụ thể và phân trang:

```http
GET /api/admin/products/category/{categoryId}?page=0&size=20
```

Tìm sản phẩm quản trị theo tên hoặc SKU (không phân biệt chữ hoa/chữ thường):

```http
GET /api/admin/products/search?keyword={keyword}&page=0&size=20
```

### Quản lý tài khoản (admin)

Các endpoint dưới đây chỉ dành cho tài khoản `ADMIN`. API danh sách hỗ trợ lọc theo từ khóa (họ tên, số điện thoại, email), vai trò, trạng thái và phân trang:

```http
GET    /api/admin/users?keyword={keyword}&role={CUSTOMER|BRANCH|ADMIN}&status={ACTIVE|LOCKED}&page=0&size=20
GET    /api/admin/users/{userId}
POST   /api/admin/users
PUT    /api/admin/users/{userId}
DELETE /api/admin/users/{userId}
```

Tạo tài khoản yêu cầu `fullName`, `phone`, `password` và `role`; `email`, `birthDate`, `gender` là tùy chọn. Tài khoản `BRANCH` phải có `branchId` và mỗi chi nhánh chỉ được gán một tài khoản. Khi cập nhật, truyền đầy đủ `fullName`, `phone`, `role`, `status`; `password` không bắt buộc và nếu bỏ trống sẽ giữ nguyên. `DELETE` khóa tài khoản (`LOCKED`) thay vì xóa vật lý, đồng thời gỡ liên kết chi nhánh nếu có để giữ nguyên lịch sử đơn hàng. Không thể tự khóa/hạ quyền hoặc khóa tài khoản admin cuối cùng.

Ví dụ tạo tài khoản nhân viên chi nhánh:

```json
{
  "fullName": "Nguyễn Văn A",
  "phone": "0987654321",
  "email": "a@example.com",
  "password": "matkhau123",
  "role": "BRANCH",
  "branchId": "3fa85f64-5717-4562-b3fc-2c963f66afa6"
}
```

```json
{
  "productId": "UUID-san-pham",
  "discountPercent": 20.00,
  "startsAt": "2026-10-01T00:00:00+07:00",
  "endsAt": "2026-10-08T00:00:00+07:00"
}
```

### AI gợi ý món ăn bằng RAG (MVP)

MVP truy xuất tối đa 5 công thức đang hoạt động bằng cosine similarity trên pgvector, sau đó yêu cầu Gemini chọn tối đa 3 món và giải thích ngắn. Nội dung embedding gồm tên, danh mục, mô tả và nguyên liệu đã liên kết với sản phẩm. Response lấy công thức/nguyên liệu từ database; Gemini không tạo ID sản phẩm, giá, tồn kho, thời gian nấu hay hướng dẫn nấu.

Trước khi chạy tính năng, áp dụng migration `V20__recipe_embeddings.sql` và cấu hình Gemini key như hướng dẫn ở `application-local.properties.example`. Model embedding mặc định là `gemini-embedding-001`, 768 chiều; nếu đổi model hoặc số chiều, cần cập nhật migration/cấu hình đồng bộ và lập chỉ mục lại.

- `POST /api/v1/ai/recipes/suggestions` yêu cầu đăng nhập, body: `{"query":"Gợi ý món chay từ rau củ"}`. Độ dài yêu cầu tối đa 500 ký tự; mỗi tài khoản được gọi tối đa 5 lần/phút (Redis).
- `POST /api/v1/admin/ai/recipes/reindex` chỉ dành cho ADMIN; dùng để lập chỉ mục lần đầu hoặc đồng bộ lại toàn bộ công thức đang hoạt động. API có thể mất thời gian và phát sinh chi phí embedding theo số công thức.
- Tạo/cập nhật món qua API admin sẽ cập nhật embedding của món đó; ẩn món sẽ xóa embedding. Nếu thông tin sản phẩm liên kết với công thức thay đổi, hãy gọi endpoint reindex để làm mới nội dung tìm kiếm.
- Nếu chưa có công thức đang hoạt động, API gợi ý trả danh sách rỗng. Nếu số công thức và số embedding không khớp, API báo lỗi đồng bộ thay vì trả kết quả thiếu dữ liệu.
- API gợi ý không sinh hướng dẫn nấu, thời gian nấu, giá hoặc tồn kho vì schema Recipe hiện chưa lưu các trường này. Trường `activeProduct` chỉ phản ánh sản phẩm còn trạng thái kinh doanh; xem giá/tồn kho theo chi nhánh qua `GET /api/v1/recipes/{id}/ingredients?branchId=...`.

Endpoint thử nghiệm cũ `/api/test-ai` chỉ dành cho ADMIN. Test tự động dùng mock; không gọi Gemini thật.

### AI dự báo nhu cầu và đề xuất nhập hàng (MVP)

- Nhân viên chi nhánh gọi `GET /api/branches/{branchId}/inventory/restock-suggestions`; chỉ tài khoản `BRANCH` gắn với chính chi nhánh đó được truy cập. API chỉ xét sản phẩm đang kinh doanh và có dòng tồn kho tại chi nhánh.
- Backend tính doanh số từ số lượng sản phẩm trong đơn có trạng thái `COMPLETED` trong 30 ngày gần nhất. Tồn khả dụng được tính bằng tồn tổng trừ hàng đang giữ và số lượng lô đã hết hạn; hàng đang về chỉ gồm phần số lượng đã duyệt nhưng chưa nhận trong yêu cầu ở trạng thái `APPROVED` hoặc `PARTIALLY_RECEIVED`.
- Khi có lịch sử bán, tồn mục tiêu bằng `ceil(số bán 30 ngày × 7 / 30) + minStockLevel`; số lượng đề nghị bằng phần thiếu sau khi trừ tồn khả dụng và hàng đã duyệt đang về. Khi chưa có doanh số 30 ngày, chỉ đề xuất nếu tồn khả dụng cộng hàng đang về thấp hơn `minStockLevel`; trường hợp này được đánh dấu độ tin cậy `LOW`. Có doanh số được đánh dấu `MEDIUM`.
- Gemini chỉ xếp hạng tối đa 30 đề xuất đã được backend tính toán và tạo lý do ngắn; mã sản phẩm không thuộc danh sách ứng viên bị loại, còn số liệu và số lượng đề nghị luôn do backend quyết định. Sản phẩm Gemini không xếp hạng vẫn được giữ lại ở cuối danh sách với lý do dự phòng dựa trên số liệu backend. Giới hạn sử dụng là 5 yêu cầu/tài khoản/phút qua Redis. Kết quả không tự tạo yêu cầu nhập: nhân viên cần kiểm tra rồi gửi yêu cầu qua API hiện có.

### AI tư vấn chat (MVP)

- `POST /api/chat/send-message` yêu cầu tài khoản CUSTOMER và body gồm `mode` (`AI`), `sessionId` (tối đa 100 ký tự chữ/số, `_` hoặc `-`), `message` (tối đa 2000 ký tự), `branchId`, và `context` tùy chọn. Ví dụ: `{"mode":"AI","sessionId":"sess_123","message":"Gợi ý sản phẩm cho tôi","branchId":"<uuid>","context":{"categoryId":"<uuid>","currentCartTotal":250000},"attachments":[]}`.
- Sản phẩm được giới hạn theo chi nhánh/danh mục, chỉ đưa ra khi tồn khả dụng (tồn kho trừ số đã giữ) lớn hơn 0; voucher được đọc từ dữ liệu đang hoạt động và kiểm tra điều kiện bằng giỏ hàng thật của tài khoản. `context.currentCartTotal` chỉ để tương thích request, không được tin cậy hay sử dụng.
- Backend tìm sản phẩm theo từ khóa trực tiếp trong tên, SKU, mô tả, danh mục và thương hiệu; kết quả còn phải đang kinh doanh và còn tồn khả dụng tại chi nhánh. Các sản phẩm khớp trực tiếp được ưu tiên trong danh sách trả về, Gemini không thể loại bỏ chúng bằng cách trả mảng ID rỗng. Giá và tồn kho trong response lấy từ backend.
- Gemini chỉ chọn ID từ danh sách backend cung cấp; API lọc ID ngoài danh sách/trùng lặp trước khi trả kết quả. Chưa có kho chính sách/FAQ được quản trị; prompt hướng dẫn AI không khẳng định dữ liệu vận chuyển, đổi trả, bảo quản, xuất xứ, sức khỏe hoặc đơn hàng khi thiếu nguồn, nhưng phản hồi văn bản do mô hình tạo vẫn cần được giám sát.
- Gemini được giới hạn tối đa 1024 output token cho phản hồi chat. Nếu JSON phản hồi bị cắt/hỏng, backend trả các sản phẩm khớp từ khóa với dữ liệu catalog đã xác minh kèm thông báo fallback; nếu không có dữ liệu khớp an toàn thì trả HTTP 502 thay vì lỗi 500 không rõ nguyên nhân.
- `sessionId` hiện chỉ được phản hồi lại, chưa lưu lịch sử hội thoại. Tệp đính kèm bị từ chối nếu danh sách không rỗng. `mode: "STAFF"` trả HTTP 501 cho tài khoản đã đăng nhập vì chưa có luồng chat nhân viên; không giả lập câu trả lời của nhân viên. `type` nhận `TEXT_ONLY`, `RECOMMEND_PRODUCTS` hoặc `RECOMMEND_VOUCHERS`.
- Giới hạn chat AI là 5 yêu cầu/tài khoản/phút qua Redis, tách biệt với giới hạn gợi ý công thức.

## Cấu trúc thư mục liên quan tới DB & hạ tầng

```
UrbanMart/
├── docker-compose.yml
├── db/
│   ├── migrations/
│   │   ├── V1__extensions_and_enums.sql
│   │   ├── V2__users_and_addresses.sql
│   │   ├── V3__branches_catalog_inventory.sql
│   │   ├── V4__wishlist_and_cart.sql
│   │   ├── V5__cart_uniqueness_constraints.sql
│   │   ├── V6__product_discounts.sql
│   │   ├── V7__daily_fresh_products.sql
│   │   ├── V8__product_sku_sequence.sql
│   │   ├── V9__orders_payments_and_promotions.sql
│   │   ├── V10__inventory_reservations_and_movements.sql
│   │   ├── V11__backfill_branch_inventory_products.sql
│   │   ├── V12__branch_inventory_expiry_lots.sql
│   │   ├── V13__order_handover_confirmation.sql
│   │   └── V14__voucher_details_and_conditions.sql
│   └── seed/
│   │   └── seed-sample-data.sql
└── src/main/
    ├── java/com/haui/UrbanMart/
    │   ├── entity/       (JPA entities and enums)
    │   ├── repository/   (Spring Data JPA)
    │   ├── security/     (JWT, UserDetails, filter, entry point/access denied)
    │   ├── config/        (SecurityConfig)
    │   ├── service/       (business logic, vd AuthService, UserService, OtpService)
    │   ├── controller/    (REST endpoint)
    │   ├── dto/request/   (input tu client)
    │   ├── dto/response/  (output tra ve, vd ApiResponse, UserResponse)
    │   └── exception/     (custom exception + GlobalExceptionHandler)
    └── resources/
        ├── application-example.properties   (mẫu, có trong Git)
        └── application.properties           (thật, KHÔNG đưa lên Git)
```

## Xử lý sự cố thường gặp

| Lỗi | Nguyên nhân | Cách xử lý |
|---|---|---|
| `password authentication failed` khi connect DBeaver/app | Có PostgreSQL khác chiếm cổng 5432, hoặc password đã bị đổi trên container cũ | Kiểm tra `Get-NetTCPConnection -LocalPort 5432`; hoặc chạy `ALTER USER urbanmart_user WITH PASSWORD 'urbanmart_password';` trong container |
| `relation "xxx" does not exist` | Chưa chạy đủ/đúng thứ tự migration | Chạy migration còn thiếu ở Bước 3; lỗi `product_sku_seq` cần chạy V8 |
| `column sale_price does not exist` | Code hoặc schema chưa đồng bộ sau khi chuyển giảm giá sang bảng riêng | Chạy V6 nếu database chưa áp dụng và dùng code mới |
| `'<' operator is reserved for future use` (PowerShell) | Dùng `<` để redirect như Linux, PowerShell không hỗ trợ | Dùng `Get-Content file.sql \| docker exec -i ...` thay vì `< file.sql` |
| `Could not resolve placeholder 'jwt.secret'` | Thiếu `jwt.secret`/`jwt.expiration-ms` trong `application.properties` | Thêm đúng 2 dòng như Bước 5 |
| `GenerationTime cannot be resolved` (entity) | Bản Hibernate mới đã bỏ `org.hibernate.annotations.GenerationTime` | Dùng `@Generated(event = EventType.INSERT)` với `org.hibernate.generator.EventType` thay vì `GenerationTime.INSERT` |
| `NullPointerException` khi service gọi repository dù đã `@RequiredArgsConstructor` | Quên khai báo `final` cho field — Lombok chỉ inject field `final` | Thêm `final` vào mọi field muốn Spring tự inject qua constructor |
| Muốn xóa sạch làm lại từ đầu | — | `docker compose down -v` (xóa cả volume) rồi làm lại từ Bước 2 |
