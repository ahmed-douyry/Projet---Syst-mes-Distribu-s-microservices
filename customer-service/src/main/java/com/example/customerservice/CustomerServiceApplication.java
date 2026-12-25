package com.example.customerservice;

import com.example.customerservice.entities.Customer;
import com.example.customerservice.services.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

import java.util.List;

@SpringBootApplication
public class CustomerServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomerServiceApplication.class, args);
	}
	@Bean
	@Profile("!prod")
	CommandLineRunner commandLineRunner(CustomerService customerService){
		return  args -> {
            List<Customer> demoCustomers = List.of(
                    Customer.builder().name("Client Démo").email("client.demo@example.test").build(),
                    Customer.builder().name("Autre Client").email("client.autre@example.test").build(),
                    Customer.builder().name("hicham").email("hicham@gmail.com").build());
            demoCustomers.forEach(customerService::saveCustomer);
		};

	}
}
