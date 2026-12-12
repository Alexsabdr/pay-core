package com.paycore.api;

import com.paycore.account.AccountBlockedException;
import com.paycore.account.AccountLimitException;
import com.paycore.account.AccountNotFoundException;
import com.paycore.account.InsufficientFundsException;
import com.paycore.idempotency.IdempotencyKeyReusedException;
import com.paycore.idempotency.RequestInProgressException;
import com.paycore.transfer.IllegalTransferStateException;
import com.paycore.transfer.TransferNotFoundException;
import com.paycore.transfer.TransferRejectedException;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** RFC 9457 problem details with a stable "type" per error, so the client can branch on it. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({AccountNotFoundException.class, TransferNotFoundException.class})
    ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, "not-found", e.getMessage());
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail insufficientFunds(InsufficientFundsException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "insufficient-funds", "Недостаточно средств на счёте");
    }

    @ExceptionHandler({TransferRejectedException.class, AccountLimitException.class, IllegalArgumentException.class})
    ProblemDetail rejected(RuntimeException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "rejected", e.getMessage());
    }

    @ExceptionHandler(AccountBlockedException.class)
    ProblemDetail blocked(AccountBlockedException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "account-blocked", e.getMessage());
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ProblemDetail keyReused(IdempotencyKeyReusedException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "idempotency-key-reused", e.getMessage());
    }

    @ExceptionHandler({RequestInProgressException.class, IllegalTransferStateException.class})
    ProblemDetail conflict(RuntimeException e) {
        return problem(HttpStatus.CONFLICT, "conflict", e.getMessage());
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})
    ProblemDetail concurrentChange(RuntimeException e) {
        return problem(HttpStatus.CONFLICT, "concurrent-change", "Данные изменились, обновите страницу");
    }

    @ExceptionHandler(BadCredentialsException.class)
    ProblemDetail badCredentials(BadCredentialsException e) {
        return problem(HttpStatus.UNAUTHORIZED, "bad-credentials", e.getMessage());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail invalid(ConstraintViolationException e) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", e.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ProblemDetail missingHeader(MissingRequestHeaderException e) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-request", "Нужен заголовок " + e.getHeaderName());
    }

    private static ProblemDetail problem(HttpStatus status, String type, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("https://paycore.local/problems/" + type));
        return problem;
    }
}
