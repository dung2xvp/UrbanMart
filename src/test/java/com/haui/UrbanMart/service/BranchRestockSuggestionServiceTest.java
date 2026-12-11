package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.BranchRestockSuggestionResponse;
import com.haui.UrbanMart.dto.response.BranchRestockSuggestionResponse.Suggestion;
import com.haui.UrbanMart.entity.Branch;
import com.haui.UrbanMart.repository.BranchRepository;
import com.haui.UrbanMart.repository.StockForecastRepository;
import com.haui.UrbanMart.repository.StockForecastRepository.StockForecastRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import tools.jackson.core.JacksonException;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BranchRestockSuggestionServiceTest {

    private ChatClient chatClient;
    private BranchRepository branchRepository;
    private StockForecastRepository stockForecastRepository;
    private AiRateLimitService aiRateLimitService;
    private BranchRestockSuggestionService service;

    @BeforeEach
    void setUp() {
        ChatClient.Builder chatClientBuilder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);
        when(chatClientBuilder.build()).thenReturn(chatClient);
        branchRepository = mock(BranchRepository.class);
        stockForecastRepository = mock(StockForecastRepository.class);
        aiRateLimitService = mock(AiRateLimitService.class);
        service = new BranchRestockSuggestionService(
                chatClientBuilder,
                branchRepository,
                stockForecastRepository,
                aiRateLimitService
        );
    }

    @Test
    void branchAccountCannotRequestAnotherBranchesForecast() {
        UUID accountId = UUID.randomUUID();
        UUID ownedBranchId = UUID.randomUUID();
        UUID requestedBranchId = UUID.randomUUID();
        Branch branch = new Branch();
        branch.setId(ownedBranchId);
        when(branchRepository.findByAccount_Id(accountId)).thenReturn(Optional.of(branch));

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> service.getSuggestions(requestedBranchId, accountId)
        );
        verifyNoInteractions(stockForecastRepository);
        verifyNoInteractions(aiRateLimitService);
    }

    @Test
    void acceptsOnlyUniqueCandidateIdsAndAppendsOmittedCandidates() {
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        UUID unknownId = UUID.randomUUID();
        Suggestion first = suggestion(firstId, 5);
        Suggestion second = suggestion(secondId, 3);

        List<Suggestion> result = BranchRestockSuggestionService.applyAiRanking(
                List.of(first, second),
                Arrays.asList(
                        new BranchRestockSuggestionService.AiSuggestion(
                                unknownId, "Không thuộc đề xuất"
                        ),
                        new BranchRestockSuggestionService.AiSuggestion(
                                secondId, " Ưu tiên sản phẩm này\n"
                        ),
                        new BranchRestockSuggestionService.AiSuggestion(
                                secondId, "Lặp"
                        ),
                        null
                )
        );

        assertEquals(List.of(secondId, firstId),
                result.stream().map(Suggestion::productId).toList());
        assertEquals(1, result.get(0).aiRank());
        assertEquals("Ưu tiên sản phẩm này", result.get(0).reason());
        assertEquals(2, result.get(1).aiRank());
        assertEquals(5, result.get(1).suggestedQuantity());
    }

    @Test
    void fallsBackToBackendReasonWhenModelReasonIsBlank() {
        UUID id = UUID.randomUUID();
        Suggestion candidate = suggestion(id, 4);

        List<Suggestion> result = BranchRestockSuggestionService.applyAiRanking(
                List.of(candidate),
                List.of(new BranchRestockSuggestionService.AiSuggestion(id, " \n "))
        );

        assertEquals(1, result.size());
        assertEquals(4, result.get(0).suggestedQuantity());
        assertEquals(true, result.get(0).reason().contains("2 sản phẩm đã bán"));
    }

    @Test
    void fallsBackToDeterministicOrderWhenAiThrowsRuntimeException() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID highNeedId = UUID.randomUUID();
        UUID lowNeedId = UUID.randomUUID();
        Branch branch = new Branch();
        branch.setId(branchId);
        when(branchRepository.findByAccount_Id(accountId)).thenReturn(Optional.of(branch));
        when(stockForecastRepository.findBranchForecastData(branchId)).thenReturn(List.of(
                new StockForecastRow(lowNeedId, "Bánh", "SKU-2", "gói", 0, 0, 1, 5, 0, 0),
                new StockForecastRow(highNeedId, "Sữa", "SKU-1", "hộp", 0, 0, 2, 30, 0, 0)
        ));
        when(chatClient.prompt()).thenThrow(new RuntimeException("timeout"));

        BranchRestockSuggestionResponse response = service.getSuggestions(branchId, accountId);

        assertEquals(List.of(highNeedId, lowNeedId),
                response.suggestions().stream().map(Suggestion::productId).toList());
        assertEquals(1, response.suggestions().get(0).aiRank());
        assertEquals(9, response.suggestions().get(0).suggestedQuantity());
        assertEquals(true, response.suggestions().get(0).reason().contains("30 sản phẩm đã bán"));
        assertEquals(2, response.suggestions().get(1).aiRank());
    }

    @Test
    void fallsBackToDeterministicOrderWhenAiReturnsMalformedJson() {
        UUID accountId = UUID.randomUUID();
        UUID branchId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Branch branch = new Branch();
        branch.setId(branchId);
        when(branchRepository.findByAccount_Id(accountId)).thenReturn(Optional.of(branch));
        when(stockForecastRepository.findBranchForecastData(branchId)).thenReturn(List.of(
                new StockForecastRow(productId, "Sữa", "SKU-1", "hộp", 0, 0, 2, 30, 0, 0)
        ));
        when(chatClient.prompt()).thenThrow(mock(JacksonException.class));

        BranchRestockSuggestionResponse response = service.getSuggestions(branchId, accountId);

        assertEquals(1, response.suggestions().size());
        assertEquals(productId, response.suggestions().get(0).productId());
        assertEquals(9, response.suggestions().get(0).suggestedQuantity());
    }

    private Suggestion suggestion(UUID id, int quantity) {
        return new Suggestion(
                id,
                "Sản phẩm",
                "SKU-01",
                "hộp",
                2,
                new BigDecimal("0.07"),
                0,
                0,
                0,
                0,
                0,
                1,
                quantity,
                quantity,
                BranchRestockSuggestionResponse.Confidence.MEDIUM,
                0,
                ""
        );
    }
}
