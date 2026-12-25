package com.example.ebankservice;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.serivces.BankAccountService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
@EnableFeignClients
public class EbankServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbankServiceApplication.class, args);
    }
    @Bean
    @Profile("!prod")
    CommandLineRunner commandLineRunner(BankAccountService bankAccountService){
        return  args -> {
            for (int i = 1; i <=3; i++) {
                for (int j = 0; j <5 ; j++) {
                    bankAccountService.saveBankAccount(BankAccount.builder()
                                    .balance(java.math.BigDecimal.valueOf(Math.random()*10000).setScale(2, java.math.RoundingMode.HALF_UP))
                                    .type(Math.random()>0.5?"CURRENT_ACCOUNT":"SAVING_ACCOUNT")
                                    .customerID(Long.valueOf(i))


                            .build());
                }
            }
        };
    }
}
