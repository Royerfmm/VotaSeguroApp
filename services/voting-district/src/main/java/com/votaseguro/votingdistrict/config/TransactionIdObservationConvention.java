package com.votaseguro.votingdistrict.config;

import com.votaseguro.votingdistrict.adapter.in.web.TransactionIdFilter;
import io.micrometer.common.KeyValue;
import io.micrometer.common.KeyValues;
import org.springframework.http.server.observation.DefaultServerRequestObservationConvention;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.stereotype.Component;

/**
 * Adds the X-Transaction-Id of each request to its trace span, so a business operation can be found in
 * Grafana by the same id that is stored in transaction_log. It is a high-cardinality value: it goes to
 * traces only, never to metric labels.
 */
@Component
class TransactionIdObservationConvention extends DefaultServerRequestObservationConvention {

    static final String KEY = "transaction.id";

    @Override
    public KeyValues getHighCardinalityKeyValues(ServerRequestObservationContext context) {
        KeyValues values = super.getHighCardinalityKeyValues(context);
        Object transactionId = context.getCarrier().getAttribute(TransactionIdFilter.ATTRIBUTE);
        return transactionId == null ? values : values.and(KeyValue.of(KEY, transactionId.toString()));
    }
}
