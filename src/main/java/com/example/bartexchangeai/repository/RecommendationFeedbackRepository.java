package com.example.bartexchangeai.repository;

import com.example.bartexchangeai.model.recommendation.RecommendationFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, Long> {

    Optional<RecommendationFeedback> findByUserIdAndOfferId(Long userId, Long offerId);

    @Query("""
            SELECT COUNT(f), COALESCE(SUM(CASE WHEN f.useful = true THEN 1 ELSE 0 END), 0)
            FROM RecommendationFeedback f
            WHERE f.updatedAt >= :from AND f.updatedAt < :toExclusive
            """)
    List<Object[]> aggregate(@Param("from") LocalDateTime from,
                             @Param("toExclusive") LocalDateTime toExclusive);

    @Query("""
            SELECT c.id, c.name, COUNT(f), COALESCE(SUM(CASE WHEN f.useful = true THEN 1 ELSE 0 END), 0)
            FROM RecommendationFeedback f
            JOIN f.offer o
            JOIN o.category c
            WHERE f.updatedAt >= :from AND f.updatedAt < :toExclusive
            GROUP BY c.id, c.name
            """)
    List<Object[]> aggregateByCategory(@Param("from") LocalDateTime from,
                                       @Param("toExclusive") LocalDateTime toExclusive);

    @Query("""
            SELECT f.updatedAt, f.useful
            FROM RecommendationFeedback f
            WHERE f.updatedAt >= :from AND f.updatedAt < :toExclusive
            """)
    List<Object[]> weeklyVotes(@Param("from") LocalDateTime from,
                               @Param("toExclusive") LocalDateTime toExclusive);
}
