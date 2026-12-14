# Graph Report - UrbanMart  (2026-12-13)

## Corpus Check
- 56 files · ~110,603 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 3546 nodes · 13674 edges · 143 communities (90 shown, 53 thin omitted)
- Extraction: 86% EXTRACTED · 14% INFERRED · 0% AMBIGUOUS · INFERRED: 1883 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- AddressController (100)
- VoucherWriteRequest (82)
- VnpayProperties (77)
- bytearrayoutputstream (76)
- ProductReviewRequest (68)
- anycollection (67)
- FoodIncompatibilityWriteRequest (67)
- NotificationPageResponse (64)
- authenticationprincipal (62)
- OrderReturnItemResponse (60)
- function (59)
- ProductController (57)
- com.haui.UrbanMart.dto.response.... (56)
- accessdeniedexception (55)
- AdminInventoryController (55)
- Order (55)
- AddCartItemRequest (54)
- OrderDetailResponse (52)
- BranchInventoryResponse (52)
- authentication (50)
- com.haui.UrbanMart.dto.request.C... (49)
- com.haui.UrbanMart.dto.response.... (47)
- collection (46)
- V29__chat_history (43)
- PostMapping (43)
- AddressResponse (42)
- duration (40)
- StockRequestResponse (36)
- dataintegrityviolationexception (34)
- ChatSessionSummaryResponse (34)
- HourlyRevenue (34)
- restclientexception (33)
- Override (33)
- predicate (32)
- BranchInventoryLotRequest (32)
- BranchWriteRequest (32)
- anystring (31)
- Cart Food Incompatibility Check (31)
- eventtype (31)
- offsetdatetime (31)
- page (31)
- annotation (30)
- addresses (29)
- AdminBranchInventoryController (29)
- LoginRequest (29)
- com.haui.UrbanMart.service.Order... (28)
- com.haui.UrbanMart.dto.response.... (27)
- com.haui.UrbanMart.dto.request.R... (26)
- instant (26)
- CreateOrderRequest (26)
- com.google.genai.Client (25)
- V13__order_handover_confirmation (25)
- docker-compose.yml (25)
- ProductStatus (25)
- CreateOrderReturnItemRequest (25)
- BranchNearbyResponse (25)
- Suggestion (25)
- anylist (24)
- com.haui.UrbanMart.dto.response.... (24)
- ioexception (24)
- OrderItemResponse (24)
- AiResponseException (23)
- AuthController (22)
- Recipe (22)
- ChatIntentContext (22)
- autowired (21)
- AdminDashboardController (21)
- Entity (21)
- chatresponsemetadata (20)
- PostMapping (20)
- abstracthttpconfigurer (19)
- com.google.api.client.googleapis... (19)
- pageable (19)
- Ingredient (19)
- GoogleProfileCompletionRequest (18)
- Address (18)
- CreateStockRequestRequest (17)
- CustomerCancellationSummary (17)
- arrays (16)
- badpaddingexception (16)
- com.haui.UrbanMart.repository.Re... (16)
- InventoryMovement (16)
- Ingredient (15)
- GoogleLoginResponse (15)
- ReviewSearchRepository (15)
- V28__google_account_identities (14)
- V3__branches_catalog_inventory (14)
- propagation (14)
- WishlistProductResponse (14)
- ChatPriceParser (14)
- badcredentialsexception (13)
- ComparisonTable (13)
- serializable (13)
- AddressRepository (13)
- Suggestion (13)
- AddressResponse (12)
- WebSocketConfig (11)
- AddressCreationRequest (11)
- AddressUpdateRequest (11)
- V12__branch_inventory_expiry_lots (10)
- TooManyRequestsException (10)
- CompleteRefundRequest (10)
- ChatHistoryPort (10)
- ShippingFeeCalculator (10)
- simplemailmessage (9)
- AdminBranchController (9)
- CustomerOrderGroup (9)
- V26__order_returns (8)
- RecipeAiController (8)
- RecipeIndexRequestedEvent (8)
- TopSellingProduct (8)
- branches (7)
- V16__recipes (7)
- BranchInventorySummaryProjection (7)
- V17__reviews (6)
- V18__food_incompatibilities (6)
- springapplication (6)
- GeminiChatService (6)
- V10__inventory_reservations_and_... (5)
- V15__notifications (4)
- SPEC: chat-catalog-commerce (Gro... (4)
- OrderQuoteRequest (4)
- FeatureNotImplementedException (3)
- com.haui:UrbanMart

## God Nodes (most connected - your core abstractions)
1. `ApiResponse` - 224 edges
2. `BadRequestException` - 160 edges
3. `Order` - 113 edges
4. `CustomUserDetails` - 110 edges
5. `ResourceNotFoundException` - 108 edges
6. `User` - 92 edges
7. `OrderRepository` - 89 edges
8. `Branch` - 85 edges
9. `Product` - 81 edges
10. `ConflictException` - 70 edges

## Surprising Connections (you probably didn't know these)
- `AI Shopping Consultation Chat` --conceptually_related_to--> `Large Language Models (Gemini via Spring AI)`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Recipe Recommendation (RAG + pgvector)` --implements--> `Retrieval-Augmented Generation (RAG) Recipe Pipeline`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Demand Forecasting & Restock Suggestions` --implements--> `Candidate Grounding & AI Usage Guardrails`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `AI Shopping Consultation Chat` --implements--> `Candidate Grounding & AI Usage Guardrails`  [INFERRED]
  README.md → docs/Co-so-ly-thuyet-AI.md
- `ChatMessageResponse` --shares_data_with--> `SuggestedProduct`  [EXTRACTED]
  spec/SPEC-chat-core.md → docs/FE-AI-Chat-Integration-Guide.md

## Import Cycles
- None detected.

## Communities (143 total, 53 thin omitted)

### Community 0 - "AddressController (100)"
Cohesion: 0.07
Nodes (9): AddressController, AdminOrderReturnController, AdminProductController, BranchInventoryController, BranchOrderController, NotificationController, OrderController, ApiResponse (+1 more)

### Community 1 - "VoucherWriteRequest (82)"
Cohesion: 0.06
Nodes (27): VoucherWriteRequest, Conditions, VoucherIneligibilityReason, BRANCH_MISMATCH, EMPTY_CART, EXPIRED, FIRST_ORDER_ONLY, GLOBAL_USAGE_LIMIT_REACHED (+19 more)

### Community 2 - "VnpayProperties (77)"
Cohesion: 0.07
Nodes (8): VnpayProperties, VnpayController, Payment, PaymentRepository, VnpayService, PaymentInit, PaymentReturn, VnpayServiceTest

### Community 3 - "bytearrayoutputstream (76)"
Cohesion: 0.05
Nodes (28): CategoryRevenue, AdminDashboardRevenueChartResponse, SeriesPoint, Summary, AdminDashboardStatsResponse, BranchRevenue, BranchReviewPageResponse, Item (+20 more)

### Community 4 - "ProductReviewRequest (68)"
Cohesion: 0.04
Nodes (12): ProductReviewRequest, ReviewType, ALL, ORDER, PRODUCT, OrderPromotion, OrderReview, ProductReview (+4 more)

### Community 5 - "anycollection (67)"
Cohesion: 0.08
Nodes (12): CompleteOrderReturnRefundRequest, PaymentStatus, FAILED, PAID, REFUND_PENDING, REFUNDED, UNPAID, OrderRepository (+4 more)

### Community 6 - "FoodIncompatibilityWriteRequest (67)"
Cohesion: 0.07
Nodes (20): FoodIncompatibilityWriteRequest, IncompatibilityCheckRequest, FoodIncompatibilityResponse, FoodTagResponse, IncompatibilityCheckResponse, ConflictingProduct, Warning, ProductFoodTagsResponse (+12 more)

### Community 8 - "NotificationPageResponse (64)"
Cohesion: 0.07
Nodes (13): NotificationPageResponse, NotificationResponse, UnreadCountResponse, Notification, NotificationType, ENGAGEMENT, ORDER, PROMOTION (+5 more)

### Community 9 - "authenticationprincipal (62)"
Cohesion: 0.15
Nodes (18): AdminOrderCancellationController, AdminRefundController, BranchController, BranchDashboardController, BrandController, OrderReturnController, TestAiController, UserController (+10 more)

### Community 10 - "OrderReturnItemResponse (60)"
Cohesion: 0.09
Nodes (12): OrderReturnItemResponse, OrderReturnResponse, OrderReturn, OrderReturnItem, OrderReturnStatus, APPROVED, REFUND_PENDING, REFUNDED (+4 more)

### Community 11 - "function (59)"
Cohesion: 0.07
Nodes (10): ProductWriteRequest, ProductAdminResponse, Product, ResourceNotFoundException, BrandRepository, CategoryRepository, ProductDiscountRepository, ProductRepository (+2 more)

### Community 12 - "ProductController (57)"
Cohesion: 0.07
Nodes (12): ProductController, BestSellingProductResponse, ProductResponse, ProductSuggestionResponse, BestSellingProduct, ProductListSort, DISCOUNT_DESC, NAME_ASC (+4 more)

### Community 13 - "com.haui.UrbanMart.dto.response.... (56)"
Cohesion: 0.08
Nodes (5): BranchInventoryProductResponse, CustomerCancellationMonitorResponse, OrderCancellationHistoryResponse, InventoryMovementRepository, AdminOrderCancellationService

### Community 14 - "accessdeniedexception (55)"
Cohesion: 0.08
Nodes (16): ChatMode, AI, STAFF, ChatResponseType, BRANCH_POLICY, ORDER_STATUS, PRODUCT_COMPARISON, PRODUCT_LIST (+8 more)

### Community 15 - "AdminInventoryController (55)"
Cohesion: 0.07
Nodes (21): AdminInventoryController, AdminVoucherController, HealthController, RecipeController, VoucherController, RecipeWriteRequest, InventoryDecreaseResponse, OrderRefundResponse (+13 more)

### Community 16 - "Order (55)"
Cohesion: 0.06
Nodes (6): Order, OrderActor, ADMIN, BRANCH, CUSTOMER, SYSTEM

### Community 17 - "AddCartItemRequest (54)"
Cohesion: 0.08
Nodes (9): AddCartItemRequest, CartResponse, Cart, CartItem, CartItemRepository, CartRepository, CartService, CartPricing (+1 more)

### Community 19 - "BranchInventoryResponse (52)"
Cohesion: 0.10
Nodes (6): BranchInventoryResponse, BranchInventory, BranchInventoryLot, BranchInventoryLotRepository, InventoryLotService, InventoryService

### Community 20 - "authentication (50)"
Cohesion: 0.06
Nodes (3): JwtAuthenticationFilter, JwtUtil, NotificationWebSocketInterceptor

### Community 21 - "com.haui.UrbanMart.dto.request.C... (49)"
Cohesion: 0.11
Nodes (5): ChatAssistantService, ModelResponse, ModelSearchTerms, ProductCandidate, ChatAssistantServiceTest

### Community 23 - "com.haui.UrbanMart.dto.response.... (47)"
Cohesion: 0.10
Nodes (12): AdminRecipeAiController, ReindexResult, AdminStockRequestController, AdminUserController, ChatController, FoodIncompatibilityController, ReviewController, FoodTagCreateRequest (+4 more)

### Community 24 - "collection (46)"
Cohesion: 0.14
Nodes (8): BranchRepository, ChatMessageRepository, ChatSessionRepository, FoodTagRepository, OrderItemRepository, OrderPromotionRepository, OrderReturnItemRepository, OrderReviewRepository

### Community 26 - "V29__chat_history (43)"
Cohesion: 0.05
Nodes (43): V29__chat_history.sql, chat-catalog-commerce, chat-core, chat-history, chat-recipes-orders-policy, Capability Map: AI Chat Multi-Intent & Rich UI Cards, ShippingFeeCalculator, BranchRestockSuggestionService (+35 more)

### Community 27 - "PostMapping (43)"
Cohesion: 0.10
Nodes (4): ProductDiscountRequest, ProductDiscountResponse, ProductDiscount, ProductDiscountService

### Community 28 - "AddressResponse (42)"
Cohesion: 0.07
Nodes (4): BrandResponse, CartItemResponse, PaymentInitResponse, ProductPrice

### Community 29 - "duration (40)"
Cohesion: 0.11
Nodes (5): UserCreationRequest, VerifyOtpRequest, AuthService, OtpService, PendingRegistrationStore

### Community 30 - "StockRequestResponse (36)"
Cohesion: 0.15
Nodes (6): StockRequestResponse, Item, StockRequest, StockRequestItemRepository, StockRequestRepository, StockRequestService

### Community 31 - "dataintegrityviolationexception (34)"
Cohesion: 0.14
Nodes (6): UserIdentity, UserIdentityRepository, GoogleIdentityProfile, GoogleIdentityTokenVerifier, GoogleAuthService, GoogleAuthServiceTest

### Community 32 - "ChatSessionSummaryResponse (34)"
Cohesion: 0.12
Nodes (5): ChatSessionSummaryResponse, ChatMessage, ChatSession, ChatHistoryService, ChatHistoryServiceTest

### Community 33 - "HourlyRevenue (34)"
Cohesion: 0.14
Nodes (5): HourlyRevenue, DailyOrderStatistics, BranchDashboardService, DateRange, BranchDashboardServiceTest

### Community 34 - "restclientexception (33)"
Cohesion: 0.09
Nodes (22): OrderSummaryResponse, DeliveryType, DELIVERY, PICKUP, OrderStatus, CANCELLED, COMPLETED, DELIVERED_PENDING_CONFIRMATION (+14 more)

### Community 35 - "Override (33)"
Cohesion: 0.09
Nodes (13): ChatIntent, BRANCH_POLICY, GENERAL, HEALTH_ALLERGY, ORDER_LOOKUP, PRODUCT_COMPARISON, PRODUCT_DETAIL, PRODUCT_SEARCH (+5 more)

### Community 36 - "predicate (32)"
Cohesion: 0.16
Nodes (12): AdminUserCreateRequest, AdminUserUpdateRequest, AdminUserResponse, UserRole, ADMIN, BRANCH, CUSTOMER, UserStatus (+4 more)

### Community 37 - "BranchInventoryLotRequest (32)"
Cohesion: 0.26
Nodes (5): BranchInventoryLotRequest, StockRequestApprovalItemRequest, StockRequestApprovalRequest, StockRequestItem, StockRequestServiceTest

### Community 38 - "BranchWriteRequest (32)"
Cohesion: 0.15
Nodes (4): BranchWriteRequest, Branch, BranchAdminService, BranchAdminServiceTest

### Community 39 - "anystring (31)"
Cohesion: 0.09
Nodes (9): BranchHourlyRevenueResponse, HourlyRevenuePoint, BranchOrdersTodayResponse, BranchRestockSuggestionResponse, Confidence, LOW, MEDIUM, Suggestion (+1 more)

### Community 40 - "Cart Food Incompatibility Check (31)"
Cohesion: 0.11
Nodes (26): Cart Food Incompatibility Check, API Week 9 Specification (Recipes, Reviews & Food Incompatibilities), Food Tag & Incompatibility Rule API, Recipe Management & Branch Ingredient API, Order & Product Review API, Artificial Intelligence in Shopping Experience, Cosine Similarity & Semantic Search, Theoretical Foundations of AI in UrbanMart (+18 more)

### Community 41 - "eventtype (31)"
Cohesion: 0.13
Nodes (6): CreateBranchAccountRequest, CreatePaymentRequest, UpdateBranchAccountRequest, UpdateCartItemRequest, VnpayIpnRequest, BranchAccountResponse

### Community 43 - "page (31)"
Cohesion: 0.12
Nodes (15): BranchInventoryByCategoryResponse, CategoryInventory, ProductInventory, SubGroup, BranchStatus, ACTIVE, CLOSED_TEMP, Category (+7 more)

### Community 44 - "annotation (30)"
Cohesion: 0.08
Nodes (6): AdminCategoryController, CartController, CategoryController, ProductDiscountController, WishlistController, CategoryService

### Community 45 - "addresses (29)"
Cohesion: 0.11
Nodes (29): addresses, branch_inventory, branch_inventory_lots, branches, brands, cart_items, carts, categories (+21 more)

### Community 46 - "AdminBranchInventoryController (29)"
Cohesion: 0.15
Nodes (9): AdminBranchInventoryController, BranchInventoryReportController, UpdateBranchInventoryLotExpiryRequest, BranchInventoryCategoryReportResponse, SubCategory, BranchInventoryReportResponse, BranchInventorySummaryResponse, BranchInventoryService (+1 more)

### Community 47 - "LoginRequest (29)"
Cohesion: 0.16
Nodes (3): LoginRequest, LoginResponse, User

### Community 48 - "com.haui.UrbanMart.service.Order... (28)"
Cohesion: 0.15
Nodes (10): ComparisonTable, SuggestedOrder, SuggestedProduct, SuggestedRecipe, SuggestedRecipeIngredient, SuggestedVoucher, Payload, ChatTurnResult (+2 more)

### Community 49 - "com.haui.UrbanMart.dto.response.... (27)"
Cohesion: 0.21
Nodes (4): CatalogCommerceChatHandler, ModelComparison, ModelReply, ScoredProduct

### Community 51 - "instant (26)"
Cohesion: 0.10
Nodes (3): Brand, StockForecastRepository, StockForecastRow

### Community 53 - "com.google.genai.Client (25)"
Cohesion: 0.14
Nodes (3): GeminiConfig, OpenApiConfig, GeminiConfigTest

### Community 54 - "V13__order_handover_confirmation (25)"
Cohesion: 0.14
Nodes (22): idx_orders_delivery_confirmation_deadline, promotion_applicable_categories, promotion_special_days, idx_order_items_order, idx_order_promotions_customer_promotion, idx_orders_branch_status_created, idx_orders_branch_updated, idx_orders_customer_created (+14 more)

### Community 55 - "docker-compose.yml (25)"
Cohesion: 0.08
Nodes (24): container_name, depends_on, image, ports, restart, POSTGRES_DB, POSTGRES_PASSWORD, POSTGRES_USER (+16 more)

### Community 56 - "ProductStatus (25)"
Cohesion: 0.16
Nodes (5): ProductStatus, ACTIVE, DISCONTINUED, BranchInventorySearchRepository, BranchInventorySearchRepositoryImpl

### Community 57 - "CreateOrderReturnItemRequest (25)"
Cohesion: 0.28
Nodes (6): CreateOrderReturnItemRequest, CreateOrderReturnRequest, ReceiveOrderReturnItemRequest, ReceiveOrderReturnRequest, RefundResult, OrderReturnServiceTest

### Community 58 - "BranchNearbyResponse (25)"
Cohesion: 0.12
Nodes (3): BranchNearbyResponse, BranchNearbyProjection, BranchService

### Community 59 - "Suggestion (25)"
Cohesion: 0.21
Nodes (3): RecipeHealthChatHandler, DietaryProfile, RecipeHealthChatHandlerTest

### Community 60 - "anylist (24)"
Cohesion: 0.12
Nodes (9): OrderPromotionStatus, APPLIED, RELEASED, PromotionType, FIXED, PERCENT, PromotionRepository, PromotionUserUsageRepository (+1 more)

### Community 61 - "com.haui.UrbanMart.dto.response.... (24)"
Cohesion: 0.18
Nodes (4): BranchRestockSuggestionService, AiResponse, AiSuggestion, BranchRestockSuggestionServiceTest

### Community 62 - "ioexception (24)"
Cohesion: 0.13
Nodes (3): VnpayConfig, CustomAccessDeniedHandler, CustomAuthenticationEntryPoint

### Community 65 - "AuthController (22)"
Cohesion: 0.16
Nodes (5): AuthController, ForgotPasswordRequest, GoogleLoginRequest, ResendOtpRequest, ResetPasswordRequest

### Community 66 - "Recipe (22)"
Cohesion: 0.11
Nodes (3): Recipe, RecipeRepository, IngredientCount

### Community 67 - "ChatIntentContext (22)"
Cohesion: 0.23
Nodes (4): ChatIntentContext, OrderPolicyChatHandler, CatalogCommerceChatHandlerTest, OrderPolicyChatHandlerTest

### Community 68 - "autowired (21)"
Cohesion: 0.13
Nodes (3): UpdateProfileRequest, UserProfileResponse, UserService

### Community 69 - "AdminDashboardController (21)"
Cohesion: 0.15
Nodes (5): AdminDashboardController, AdminDashboardCategoryRevenueResponse, AdminDashboardTopBranchesResponse, AdminDashboardTopProductResponse, OrderCancellationMonitorResponse

### Community 70 - "Entity (21)"
Cohesion: 0.17
Nodes (4): Wishlist, ProductStockQuantity, WishlistRepository, WishlistService

### Community 72 - "PostMapping (20)"
Cohesion: 0.17
Nodes (3): CategoryCreateRequest, CategoryUpdateRequest, CategoryDto

### Community 74 - "com.google.api.client.googleapis... (19)"
Cohesion: 0.15
Nodes (3): GoogleIdTokenVerifierService, OrderCompletionScheduler, VnpayApiClient

### Community 75 - "pageable (19)"
Cohesion: 0.15
Nodes (3): UserRepository, CustomUserDetailsService, AdminUserServiceTest

### Community 76 - "Ingredient (19)"
Cohesion: 0.20
Nodes (5): RecipeAiSuggestionService, ModelResponse, ModelSuggestion, RecipeEmbeddingCandidate, RecipeAiSuggestionServiceTest

### Community 77 - "GoogleProfileCompletionRequest (18)"
Cohesion: 0.25
Nodes (3): GoogleProfileCompletionRequest, GoogleOnboardingStore, PendingGoogleRegistration

### Community 79 - "CreateStockRequestRequest (17)"
Cohesion: 0.15
Nodes (13): CreateStockRequestRequest, StockRequestClosureRequest, StockRequestItemWriteRequest, StockRequestRejectionRequest, BranchInventoryLotResponse, StockRequestStatus, APPROVED, CANCELLED (+5 more)

### Community 80 - "CustomerCancellationSummary (17)"
Cohesion: 0.16
Nodes (3): CustomerCancellationSummary, AdminOrderCancellationServiceTest, OrderRepository.CustomerCancellationSummary

### Community 85 - "Ingredient (15)"
Cohesion: 0.13
Nodes (6): Ingredient, IngredientGroup, MAIN, SIDE, SPICE, RecipeIngredient

### Community 87 - "ReviewSearchRepository (15)"
Cohesion: 0.35
Nodes (3): ReviewSearchRepository, Filter, Row

### Community 88 - "V28__google_account_identities (14)"
Cohesion: 0.24
Nodes (11): idx_user_identities_user_id, user_identities, addresses, idx_addresses_user, users, branches, cart_items, carts (+3 more)

### Community 89 - "V3__branches_catalog_inventory (14)"
Cohesion: 0.23
Nodes (11): branch_inventory, brands, categories, idx_branch_inventory_branch, idx_branch_inventory_product, idx_categories_parent, idx_products_brand, idx_products_category (+3 more)

### Community 90 - "propagation (14)"
Cohesion: 0.22
Nodes (4): BranchNewOrderEvent, BranchOrderCreatedEvent, NotificationCreatedEvent, NotificationRealtimeListener

### Community 92 - "ChatPriceParser (14)"
Cohesion: 0.27
Nodes (3): ChatPriceParser, PriceRange, ChatPriceParserTest

### Community 94 - "ComparisonTable (13)"
Cohesion: 0.15
Nodes (13): ComparisonTable, FE AI Chat Integration Guide, GET /api/chat/sessions/{sessionId}/messages, GET /api/chat/sessions, POST /api/v1/ai/recipes/suggestions, POST /api/chat/send-message, SendChatMessageRequest, SuggestedOrder (+5 more)

### Community 103 - "V12__branch_inventory_expiry_lots (10)"
Cohesion: 0.31
Nodes (8): branch_inventory_lots, idx_branch_inventory_lots_inventory_expiry, idx_branch_inventory_lots_stock_request_item, idx_stock_request_items_request, idx_stock_requests_branch_created, idx_stock_requests_status_created, stock_request_items, stock_requests

### Community 106 - "CompleteRefundRequest (10)"
Cohesion: 0.53
Nodes (3): CompleteRefundRequest, AdminRefundService, AdminRefundServiceTest

### Community 111 - "CustomerOrderGroup (9)"
Cohesion: 0.22
Nodes (8): CustomerOrderGroup, ALL, CANCELLED, COMPLETED, PENDING, PROCESSING, RETURNED, WAITING

### Community 112 - "V26__order_returns (8)"
Cohesion: 0.39
Nodes (6): idx_order_return_items_order_item, idx_order_return_requests_customer_order, idx_order_return_requests_status_created, order_return_items, order_return_requests, uq_order_return_requests_refund_request_id

### Community 113 - "RecipeAiController (8)"
Cohesion: 0.32
Nodes (6): RecipeAiController, RecipeAiSuggestionRequest, Ingredient, RecipeAiSuggestionsResponse, Ingredient, Suggestion

### Community 114 - "RecipeIndexRequestedEvent (8)"
Cohesion: 0.54
Nodes (3): RecipeIndexRequestedEvent, RecipeIndexListener, RecipeIndexListenerTest

### Community 116 - "branches (7)"
Cohesion: 0.43
Nodes (4): chat_messages, chat_sessions, idx_chat_messages_session_created, idx_chat_sessions_customer_updated

### Community 117 - "V16__recipes (7)"
Cohesion: 0.43
Nodes (5): idx_recipe_ingredients_product, idx_recipes_active_category, recipe_ingredients, recipes, recipe_embeddings

### Community 119 - "V17__reviews (6)"
Cohesion: 0.53
Nodes (5): idx_order_reviews_branch_created, idx_product_reviews_branch_created, idx_product_reviews_product_created, order_reviews, product_reviews

### Community 120 - "V18__food_incompatibilities (6)"
Cohesion: 0.60
Nodes (5): food_incompatibilities, food_tags, idx_food_incompatibilities_tag_b, idx_product_food_tags_tag, product_food_tags

### Community 123 - "V10__inventory_reservations_and_... (5)"
Cohesion: 0.60
Nodes (4): idx_inventory_movements_branch_product_created, idx_inventory_movements_order, inventory_movements, idx_inventory_movements_stock_request_item

### Community 124 - "V15__notifications (4)"
Cohesion: 0.83
Nodes (3): idx_notifications_unread, idx_notifications_user_created, notifications

### Community 125 - "SPEC: chat-catalog-commerce (Gro... (4)"
Cohesion: 0.67
Nodes (4): SPEC: chat-catalog-commerce (Groups 1, 4, 5, 6), SPEC: chat-recipes-orders-policy (Groups 2, 3, 7), Implementation Plan: chat-recipes-orders-policy, Tasks: chat-recipes-orders-policy

### Community 126 - "OrderQuoteRequest (4)"
Cohesion: 0.50
Nodes (3): OrderQuoteRequest, VoucherApplyRequest, VoucherApplyResponse

## Knowledge Gaps
- **168 isolated node(s):** `MAIN`, `SIDE`, `SPICE`, `APPROVED`, `CANCELLED` (+163 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 670 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **53 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `BadRequestException` connect `authenticationprincipal (62)` to `AddressController (100)`, `VoucherWriteRequest (82)`, `VnpayProperties (77)`, `bytearrayoutputstream (76)`, `ProductReviewRequest (68)`, `anycollection (67)`, `FoodIncompatibilityWriteRequest (67)`, `OrderReturnItemResponse (60)`, `function (59)`, `ProductController (57)`, `com.haui.UrbanMart.dto.response.... (56)`, `AdminInventoryController (55)`, `AddCartItemRequest (54)`, `OrderDetailResponse (52)`, `BranchInventoryResponse (52)`, `com.haui.UrbanMart.dto.response.... (47)`, `arraylist (44)`, `PostMapping (43)`, `duration (40)`, `StockRequestResponse (36)`, `dataintegrityviolationexception (34)`, `HourlyRevenue (34)`, `restclientexception (33)`, `predicate (32)`, `BranchInventoryLotRequest (32)`, `BranchWriteRequest (32)`, `anystring (31)`, `eventtype (31)`, `page (31)`, `LoginRequest (29)`, `CreateOrderRequest (26)`, `ProductStatus (25)`, `CreateOrderReturnItemRequest (25)`, `BranchNearbyResponse (25)`, `anylist (24)`, `AiResponseException (23)`, `AuthController (22)`, `AdminDashboardController (21)`, `PostMapping (20)`, `com.google.api.client.googleapis... (19)`, `GoogleProfileCompletionRequest (18)`, `Address (18)`, `CreateStockRequestRequest (17)`, `badcredentialsexception (13)`, `bytebuffer (10)`, `CompleteRefundRequest (10)`, `ShippingFeeCalculator (10)`, `AdminBranchController (9)`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **What connects `MAIN`, `SIDE`, `SPICE` to the rest of the system?**
  _168 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AddressController (100)` be split into smaller, more focused modules?**
  _Cohesion score 0.07353535353535354 - nodes in this community are weakly interconnected._
- **Why does `ApiResponse` connect `AddressController (100)` to `VoucherWriteRequest (82)`, `VnpayProperties (77)`, `authenticationprincipal (62)`, `ProductController (57)`, `AdminInventoryController (55)`, `com.haui.UrbanMart.dto.response.... (47)`, `PostMapping (43)`, `AddressResponse (42)`, `duration (40)`, `predicate (32)`, `annotation (30)`, `AdminBranchInventoryController (29)`, `LoginRequest (29)`, `ioexception (24)`, `AiResponseException (23)`, `AuthController (22)`, `AdminDashboardController (21)`, `PostMapping (20)`, `GoogleProfileCompletionRequest (18)`, `AdminBranchController (9)`, `RecipeAiController (8)`, `OrderQuoteRequest (4)`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Should `VoucherWriteRequest (82)` be split into smaller, more focused modules?**
  _Cohesion score 0.06172839506172839 - nodes in this community are weakly interconnected._
- **Why does `Order` connect `Order (55)` to `VoucherWriteRequest (82)`, `VnpayProperties (77)`, `ProductReviewRequest (68)`, `anycollection (67)`, `NotificationPageResponse (64)`, `OrderReturnItemResponse (60)`, `OrderDetailResponse (52)`, `BranchInventoryResponse (52)`, `cascadetype (48)`, `collection (46)`, `AddressResponse (42)`, `restclientexception (33)`, `BranchWriteRequest (32)`, `eventtype (31)`, `offsetdatetime (31)`, `LoginRequest (29)`, `CreateOrderReturnItemRequest (25)`, `anylist (24)`, `OrderItemResponse (24)`, `Address (18)`, `CustomerCancellationSummary (17)`, `InventoryMovement (16)`, `CompleteRefundRequest (10)`?**
  _High betweenness centrality (0.029) - this node is a cross-community bridge._
- **Should `VnpayProperties (77)` be split into smaller, more focused modules?**
  _Cohesion score 0.0673274094326726 - nodes in this community are weakly interconnected._