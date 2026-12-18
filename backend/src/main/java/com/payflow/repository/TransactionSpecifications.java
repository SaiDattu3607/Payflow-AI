package com.payflow.repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.payflow.entity.Category;
import com.payflow.entity.TransactionStatus;
import com.payflow.entity.TransactionType;
import com.payflow.entity.User;
import com.payflow.entity.WalletTransaction;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {

    private TransactionSpecifications() {}

    public static Specification<WalletTransaction> forUser(
            UUID userId,
            String search,
            Instant fromInclusive,
            Instant toExclusive,
            TransactionType type,
            TransactionStatus status,
            Long categoryId) {
        return (root, query, criteriaBuilder) -> {
            Join<WalletTransaction, User> sender = root.join("sender", JoinType.LEFT);
            Join<WalletTransaction, User> receiver = root.join("receiver", JoinType.LEFT);
            Join<WalletTransaction, Category> category =
                    root.join("category", JoinType.LEFT);

            List<Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.or(
                    criteriaBuilder.equal(sender.get("id"), userId),
                    criteriaBuilder.equal(receiver.get("id"), userId)));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.toLowerCase(Locale.ROOT)) + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.get("description")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(category.get("name")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(sender.get("name")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(sender.get("email")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(receiver.get("name")), pattern, '\\'),
                        criteriaBuilder.like(criteriaBuilder.lower(receiver.get("email")), pattern, '\\')));
            }

            if (fromInclusive != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), fromInclusive));
            }
            if (toExclusive != null) {
                predicates.add(criteriaBuilder.lessThan(root.get("createdAt"), toExclusive));
            }
            if (type != null) {
                predicates.add(criteriaBuilder.equal(root.get("transactionType"), type));
            }
            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }
            if (categoryId != null) {
                predicates.add(criteriaBuilder.equal(category.get("id"), categoryId));
            }

            query.distinct(true);
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
