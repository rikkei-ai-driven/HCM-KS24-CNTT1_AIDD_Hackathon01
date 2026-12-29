package com.cargo.service;

import com.cargo.dto.CreateBookingRequest;
import com.cargo.exception.ApiException;
import com.cargo.model.*;
import com.cargo.repository.*;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingServiceTest {
  private BookingRepository bookings;
  private CarRepository cars;
  private BookingService service;

  @BeforeEach
  void setUp() {
    bookings = mock(BookingRepository.class);
    cars = mock(CarRepository.class);
    service = new BookingService(bookings, cars, mock(BookingExtensionRepository.class), "2026-12-18");
  }

  private Booking booking(long id, CarType type, BookingStatus status, String start) {
    Car car = new Car();
    car.setId(id);
    car.setCarType(type);
    car.setDailyRate(800000);
    Booking booking = new Booking();
    booking.setId(id);
    booking.setCar(car);
    booking.setStatus(status);
    booking.setStartDate(LocalDate.parse(start));
    booking.setEndDate(LocalDate.parse(start).plusDays(3));
    return booking;
  }

  @SuppressWarnings("unchecked")
  private List<Booking> rows(Map<String, Object> response) {
    return (List<Booking>) response.get("bookings");
  }

  @Test
  void paginationStartsAtOneAndHandlesLastAndArbitrarilyLargePages() {
    when(bookings.findAllByOrderByIdAsc()).thenReturn(IntStream.rangeClosed(1, 22)
        .mapToObj(id -> booking(id, CarType.SEDAN, BookingStatus.BOOKED, "2026-12-18")).toList());
    assertThat(rows(service.listBookings(null, null, "1", "5"))).extracting(Booking::getId)
        .containsExactly(1L, 2L, 3L, 4L, 5L);
    Map<String, Object> last = service.listBookings(null, null, "5", "5");
    assertThat(rows(last)).extracting(Booking::getId).containsExactly(21L, 22L);
    assertThat(last).containsEntry("totalItems", 22).containsEntry("totalPages", 5);
    assertThat(rows(service.listBookings(null, null, "9999999999999999999999999999999999999", "5"))).isEmpty();
  }

  @Test
  void filtersAreCombinedBeforeCountingAndPaging() {
    when(bookings.findAllByOrderByIdAsc()).thenReturn(List.of(
        booking(1, CarType.SEDAN, BookingStatus.BOOKED, "2026-12-18"),
        booking(2, CarType.SUV, BookingStatus.BOOKED, "2026-12-18"),
        booking(3, CarType.SUV, BookingStatus.RETURNED, "2026-12-18"),
        booking(4, CarType.SUV, BookingStatus.BOOKED, "2026-12-18")));
    Map<String, Object> result = service.listBookings("BOOKED", "SUV", "2", "1");
    assertThat(rows(result)).extracting(Booking::getId).containsExactly(4L);
    assertThat(result).containsEntry("totalItems", 2).containsEntry("totalPages", 2);
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "1.5", "", "abc", " 1", "+1"})
  void rejectsInvalidPage(String value) {
    assertBadRequest(() -> service.listBookings(null, null, value, "5"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "51", "-1", "1.5", "", "999999999999999999999999"})
  void rejectsInvalidSize(String value) {
    assertBadRequest(() -> service.listBookings(null, null, "1", value));
  }

  @Test
  void rejectsUnknownFilters() {
    assertBadRequest(() -> service.listBookings(null, "TRUCK", "1", "5"));
    assertBadRequest(() -> service.listBookings("UNKNOWN", null, "1", "5"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-12-18", "2026-12-17"})
  void pickupAllowedOnStartAndFollowingDay(String start) {
    Booking booking = booking(37, CarType.MPV, BookingStatus.BOOKED, start);
    when(bookings.findById(37L)).thenReturn(Optional.of(booking));
    when(bookings.save(booking)).thenReturn(booking);
    assertThat(service.pickUpCar(37L).getStatus()).isEqualTo(BookingStatus.ON_TRIP);
    verify(bookings).save(booking);
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-12-19", "2026-12-16"})
  void pickupRejectsEarlyAndTooLateWithoutMutation(String start) {
    Booking booking = booking(37, CarType.MPV, BookingStatus.BOOKED, start);
    when(bookings.findById(37L)).thenReturn(Optional.of(booking));
    assertThatThrownBy(() -> service.pickUpCar(37L)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    assertThat(booking.getStatus()).isEqualTo(BookingStatus.BOOKED);
    verify(bookings, never()).save(any());
  }

  @Test
  void pickupRejectsWrongStatusAndMissingBooking() {
    Booking booking = booking(37, CarType.MPV, BookingStatus.RETURNED, "2026-12-18");
    when(bookings.findById(37L)).thenReturn(Optional.of(booking));
    assertThatThrownBy(() -> service.pickUpCar(37L)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    assertThatThrownBy(() -> service.pickUpCar(999L)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void creationStillChargesInclusiveDaysAndRejectsAdjacentBooking() {
    Booking existing = booking(37, CarType.MPV, BookingStatus.BOOKED, "2026-12-18");
    Car car = existing.getCar();
    when(cars.findById(37L)).thenReturn(Optional.of(car));
    when(bookings.findByCarIdAndStatusIn(eq(37L), any())).thenReturn(List.of(existing));
    CreateBookingRequest request = new CreateBookingRequest();
    request.setCarId(37L);
    request.setCustomerName(" Customer ");
    request.setStartDate("2026-12-22");
    request.setEndDate("2026-12-23");
    assertThatThrownBy(() -> service.createBooking(request)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    request.setStartDate("2026-12-23");
    request.setEndDate("2026-12-24");
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    Booking created = service.createBooking(request);
    assertThat(created.getRentalFee()).isEqualTo(1600000);
    assertThat(created.getCustomerName()).isEqualTo("Customer");
  }

  private void assertBadRequest(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
