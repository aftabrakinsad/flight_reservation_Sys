package frs.business.control;

import frs.business.domain.PaymentMethod;
import frs.util.Validation;

import java.util.ArrayList;
import java.util.List;

/** Raw payment-form input, validated before anything is sent to the (simulated) gateway. */
public class PaymentDetails {
    private final PaymentMethod method;
    private final String cardholderName;
    private final String cardNumberDigits;
    private final int expiryMonth;
    private final int expiryYear;
    private final String cvv;

    public PaymentDetails(PaymentMethod method, String cardholderName, String cardNumberRaw,
                           int expiryMonth, int expiryYear, String cvv) {
        this.method = method;
        this.cardholderName = cardholderName == null ? "" : cardholderName.trim();
        this.cardNumberDigits = cardNumberRaw == null ? "" : cardNumberRaw.replaceAll("[\\s-]", "");
        this.expiryMonth = expiryMonth;
        this.expiryYear = expiryYear;
        this.cvv = cvv == null ? "" : cvv.trim();
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (Validation.isBlank(cardholderName)) errors.add("Cardholder name is required.");
        if (!Validation.isValidCardNumber(cardNumberDigits)) errors.add("Card number is invalid.");
        if (!Validation.isValidExpiry(expiryMonth, expiryYear)) errors.add("Card expiry date is invalid or in the past.");
        if (!Validation.isValidCvv(cvv)) errors.add("CVV must be 3-4 digits.");
        return errors;
    }

    public String maskedLast4() {
        return cardNumberDigits.length() >= 4 ? cardNumberDigits.substring(cardNumberDigits.length() - 4) : cardNumberDigits;
    }

    public PaymentMethod getMethod() { return method; }
    public String getCardholderName() { return cardholderName; }
    public String getCardNumberDigits() { return cardNumberDigits; }
    public int getExpiryMonth() { return expiryMonth; }
    public int getExpiryYear() { return expiryYear; }
    public String getCvv() { return cvv; }
}
