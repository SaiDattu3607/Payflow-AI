package com.payflow.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.payflow.dto.TransferRequest;
import com.payflow.entity.Category;
import com.payflow.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class TransactionCategorizationService {

    private static final String FALLBACK_CATEGORY = "Other";
    private static final List<KeywordRule> KEYWORD_RULES = List.of(
            new KeywordRule(
                    "Food",
                    List.of("swiggy", "zomato", "food", "dinner", "lunch", "breakfast", "restaurant", "cafe", "meal")),
            new KeywordRule(
                    "Groceries",
                    List.of("grocery", "groceries", "supermarket", "vegetables", "produce")),
            new KeywordRule(
                    "Transport",
                    List.of("uber", "ola", "ride", "taxi", "cab", "metro", "bus", "train", "petrol", "fuel")),
            new KeywordRule(
                    "Bills",
                    List.of("electricity", "electric", "bill", "utility", "rent", "water", "gas", "internet", "broadband")),
            new KeywordRule(
                    "Shopping",
                    List.of("amazon", "flipkart", "purchase", "shopping", "clothing", "clothes")),
            new KeywordRule(
                    "Entertainment",
                    List.of("movie", "movies", "cinema", "ticket", "tickets", "netflix", "concert", "streaming")),
            new KeywordRule(
                    "Healthcare",
                    List.of("hospital", "doctor", "pharmacy", "medicine", "clinic")),
            new KeywordRule(
                    "Education",
                    List.of("tuition", "course", "education", "school", "university")),
            new KeywordRule(
                    "Travel",
                    List.of("flight", "hotel", "travel", "trip", "accommodation")));

    private final CategoryRepository categoryRepository;

    public TransactionCategorizationService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public TransferCategorization categorize(TransferRequest request) {
        if (request.categoryId() != null) {
            return new TransferCategorization(null, false);
        }

        Map<String, Category> categoriesByName = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(
                        category -> normalizeCategory(category.getName()),
                        Function.identity(),
                        (first, ignored) -> first));
        Category fallback = categoriesByName.get(normalizeCategory(FALLBACK_CATEGORY));
        if (fallback == null) {
            throw new IllegalStateException("Other category is missing from the database");
        }

        String description = request.description();
        if (!StringUtils.hasText(description)) {
            return automaticCategory(fallback);
        }

        String normalizedDescription = normalizeDescription(description);
        for (KeywordRule rule : KEYWORD_RULES) {
            if (rule.matches(normalizedDescription)) {
                Category category = categoriesByName.get(normalizeCategory(rule.categoryName()));
                if (category != null) {
                    return automaticCategory(category);
                }
            }
        }

        return automaticCategory(fallback);
    }

    private TransferCategorization automaticCategory(Category category) {
        return new TransferCategorization(category.getName(), true);
    }

    private String normalizeDescription(String description) {
        return " " + Normalizer.normalize(description, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                + " ";
    }

    private String normalizeCategory(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private record KeywordRule(String categoryName, List<String> keywords) {
        private boolean matches(String normalizedDescription) {
            return keywords.stream()
                    .map(keyword -> " " + keyword + " ")
                    .anyMatch(normalizedDescription::contains);
        }
    }
}
