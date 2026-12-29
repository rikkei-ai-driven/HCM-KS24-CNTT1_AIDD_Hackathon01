package com.cargo.service;

import com.cargo.dto.CreateBookingRequest;
import com.cargo.exception.ApiException;
import com.cargo.model.Booking;
import com.cargo.model.BookingExtension;
import com.cargo.model.BookingStatus;
import com.cargo.model.Car;
import com.cargo.model.CarType;
import com.cargo.repository.BookingRepository;
import com.cargo.repository.BookingExtensionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.cargo.repository.CarRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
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
  private final BookingExtensionRepository bookingExtensionRepository;
  private final String configuredToday;

  public BookingService(
      BookingRepository bookingRepository,
      CarRepository carRepository,
      BookingExtensionRepository bookingExtensionRepository,
      @Value("${cargo.today:2026-12-18}") String configuredToday) {
    this.bookingRepository = bookingRepository;
    this.carRepository = carRepository;
    this.bookingExtensionRepository = bookingExtensionRepository;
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

  private Booking findBooking(Long id) {
    return bookingRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found"));
  }

  public Map<String, Object> getBookingDetail(Long id) {
    return Map.of("booking", findBooking(id), "history", bookingExtensionRepository.findByBookingIdOrderByIdAsc(id));
  }

  private int parseExtraDays(JsonNode raw) {
    if (raw == null || !raw.isIntegralNumber() || !raw.canConvertToInt()
        || raw.intValue() < 1 || raw.intValue() > 10) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraDays must be a JSON integer between 1 and 10");
    }
    return raw.intValue();
  }

  public static int checkedMoney(long amount) {
    if (amount < 0 || amount > Integer.MAX_VALUE) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Calculated amount exceeds supported VND range");
    }
    return (int) amount;
  }

  public static int calculateExtensionFee(int dailyRate, int addedDays) {
    long fullPriceDays = Math.min(addedDays, 2);
    long discountedDays = Math.max(addedDays - 2, 0);
    return checkedMoney(fullPriceDays * dailyRate + discountedDays * dailyRate * 75L / 100L);
  }

  @Transactional
  public Map<String, Object> extendBooking(Long bookingId, JsonNode rawExtraDays) {
    int addedDays = parseExtraDays(rawExtraDays);
    Booking booking = findBooking(bookingId);
    if (!HOLDING_STATUSES.contains(booking.getStatus())) {
      throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED or ON_TRIP bookings can be extended");
    }
    LocalDate today = getToday();
    LocalDate oldEndDate = booking.getEndDate();
    if (oldEndDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "Booking is overdue; return the car instead");
    }
    if (booking.getExtensionCount() >= 3) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum of 3 extensions reached");
    }
    LocalDate newEndDate = oldEndDate.plusDays(addedDays);
    boolean conflict = bookingRepository.findByCarIdAndStatusIn(booking.getCar().getId(), HOLDING_STATUSES)
        .stream().filter(other -> !other.getId().equals(bookingId))
        .anyMatch(other -> tooClose(booking.getStartDate(), newEndDate, other.getStartDate(), other.getEndDate()));
    if (conflict) {
      throw new ApiException(HttpStatus.CONFLICT, "Extension needs one free cleaning day before another booking");
    }
    int fee = calculateExtensionFee(booking.getCar().getDailyRate(), addedDays);
    int totalExtensionFee = checkedMoney((long) booking.getExtensionFee() + fee);
    booking.setEndDate(newEndDate);
    booking.setExtensionCount(booking.getExtensionCount() + 1);
    booking.setExtensionFee(totalExtensionFee);
    Booking saved = bookingRepository.save(booking);
    BookingExtension extension = new BookingExtension();
    extension.setBookingId(bookingId);
    extension.setOldEndDate(oldEndDate);
    extension.setNewEndDate(newEndDate);
    extension.setAddedDays(addedDays);
    extension.setFee(fee);
    extension.setCreatedAt(today);
    bookingExtensionRepository.save(extension);
    return Map.of("booking", saved, "fee", fee,
        "history", bookingExtensionRepository.findByBookingIdOrderByIdAsc(bookingId));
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
    booking.setRentalFee(checkedMoney(days * car.getDailyRate()));
    booking.setStatus(BookingStatus.BOOKED);
    return bookingRepository.save(booking);
  }

  @Transactional
  public Booking returnCar(Long bookingId, JsonNode rawKmDriven, JsonNode rawReturnTime) {
    if (rawKmDriven == null || !rawKmDriven.isIntegralNumber() || !rawKmDriven.canConvertToInt()
        || rawKmDriven.intValue() < 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "kmDriven must be a nonnegative JSON integer within supported range");
    }
    if (rawReturnTime == null || !rawReturnTime.isTextual()
        || !rawReturnTime.textValue().matches("(?:[01][0-9]|2[0-3]):[0-5][0-9]")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "returnTime must be a HH:mm string from 00:00 to 23:59");
    }
    int kmDriven = rawKmDriven.intValue();
    String returnTime = rawReturnTime.textValue();
    Booking booking = findBooking(bookingId);
    if (booking.getStatus() != BookingStatus.ON_TRIP) {
      throw new ApiException(HttpStatus.CONFLICT, "Only ON_TRIP bookings can be returned");
    }
    LocalDate today = getToday();
    long lateDays = Math.max(ChronoUnit.DAYS.between(booking.getEndDate(), today), 0);
    if (today.equals(booking.getEndDate()) && LocalTime.parse(returnTime).isAfter(LocalTime.of(18, 0))) {
      lateDays = 1;
    }
    int lateFee = checkedMoney(lateDays * booking.getCar().getDailyRate() * 3L / 2L);
    long rentalDays = ChronoUnit.DAYS.between(booking.getStartDate(), booking.getEndDate()) + 1;
    long freeKm = rentalDays * 250L;
    int extraKmFee = checkedMoney(Math.max(kmDriven - freeKm, 0L) * 4000L);
    long subtotal = (long) booking.getRentalFee() + booking.getExtensionFee() + lateFee + extraKmFee;
    int serviceFee = checkedMoney(subtotal * 4L / 100000L * 1000L);
    int totalAmount = checkedMoney(subtotal + serviceFee);
    // Validate all calculated amounts before mutating the persistent booking.
    booking.setLateFee(lateFee);
    booking.setKmDriven(kmDriven);
    booking.setExtraKmFee(extraKmFee);
    booking.setServiceFee(serviceFee);
    booking.setTotalAmount(totalAmount);
    booking.setReturnedDate(today);
    booking.setReturnTime(returnTime);
    booking.setStatus(BookingStatus.RETURNED);
    return bookingRepository.save(booking);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> monthlyReport(String rawMonth) {
    if (rawMonth == null || !rawMonth.matches("[0-9]{4}-[0-9]{2}")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM month");
    }
    YearMonth month;
    try {
      month = YearMonth.parse(rawMonth);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "month must be a valid YYYY-MM month");
    }
    List<Booking> returned = bookingRepository.findAllByOrderByIdAsc().stream()
        .filter(booking -> booking.getStatus() == BookingStatus.RETURNED
            && booking.getReturnedDate() != null && YearMonth.from(booking.getReturnedDate()).equals(month))
        .toList();
    List<Map<String, Object>> byCarType = new ArrayList<>();
    long totalBookings = 0;
    long totalRevenue = 0;
    for (CarType carType : CarType.values()) {
      long count = 0;
      long revenue = 0;
      for (Booking booking : returned) {
        if (booking.getCar().getCarType() == carType) {
          count++;
          revenue += booking.getTotalAmount();
        }
      }
      byCarType.add(Map.of("carType", carType.name(), "count", count, "revenue", revenue));
      totalBookings += count;
      totalRevenue += revenue;
    }
    return Map.of("month", rawMonth, "byCarType", byCarType,
        "totalBookings", totalBookings, "totalRevenue", totalRevenue);
  }
}
