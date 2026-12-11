package com.haui.UrbanMart.service;

import com.haui.UrbanMart.entity.Recipe;
import com.haui.UrbanMart.event.RecipeIndexRequestedEvent;
import com.haui.UrbanMart.repository.RecipeRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecipeIndexListenerTest {

    @Test
    void indexesRecipeWhenFound() {
        UUID recipeId = UUID.randomUUID();
        Recipe recipe = new Recipe();
        recipe.setId(recipeId);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        when(recipeRepository.findWithIngredientsById(recipeId)).thenReturn(Optional.of(recipe));

        RecipeIndexListener listener = new RecipeIndexListener(recipeRepository, knowledgeService);
        listener.onRecipeIndexRequested(new RecipeIndexRequestedEvent(recipeId));

        verify(knowledgeService).indexRecipe(recipe);
    }

    @Test
    void swallowsEmbeddingFailureSoCommitIsNotBroken() {
        UUID recipeId = UUID.randomUUID();
        Recipe recipe = new Recipe();
        recipe.setId(recipeId);
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        when(recipeRepository.findWithIngredientsById(recipeId)).thenReturn(Optional.of(recipe));
        doThrow(new RuntimeException("Gemini timeout")).when(knowledgeService).indexRecipe(recipe);

        RecipeIndexListener listener = new RecipeIndexListener(recipeRepository, knowledgeService);

        assertDoesNotThrow(() -> listener.onRecipeIndexRequested(new RecipeIndexRequestedEvent(recipeId)));
    }

    @Test
    void skipsWhenRecipeNotFound() {
        UUID recipeId = UUID.randomUUID();
        RecipeRepository recipeRepository = mock(RecipeRepository.class);
        RecipeKnowledgeService knowledgeService = mock(RecipeKnowledgeService.class);
        when(recipeRepository.findWithIngredientsById(recipeId)).thenReturn(Optional.empty());

        RecipeIndexListener listener = new RecipeIndexListener(recipeRepository, knowledgeService);
        listener.onRecipeIndexRequested(new RecipeIndexRequestedEvent(recipeId));

        verifyNoInteractions(knowledgeService);
    }
}
