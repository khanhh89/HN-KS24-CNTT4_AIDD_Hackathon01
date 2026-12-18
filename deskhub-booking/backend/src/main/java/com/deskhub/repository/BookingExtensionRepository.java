package com.deskhub.repository;

import com.deskhub.model.BookingExtension;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingExtensionRepository extends JpaRepository<BookingExtension, Long> {
  List<BookingExtension> findByBookingIdOrderByIdAsc(Long bookingId);
}
