# Graph Report - UrbanMart  (2026-12-11)

## Corpus Check
- 409 files · ~86,789 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 3128 nodes · 12418 edges · 139 communities (75 shown, 64 thin omitted)
- Extraction: 85% EXTRACTED · 15% INFERRED · 0% AMBIGUOUS · INFERRED: 1852 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Customer & Address Controllers
- Spring Web & Auth Annotations
- PDF & Excel Export Utilities
- Unit Test Assertions
- Food Incompatibility & Reviews
- Bean Validation Constraints
- AddressResponse Group
- Branch Inventory Repository
- java Group
- Shopping Cart Operations
- Google Identity & User Tests
- Lombok & Entity Annotations
- JPA Criteria & EntityManager
- Order Summary & DTOs
- authentication Group
- Unit Test Assertions
- Admin Dashboard & Analytics
- Chat Assistant & Modes
- UpdateProfileRequest Group
- JPA Criteria & EntityManager
- Order Returns & Admin Review
- Realtime Notifications & WebSocket
- Java Collections & Exceptions
- Security Hashing & Redis
- VNPay Payment & Config
- Admin Inventory Management
- Inventory Expiry Lots & Stock Approval
- Branch Revenue & Analytics
- Recipe Ingredients & Similar Products
- VNPay Payment & Config
- Branch Stock Requests
- Customer Wishlist
- Branch Administration
- Recipe Group
- Order Detail & Pricing
- Admin User Management
- Lombok & Entity Annotations
- InventoryMovement Group
- Week 9 API Docs & Specs
- Recipe AI Embeddings & RAG
- Database ERD Schema
- Admin Dashboard & Analytics
- abstracthttpconfigurer Group
- Lombok & Entity Annotations
- java Group
- OrderServiceTest Group
- Order Return Requests
- sql Group
- yml Group
- CreateOrderRequest Group
- GrantedAuthority Group
- normalizer Group
- FoodIncompatibilityController Group
- Product Catalog & Daily Fresh
- Promotion Group
- Confidence Group
- Transactional Group
- AuthController Group
- BranchNearbyResponse Group
- Admin Inventory Management
- Category Management
- Admin Product Management
- ReviewSearchRepository Group
- Recipe Management & Categories
- VoucherIneligibilityReason Group
- OrderActor Group
- HttpServletRequest Group
- VoucherWriteRequest Group
- Order Detail & Pricing
- PromotionRepository Group
- badpaddingexception Group
- Java Collections & Exceptions
- Product Catalog & Daily Fresh
- BranchInventoryLot Group
- OrderActor Group
- java Group
- arrays Group
- bytebuffer Group
- UserDetails Group
- sql Group
- sql Group
- Branch Administration
- CartItemResponse Group
- OrderItemResponse Group
- Embeddable Group
- Realtime Notifications & WebSocket
- Admin User Creation & Google Auth
- StockForecastRow Group
- components Group
- OrderPromotion Group
- OrderItemResponse Group
- Slf4j Group
- java Group
- RecipeIngredient Group
- GoogleIdTokenVerifier Group
- sql Group
- DefaultRedisScript Group
- JavaMailSender Group
- java Group
- Lombok & Entity Annotations
- Embeddable Group
- Branch Administration
- BrandResponse Group
- OrderPromotion Group
- java Group
- sql Group
- PostMapping Group
- OrderReviewRequest Group
- OrderReviewRequest Group
- sql Group
- Admin Dashboard & Analytics
- sql Group
- sql Group
- SpringBootApplication Group
- sql Group
- Admin Dashboard & Analytics
- AdminUserController Group
- DeleteMapping Group
- AI Assistant & Test Suite
- sql Group
- Chat Assistant & Modes
- haui:UrbanMart Group

