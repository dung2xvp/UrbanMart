package com.haui.UrbanMart.service;

import com.haui.UrbanMart.event.RecipeIndexRequestedEvent;
import com.haui.UrbanMart.repository.RecipeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecipeIndexListener {

    private final RecipeRepository recipeRepository;
    private final RecipeKnowledgeService recipeKnowledgeService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onRecipeIndexRequested(RecipeIndexRequestedEvent event) {
        try {
            recipeRepository.findWithIngredientsById(event.recipeId())
                    .ifPresent(recipeKnowledgeService::indexRecipe);
        } catch (RuntimeException exception) {
            log.warn(
                    "Failed to index recipe {} after commit: {}",
                    event.recipeId(),
                    exception.getClass().getSimpleName()
            );
        }
    }
}
