package com.cargo.controller;

import com.cargo.exception.GlobalExceptionHandler;
import com.cargo.repository.BookingRepository;
import com.cargo.repository.CarRepository;
import com.cargo.repository.BookingExtensionRepository;
import com.cargo.service.BookingService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.http.MediaType;

class BookingControllerTest {
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    BookingRepository repository = mock(BookingRepository.class);
    when(repository.findAllByOrderByIdAsc()).thenReturn(List.of());
    BookingService service = new BookingService(repository, mock(CarRepository.class), mock(BookingExtensionRepository.class), "2026-12-18");
    mvc = MockMvcBuilders.standaloneSetup(new BookingController(service), new ReportController(service))
        .setControllerAdvice(new GlobalExceptionHandler()).build();
  }

  @Test
  void invalidPaginationAndTypeHaveApiErrorShape() throws Exception {
    for (String query : List.of("page=0", "page=", "page=2.5", "size=51", "carType=TRUCK")) {
      mvc.perform(get("/api/bookings?" + query)).andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error").isString());
    }
  }

  @Test
  void hugePageAndMissingPickupReturnExpectedHttpStatus() throws Exception {
    mvc.perform(get("/api/bookings?page=999999999999999999999999999&size=5"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.bookings").isEmpty());
    mvc.perform(post("/api/bookings/999/pickup")).andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Booking not found"));
  }

  @Test
  void extensionRejectsMissingAndCoercedJsonAndReturns404ForMissingId() throws Exception {
    for (String json : List.of("{}", "{\"extraDays\":\"3\"}", "{\"extraDays\":2.5}", "{\"extraDays\":false}")) {
      mvc.perform(post("/api/bookings/999/extend").contentType(MediaType.APPLICATION_JSON).content(json))
          .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    }
    mvc.perform(post("/api/bookings/999/extend").contentType(MediaType.APPLICATION_JSON).content("{\"extraDays\":3}"))
        .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("Booking not found"));
    mvc.perform(get("/api/bookings/999")).andExpect(status().isNotFound());
  }

  @Test
  void returnRequiresStrictBodyTypesAndValidTime() throws Exception {
    for (String json : List.of("{}", "{\"kmDriven\":\"0\",\"returnTime\":\"09:00\"}",
        "{\"kmDriven\":0,\"returnTime\":900}", "{\"kmDriven\":0,\"returnTime\":\"24:00\"}")) {
      mvc.perform(post("/api/bookings/999/return").contentType(MediaType.APPLICATION_JSON).content(json))
          .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").isString());
    }
    mvc.perform(post("/api/bookings/999/return")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/bookings/999/return").contentType(MediaType.APPLICATION_JSON)
        .content("{\"kmDriven\":0,\"returnTime\":\"00:00\"}"))
        .andExpect(status().isNotFound()).andExpect(jsonPath("$.error").value("Booking not found"));
  }

  @Test
  void reportValidatesMonthAndIncludesZeroGroups() throws Exception {
    mvc.perform(get("/api/reports/monthly")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").isString());
    mvc.perform(get("/api/reports/monthly?month=2026-13")).andExpect(status().isBadRequest());
    mvc.perform(get("/api/reports/monthly?month=2026-12")).andExpect(status().isOk())
        .andExpect(jsonPath("$.byCarType.length()").value(3))
        .andExpect(jsonPath("$.totalBookings").value(0))
        .andExpect(jsonPath("$.totalRevenue").value(0));
  }
}
