package com.deskhub.repository;

import com.deskhub.model.Booking;
import com.deskhub.model.BookingStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {
  List<Booking> findAllByOrderByIdAsc();

  List<Booking> findByZoneIdAndStatusIn(Long zoneId, List<BookingStatus> statuses);

  List<Booking> findByCustomerNameAndStatusIn(String customerName, List<BookingStatus> statuses);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT b FROM Booking b WHERE b.id = :id")
  Optional<Booking> findByIdForUpdate(@Param("id") Long id);
}
