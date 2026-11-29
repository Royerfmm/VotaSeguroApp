package com.votaseguro.voterregistry.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.voterregistry.adapter.in.web.TransactionIdFilter;
import io.micrometer.common.KeyValue;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class TransactionIdObservationConventionTest {

    private final TransactionIdObservationConvention convention = new TransactionIdObservationConvention();

    @Test
    void addsTransactionIdToTheSpan() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/test");
        request.setAttribute(TransactionIdFilter.ATTRIBUTE, "txn-12345678");
        ServerRequestObservationContext context =
                new ServerRequestObservationContext(request, new MockHttpServletResponse());

        assertThat(convention.getHighCardinalityKeyValues(context))
                .contains(KeyValue.of(TransactionIdObservationConvention.KEY, "txn-12345678"));
    }

    @Test
    void skipsTheKeyWhenTheRequestHasNoTransactionId() {
        ServerRequestObservationContext context = new ServerRequestObservationContext(
                new MockHttpServletRequest("GET", "/v1/test"), new MockHttpServletResponse());

        assertThat(convention.getHighCardinalityKeyValues(context))
                .noneMatch(value -> value.getKey().equals(TransactionIdObservationConvention.KEY));
    }
}
