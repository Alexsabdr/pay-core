package com.paycore.transfer;

public class IllegalTransferStateException extends RuntimeException {

    public IllegalTransferStateException(TransferStatus current, String action) {
        super("Нельзя %s перевод в статусе %s".formatted(action, current));
    }
}
