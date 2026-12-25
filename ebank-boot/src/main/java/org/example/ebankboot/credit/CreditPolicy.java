package org.example.ebankboot.credit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class CreditPolicy {
    private final BigDecimal minimum;
    private final BigDecimal maximum;
    private final int minimumMonths;
    private final int maximumMonths;
    private final BigDecimal annualRate;
    private final String currency;

    public CreditPolicy(@Value("${ebank.credit.min-amount}") BigDecimal minimum,
            @Value("${ebank.credit.max-amount}") BigDecimal maximum,
            @Value("${ebank.credit.min-months}") int minimumMonths,
            @Value("${ebank.credit.max-months}") int maximumMonths,
            @Value("${ebank.credit.annual-rate:}") String annualRate,
            @Value("${ebank.credit.currency:}") String currency) {
        this.minimum = minimum;
        this.maximum = maximum;
        this.minimumMonths = minimumMonths;
        this.maximumMonths = maximumMonths;
        this.annualRate = annualRate.isBlank() ? null : new BigDecimal(annualRate);
        this.currency = currency.isBlank() ? null : currency;
    }

    public void validate(BigDecimal amount, int months) {
        if (amount == null || amount.scale() > 2 || amount.compareTo(minimum) < 0 || amount.compareTo(maximum) > 0)
            throw new IllegalArgumentException("Le montant doit être compris entre " + minimum + " et " + maximum + ".");
        if (months < minimumMonths || months > maximumMonths)
            throw new IllegalArgumentException("La durée doit être comprise entre " + minimumMonths + " et " + maximumMonths + " mois.");
    }

    public Config config() { return new Config(minimum, maximum, minimumMonths, maximumMonths, annualRate, currency); }
    public BigDecimal annualRate() { return annualRate; }
    public String currency() { return currency; }
    public record Config(BigDecimal minAmount, BigDecimal maxAmount, int minMonths, int maxMonths, BigDecimal annualRate, String currency) { }
}
