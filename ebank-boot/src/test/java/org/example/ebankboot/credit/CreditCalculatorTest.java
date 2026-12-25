package org.example.ebankboot.credit;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreditCalculatorTest {
    private CreditPolicy policy(String rate) { return new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, rate, "MAD"); }

    @Test void zeroRateProducesEqualPaymentsAndZeroInterest() {
        var quote = new CreditCalculator(policy("0")).quote(new BigDecimal("12000.00"), 12);
        assertThat(quote.monthlyPayment()).isEqualByComparingTo("1000.00");
        assertThat(quote.totalInterest()).isEqualByComparingTo("0.00");
        assertThat(quote.schedule().getLast().remaining()).isEqualByComparingTo("0.00");
    }

    @Test void roundingAdjustsFinalPaymentToClearPrincipal() {
        var quote = new CreditCalculator(policy("4.5")).quote(new BigDecimal("5000.00"), 84);
        assertThat(quote.totalRepayment()).isEqualByComparingTo(quote.capital().add(quote.totalInterest()));
        assertThat(quote.schedule().getLast().remaining()).isEqualByComparingTo("0.00");
        assertThat(quote.schedule()).hasSize(84);
    }

    @Test void rejectsOutOfPolicyAmountsAndDurations() {
        var calculator = new CreditCalculator(policy("4.5"));
        assertThatThrownBy(() -> calculator.quote(new BigDecimal("4999"), 12)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> calculator.quote(new BigDecimal("5000"), 85)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void refusesToInventMissingRate() {
        assertThatThrownBy(() -> new CreditCalculator(policy("")).quote(new BigDecimal("5000"), 12))
                .isInstanceOf(IllegalStateException.class);
    }
}
