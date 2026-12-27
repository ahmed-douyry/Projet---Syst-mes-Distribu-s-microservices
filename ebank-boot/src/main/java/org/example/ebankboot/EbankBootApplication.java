package org.example.ebankboot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EbankBootApplication {

    public static void main(String[] args) {
        SpringApplication.run(EbankBootApplication.class, args);
    }

}