## God Nodes (most connected - your core abstractions)
1. `ApiResponse` - 226 edges
2. `BadRequestException` - 165 edges
3. `Order` - 126 edges
4. `ResourceNotFoundException` - 113 edges
5. `CustomUserDetails` - 112 edges
6. `User` - 92 edges
7. `Product` - 87 edges
8. `Branch` - 87 edges
9. `OrderRepository` - 85 edges
10. `ConflictException` - 74 edges

## Surprising Connections (you probably didn't know these)
- `AI Shopping Consultation Chat` --conceptually_related_to--> `Large Language Models (Gemini via Spring AI)`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Recipe Recommendation (RAG + pgvector)` --implements--> `Retrieval-Augmented Generation (RAG) Recipe Pipeline`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Demand Forecasting & Restock Suggestions` --implements--> `Candidate Grounding & AI Usage Guardrails`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Shopping Consultation Chat` --implements--> `Candidate Grounding & AI Usage Guardrails`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `Order Lifecycle, Auto-Completion & Order Returns / Refunds` --conceptually_related_to--> `Order & Product Review API`  [INFERRED]
  README.md → API_TUAN_9.md

## Import Cycles
- None detected.

## Communities (139 total, 64 thin omitted)

### Community 0 - "Customer & Address Controllers"
Cohesion: 0.07
Nodes (9): AddressController, AdminOrderReturnController, BranchInventoryController, BranchOrderController, NotificationController, OrderController, ApiResponse, ReviewCreatedResponse (+1 more)

### Community 1 - "Spring Web & Auth Annotations"
Cohesion: 0.10
Nodes (25): AdminCategoryController, AdminUserController, BranchDashboardController, BranchInventoryReportController, CartController, ChatController, OrderReturnController, RecipeAiController (+17 more)

### Community 2 - "PDF & Excel Export Utilities"
Cohesion: 0.05
Nodes (27): AdminDashboardCategoryRevenueResponse, CategoryRevenue, AdminDashboardRevenueChartResponse, SeriesPoint, Summary, AdminDashboardStatsResponse, AdminDashboardTopBranchesResponse, BranchRevenue (+19 more)

### Community 3 - "Unit Test Assertions"
Cohesion: 0.08
Nodes (9): BranchRestockSuggestionResponse, BranchStatus, ACTIVE, CLOSED_TEMP, PromotionType, FIXED, PERCENT, BranchRepository (+1 more)

### Community 4 - "Food Incompatibility & Reviews"
Cohesion: 0.06
Nodes (19): FoodIncompatibilityWriteRequest, IncompatibilityCheckRequest, FoodTagResponse, IncompatibilityCheckResponse, ConflictingProduct, Warning, ProductFoodTagsResponse, ProductIncompatibilityResponse (+11 more)

### Community 6 - "AddressResponse Group"
Cohesion: 0.06
Nodes (6): AddressCreationRequest, AddressUpdateRequest, AddressResponse, Address, AddressRepository, AddressService

### Community 7 - "Branch Inventory Repository"
Cohesion: 0.11
Nodes (4): BranchInventoryRepository, OrderRepository, PromotionUserUsageRepository, UserIdentityRepository

### Community 8 - "java Group"
Cohesion: 0.06
Nodes (22): ProductReviewRequest, DeliveryType, DELIVERY, PICKUP, OrderStatus, CANCELLED, COMPLETED, DELIVERED_PENDING_CONFIRMATION (+14 more)

### Community 9 - "Shopping Cart Operations"
Cohesion: 0.08
Nodes (9): AddCartItemRequest, UpdateCartItemRequest, CartResponse, Cart, CartItem, CartItemRepository, CartRepository, CartService (+1 more)

### Community 10 - "Google Identity & User Tests"
Cohesion: 0.10
Nodes (8): GoogleProfileCompletionRequest, UserIdentity, GoogleIdentityProfile, GoogleIdentityTokenVerifier, GoogleAuthService, GoogleOnboardingStore, PendingGoogleRegistration, GoogleAuthServiceTest

### Community 11 - "Lombok & Entity Annotations"
Cohesion: 0.07
Nodes (6): CategoryUpdateRequest, BrandResponse, CategoryDto, GoogleLoginResponse, LoginResponse, PaymentInitResponse

### Community 12 - "JPA Criteria & EntityManager"
Cohesion: 0.10
Nodes (5): ProductDiscountRequest, ProductDiscountResponse, ProductDiscount, ProductDiscountRepository, ProductDiscountService

### Community 15 - "authentication Group"
Cohesion: 0.06
Nodes (3): UnauthorizedException, JwtAuthenticationFilter, JwtUtil

### Community 16 - "Unit Test Assertions"
Cohesion: 0.07
Nodes (24): VnpayConfig, CompleteOrderReturnRefundRequest, OrderReturnDecisionRequest, OrderSummaryResponse, OrderReturnStatus, APPROVED, REFUND_PENDING, REFUNDED (+16 more)

### Community 17 - "Admin Dashboard & Analytics"
Cohesion: 0.08
Nodes (10): AdminBranchInventoryController, AdminDashboardController, AdminProductController, AdminStockRequestController, CategoryController, HealthController, AdminDashboardTopProductResponse, BranchInventoryCategoryReportResponse (+2 more)

### Community 18 - "Chat Assistant & Modes"
Cohesion: 0.12
Nodes (10): ChatRequest, Context, ChatMessageResponse, SuggestedProduct, SuggestedVoucher, ChatAssistantService, ModelResponse, ModelSearchTerms (+2 more)

### Community 19 - "UpdateProfileRequest Group"
Cohesion: 0.09
Nodes (13): AdminUserCreateRequest, AdminUserUpdateRequest, UpdateProfileRequest, AdminUserResponse, UserProfileResponse, UserRole, ADMIN, BRANCH (+5 more)

### Community 20 - "JPA Criteria & EntityManager"
Cohesion: 0.11
Nodes (6): BranchInventory, ProductStatus, ACTIVE, DISCONTINUED, BranchInventorySearchRepository, BranchInventorySearchRepositoryImpl

### Community 21 - "Order Returns & Admin Review"
Cohesion: 0.15
Nodes (4): OrderReturnResponse, OrderReturn, OrderReturnRepository, OrderReturnService

### Community 22 - "Realtime Notifications & WebSocket"
Cohesion: 0.11
Nodes (11): NotificationPageResponse, NotificationResponse, UnreadCountResponse, Notification, NotificationType, ENGAGEMENT, ORDER, PROMOTION (+3 more)

### Community 24 - "Security Hashing & Redis"
Cohesion: 0.12
Nodes (4): UserCreationRequest, AuthService, OtpService, PendingRegistrationStore

### Community 25 - "VNPay Payment & Config"
Cohesion: 0.12
Nodes (4): VnpayProperties, VnpayService, PaymentInit, PaymentReturn

### Community 27 - "Inventory Expiry Lots & Stock Approval"
Cohesion: 0.22
Nodes (8): BranchInventoryLotRequest, CreateStockRequestRequest, StockRequestApprovalItemRequest, StockRequestApprovalRequest, StockRequestItemWriteRequest, StockRequestItem, StockRequestItemRepository, StockRequestServiceTest

### Community 28 - "Branch Revenue & Analytics"
Cohesion: 0.12
Nodes (9): BranchHourlyRevenueResponse, HourlyRevenuePoint, BranchOrdersTodayResponse, BranchRevenueTodayResponse, HourlyRevenue, DailyOrderStatistics, BranchDashboardService, DateRange (+1 more)

### Community 29 - "Recipe Ingredients & Similar Products"
Cohesion: 0.15
Nodes (6): RecipeIngredientsResponse, Item, SimilarProduct, Product, ProductPrice, ProductPricingService

### Community 30 - "VNPay Payment & Config"
Cohesion: 0.14
Nodes (3): Payment, PaymentRepository, VnpayServiceTest

### Community 31 - "Branch Stock Requests"
Cohesion: 0.16
Nodes (5): StockRequestResponse, Item, StockRequest, StockRequestRepository, StockRequestService

### Community 32 - "Customer Wishlist"
Cohesion: 0.08
Nodes (5): WishlistProductResponse, Wishlist, ProductStockQuantity, WishlistRepository, WishlistService

### Community 33 - "Branch Administration"
Cohesion: 0.14
Nodes (4): BranchWriteRequest, Branch, BranchAdminService, BranchAdminServiceTest

### Community 34 - "Recipe Group"
Cohesion: 0.17
Nodes (4): RecipeWriteRequest, RecipeAdminResponse, Recipe, RecipeService

### Community 36 - "Admin User Management"
Cohesion: 0.17
Nodes (3): User, AdminUserService, AdminUserServiceTest

### Community 38 - "InventoryMovement Group"
Cohesion: 0.11
Nodes (12): InventoryDecreaseResponse, InventoryMovement, InventoryMovementType, ADJUSTMENT, DISPATCHED, RECEIVED, RELEASED, RESERVED (+4 more)

### Community 39 - "Week 9 API Docs & Specs"
Cohesion: 0.11
Nodes (26): Cart Food Incompatibility Check, API Week 9 Specification (Recipes, Reviews & Food Incompatibilities), Food Tag & Incompatibility Rule API, Recipe Management & Branch Ingredient API, Order & Product Review API, Artificial Intelligence in Shopping Experience, Cosine Similarity & Semantic Search, Theoretical Foundations of AI in UrbanMart (+18 more)

### Community 40 - "Recipe AI Embeddings & RAG"
Cohesion: 0.12
Nodes (8): RecipeRepository, RecipeAiSuggestionService, ModelResponse, ModelSuggestion, RecipeKnowledgeService, RecipeEmbeddingCandidate, RecipeAiSuggestionServiceTest, RecipeKnowledgeServiceTest

### Community 41 - "Database ERD Schema"
Cohesion: 0.11
Nodes (29): addresses, branch_inventory, branch_inventory_lots, branches, brands, cart_items, carts, categories (+21 more)

### Community 42 - "Admin Dashboard & Analytics"
Cohesion: 0.12
Nodes (9): AdminInventoryController, AdminRefundController, AdminVoucherController, RecipeController, ReviewController, AdminReviewResponse, OrderRefundResponse, PageResponse (+1 more)

### Community 44 - "Lombok & Entity Annotations"
Cohesion: 0.16
Nodes (5): CreateBranchAccountRequest, CreatePaymentRequest, UpdateBranchAccountRequest, VnpayIpnRequest, BranchAccountResponse

### Community 45 - "java Group"
Cohesion: 0.16
Nodes (7): BranchInventoryByCategoryResponse, CategoryInventory, ProductInventory, SubGroup, SubCategory, BranchInventoryService, InventoryCategoryTotals

### Community 47 - "Order Return Requests"
Cohesion: 0.26
Nodes (6): CreateOrderReturnItemRequest, CreateOrderReturnRequest, ReceiveOrderReturnItemRequest, ReceiveOrderReturnRequest, RefundResult, OrderReturnServiceTest

### Community 48 - "sql Group"
Cohesion: 0.14
Nodes (22): idx_orders_delivery_confirmation_deadline, promotion_applicable_categories, promotion_special_days, idx_order_items_order, idx_order_promotions_customer_promotion, idx_orders_branch_status_created, idx_orders_branch_updated, idx_orders_customer_created (+14 more)

### Community 49 - "yml Group"
Cohesion: 0.08
Nodes (24): container_name, depends_on, image, ports, restart, POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER (+16 more)

### Community 50 - "CreateOrderRequest Group"
Cohesion: 0.22
Nodes (3): CreateOrderRequest, OrderService, CartPricing

### Community 53 - "FoodIncompatibilityController Group"
Cohesion: 0.13
Nodes (6): AdminRecipeAiController, ReindexResult, FoodIncompatibilityController, FoodTagCreateRequest, ProductFoodTagsRequest, FoodIncompatibilityResponse

### Community 56 - "Confidence Group"
Cohesion: 0.17
Nodes (9): Confidence, LOW, MEDIUM, Suggestion, AiResponseException, BranchRestockSuggestionService, AiResponse, AiSuggestion (+1 more)

### Community 57 - "Transactional Group"
Cohesion: 0.21
Nodes (3): ConflictException, InventoryLotService, InventoryService

### Community 58 - "AuthController Group"
Cohesion: 0.16
Nodes (5): AuthController, ForgotPasswordRequest, GoogleLoginRequest, ResendOtpRequest, ResetPasswordRequest

### Community 60 - "Admin Inventory Management"
Cohesion: 0.18
Nodes (8): ProductListSort, DISCOUNT_DESC, NAME_ASC, NAME_DESC, NEWEST, PRICE_ASC, PRICE_DESC, ProductService

### Community 61 - "Category Management"
Cohesion: 0.18
Nodes (4): CategoryCreateRequest, Category, CategoryRepository, CategoryService

### Community 62 - "Admin Product Management"
Cohesion: 0.17
Nodes (3): ProductWriteRequest, ResourceNotFoundException, CartVoucherContext

### Community 63 - "ReviewSearchRepository Group"
Cohesion: 0.22
Nodes (7): ReviewType, ALL, ORDER, PRODUCT, ReviewSearchRepository, Filter, Row

### Community 64 - "Recipe Management & Categories"
Cohesion: 0.14
Nodes (11): RecipeSummaryResponse, RecipeCategory, DESSERT, HOTPOT, MEAT, OTHER, SEAFOOD, SOUP (+3 more)

### Community 65 - "VoucherIneligibilityReason Group"
Cohesion: 0.11
Nodes (17): VoucherIneligibilityReason, BRANCH_MISMATCH, EMPTY_CART, EXPIRED, FIRST_ORDER_ONLY, GLOBAL_USAGE_LIMIT_REACHED, MIN_ORDER_VALUE, NO_APPLICABLE_PRODUCTS (+9 more)

### Community 66 - "OrderActor Group"
Cohesion: 0.16
Nodes (3): CustomerCancellationSummary, AdminOrderCancellationServiceTest, OrderRepository.CustomerCancellationSummary

### Community 68 - "VoucherWriteRequest Group"
Cohesion: 0.26
Nodes (5): VoucherWriteRequest, Conditions, VoucherResponse, Conditions, VoucherService

### Community 70 - "PromotionRepository Group"
Cohesion: 0.23
Nodes (4): PromotionRepository, PromotionService, PromotionDiscount, PromotionServiceTest

### Community 74 - "BranchInventoryLot Group"
Cohesion: 0.22
Nodes (3): BranchInventoryLotResponse, BranchInventoryLot, BranchInventoryLotRepository

### Community 75 - "OrderActor Group"
Cohesion: 0.16
Nodes (8): CustomerCancellationMonitorResponse, OrderCancellationHistoryResponse, OrderActor, ADMIN, BRANCH, CUSTOMER, SYSTEM, AdminOrderCancellationService

### Community 76 - "java Group"
Cohesion: 0.22
Nodes (3): OrderReturnItemResponse, OrderReturnItem, OrderReturnItemRepository

### Community 78 - "bytebuffer Group"
Cohesion: 0.13
Nodes (8): CustomerOrderGroup, ALL, CANCELLED, COMPLETED, PENDING, PROCESSING, RETURNED, WAITING

### Community 80 - "sql Group"
Cohesion: 0.24
Nodes (11): idx_user_identities_user_id, user_identities, addresses, idx_addresses_user, users, branches, cart_items, carts (+3 more)

### Community 81 - "sql Group"
Cohesion: 0.23
Nodes (11): branch_inventory, brands, categories, idx_branch_inventory_branch, idx_branch_inventory_product, idx_categories_parent, idx_products_brand, idx_products_category (+3 more)

### Community 82 - "Branch Administration"
Cohesion: 0.21
Nodes (4): AdminBranchController, BranchController, BranchAdminResponse, BranchService

### Community 86 - "Realtime Notifications & WebSocket"
Cohesion: 0.24
Nodes (4): BranchNewOrderEvent, BranchOrderCreatedEvent, NotificationCreatedEvent, NotificationRealtimeListener

### Community 90 - "OrderPromotion Group"
Cohesion: 0.21
Nodes (5): OrderPromotionStatus, APPLIED, RELEASED, OrderPromotionRepository, Redemption

### Community 96 - "sql Group"
Cohesion: 0.31
Nodes (8): branch_inventory_lots, idx_branch_inventory_lots_inventory_expiry, idx_branch_inventory_lots_stock_request_item, idx_stock_request_items_request, idx_stock_requests_branch_created, idx_stock_requests_status_created, stock_request_items, stock_requests

### Community 101 - "Lombok & Entity Annotations"
Cohesion: 0.20
Nodes (9): Ingredient, Ingredient, RecipeAiSuggestionsResponse, Ingredient, Suggestion, IngredientGroup, MAIN, SIDE (+1 more)

### Community 106 - "java Group"
Cohesion: 0.22
Nodes (8): StockRequestStatus, APPROVED, CANCELLED, CLOSED, COMPLETED, PARTIALLY_RECEIVED, PENDING, REJECTED

### Community 107 - "sql Group"
Cohesion: 0.39
Nodes (6): idx_order_return_items_order_item, idx_order_return_requests_customer_order, idx_order_return_requests_status_created, order_return_items, order_return_requests, uq_order_return_requests_refund_request_id

### Community 111 - "sql Group"
Cohesion: 0.43
Nodes (5): idx_recipe_ingredients_product, idx_recipes_active_category, recipe_ingredients, recipes, recipe_embeddings

### Community 112 - "Admin Dashboard & Analytics"
Cohesion: 0.33
Nodes (3): VoucherController, VoucherApplyRequest, VoucherApplyResponse

### Community 113 - "sql Group"
Cohesion: 0.53
Nodes (5): idx_order_reviews_branch_created, idx_product_reviews_branch_created, idx_product_reviews_product_created, order_reviews, product_reviews

### Community 114 - "sql Group"
Cohesion: 0.60
Nodes (5): food_incompatibilities, food_tags, idx_food_incompatibilities_tag_b, idx_product_food_tags_tag, product_food_tags

### Community 116 - "sql Group"
Cohesion: 0.60
Nodes (4): idx_inventory_movements_branch_product_created, idx_inventory_movements_order, inventory_movements, idx_inventory_movements_stock_request_item

### Community 121 - "sql Group"
Cohesion: 0.83
Nodes (3): idx_notifications_unread, idx_notifications_user_created, notifications

### Community 122 - "Chat Assistant & Modes"
Cohesion: 0.50
Nodes (3): ChatMode, AI, STAFF

## Knowledge Gaps
- **125 isolated node(s):** `ACTIVE`, `CLOSED_TEMP`, `ACTIVE`, `DISCONTINUED`, `FIXED` (+120 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 584 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **64 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `BadRequestException` connect `Spring Web & Auth Annotations` to `Customer & Address Controllers`, `PDF & Excel Export Utilities`, `Unit Test Assertions`, `Food Incompatibility & Reviews`, `java Group`, `Shopping Cart Operations`, `Google Identity & User Tests`, `Lombok & Entity Annotations`, `JPA Criteria & EntityManager`, `authentication Group`, `Unit Test Assertions`, `Admin Dashboard & Analytics`, `Chat Assistant & Modes`, `UpdateProfileRequest Group`, `JPA Criteria & EntityManager`, `Order Returns & Admin Review`, `Java Collections & Exceptions`, `Security Hashing & Redis`, `VNPay Payment & Config`, `Admin Inventory Management`, `Inventory Expiry Lots & Stock Approval`, `Branch Revenue & Analytics`, `Recipe Ingredients & Similar Products`, `Branch Stock Requests`, `Branch Administration`, `Recipe Group`, `Admin User Management`, `Lombok & Entity Annotations`, `InventoryMovement Group`, `Admin Dashboard & Analytics`, `Lombok & Entity Annotations`, `java Group`, `OrderServiceTest Group`, `Order Return Requests`, `CreateOrderRequest Group`, `GrantedAuthority Group`, `normalizer Group`, `FoodIncompatibilityController Group`, `Promotion Group`, `Transactional Group`, `AuthController Group`, `Category Management`, `Admin Product Management`, `VoucherWriteRequest Group`, `PromotionRepository Group`, `Product Catalog & Daily Fresh`, `bytebuffer Group`, `Branch Administration`, `Admin User Creation & Google Auth`, `OrderPromotion Group`, `GoogleIdTokenVerifier Group`, `java Group`, `Branch Administration`, `Admin Dashboard & Analytics`, `Admin Dashboard & Analytics`?**
  _High betweenness centrality (0.064) - this node is a cross-community bridge._
- **What connects `ACTIVE`, `CLOSED_TEMP`, `ACTIVE` to the rest of the system?**
  _125 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Customer & Address Controllers` be split into smaller, more focused modules?**
  _Cohesion score 0.07150858849887975 - nodes in this community are weakly interconnected._
