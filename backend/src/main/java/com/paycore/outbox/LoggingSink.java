package com.paycore.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Used when no webhook URL is configured: local development and tests. */
public class LoggingSink implements EventSink {

    private static final Logger log = LoggerFactory.getLogger(LoggingSink.class);

    @Override
    public void deliver(OutboxEvent event) {
        log.info("event {} {} {}", event.getId(), event.getType(), event.getPayload());
    }
}
