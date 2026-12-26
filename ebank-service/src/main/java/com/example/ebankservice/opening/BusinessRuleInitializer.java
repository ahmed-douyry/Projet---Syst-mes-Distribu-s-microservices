package com.example.ebankservice.opening;

import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BusinessRuleInitializer implements ApplicationRunner {
    private final BusinessRuleRepository rules;
    public BusinessRuleInitializer(BusinessRuleRepository rules) { this.rules = rules; }
    @Override @Transactional public void run(ApplicationArguments args) {
        Map.of("max-accounts-per-client", "5", "withdrawal-limit-mad", "5000.00", "transfer-limit-mad", "20000.00", "savings-interest-rate", "2.00")
                .forEach((key, value) -> rules.findById(key).orElseGet(() -> rules.save(new BusinessRule(key, value, "system"))));
    }
}
