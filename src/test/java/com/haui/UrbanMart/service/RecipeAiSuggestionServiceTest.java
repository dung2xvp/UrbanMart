package com.haui.UrbanMart.service;

import com.haui.UrbanMart.dto.response.RecipeAiSuggestionsResponse;
import com.haui.UrbanMart.entity.Recipe;
import com.haui.UrbanMart.entity.RecipeCategory;
import com.haui.UrbanMart.exception.ConflictException;
import com.haui.UrbanMart.repository.RecipeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecipeAiSuggestionServiceTest {

    @Test
    void onlyUniqueSuggestionsFromRetrievedRecipesAreAccepted() {
        UUID retrievedId = UUID.randomUUID();
        UUID unknownId = UUID.randomUUID();

        List<RecipeAiSuggestionService.ModelSuggestion> result =
                RecipeAiSuggestionService.filterModelSuggestions(
                        List.of(
                                new RecipeAiSuggestionService.ModelSuggestion(
                                        unknownId, "Không thuộc kết quả truy xuất"
                                ),
                                new RecipeAiSuggestionService.ModelSuggestion(
                                        retrievedId, "  Phù hợp với yêu cầu\n"
                                ),
                                new RecipeAiSuggestionService.ModelSuggestion(
                                        retrievedId, "Trùng công thức"
                                ),
                                new RecipeAiSuggestionService.ModelSuggestion(
                                        retrievedId, " "
                                )
                        ),
                        Set.of(retrievedId)
                );

        assertEquals(1, result.size());
        assertEquals(retrievedId, result.getFirst().recipeId());
        assertEquals("Phù hợp với yêu cầu", result.getFirst().reason());
    }

    @Test
    void suggestionsAreLimitedToThree() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        UUID fourth = UUID.randomUUID();

        List<RecipeAiSuggestionService.ModelSuggestion> result =
                RecipeAiSuggestionService.filterModelSuggestions(
                        List.of(
                                new RecipeAiSuggestionService.ModelSuggestion(first, "Một"),
                                new RecipeAiSuggestionService.ModelSuggestion(second, "Hai"),
                                new RecipeAiSuggestionService.ModelSuggestion(third, "Ba"),
                                new RecipeAiSuggestionService.ModelSuggestion(fourth, "Bốn")
                        ),
                        Set.of(first, second, third, fourth)
                );

        assertEquals(3, result.size());
    }

    @Test
    void returnsEmptyWhenNoActiveRecipesExist() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        when(recipeRepository.countByActiveTrue()).thenReturn(0L);

        RecipeAiSuggestionService service = new RecipeAiSuggestionService(
                builder, knowledgeService, recipeRepository
        );
        RecipeAiSuggestionsResponse response = service.suggest("canh chua");

        assertTrue(response.suggestions().isEmpty());
        verifyNoInteractions(knowledgeService);
    }

    @Test
    void throwsConflictWhenActiveRecipesExistButNoneAreIndexed() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        when(recipeRepository.countByActiveTrue()).thenReturn(5L);
        when(knowledgeService.countIndexedRecipes()).thenReturn(0L);

        RecipeAiSuggestionService service = new RecipeAiSuggestionService(
                builder, knowledgeService, recipeRepository
        );

        assertThrows(ConflictException.class, () -> service.suggest("canh chua"));
    }

    @Test
    void suggestsFromIndexedRecipesWhenPartiallySynced() {
        UUID recipeId = UUID.randomUUID();
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        when(callSpec.entity(RecipeAiSuggestionService.ModelResponse.class))
                .thenReturn(new RecipeAiSuggestionService.ModelResponse(
                        List.of(new RecipeAiSuggestionService.ModelSuggestion(recipeId, "Hợp vị"))
                ));

        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        when(recipeRepository.countByActiveTrue()).thenReturn(5L);
        when(knowledgeService.countIndexedRecipes()).thenReturn(3L);
        when(knowledgeService.search(anyString(), anyInt())).thenReturn(List.of(
                new RecipeKnowledgeService.RecipeEmbeddingCandidate(recipeId, "Canh chua", 0.1)
        ));
        Recipe recipe = new Recipe();
        recipe.setId(recipeId);
        recipe.setName("Canh chua");
        recipe.setCategory(RecipeCategory.SOUP);
        recipe.setActive(true);
        when(recipeRepository.findWithIngredientsById(recipeId)).thenReturn(Optional.of(recipe));

        RecipeAiSuggestionService service = new RecipeAiSuggestionService(
                builder, knowledgeService, recipeRepository
        );
        RecipeAiSuggestionsResponse response = service.suggest("canh chua");

        assertEquals(1, response.suggestions().size());
        assertEquals(recipeId, response.suggestions().getFirst().recipeId());
    }

    @Test
    void skipsIngredientWhenLinkedProductIsMissing() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        ChatClient.CallResponseSpec callSpec = mock(ChatClient.CallResponseSpec.class);
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callSpec);
        UUID recipeId = UUID.randomUUID();
        when(callSpec.entity(RecipeAiSuggestionService.ModelResponse.class))
                .thenReturn(new RecipeAiSuggestionService.ModelResponse(
                        List.of(new RecipeAiSuggestionService.ModelSuggestion(recipeId, "Phù hợp"))
                ));

        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        when(recipeRepository.countByActiveTrue()).thenReturn(1L);
        when(knowledgeService.countIndexedRecipes()).thenReturn(1L);
        when(knowledgeService.search(anyString(), anyInt())).thenReturn(List.of(
                new RecipeKnowledgeService.RecipeEmbeddingCandidate(recipeId, "Bò kho", 0.1)
        ));

        com.haui.UrbanMart.entity.Product validProduct = new com.haui.UrbanMart.entity.Product();
        validProduct.setId(UUID.randomUUID());
        validProduct.setName("Thịt bò");
        validProduct.setStatus(com.haui.UrbanMart.entity.ProductStatus.ACTIVE);

        com.haui.UrbanMart.entity.RecipeIngredient validIng = new com.haui.UrbanMart.entity.RecipeIngredient();
        validIng.setProduct(validProduct);
        validIng.setQuantity(1);

        com.haui.UrbanMart.entity.RecipeIngredient orphanedIng = new com.haui.UrbanMart.entity.RecipeIngredient();
        orphanedIng.setProduct(null);
        orphanedIng.setQuantity(1);

        Recipe recipe = new Recipe();
        recipe.setId(recipeId);
        recipe.setName("Bò kho");
        recipe.setCategory(RecipeCategory.SOUP);
        recipe.setActive(true);
        recipe.getIngredients().add(validIng);
        recipe.getIngredients().add(orphanedIng);
        when(recipeRepository.findWithIngredientsById(recipeId)).thenReturn(Optional.of(recipe));

        RecipeAiSuggestionService service = new RecipeAiSuggestionService(
                builder, knowledgeService, recipeRepository
        );
        RecipeAiSuggestionsResponse response = service.suggest("thịt bò");

        assertEquals(1, response.suggestions().size());
        assertEquals(1, response.suggestions().getFirst().ingredients().size());
    }
}
