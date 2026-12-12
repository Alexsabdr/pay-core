package com.paycore.transfer;

/** A request that is valid JSON but cannot become a transfer: same account, other currency and so on. */
public class TransferRejectedException extends RuntimeException {

    public TransferRejectedException(String message) {
        super(message);
    }
}
