package com.paycore.account;

public enum AccountKind {
    /** A customer's account: can never go below zero. */
    CLIENT,
    /** The bank's settlement account: the source of deposits, allowed to go negative. */
    SYSTEM
}
