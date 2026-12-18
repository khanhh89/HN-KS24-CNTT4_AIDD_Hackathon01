package com.deskhub.service;

import com.deskhub.dto.CheckOutRequest;
import com.deskhub.dto.CreateBookingRequest;
import com.deskhub.dto.ExtendBookingRequest;
import com.deskhub.exception.ApiException;
import com.deskhub.model.Booking;
import com.deskhub.model.BookingExtension;
import com.deskhub.model.BookingStatus;
import com.deskhub.model.Zone;
import com.deskhub.model.ZoneType;
import com.deskhub.repository.BookingExtensionRepository;
import com.deskhub.repository.BookingRepository;
import com.deskhub.repository.ZoneRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 14;
  private static final List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.RESERVED, BookingStatus.ACTIVE);

  private final BookingRepository bookingRepository;
  private final BookingExtensionRepository bookingExtensionRepository;
  private final ZoneRepository zoneRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      BookingExtensionRepository bookingExtensionRepository,
      ZoneRepository zoneRepository,
      @Value("${deskhub.today:2026-12-15}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.bookingExtensionRepository = bookingExtensionRepository;
    this.zoneRepository = zoneRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  /** Number of days of a period, counting both the first and the last day. */
  public static int lengthOf(LocalDate startDate, LocalDate endDate) {
    return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
  }

  public List<Zone> listZones() {
    return zoneRepository.findAllByOrderByIdAsc();
  }

  public List<Booking> listBookings(String statusFilter, String keyword, String zoneTypeFilter) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    ZoneType zoneType = null;
    if (zoneTypeFilter != null && !zoneTypeFilter.isEmpty()) {
      try {
        zoneType = ZoneType.valueOf(zoneTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid zoneType filter");
      }
    }

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (zoneType != null) {
      final ZoneType targetZoneType = zoneType;
      bookings = bookings.stream()
          .filter(b -> b.getZone() != null && b.getZone().getZoneType() == targetZoneType)
          .toList();
    }
    String trimmedKeyword = keyword == null ? "" : keyword.trim();
    if (!trimmedKeyword.isEmpty()) {
      String lowerKeyword = trimmedKeyword.toLowerCase();
      bookings = bookings.stream()
          .filter(b -> b.getCustomerName() != null && b.getCustomerName().toLowerCase().contains(lowerKeyword))
          .toList();
    }
    return bookings;
  }

  public Booking checkIn(Long id) {
    Booking booking = bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.RESERVED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED bookings can check in");
    }
    LocalDate today = getToday();
    if (today.isBefore(booking.getStartDate()) || today.isAfter(booking.getEndDate())) {
      throw new ApiException(HttpStatus.CONFLICT, "Check-in is only allowed within the booking period");
    }
    booking.setStatus(BookingStatus.ACTIVE);
    return bookingRepository.save(booking);
  }

  public List<BookingExtension> getExtensionHistory(Long id) {
    if (!bookingRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Booking not found");
    }
    return bookingExtensionRepository.findByBookingIdOrderByIdAsc(id);
  }

  @Transactional
  public Map<String, Object> extendBooking(Long id, ExtendBookingRequest request) {
    if (request == null || request.getExtraDays() == null || !request.getExtraDays().isIntegralNumber()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be an integer between 1 and 10");
    }
    int extraDays = request.getExtraDays().asInt();
    if (extraDays < 1 || extraDays > 10) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be between 1 and 10");
    }

    Booking booking = bookingRepository.findByIdForUpdate(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

    if (booking.getStatus() != BookingStatus.RESERVED && booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only RESERVED or ACTIVE bookings can be extended");
    }

    LocalDate today = getToday();
    if (booking.getEndDate().isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Cannot extend an expired booking");
    }

    if (booking.getExtensionCount() >= 3) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum 3 extensions reached");
    }

    LocalDate previousEndDate = booking.getEndDate();
    LocalDate newEndDate = previousEndDate.plusDays(extraDays);

    List<Booking> customerActiveBookings = bookingRepository.findByCustomerNameAndStatusIn(
        booking.getCustomerName(), ACTIVE_STATUSES);
    int totalCustomerDays = 0;
    for (Booking other : customerActiveBookings) {
      if (other.getId().equals(booking.getId())) {
        totalCustomerDays += lengthOf(other.getStartDate(), newEndDate);
      } else {
        totalCustomerDays += lengthOf(other.getStartDate(), other.getEndDate());
      }
    }
    if (totalCustomerDays > 20) {
      throw new ApiException(HttpStatus.CONFLICT, "Customer total active/reserved days cannot exceed 20");
    }

    Zone zone = booking.getZone();
    List<Booking> zoneHolding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    LocalDate checkStart = previousEndDate.plusDays(1);
    for (LocalDate day = checkStart; !day.isAfter(newEndDate); day = day.plusDays(1)) {
      final LocalDate current = day;
      long usedByOthers = zoneHolding.stream()
          .filter(other -> !other.getId().equals(booking.getId()))
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (usedByOthers >= zone.getSeatCount()) {
        throw new ApiException(HttpStatus.CONFLICT, "Zone is full on " + current);
      }
    }

    long dailyPrice = zone.getDailyRate();
    long fee = Math.min(extraDays, 5) * dailyPrice
        + Math.max(extraDays - 5, 0) * Math.round(dailyPrice * 0.7);

    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee((int) (booking.getExtensionFee() + fee));
    Booking saved = bookingRepository.save(booking);

    BookingExtension ext = new BookingExtension();
    ext.setBookingId(saved.getId());
    ext.setPreviousEndDate(previousEndDate);
    ext.setNewEndDate(newEndDate);
    ext.setExtraDays(extraDays);
    ext.setFee(fee);
    ext.setExtendedDate(today);
    bookingExtensionRepository.save(ext);

    List<BookingExtension> history = bookingExtensionRepository.findByBookingIdOrderByIdAsc(saved.getId());
    return Map.of("booking", saved, "fee", fee, "history", history);
  }

  @Transactional
  public Booking checkOut(Long id, CheckOutRequest request) {
    if (request == null || request.getCardReturned() == null || !request.getCardReturned().isBoolean()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "cardReturned must be a boolean");
    }
    boolean cardReturned = request.getCardReturned().asBoolean();

    Booking booking = bookingRepository.findByIdForUpdate(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));

    if (booking.getStatus() != BookingStatus.ACTIVE) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ACTIVE bookings can check out");
    }

    LocalDate today = getToday();
    long overstayDays = Math.max(0, ChronoUnit.DAYS.between(booking.getEndDate(), today));
    int overstayFee = (int) (booking.getZone().getDailyRate() * Math.min(overstayDays, 3));
    int cardFee = cardReturned ? 0 : 200000;
    int totalDeduction = overstayFee + cardFee;
    int deposit = booking.getDeposit();

    int refundAmount = deposit >= totalDeduction ? deposit - totalDeduction : 0;
    int extraCharge = deposit < totalDeduction ? totalDeduction - deposit : 0;

    booking.setOverstayFee(overstayFee);
    booking.setCardFee(cardFee);
    booking.setRefundAmount(refundAmount);
    booking.setExtraCharge(extraCharge);
    booking.setStatus(BookingStatus.COMPLETED);
    booking.setCheckoutDate(today);

    return bookingRepository.save(booking);
  }

  public Map<String, Object> getMonthlyReport(String month) {
    if (month == null || !month.matches("^\\d{4}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be in YYYY-MM format");
    }
    YearMonth targetMonth;
    try {
      targetMonth = YearMonth.parse(month);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid month value");
    }

    List<Booking> completedInMonth = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(b -> b.getStatus() == BookingStatus.COMPLETED)
        .filter(b -> b.getCheckoutDate() != null && YearMonth.from(b.getCheckoutDate()).equals(targetMonth))
        .toList();

    List<Map<String, Object>> zones = new ArrayList<>();
    long totalBookings = 0;
    long totalRevenue = 0;

    for (ZoneType zt : List.of(ZoneType.OPEN, ZoneType.QUIET, ZoneType.PRIVATE)) {
      List<Booking> group = completedInMonth.stream()
          .filter(b -> b.getZone() != null && b.getZone().getZoneType() == zt)
          .toList();
      long count = group.size();
      long revenue = group.stream()
          .mapToLong(b -> (long) b.getBookingFee() + b.getExtensionFee() + b.getOverstayFee() + b.getCardFee())
          .sum();
      zones.add(Map.of(
          "zoneType", zt.name(),
          "bookingCount", count,
          "revenue", revenue));
      totalBookings += count;
      totalRevenue += revenue;
    }

    return Map.of(
        "month", month,
        "zones", zones,
        "totalBookings", totalBookings,
        "totalRevenue", totalRevenue);
  }

  /** True when on at least one day of the period every seat of the zone is held by another booking. */
  private boolean isZoneFull(Zone zone, LocalDate start, LocalDate end) {
    List<Booking> holding = bookingRepository.findByZoneIdAndStatusIn(zone.getId(), ACTIVE_STATUSES);
    for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
      final LocalDate current = day;
      long used = holding.stream()
          .filter(other -> !other.getStartDate().isAfter(current) && !other.getEndDate().isBefore(current))
          .count();
      if (used >= zone.getSeatCount()) {
        return true;
      }
    }
    return false;
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getZoneId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "zoneId is required");
    }
    Zone zone = zoneRepository.findById(request.getZoneId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Zone not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    int days = lengthOf(startDate, endDate);
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 14 days");
    }
    if (isZoneFull(zone, startDate, endDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "The zone has no free seat on at least one day of this period");
    }

    Booking booking = new Booking();
    booking.setZone(zone);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setBookingFee(days * zone.getDailyRate());
    booking.setDeposit(zone.getDeposit());
    booking.setStatus(BookingStatus.RESERVED);
    return bookingRepository.save(booking);
  }
}
