package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.ChatMode;
import com.haui.UrbanMart.dto.ChatResponseType;
import com.haui.UrbanMart.dto.request.ChatRequest;
import com.haui.UrbanMart.dto.response.ChatMessageResponse;
import com.haui.UrbanMart.repository.BranchInventoryRepository;
import com.haui.UrbanMart.service.chat.ChatHistoryEntry;
import com.haui.UrbanMart.service.chat.ChatHistoryPort;
import com.haui.UrbanMart.service.chat.ChatIntent;
import com.haui.UrbanMart.service.chat.ChatIntentClassifier;
import com.haui.UrbanMart.service.chat.ChatIntentHandler;
import com.haui.UrbanMart.service.chat.ChatTurnResult;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.data.domain.Page;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChatAssistantServiceTest {

    @Test
    void onlyUniqueIdsFromBackendCandidatesAreAccepted() {
        UUID candidateId = UUID.randomUUID();
        UUID unknownId = UUID.randomUUID();

        List<UUID> result = ChatAssistantService.filterModelIds(
                java.util.Arrays.asList(
                        unknownId,
                        candidateId,
                        candidateId,
                        null
                ),
                Set.of(candidateId),
                5
        );

        assertEquals(List.of(candidateId), result);
    }

    @Test
    void modelSuggestionsRespectConfiguredMaximum() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        UUID thirdId = UUID.randomUUID();

        List<UUID> result = ChatAssistantService.filterModelIds(
                List.of(firstId, secondId, thirdId),
                Set.of(firstId, secondId, thirdId),
                2
        );

        assertEquals(List.of(firstId, secondId), result);
    }

    @Test
    void modelCannotForceSuggestionsWhenNoCandidatesExist() {
        UUID unknownId = UUID.randomUUID();

        List<UUID> result = ChatAssistantService.filterModelIds(
                List.of(unknownId),
                Set.of(),
                5
        );

        assertEquals(List.of(), result);
    }

    @Test
    void replyTextIsTrimmedAndControlCharactersAreRemoved() {
        assertEquals(
                "Xin chào!",
                ChatAssistantService.sanitizeReply(" \tXin chào!\n")
        );
    }

    @Test
    void replyTextPreservesMarkdownNewlinesAndStripsOtherControlCharacters() {
        assertEquals(
                "**Gợi ý**\n- Sản phẩm A",
                ChatAssistantService.sanitizeReply("**Gợi ý**\r\n-\tSản phẩm A")
        );
    }

    @Test
    void voucherOnlyReplyUsesVoucherRecommendationType() {
        assertEquals(ChatResponseType.VOUCHER_LIST, ChatAssistantService.responseType(false, true));
    }

    @Test
    void directSearchExtractsProductKeywordsFromNaturalVietnameseRequest() {
        assertEquals(
                List.of("sua"),
                ChatAssistantService.extractDirectProductSearchTerms(
                        "Gợi ý sản phẩm sữa có trong cửa hàng"
                )
        );
    }

    @Test
    void directSearchKeepsRecipeTermsAndDropsIntentWordsAndQuantities() {
        assertEquals(
                List.of("lau", "thai"),
                ChatAssistantService.extractDirectProductSearchTerms(
                        "Gợi ý nguyên liệu lẩu Thái cho 4 người ăn"
                )
        );
    }

    @Test
    void directFallbackSelectsOnlyProductsMatchingSearchTerms() {
        UUID milkId = UUID.randomUUID();
        UUID juiceId = UUID.randomUUID();
        List<ChatAssistantService.ProductCandidate> candidates = List.of(
                candidate(milkId, "MILK-01", "Sữa tươi 1L", "sữa tươi"),
                candidate(juiceId, "JUICE-01", "Nước cam", "nước cam")
        );

        assertEquals(
                List.of(milkId),
                ChatAssistantService.selectDirectProductMatches(candidates, List.of("sua"))
        );
    }

    @Test
    void malformedAiOutputCanFallbackToVerifiedMatchingProducts() {
        UUID milkId = UUID.randomUUID();
        List<ChatAssistantService.ProductCandidate> candidates = List.of(
                candidate(milkId, "MILK-01", "Sữa tươi 1L", "sữa tươi")
        );

        ChatAssistantService.ModelResponse fallback =
                ChatAssistantService.createCatalogFallback(
                        "Gợi ý sản phẩm sữa có trong cửa hàng",
                        candidates
                );

        assertEquals(List.of(milkId), fallback.productIds());
        assertEquals(List.of(), fallback.voucherIds());
        assertEquals(true, fallback.replyText().contains("AI tạm thời"));
    }

    @Test
    void malformedAiOutputHasNoSuccessFallbackWithoutMatchingCatalogData() {
        assertEquals(
                null,
                ChatAssistantService.createCatalogFallback(
                        "Gợi ý sản phẩm sữa",
                        List.of()
                )
        );
    }

    @Test
    void directSearchCanMatchBrandOrDescriptionWhenNameOmitsKeyword() {
        UUID productId = UUID.randomUUID();

        assertEquals(
                List.of(productId),
                ChatAssistantService.selectDirectProductMatches(
                        List.of(candidate(
                                productId,
                                "SKU-01",
                                "Dinh dưỡng tiệt trùng",
                                "dinh dưỡng tiệt trùng vinamilk sữa"
                        )),
                        List.of("sua")
                )
        );
    }

    @Test
    void directSearchIsAccentInsensitiveForVietnameseCatalogText() {
        assertEquals(
                List.of("sua", "dau"),
                ChatAssistantService.extractDirectProductSearchTerms(
                        "Gợi ý sản phẩm sữa đậu"
                )
        );
        UUID productId = UUID.randomUUID();
        assertEquals(
                List.of(productId),
                ChatAssistantService.selectDirectProductMatches(
                        List.of(candidate(
                                productId,
                                "SKU-01",
                                "Sua tuoi",
                                "sua tuoi"
                        )),
                        List.of("sua")
                )
        );
    }

    @Test
    void wholeWordMatchingRejectsSubstringCollisionsLikeBotAndCombo() {
        UUID beefId = UUID.randomUUID();
        UUID flourId = UUID.randomUUID();
        UUID comboId = UUID.randomUUID();
        List<ChatAssistantService.ProductCandidate> candidates = List.of(
                candidate(flourId, "SKU-1", "Bột mì đa dụng", "bột mì đa dụng"),
                candidate(comboId, "SKU-2", "Combo ăn vặt", "combo ăn vặt"),
                candidate(beefId, "SKU-3", "Thịt bò Úc", "thịt bò úc")
        );

        assertEquals(
                List.of(beefId),
                ChatAssistantService.selectDirectProductMatches(candidates, List.of("bo"))
        );
    }

    @Test
    void rankingPrefersMoreMatchedTermsThenNameMatchesOverDescription() {
        UUID descOnlyId = UUID.randomUUID();
        UUID oneNameTermId = UUID.randomUUID();
        UUID twoNameTermsId = UUID.randomUUID();
        List<ChatAssistantService.ProductCandidate> candidates = List.of(
                candidate(descOnlyId, "SKU-1", "Nước dùng cô đặc", "nước dùng cô đặc nấu lẩu"),
                candidate(oneNameTermId, "SKU-2", "Nồi lẩu mini", "nồi lẩu mini"),
                candidate(twoNameTermsId, "SKU-3", "Gói gia vị lẩu Thái", "gói gia vị lẩu thái")
        );

        assertEquals(
                List.of(twoNameTermsId, oneNameTermId, descOnlyId),
                ChatAssistantService.selectDirectProductMatches(candidates, List.of("lau", "thai"))
        );
    }

    @Test
    void accentedMatchPrefersBeefOverButterWhenBothExist() {
        UUID beefId = UUID.randomUUID();
        UUID butterId = UUID.randomUUID();
        List<ChatAssistantService.ProductCandidate> candidates = List.of(
                candidate(butterId, "SKU-1", "Bơ lạt Anchor", "bơ lạt anchor"),
                candidate(beefId, "SKU-2", "Thịt bò Úc", "thịt bò úc")
        );

        List<UUID> matches = ChatAssistantService.selectDirectProductMatches(
                candidates,
                ChatAssistantService.extractAccentedProductSearchTerms("Tìm bò tươi"),
                ChatAssistantService.extractDirectProductSearchTerms("Tìm bò tươi")
        );

        assertEquals(List.of(beefId), matches);
    }

    @Test
    void stopWordOnlyMessageWithoutCategoryDoesNotFetchAlphabeticalCatalog() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.entity(ChatAssistantService.ModelSearchTerms.class))
                .thenReturn(new ChatAssistantService.ModelSearchTerms(List.of()));
        when(callSpec.entity(ChatAssistantService.ModelResponse.class))
                .thenReturn(new ChatAssistantService.ModelResponse(
                        "Bạn muốn mua loại sản phẩm nào?",
                        List.of(),
                        List.of()
                ));

        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository branchInventoryRepository = mock(BranchInventoryRepository.class);
        VoucherService voucherService = mock(VoucherService.class);
        OrderService orderService = mock(OrderService.class);
        UUID customerId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        when(orderService.getCartVoucherContext(customerId, branchId))
                .thenReturn(new OrderService.CartVoucherContext(false, BigDecimal.ZERO, java.util.Map.of()));
        when(voucherService.getPublicVouchers(any(), anyBoolean(), any(), any(), any()))
                .thenReturn(Page.empty());

        ChatIntentClassifier intentClassifier = mock(ChatIntentClassifier.class);
        when(intentClassifier.classify(any(), any())).thenReturn(ChatIntent.GENERAL);

        ChatAssistantService service = new ChatAssistantService(
                builder,
                new ObjectMapper(),
                productService,
                branchInventoryRepository,
                voucherService,
                orderService,
                intentClassifier,
                List.of(),
                Optional.empty()
        );
        ChatMessageResponse response = service.send(
                customerId,
                new ChatRequest(ChatMode.AI, "sess-1", "Gợi ý sản phẩm cho tôi", branchId, null, null)
        );

        assertTrue(response.suggestedProducts().isEmpty());
        assertEquals(ChatResponseType.TEXT, response.type());
        verifyNoInteractions(productService);
        verifyNoInteractions(branchInventoryRepository);
    }

    @Test
    void generalGreetingReturnsHelpfulTextWithoutSearchingCatalog() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        ProductService productService = mock(ProductService.class);
        BranchInventoryRepository branchInventoryRepository = mock(BranchInventoryRepository.class);
        VoucherService voucherService = mock(VoucherService.class);
        OrderService orderService = mock(OrderService.class);
        ChatIntentClassifier intentClassifier = mock(ChatIntentClassifier.class);
        when(intentClassifier.classify(any(), any())).thenReturn(ChatIntent.GENERAL);

        ChatAssistantService service = new ChatAssistantService(
                builder,
                new ObjectMapper(),
                productService,
                branchInventoryRepository,
                voucherService,
                orderService,
                intentClassifier,
                List.of(),
                Optional.empty()
        );
        ChatMessageResponse response = service.send(
                UUID.randomUUID(),
                new ChatRequest(ChatMode.AI, "sess-greet", "Xin chào, bạn giúp được gì cho tôi?", UUID.randomUUID(), null, null)
        );

        assertEquals(ChatResponseType.TEXT, response.type());
        assertTrue(response.replyText().contains("UrbanMart"));
        assertTrue(response.suggestedProducts().isEmpty());
        verifyNoInteractions(productService);
        verifyNoInteractions(branchInventoryRepository);
    }

    @Test
    void delegatesToMatchingIntentHandlerAndRecordsHistory() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        ChatIntentClassifier intentClassifier = mock(ChatIntentClassifier.class);
        ChatIntentHandler policyHandler = mock(ChatIntentHandler.class);
        ChatHistoryPort historyPort = mock(ChatHistoryPort.class);

        UUID customerId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        List<ChatHistoryEntry> recent = List.of(
                new ChatHistoryEntry("USER", "Xin chào", ChatResponseType.TEXT)
        );
        when(historyPort.loadRecent(customerId, "sess-2", 6)).thenReturn(recent);
        when(intentClassifier.classify("Chi nhánh mở cửa mấy giờ?", recent))
                .thenReturn(ChatIntent.BRANCH_POLICY);
        when(policyHandler.supportedIntents()).thenReturn(Set.of(ChatIntent.BRANCH_POLICY));
        when(policyHandler.handle(any())).thenReturn(new ChatTurnResult(
                ChatResponseType.BRANCH_POLICY,
                "**Giờ mở cửa:** 07:00 - 22:00",
                List.of(),
                List.of(),
                null,
                List.of(),
                List.of(),
                List.of("Xem phí giao hàng")
        ));

        ChatAssistantService service = new ChatAssistantService(
                builder,
                new ObjectMapper(),
                mock(ProductService.class),
                mock(BranchInventoryRepository.class),
                mock(VoucherService.class),
                mock(OrderService.class),
                intentClassifier,
                List.of(policyHandler),
                Optional.of(historyPort)
        );

        ChatMessageResponse response = service.send(
                customerId,
                new ChatRequest(ChatMode.AI, "sess-2", "Chi nhánh mở cửa mấy giờ?", branchId, null, null)
        );

        assertEquals(ChatResponseType.BRANCH_POLICY, response.type());
        assertEquals("**Giờ mở cửa:** 07:00 - 22:00", response.replyText());
        assertEquals(List.of("Xem phí giao hàng"), response.quickReplies());
        verify(historyPort).recordTurn(eq(customerId), eq(branchId), eq("sess-2"), eq("Chi nhánh mở cửa mấy giờ?"), eq(response));
    }

    private ChatAssistantService.ProductCandidate candidate(
            UUID id,
            String sku,
            String name,
            String searchableText
    ) {
        return new ChatAssistantService.ProductCandidate(
                new ChatMessageResponse.SuggestedProduct(
                        id, sku, name, null, null, null, "Hộp", 5, true, null
                ),
                searchableText
        );
    }
}
