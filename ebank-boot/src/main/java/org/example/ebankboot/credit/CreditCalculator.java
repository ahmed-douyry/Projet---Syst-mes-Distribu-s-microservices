package org.example.ebankboot.credit;

import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

@Service
public class CreditCalculator {
    private static final MathContext MC = MathContext.DECIMAL128;
    private final CreditPolicy policy;
    public CreditCalculator(CreditPolicy policy) { this.policy = policy; }

    public Quote quote(BigDecimal capital, int months) {
        policy.validate(capital, months);
        BigDecimal rate = policy.annualRate();
        if (rate == null) throw new IllegalStateException("Aucun taux de crédit n’est configuré. La simulation est indisponible.");
        if (rate.signum() < 0) throw new IllegalStateException("Le taux de crédit configuré est invalide.");
        BigDecimal monthlyRate = rate.divide(BigDecimal.valueOf(1200), MC);
        BigDecimal payment = monthlyRate.signum() == 0
                ? capital.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_EVEN)
                : capital.multiply(monthlyRate, MC).divide(BigDecimal.ONE.subtract(
                        BigDecimal.ONE.divide(BigDecimal.ONE.add(monthlyRate, MC).pow(months, MC), MC), MC), 2, RoundingMode.HALF_EVEN);
        List<Installment> schedule = new ArrayList<>(months);
        BigDecimal remaining = capital.setScale(2, RoundingMode.HALF_EVEN);
        BigDecimal totalInterest = BigDecimal.ZERO.setScale(2);
        BigDecimal totalPaid = BigDecimal.ZERO.setScale(2);
        for (int number = 1; number <= months; number++) {
            BigDecimal interest = remaining.multiply(monthlyRate, MC).setScale(2, RoundingMode.HALF_EVEN);
            BigDecimal principal = number == months ? remaining : payment.subtract(interest).min(remaining);
            BigDecimal due = principal.add(interest);
            remaining = remaining.subtract(principal);
            totalInterest = totalInterest.add(interest);
            totalPaid = totalPaid.add(due);
            schedule.add(new Installment(number, due, principal, interest, remaining));
        }
        return new Quote(capital, months, rate, payment, totalInterest, totalPaid, policy.currency(), schedule);
    }

    public record Installment(int number, BigDecimal payment, BigDecimal principal, BigDecimal interest, BigDecimal remaining) { }
    public record Quote(BigDecimal capital, int months, BigDecimal annualRate, BigDecimal monthlyPayment,
                        BigDecimal totalInterest, BigDecimal totalRepayment, String currency, List<Installment> schedule) { }
}
