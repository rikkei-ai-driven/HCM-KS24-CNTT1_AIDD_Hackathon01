package com.cargo.service;

import com.cargo.exception.ApiException;
import com.cargo.model.*;
import com.cargo.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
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

class BookingExtensionTest {
  private BookingRepository bookings;
  private BookingExtensionRepository history;
  private BookingService service;
  private Booking booking;
  private final ObjectMapper mapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    bookings = mock(BookingRepository.class);
    history = mock(BookingExtensionRepository.class);
    service = new BookingService(bookings, mock(CarRepository.class), history, "2026-12-18");
    Car car = new Car();
    car.setId(41L);
    car.setDailyRate(800000);
    booking = new Booking();
    booking.setId(73L);
    booking.setCar(car);
    booking.setStartDate(LocalDate.parse("2026-12-20"));
    booking.setEndDate(LocalDate.parse("2026-12-23"));
    booking.setRentalFee(3200000);
    when(bookings.findById(73L)).thenReturn(Optional.of(booking));
    when(bookings.findByCarIdAndStatusIn(eq(41L), any())).thenReturn(List.of(booking));
    when(bookings.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void tieredFeeUsesFirstTwoDaysAtFullRateEachTime() throws Exception {
    assertThat(BookingService.calculateExtensionFee(800000, 1)).isEqualTo(800000);
    assertThat(BookingService.calculateExtensionFee(800000, 2)).isEqualTo(1600000);
    assertThat(BookingService.calculateExtensionFee(800000, 7)).isEqualTo(4600000);
    assertThat(BookingService.calculateExtensionFee(101, 3)).isEqualTo(277);
    Map<String, Object> first = service.extendBooking(73L, mapper.readTree("7"));
    assertThat(first.get("fee")).isEqualTo(4600000);
    assertThat(booking.getEndDate()).isEqualTo("2026-12-30");
    assertThat(booking.getExtensionCount()).isEqualTo(1);
    assertThat(booking.getExtensionFee()).isEqualTo(4600000);
    assertThat(booking.getRentalFee()).isEqualTo(3200000);
    service.extendBooking(73L, mapper.readTree("1"));
    assertThat(booking.getExtensionFee()).isEqualTo(5400000);
    verify(history, times(2)).save(any());
  }

  @Test
  void historyCapturesOldNewDatesFeeAndConfiguredDate() throws Exception {
    service.extendBooking(73L, mapper.readTree("3"));
    verify(history).save(argThat(entry -> entry.getBookingId().equals(73L)
        && entry.getOldEndDate().equals(LocalDate.parse("2026-12-23"))
        && entry.getNewEndDate().equals(LocalDate.parse("2026-12-26"))
        && entry.getAddedDays() == 3 && entry.getFee() == 2200000
        && entry.getCreatedAt().equals(LocalDate.parse("2026-12-18"))));
    verify(history).findByBookingIdOrderByIdAsc(73L);
    service.getBookingDetail(73L);
    verify(history, times(2)).findByBookingIdOrderByIdAsc(73L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"null", "0", "11", "-1", "2.5", "3.0", "\"3\"", "true", "[]", "{}", "99999999999999999999"})
  void rejectsNonIntegerAndOutOfRangeJsonWithoutMutation(String json) throws Exception {
    JsonNode node = mapper.readTree(json);
    assertThatThrownBy(() -> service.extendBooking(73L, node)).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    verify(bookings, never()).save(any());
    verify(history, never()).save(any());
  }

  @Test
  void requiresCleaningDayAndLeavesBookingUntouchedOnConflict() throws Exception {
    Booking next = new Booking();
    next.setId(74L);
    next.setStartDate(LocalDate.parse("2026-12-26"));
    next.setEndDate(LocalDate.parse("2026-12-29"));
    when(bookings.findByCarIdAndStatusIn(eq(41L), any())).thenReturn(List.of(booking, next));
    assertConflict(() -> service.extendBooking(73L, mapper.readTree("2")));
    assertThat(booking.getEndDate()).isEqualTo("2026-12-23");
    assertThat(booking.getExtensionCount()).isZero();
    verify(history, never()).save(any());
    service.extendBooking(73L, mapper.readTree("1"));
    assertThat(booking.getEndDate()).isEqualTo("2026-12-24");
  }

  @Test
  void blocksFourthOverdueAndInactiveButAllowsDeadlineToday() throws Exception {
    booking.setExtensionCount(3);
    assertConflict(() -> service.extendBooking(73L, mapper.readTree("1")));
    booking.setExtensionCount(0);
    booking.setEndDate(LocalDate.parse("2026-12-17"));
    assertConflict(() -> service.extendBooking(73L, mapper.readTree("1")));
    booking.setEndDate(LocalDate.parse("2026-12-18"));
    booking.setStatus(BookingStatus.CANCELLED);
    assertConflict(() -> service.extendBooking(73L, mapper.readTree("1")));
    booking.setStatus(BookingStatus.RETURNED);
    assertConflict(() -> service.extendBooking(73L, mapper.readTree("1")));
    booking.setStatus(BookingStatus.ON_TRIP);
    service.extendBooking(73L, mapper.readTree("1"));
    assertThat(booking.getExtensionCount()).isEqualTo(1);
  }

  @Test
  void missingBookingIs404AndOverflowDoesNotMutate() throws Exception {
    assertThatThrownBy(() -> service.extendBooking(999L, mapper.readTree("1")))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    booking.setExtensionFee(Integer.MAX_VALUE);
    assertThatThrownBy(() -> service.extendBooking(73L, mapper.readTree("1")))
        .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    assertThat(booking.getEndDate()).isEqualTo("2026-12-23");
    verify(history, never()).save(any());
  }

  private void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
    assertThatThrownBy(action).isInstanceOfSatisfying(ApiException.class,
        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
  }
}
