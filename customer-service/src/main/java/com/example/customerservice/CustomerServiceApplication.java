package com.example.customerservice;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.services.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.List;

@SpringBootApplication
@EnableScheduling
public class CustomerServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomerServiceApplication.class, args);
	}
	@Bean
	@Profile("!prod")
	CommandLineRunner commandLineRunner(CustomerService customerService){
		return  args -> {
            List<Customer> demoCustomers = List.of(
                    Customer.builder().firstName("Client").lastName("Démo").email("client.demo@example.test").build(),
                    Customer.builder().firstName("Autre").lastName("Client").email("client.autre@example.test").build(),
                    Customer.builder().firstName("hicham").lastName("demo").email("hicham@gmail.com").build());
            demoCustomers.forEach(customerService::saveCustomer);
		};

	}
}
