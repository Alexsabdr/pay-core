package com.paycore.transfer;

public enum TransferStatus {
    /** Money is reserved on the sender's account; waiting for a fraud analyst. */
    PENDING_REVIEW,
    COMPLETED,
    DECLINED;

    public boolean isFinal() {
        return this != PENDING_REVIEW;
    }
}
