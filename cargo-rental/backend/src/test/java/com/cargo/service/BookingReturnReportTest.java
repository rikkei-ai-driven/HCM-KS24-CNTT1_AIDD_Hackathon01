package com.cargo.service;

import com.cargo.exception.ApiException;
import com.cargo.model.*;
import com.cargo.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingReturnReportTest {
  private BookingRepository bookings;
  private BookingService service;
  private final ObjectMapper mapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    bookings = mock(BookingRepository.class);
    service = new BookingService(bookings, mock(CarRepository.class), mock(BookingExtensionRepository.class), "2026-12-18");
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
  }

  private Booking booking(long id, int rate, String start, String end) {
    Car car = new Car();
    car.setId(id + 100);
    car.setCarType(CarType.SUV);
    car.setDailyRate(rate);
    Booking booking = new Booking();
    booking.setId(id);
    booking.setCar(car);
    booking.setStartDate(LocalDate.parse(start));
    booking.setEndDate(LocalDate.parse(end));
    booking.setStatus(BookingStatus.ON_TRIP);
    when(bookings.findById(id)).thenReturn(Optional.of(booking));
    return booking;
  }

  @Test
  void lateAndExtraKmFeesAndServiceFloorMatchAcceptanceExample() throws Exception {
    Booking booking = booking(6, 1000000, "2026-12-14", "2026-12-17");
    booking.setRentalFee(4000000);
    Booking returned = service.returnCar(6L, mapper.readTree("1029"), mapper.readTree("\"09:00\""));
    assertThat(returned.getLateFee()).isEqualTo(1500000);
    assertThat(returned.getExtraKmFee()).isEqualTo(116000);
    assertThat(returned.getServiceFee()).isEqualTo(224000);
    assertThat(returned.getTotalAmount()).isEqualTo(5840000);
    assertThat(returned.getReturnedDate()).isEqualTo("2026-12-18");
    assertThat(returned.getReturnTime()).isEqualTo("09:00");
    assertThat(returned.getKmDriven()).isEqualTo(1029);
    assertThat(returned.getStatus()).isEqualTo(BookingStatus.RETURNED);
    assertConflict(() -> service.returnCar(6L, mapper.readTree("1029"), mapper.readTree("\"09:00\"")));
    assertConflict(() -> service.pickUpCar(6L));
    assertConflict(() -> service.extendBooking(6L, mapper.readTree("1")));
  }

  @Test
  void sameDayGraceBoundaryAndFollowingDayIgnoreHours() throws Exception {
    Booking exact = booking(31, 1200000, "2026-12-15", "2026-12-18");
    exact.setRentalFee(4800000);
    service.returnCar(31L, mapper.readTree("0"), mapper.readTree("\"18:00\""));
    assertThat(exact.getLateFee()).isZero();
    Booking late = booking(32, 1200000, "2026-12-15", "2026-12-18");
    late.setRentalFee(4800000);
    service.returnCar(32L, mapper.readTree("0"), mapper.readTree("\"18:01\""));
    assertThat(late.getLateFee()).isEqualTo(1800000);
    assertThat(late.getServiceFee()).isEqualTo(264000);
    assertThat(late.getTotalAmount()).isEqualTo(6864000);
    Booking following = booking(33, 777777, "2026-12-10", "2026-12-16");
    following.setRentalFee(5444439);
    service.returnCar(33L, mapper.readTree("0"), mapper.readTree("\"23:59\""));
    assertThat(following.getLateFee()).isEqualTo(2333331); // Two days, not three.
  }

  @Test
  void earlyReturnKeepsFullRentAndExtensionAndUsesExtendedFreeKm() throws Exception {
    Booking booking = booking(51, 900001, "2026-12-17", "2026-12-22");
    booking.setRentalFee(2700003);
    booking.setExtensionFee(2475002);
    service.returnCar(51L, mapper.readTree("1501"), mapper.readTree("\"23:59\""));
    assertThat(booking.getLateFee()).isZero();
    assertThat(booking.getExtraKmFee()).isEqualTo(4000); // Six booked days × 250, not elapsed days.
    assertThat(booking.getServiceFee()).isEqualTo(207000);
    assertThat(booking.getTotalAmount()).isEqualTo(5386005);
    assertThat(booking.getRentalFee()).isEqualTo(2700003);
    assertThat(booking.getExtensionFee()).isEqualTo(2475002);
  }

  @ParameterizedTest
  @ValueSource(strings = {"null", "-1", "2.5", "1.0", "\"2\"", "true", "{}", "[]", "2147483648"})
  void invalidKmIs400(String json) throws Exception {
    assertThatThrownBy(() -> service.returnCar(71L, mapper.readTree(json), mapper.readTree("\"09:00\"")))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    verify(bookings, never()).save(any());
  }

  @ParameterizedTest
  @ValueSource(strings = {"null", "900", "true", "\"24:00\"", "\"9:00\"", "\"23:60\"", "\"18:00:00\"", "\"\""})
  void invalidTimeIs400(String json) throws Exception {
    assertThatThrownBy(() -> service.returnCar(71L, mapper.readTree("0"), mapper.readTree(json)))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void statusMissingAndOverflowHaveExpectedErrorsWithoutMutation() throws Exception {
    assertThatThrownBy(() -> service.returnCar(999L, mapper.readTree("0"), mapper.readTree("\"00:00\"")))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    Booking booking = booking(71, 1000000, "2026-12-18", "2026-12-18");
    booking.setStatus(BookingStatus.BOOKED);
    assertConflict(() -> service.returnCar(71L, mapper.readTree("0"), mapper.readTree("\"00:00\"")));
    booking.setStatus(BookingStatus.ON_TRIP);
    booking.setRentalFee(Integer.MAX_VALUE);
    assertThatThrownBy(() -> service.returnCar(71L, mapper.readTree("0"), mapper.readTree("\"00:00\"")))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    assertThat(booking.getStatus()).isEqualTo(BookingStatus.ON_TRIP);
    assertThat(booking.getReturnedDate()).isNull();
    verify(bookings, never()).save(any());
  }

  @SuppressWarnings("unchecked")
  @Test
  void reportUsesActualReturnMonthStoredTotalsAllTypesAndLongSum() {
    Booking first = booking(81, 1, "2026-10-01", "2026-11-30");
    first.setStatus(BookingStatus.RETURNED);
    first.setReturnedDate(LocalDate.parse("2026-12-01"));
    first.setTotalAmount(2000000000);
    Booking second = booking(82, 1, "2026-12-01", "2026-12-03");
    second.setStatus(BookingStatus.RETURNED);
    second.setReturnedDate(LocalDate.parse("2026-12-03"));
    second.setTotalAmount(2000000000);
    Booking outside = booking(83, 1, "2026-12-01", "2026-12-02");
    outside.setStatus(BookingStatus.RETURNED);
    outside.setReturnedDate(LocalDate.parse("2027-01-01"));
    outside.setTotalAmount(123);
    Booking active = booking(84, 1, "2026-12-01", "2026-12-02");
    active.setReturnedDate(LocalDate.parse("2026-12-02"));
    active.setTotalAmount(456);
    when(bookings.findAllByOrderByIdAsc()).thenReturn(List.of(first, second, outside, active));
    Map<String, Object> report = service.monthlyReport("2026-12");
    assertThat(report).containsEntry("totalBookings", 2L).containsEntry("totalRevenue", 4000000000L);
    List<Map<String, Object>> groups = (List<Map<String, Object>>) report.get("byCarType");
    assertThat(groups).hasSize(3);
    assertThat(groups).anySatisfy(row -> assertThat(row).containsEntry("carType", "SUV").containsEntry("count", 2L).containsEntry("revenue", 4000000000L));
    assertThat(groups).anySatisfy(row -> assertThat(row).containsEntry("carType", "SEDAN").containsEntry("count", 0L).containsEntry("revenue", 0L));
    assertThat(service.monthlyReport("2026-09")).containsEntry("totalBookings", 0L).containsEntry("totalRevenue", 0L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "2026-13", "2026-00", "11-2026", "2026-1", "2026-01-01", " 2026-12"})
  void reportRejectsInvalidMonth(String value) {
    assertThatThrownBy(() -> service.monthlyReport(value)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  private void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }
}
