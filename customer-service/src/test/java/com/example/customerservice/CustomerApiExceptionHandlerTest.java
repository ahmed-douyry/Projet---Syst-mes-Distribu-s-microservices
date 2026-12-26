package com.example.customerservice;

import com.example.customerservice.kyc.CustomerApiExceptionHandler;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerApiExceptionHandlerTest {
    private final CustomerApiExceptionHandler handler = new CustomerApiExceptionHandler();

    @Test
    void shouldReturnNotFoundForMissingCustomerProfile() {
        var response = handler.notFound(new NoSuchElementException("Profile not found"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Profile not found", response.getBody().get("error"));
    }

    @Test
    void shouldReturnConflictForInvalidProfileState() {
        var response = handler.conflict(new IllegalStateException("KYC cannot be submitted"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }
}
