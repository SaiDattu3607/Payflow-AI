package com.payflow.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.payflow.dto.TransferRequest;
import com.payflow.entity.Category;
import com.payflow.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TransactionCategorizationServiceTest {

    private final CategoryRepository categoryRepository = org.mockito.Mockito.mock(CategoryRepository.class);
    private final TransactionCategorizationService service = new TransactionCategorizationService(categoryRepository);

    @BeforeEach
    void loadExistingCategories() {
        when(categoryRepository.findAll()).thenReturn(List.of(
                new Category("Food", ""),
                new Category("Groceries", ""),
                new Category("Transport", ""),
                new Category("Bills", ""),
                new Category("Shopping", ""),
                new Category("Entertainment", ""),
                new Category("Healthcare", ""),
                new Category("Education", ""),
                new Category("Travel", ""),
                new Category("Other", ""),
                new Category("Income", "")));
    }

    @Test
    void assignsCommonDescriptionsWithDeterministicRules() {
        Map<String, String> examples = Map.of(
                "Swiggy dinner", "Food",
                "Uber ride", "Transport",
                "Monthly electricity bill", "Bills",
                "Amazon purchase", "Shopping",
                "Movie tickets", "Entertainment",
                "Weekly groceries", "Groceries");

        examples.forEach((description, expectedCategory) -> {
            TransferCategorization result = service.categorize(request(description));
            assertThat(result.categoryName()).isEqualTo(expectedCategory);
            assertThat(result.automatic()).isTrue();
        });

    }

    @Test
    void fallsBackToOtherForAnEmptyDescription() {
        TransferCategorization result = service.categorize(request(" "));

        assertThat(result.categoryName()).isEqualTo("Other");
    }

    @Test
    void fallsBackToOtherForAnAmbiguousDescriptionWithoutSendingItToAnExternalClassifier() {
        TransferCategorization result = service.categorize(request("Unrecognized charge from kiosk 491"));

        assertThat(result.categoryName()).isEqualTo("Other");
        assertThat(result.automatic()).isTrue();
    }

    @Test
    void preservesAnExplicitExistingCategoryForWalletServiceValidation() {
        TransferCategorization result =
                service.categorize(new TransferRequest("recipient@example.com", new BigDecimal("1.00"), "Dinner", 4L));

        assertThat(result.categoryName()).isNull();
        assertThat(result.automatic()).isFalse();
        verify(categoryRepository, never()).findAll();
    }

    private TransferRequest request(String description) {
        return new TransferRequest("recipient@example.com", new BigDecimal("1.00"), description);
    }
}
