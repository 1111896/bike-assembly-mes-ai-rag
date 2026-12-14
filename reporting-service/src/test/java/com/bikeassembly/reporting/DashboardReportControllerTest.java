package com.bikeassembly.reporting;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DashboardReportControllerTest {
    @Test
    void failsFastWhenNoCoreTargetsAreConfigured() {
        assertThrows(IllegalArgumentException.class,
                () -> new DashboardReportController(RestClient.builder(), " , "));
    }

    @Test
    void retriesTheNextCoreAndPreservesAuthHeaders() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://backend-a:8080/admin/dashboard/screen?days=7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("token", "training-token"))
                .andRespond(withServerError());
        server.expect(requestTo("http://backend-b:8080/admin/dashboard/screen?days=7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("token", "training-token"))
                .andRespond(withSuccess("{\"code\":1}", MediaType.APPLICATION_JSON));

        DashboardReportController controller = new DashboardReportController(builder,
                "http://backend-a:8080,http://backend-b:8080");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin/dashboard/screen");
        request.setQueryString("days=7");
        HttpHeaders headers = new HttpHeaders();
        headers.set("token", "training-token");

        var response = controller.screen(request, headers);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals("{\"code\":1}".getBytes(java.nio.charset.StandardCharsets.UTF_8), response.getBody());
        server.verify();
    }
}
