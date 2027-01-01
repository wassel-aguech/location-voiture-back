package com.gldra.reservation.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    List<Reservation> findByClientUserIdOrderByCreatedAtDesc(Long clientUserId);

    List<Reservation> findByAgencyIdOrderByCreatedAtDesc(Long agencyId);

    List<Reservation> findAllByOrderByCreatedAtDesc();

    List<Reservation> findByStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
            ReservationStatus status, LocalDate startDate, LocalDate endDate);

    List<Reservation> findByStatusAndEndDateLessThanEqual(ReservationStatus status, LocalDate endDate);

    boolean existsByVehicleIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
            Long vehicleId, ReservationStatus status, LocalDate startDate, LocalDate endDate);

    @Query("""
            select case when count(reservation) > 0 then true else false end
            from Reservation reservation
            where reservation.vehicleId = :vehicleId
              and reservation.status in :statuses
              and reservation.startDate < :endDate
              and reservation.endDate > :startDate
            """)
    boolean existsOverlapping(@Param("vehicleId") Long vehicleId,
                              @Param("startDate") LocalDate startDate,
                              @Param("endDate") LocalDate endDate,
                              @Param("statuses") Collection<ReservationStatus> statuses);

    @Query("""
            select distinct reservation.vehicleId
            from Reservation reservation
            where reservation.status in :statuses
              and reservation.startDate < :endDate
              and reservation.endDate > :startDate
            """)
    List<Long> findUnavailableVehicleIds(@Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate,
                                         @Param("statuses") Collection<ReservationStatus> statuses);

    @Query("""
            select reservation
            from Reservation reservation
            where reservation.vehicleId = :vehicleId
              and reservation.status in :statuses
              and reservation.startDate < :to
              and reservation.endDate > :from
            order by reservation.startDate asc
            """)
    List<Reservation> findOverlappingForVehicle(@Param("vehicleId") Long vehicleId,
                                                @Param("from") LocalDate from,
                                                @Param("to") LocalDate to,
                                                @Param("statuses") Collection<ReservationStatus> statuses);
}
