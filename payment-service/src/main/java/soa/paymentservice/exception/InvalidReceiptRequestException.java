package soa.paymentservice.exception;

public class InvalidReceiptRequestException extends RuntimeException {
    public InvalidReceiptRequestException(String message) {
        super(message);
    }
}
