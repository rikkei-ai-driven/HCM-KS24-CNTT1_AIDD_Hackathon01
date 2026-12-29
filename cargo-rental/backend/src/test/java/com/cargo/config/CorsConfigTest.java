package com.cargo.config;

import com.cargo.controller.BookingController;
import com.cargo.dto.CreateBookingRequest;
import com.cargo.model.Booking;
import com.cargo.service.BookingService;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BookingController.class)
@Import(CorsConfig.class)
class CorsConfigTest {
  @Autowired
  private MockMvc mvc;

  @MockBean
  private BookingService bookingService;

  @BeforeEach
  void setUp() {
    Booking booking = new Booking();
    booking.setId(37L);
    when(bookingService.pickUpCar(37L)).thenReturn(booking);
    when(bookingService.extendBooking(eq(37L), any())).thenReturn(Map.of("booking", booking));
    when(bookingService.returnCar(eq(37L), any(), any())).thenReturn(booking);
    when(bookingService.createBooking(any(CreateBookingRequest.class))).thenReturn(booking);
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://localhost:5173", "http://127.0.0.1:5173"})
  void bothDevelopmentOriginsReachAllMutationControllers(String origin) throws Exception {
    mvc.perform(post("/api/bookings/37/pickup").header(HttpHeaders.ORIGIN, origin))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
        .andExpect(jsonPath("$.booking.id").value(37));
    mvc.perform(post("/api/bookings/37/extend").header(HttpHeaders.ORIGIN, origin)
        .contentType(MediaType.APPLICATION_JSON).content("{\"extraDays\":3}"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
        .andExpect(jsonPath("$.booking.id").value(37));
    mvc.perform(post("/api/bookings/37/return").header(HttpHeaders.ORIGIN, origin)
        .contentType(MediaType.APPLICATION_JSON).content("{\"kmDriven\":100,\"returnTime\":\"18:00\"}"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
        .andExpect(jsonPath("$.booking.id").value(37));
    mvc.perform(post("/api/bookings").header(HttpHeaders.ORIGIN, origin)
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"carId\":8,\"customerName\":\"Customer\",\"startDate\":\"2026-12-20\",\"endDate\":\"2026-12-22\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
        .andExpect(jsonPath("$.booking.id").value(37));
    verify(bookingService).pickUpCar(37L);
    verify(bookingService).extendBooking(eq(37L), any());
    verify(bookingService).returnCar(eq(37L), any(), any());
    verify(bookingService).createBooking(any(CreateBookingRequest.class));
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://localhost:5173", "http://127.0.0.1:5173"})
  void bothDevelopmentOriginsPassJsonPostPreflightsWithoutCallingService(String origin) throws Exception {
    for (String path : new String[] {"/api/bookings", "/api/bookings/37/pickup", "/api/bookings/37/extend", "/api/bookings/37/return"}) {
      mvc.perform(options(path).header(HttpHeaders.ORIGIN, origin)
          .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
          .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
          .andExpect(status().isOk())
          .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin))
          .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")))
          .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "content-type"));
    }
    verifyNoInteractions(bookingService);
  }

  @ParameterizedTest
  @ValueSource(strings = {"http://unapproved.example:5173", "http://127.0.0.1:5174"})
  void unapprovedOriginsAreRejectedForPostsAndPreflights(String origin) throws Exception {
    mvc.perform(post("/api/bookings/37/pickup").header(HttpHeaders.ORIGIN, origin))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    mvc.perform(options("/api/bookings/37/extend").header(HttpHeaders.ORIGIN, origin)
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    verifyNoInteractions(bookingService);
  }
}
