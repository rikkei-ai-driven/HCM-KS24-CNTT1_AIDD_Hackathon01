package com.cargo.service;

import com.cargo.dto.CreateBookingRequest;
import com.cargo.exception.ApiException;
import com.cargo.model.Booking;
import com.cargo.model.BookingStatus;
import com.cargo.model.Car;
import com.cargo.model.CarType;
import com.cargo.repository.BookingRepository;
import com.cargo.repository.CarRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {
  public static final int MAX_BOOKING_DAYS = 30;
  private static final List<BookingStatus> HOLDING_STATUSES = List.of(BookingStatus.BOOKED, BookingStatus.ON_TRIP);

  private final BookingRepository bookingRepository;
  private final CarRepository carRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      CarRepository carRepository,
      @Value("${cargo.today:2026-12-18}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.carRepository = carRepository;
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

  /**
   * Two bookings of the same car need at least one free day between them (cleaning day).
   * Both periods include their first and last day.
   */
  public static boolean tooClose(LocalDate startA, LocalDate endA, LocalDate startB, LocalDate endB) {
    return !startA.isAfter(endB.plusDays(1)) && !startB.isAfter(endA.plusDays(1));
  }

  public List<Car> listCars() {
    return carRepository.findAllByOrderByIdAsc();
  }

  private BigInteger parsePositiveInteger(String raw, String fieldName, int defaultValue) {
    if (raw == null) return BigInteger.valueOf(defaultValue);
    if (!raw.matches("[0-9]+")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a positive integer");
    }
    BigInteger value = new BigInteger(raw);
    if (value.signum() <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a positive integer");
    }
    return value;
  }

  public Map<String, Object> listBookings(String statusFilter, String carTypeFilter, String rawPage, String rawSize) {
    BookingStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = BookingStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    CarType carType = null;
    if (carTypeFilter != null && !carTypeFilter.isEmpty()) {
      try {
        carType = CarType.valueOf(carTypeFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid carType filter");
      }
    }
    BigInteger page = parsePositiveInteger(rawPage, "page", 1);
    BigInteger parsedSize = parsePositiveInteger(rawSize, "size", 10);
    if (parsedSize.compareTo(BigInteger.valueOf(50)) > 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "size must be between 1 and 50");
    }
    int size = parsedSize.intValueExact();

    List<Booking> bookings = bookingRepository.findAllByOrderByIdAsc();
    if (status != null) {
      final BookingStatus targetStatus = status;
      bookings = bookings.stream().filter(b -> b.getStatus() == targetStatus).toList();
    }
    if (carType != null) {
      final CarType targetCarType = carType;
      bookings = bookings.stream().filter(b -> b.getCar().getCarType() == targetCarType).toList();
    }

    int totalItems = bookings.size();
    int totalPages = (int) ((totalItems + (long) size - 1) / size);
    int fromIndex = page.compareTo(BigInteger.valueOf(totalPages)) > 0
        ? totalItems : (page.intValueExact() - 1) * size;
    int toIndex = Math.min(fromIndex + size, totalItems);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("bookings", bookings.subList(fromIndex, toIndex));
    result.put("page", page);
    result.put("size", size);
    result.put("totalItems", totalItems);
    result.put("totalPages", totalPages);
    return result;
  }

  @Transactional
  public Booking pickUpCar(Long bookingId) {
    Booking booking = bookingRepository.findById(bookingId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
    if (booking.getStatus() != BookingStatus.BOOKED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED bookings can be picked up");
    }
    long daysSinceStart = ChronoUnit.DAYS.between(booking.getStartDate(), getToday());
    if (daysSinceStart < 0 || daysSinceStart > 1) {
      throw new ApiException(HttpStatus.CONFLICT, "Pick-up is allowed on the start date or the following day");
    }
    booking.setStatus(BookingStatus.ON_TRIP);
    return bookingRepository.save(booking);
  }

  private boolean hasConflict(Long carId, LocalDate start, LocalDate end) {
    return bookingRepository.findByCarIdAndStatusIn(carId, HOLDING_STATUSES).stream()
        .anyMatch(other -> tooClose(start, end, other.getStartDate(), other.getEndDate()));
  }

  public Booking createBooking(CreateBookingRequest request) {
    if (request == null || request.getCustomerName() == null || request.getCustomerName().isBlank()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "customerName is required");
    }
    if (request.getCarId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "carId is required");
    }
    Car car = carRepository.findById(request.getCarId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Car not found"));
    LocalDate startDate = parseStrictDate(request.getStartDate(), "startDate");
    LocalDate endDate = parseStrictDate(request.getEndDate(), "endDate");
    if (startDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startDate cannot be in the past");
    }
    if (endDate.isBefore(startDate)) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
    }
    long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
    if (days > MAX_BOOKING_DAYS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A booking lasts at most 30 days");
    }
    if (hasConflict(car.getId(), startDate, endDate)) {
      throw new ApiException(HttpStatus.CONFLICT, "Car is booked too close to this period (one cleaning day is needed)");
    }

    Booking booking = new Booking();
    booking.setCar(car);
    booking.setCustomerName(request.getCustomerName().trim());
    booking.setStartDate(startDate);
    booking.setEndDate(endDate);
    booking.setRentalFee((int) days * car.getDailyRate());
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }
}
