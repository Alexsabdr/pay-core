package com.paycore.outbox;

/** Where outbox events go. Throwing means "not delivered, try again later". */
public interface EventSink {

    void deliver(OutboxEvent event) throws Exception;
}
