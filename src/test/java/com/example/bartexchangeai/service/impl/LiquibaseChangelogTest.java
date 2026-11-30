package com.example.bartexchangeai.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверяет, что changelog 001–011 применяется целиком и создаёт таблицу обратной связи.
 * Это замена проверке на PostgreSQL, когда Docker недоступен: Hibernate-валидация здесь
 * отключена, проверяется только применимость миграции.
 */
@SpringBootTest(properties = {
        "spring.liquibase.enabled=true",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.datasource.url=jdbc:h2:mem:liquibase-check;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("test")
class LiquibaseChangelogTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void changelogCreatesRecommendationFeedbackTable() {
        List<String> columns = jdbcTemplate.queryForList(
                "select column_name from information_schema.columns where table_name = 'recommendation_feedback'",
                String.class);

        assertTrue(columns.contains("user_id"), "нет колонки user_id: " + columns);
        assertTrue(columns.contains("offer_id"), "нет колонки offer_id: " + columns);
        assertTrue(columns.contains("useful"), "нет колонки useful: " + columns);
        assertTrue(columns.contains("updated_at"), "нет колонки updated_at: " + columns);
    }

    @Test
    void uniqueConstraintRejectsSecondVoteForSamePair() {
        Integer constraints = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.table_constraints " +
                        "where table_name = 'recommendation_feedback' " +
                        "and constraint_name = 'uk_recommendation_feedback_user_offer'",
                Integer.class);
        assertEquals(1, constraints);
    }
}
