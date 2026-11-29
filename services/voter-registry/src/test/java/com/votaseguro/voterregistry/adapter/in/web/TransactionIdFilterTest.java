package com.votaseguro.voterregistry.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TransactionIdFilterTest {

    private final TransactionIdFilter filter = new TransactionIdFilter();

    @Test
    void reusesValidIncomingTransactionId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TransactionIdFilter.HEADER, "abc-12345-def");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TransactionIdFilter.HEADER)).isEqualTo("abc-12345-def");
        assertThat(request.getAttribute(TransactionIdFilter.ATTRIBUTE)).isEqualTo("abc-12345-def");
    }

    @Test
    void generatesTransactionIdWhenHeaderIsMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TransactionIdFilter.HEADER)).hasSize(36);
    }

    @Test
    void replacesMalformedTransactionId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TransactionIdFilter.HEADER, "bad id; drop table");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TransactionIdFilter.HEADER)).isNotEqualTo("bad id; drop table").hasSize(36);
    }
}
