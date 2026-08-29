package com.portfolio.appointment.repository;

import com.portfolio.appointment.domain.AppointmentSlot;
import com.portfolio.appointment.domain.SlotStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, Long> {

    /**
     * Every slot of a provider inside a half-open UTC window, regardless of status.
     * Backs the calendar grid, which has to render booked and cancelled blocks too.
     *
     * <p>The provider and booking user are fetch-joined so mapping the results to
     * DTOs cannot trigger an N+1 query storm.
     */
    @Query("""
            SELECT s FROM AppointmentSlot s
            JOIN FETCH s.provider p
            LEFT JOIN FETCH s.bookedBy u
            WHERE p.id = :providerId
              AND s.startTime >= :windowStart
              AND s.startTime < :windowEnd
            ORDER BY s.startTime ASC
            """)
    List<AppointmentSlot> findDaySchedule(@Param("providerId") Long providerId,
                                          @Param("windowStart") Instant windowStart,
                                          @Param("windowEnd") Instant windowEnd);

    /**
     * Bookable slots only: correct status and not already in the past.
     */
    @Query("""
            SELECT s FROM AppointmentSlot s
            JOIN FETCH s.provider p
            WHERE p.id = :providerId
              AND s.status = :status
              AND s.startTime >= :windowStart
              AND s.startTime < :windowEnd
              AND s.startTime > :now
            ORDER BY s.startTime ASC
            """)
    List<AppointmentSlot> findBookableSlots(@Param("providerId") Long providerId,
                                            @Param("status") SlotStatus status,
                                            @Param("windowStart") Instant windowStart,
                                            @Param("windowEnd") Instant windowEnd,
                                            @Param("now") Instant now);

    /**
     * Loads a slot with its associations initialised, for building a response after
     * a successful booking without a second round trip.
     */
    @Query("""
            SELECT s FROM AppointmentSlot s
            JOIN FETCH s.provider p
            LEFT JOIN FETCH s.bookedBy u
            WHERE s.id = :id
            """)
    Optional<AppointmentSlot> findByIdWithDetails(@Param("id") Long id);

    /**
     * All appointments a given user currently holds.
     */
    @Query("""
            SELECT s FROM AppointmentSlot s
            JOIN FETCH s.provider p
            LEFT JOIN FETCH s.bookedBy u
            WHERE u.id = :userId
              AND s.status = :status
            ORDER BY s.startTime ASC
            """)
    List<AppointmentSlot> findByUserAndStatus(@Param("userId") Long userId,
                                              @Param("status") SlotStatus status);

    boolean existsByProviderIdAndStartTime(Long providerId, Instant startTime);

    long countByProviderIdAndStatus(Long providerId, SlotStatus status);
}
