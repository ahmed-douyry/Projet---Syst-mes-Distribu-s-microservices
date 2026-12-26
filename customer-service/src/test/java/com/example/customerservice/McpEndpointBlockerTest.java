package com.example.customerservice;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class McpEndpointBlockerTest {
    @Test
    void blocksDirectMcpForEveryCaller() throws Exception {
        for (String role : new String[]{"", "CLIENT", "CONSEILLER"}) {
            var request = new MockHttpServletRequest("POST", "/mcp");
            if (!role.isEmpty()) request.addHeader("X-Role", role);
            var response = new MockHttpServletResponse();
            new McpEndpointBlocker().doFilter(request, response, new MockFilterChain());
            assertEquals(403, response.getStatus());
        }
    }
}
