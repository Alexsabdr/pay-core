package com.paycore.transfer;

import java.util.UUID;

public class TransferNotFoundException extends RuntimeException {

    public TransferNotFoundException(UUID id) {
        super("Перевод не найден: " + id);
    }
}
