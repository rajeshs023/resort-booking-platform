package com.resortbooking.booking.booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    List<Booking> findByUserIdOrderByCheckInDesc(UUID userId);

    List<Booking> findAllByOrderByCreatedAtDesc();

    List<Booking> findByStatusAndCreatedAtBefore(BookingStatus status, Instant cutoff);

    /** Two stays overlap when each starts before the other ends. Same-day turnover is allowed. */
    @Query("""
            select count(b) > 0 from Booking b
            where b.roomId = :roomId and b.status in :statuses
              and b.checkIn < :checkOut and b.checkOut > :checkIn
            """)
    boolean existsOverlap(@Param("roomId") UUID roomId,
                          @Param("statuses") Collection<BookingStatus> statuses,
                          @Param("checkIn") LocalDate checkIn,
                          @Param("checkOut") LocalDate checkOut);

    @Query("""
            select distinct b.roomId from Booking b
            where b.status in :statuses
              and b.checkIn < :checkOut and b.checkOut > :checkIn
            """)
    List<UUID> findBookedRoomIds(@Param("statuses") Collection<BookingStatus> statuses,
                                 @Param("checkIn") LocalDate checkIn,
                                 @Param("checkOut") LocalDate checkOut);
}
