package com.cargo.controller;

import com.cargo.exception.GlobalExceptionHandler;
import com.cargo.repository.BookingRepository;
import com.cargo.repository.CarRepository;
import com.cargo.service.BookingService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class BookingControllerTest {
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    BookingRepository repository = mock(BookingRepository.class);
    when(repository.findAllByOrderByIdAsc()).thenReturn(List.of());
    BookingService service = new BookingService(repository, mock(CarRepository.class), "2026-12-18");
    mvc = MockMvcBuilders.standaloneSetup(new BookingController(service))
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
}
