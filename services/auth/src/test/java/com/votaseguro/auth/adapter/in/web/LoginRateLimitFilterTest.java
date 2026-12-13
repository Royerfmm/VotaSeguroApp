package com.votaseguro.auth.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.auth.config.LoginRateLimitProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class LoginRateLimitFilterTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T10:00:30Z"), ZoneOffset.UTC);

    private final LoginRateLimitFilter filter = new LoginRateLimitFilter(
            new LoginRateLimitProperties(2, "X-Client-Ip"), JsonMapper.builder().build(), CLOCK);

    @Test
    void rejectsAttemptsOverTheLimitWithRetryAfter() throws Exception {
        assertThat(login("203.0.113.5").getStatus()).isEqualTo(200);
        assertThat(login("203.0.113.5").getStatus()).isEqualTo(200);

        MockHttpServletResponse rejected = login("203.0.113.5");

        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(rejected.getHeader("Retry-After")).isEqualTo("30");
        assertThat(rejected.getContentAsString()).contains("RATE_LIMITED");
    }

    @Test
    void countsEachClientAddressSeparately() throws Exception {
        login("203.0.113.5");
        login("203.0.113.5");

        assertThat(login("198.51.100.7").getStatus()).isEqualTo(200);
    }

    @Test
    void ignoresOtherRequests() throws Exception {
        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/auth/sessions/current");
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void doesNothingWhenTheLimitIsOff() throws Exception {
        LoginRateLimitFilter off = new LoginRateLimitFilter(
                new LoginRateLimitProperties(0, ""), JsonMapper.builder().build(), CLOCK);
        for (int i = 0; i < 20; i++) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", LoginRateLimitFilter.LOGIN_PATH);
            MockHttpServletResponse response = new MockHttpServletResponse();
            off.doFilter(request, response, new MockFilterChain());
            assertThat(response.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void usesThePeerAddressWithoutTheHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", LoginRateLimitFilter.LOGIN_PATH);
        request.setRemoteAddr("10.0.1.20");

        assertThat(filter.clientAddress(request)).isEqualTo("10.0.1.20");
    }

    private MockHttpServletResponse login(String clientIp) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", LoginRateLimitFilter.LOGIN_PATH);
        request.addHeader("X-Client-Ip", clientIp);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
