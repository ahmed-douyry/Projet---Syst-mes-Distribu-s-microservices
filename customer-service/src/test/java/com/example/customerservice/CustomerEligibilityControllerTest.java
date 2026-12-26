package com.example.customerservice;

import com.example.customerservice.controllers.CustomerController;
import com.example.customerservice.kyc.KycStatus;
import com.example.customerservice.kyc.ProfileDtos;
import com.example.customerservice.kyc.ProfileService;
import com.example.customerservice.services.CustomerService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerEligibilityControllerTest {
    @Mock CustomerService legacy;
    @Mock ProfileService profiles;
    @InjectMocks CustomerController controller;

    @Test void shouldAllowAdvisorToRecheckAccountOwnerEligibility() {
        when(profiles.mine("client-1")).thenReturn(eligibleProfile());
        ProfileDtos.Eligibility result = controller.eligibility(jwt("advisor-1", "CONSEILLER"), "client-1");
        assertTrue(result.complete());
        assertEquals(KycStatus.VERIFIED, result.kycStatus());
    }

    @Test void shouldPreventClientFromCheckingAnotherCustomerEligibility() {
        assertThrows(AccessDeniedException.class, () -> controller.eligibility(jwt("client-2", "CLIENT"), "client-1"));
        verifyNoInteractions(profiles);
    }

    private static ProfileDtos.View eligibleProfile() {
        return new ProfileDtos.View(1L,"client-1","Sara","A","s@example.test","+212600000000",java.time.LocalDate.of(1995,1,1),"Casablanca","CIN",KycStatus.VERIFIED,Instant.now(),Instant.now(),Instant.now());
    }
    private static Jwt jwt(String subject,String role){return Jwt.withTokenValue("test-token").header("alg","none").subject(subject).claim("realm_access",Map.of("roles",List.of(role))).build();}
}
