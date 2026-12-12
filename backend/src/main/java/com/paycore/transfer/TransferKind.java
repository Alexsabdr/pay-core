package com.paycore.transfer;

public enum TransferKind {
    /** Between two customer accounts. */
    P2P,
    /** Money coming in from the bank's settlement account. */
    DEPOSIT
}
