package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.api.SystemRole;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.entity.UserProfile;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> filter(String search, SystemRole role, Boolean active, Boolean emailVerified) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (role != null) {
                predicates.add(builder.equal(root.get("systemRole"), role));
            }

            if (active != null) {
                predicates.add(builder.equal(root.get("active"), active));
            }

            if (emailVerified != null) {
                predicates.add(emailVerified ? root.get("emailVerifiedAt").isNotNull() : root.get("emailVerifiedAt").isNull());
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeSearch(search.strip().toLowerCase(Locale.ROOT)) + "%";
                Subquery<Integer> profileQuery = query.subquery(Integer.class);
                Root<UserProfile> profile = profileQuery.from(UserProfile.class);
                profileQuery.select(builder.literal(1)).where(
                        builder.equal(profile.get("userId"), root.get("id")),
                        builder.like(builder.lower(builder.concat(builder.concat(profile.get("firstName"), " "), profile.get("lastName"))), pattern, '\\')
                );

                predicates.add(builder.or(builder.like(builder.lower(root.get("email")), pattern, '\\'), builder.exists(profileQuery)));
            }

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escapeSearch(String search) {
        return search.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