- **Why does `User` connect `Admin User Management` to `Customer & Address Controllers`, `Unit Test Assertions`, `AddressResponse Group`, `Branch Inventory Repository`, `Shopping Cart Operations`, `Google Identity & User Tests`, `Lombok & Entity Annotations`, `Order Summary & DTOs`, `authentication Group`, `Unit Test Assertions`, `UpdateProfileRequest Group`, `Order Returns & Admin Review`, `Realtime Notifications & WebSocket`, `Java Collections & Exceptions`, `Security Hashing & Redis`, `Inventory Expiry Lots & Stock Approval`, `Branch Stock Requests`, `Customer Wishlist`, `Branch Administration`, `Lombok & Entity Annotations`, `InventoryMovement Group`, `Lombok & Entity Annotations`, `Order Return Requests`, `GrantedAuthority Group`, `AuthController Group`, `OrderActor Group`, `PromotionRepository Group`, `UserDetails Group`, `Embeddable Group`, `OrderPromotion Group`, `OrderPromotion Group`, `OrderReviewRequest Group`, `OrderReviewRequest Group`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Should `Spring Web & Auth Annotations` be split into smaller, more focused modules?**
  _Cohesion score 0.0986267166042447 - nodes in this community are weakly interconnected._
- **Why does `Order` connect `Order Summary & DTOs` to `Unit Test Assertions`, `AddressResponse Group`, `Branch Inventory Repository`, `java Group`, `Lombok & Entity Annotations`, `JPA Mapping Annotations`, `Unit Test Assertions`, `Order Returns & Admin Review`, `Realtime Notifications & WebSocket`, `Admin Inventory Management`, `VNPay Payment & Config`, `Branch Administration`, `Order Detail & Pricing`, `Admin User Management`, `Lombok & Entity Annotations`, `InventoryMovement Group`, `Admin Dashboard & Analytics`, `Lombok & Entity Annotations`, `OrderServiceTest Group`, `Order Return Requests`, `Transactional Group`, `OrderActor Group`, `Order Detail & Pricing`, `PromotionRepository Group`, `OrderActor Group`, `OrderItemResponse Group`, `OrderPromotion Group`, `java Group`, `OrderPromotion Group`, `OrderReviewRequest Group`, `OrderReviewRequest Group`?**
  _High betweenness centrality (0.039) - this node is a cross-community bridge._
- **Should `PDF & Excel Export Utilities` be split into smaller, more focused modules?**
  _Cohesion score 0.05189873417721519 - nodes in this community are weakly interconnected._