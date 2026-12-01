package com.gldra.agency.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgencyReviewRepository extends JpaRepository<AgencyReview, Long> {
    List<AgencyReview> findByAgencyIdOrderByCreatedAtDesc(Long agencyId);

    List<AgencyReview> findAllByOrderByCreatedAtDesc();

    Optional<AgencyReview> findByAgencyIdAndUserId(Long agencyId, Long userId);

    long countByAgencyId(Long agencyId);

    void deleteByAgencyId(Long agencyId);

    @Query("select avg(r.rating) from AgencyReview r where r.agencyId = :agencyId")
    Double findAverageRating(@Param("agencyId") Long agencyId);

    @Query("""
            select r.agencyId as agencyId, avg(r.rating) as averageRating, count(r) as reviewCount
            from AgencyReview r
            group by r.agencyId
            """)
    List<AgencyRating> findAllRatings();
}
