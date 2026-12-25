package com.yavor.server.task.internal.repository;

import com.yavor.server.task.api.TaskPriority;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.internal.dto.request.TaskFilterRequest;
import com.yavor.server.task.internal.dto.request.TaskSortBy;
import com.yavor.server.task.internal.entity.Task;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class TaskSpecifications {

    private TaskSpecifications() {
    }

    public static Specification<Task> filter(List<UUID> teamIds, UUID assigneeUserId, TaskFilterRequest filters, Instant now) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("teamId").in(teamIds));

            if (assigneeUserId != null) {
                predicates.add(builder.equal(root.get("assigneeUserId"), assigneeUserId));
            }

            if (filters.status() != null) {
                predicates.add(builder.equal(root.get("status"), filters.status()));
            }

            if (filters.priority() != null) {
                predicates.add(builder.equal(root.get("priority"), filters.priority()));
            }

            if (filters.unassigned() != null) {
                predicates.add(filters.unassigned() ? root.get("assigneeUserId").isNull() : root.get("assigneeUserId").isNotNull());
            }

            if (filters.search() != null && !filters.search().isBlank()) {
                String search = "%" + escapeSearch(filters.search().trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("title")), search, '\\'),
                        builder.like(builder.lower(root.get("description")), search, '\\')
                ));
            }

            if (filters.dueFrom() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("dueAt"), filters.dueFrom()));
            }

            if (filters.dueTo() != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("dueAt"), filters.dueTo()));
            }

            if (filters.overdue() != null) {
                predicates.add(overduePredicate(root, builder, filters.overdue(), now));
            }

            applySort(root, query, builder, filters);

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate overduePredicate(Root<Task> root, CriteriaBuilder builder, boolean overdue, Instant now) {
        if (overdue) {
            return builder.and(
                    builder.notEqual(root.get("status"), TaskStatus.DONE),
                    builder.lessThan(root.get("dueAt"), now)
            );
        }

        return builder.or(
                builder.equal(root.get("status"), TaskStatus.DONE),
                root.get("dueAt").isNull(),
                builder.greaterThanOrEqualTo(root.get("dueAt"), now)
        );
    }

    private static void applySort(Root<Task> root, CriteriaQuery<?> query, CriteriaBuilder builder, TaskFilterRequest filters) {
        if (query == null || query.getResultType() == Long.class || query.getResultType() == long.class) {
            return;
        }

        TaskSortBy sortBy = filters.sortBy() == null ? TaskSortBy.CREATED_AT : filters.sortBy();
        Sort.Direction direction = filters.direction() == null ? Sort.Direction.DESC : filters.direction();
        List<Order> orders = new ArrayList<>();

        if (sortBy == TaskSortBy.DUE_AT) {
            orders.add(builder.asc(builder.<Integer>selectCase().when(root.get("dueAt").isNull(), 1).otherwise(0)));
        }

        Expression<?> sort = sortExpression(root, builder, sortBy);
        orders.add(direction.isAscending() ? builder.asc(sort) : builder.desc(sort));
        orders.add(builder.asc(root.get("id")));
        query.orderBy(orders);
    }

    private static Expression<?> sortExpression(Root<Task> root, CriteriaBuilder builder, TaskSortBy sortBy) {
        return switch (sortBy) {
            case CREATED_AT -> root.get("createdAt");
            case UPDATED_AT -> root.get("updatedAt");
            case DUE_AT -> root.get("dueAt");
            case TITLE -> builder.lower(root.get("title"));
            case PRIORITY -> builder.<Integer>selectCase()
                    .when(builder.equal(root.get("priority"), TaskPriority.LOW), 1)
                    .when(builder.equal(root.get("priority"), TaskPriority.MEDIUM), 2)
                    .otherwise(3);
            case STATUS -> statusOrder(root, builder);
        };
    }

    private static Expression<Integer> statusOrder(Root<Task> root, CriteriaBuilder builder) {
        CriteriaBuilder.Case<Integer> order = builder.selectCase();

        for (TaskStatus status : TaskStatus.values()) {
            order.when(builder.equal(root.get("status"), status), status.ordinal());
        }

        return order.otherwise(TaskStatus.values().length);
    }

    private static String escapeSearch(String search) {
        return search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
