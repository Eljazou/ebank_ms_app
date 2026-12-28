package com.example.customer_service;

import com.example.customer_service.entities.Customer;
import com.example.customer_service.services.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.List;

@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(CustomerService customerService) {
        return args -> {
            List<Customer> customerList = List.of(
                    Customer.builder().name("Sara Alaoui").email("client1@ebank.local").build(),
                    Customer.builder().name("Youssef Bennani").email("client2@ebank.local").build(),
                    Customer.builder().name("Imane").email("imane@gmail.com").build()
            );
            customerList.forEach(customerService::saveCustomer);
        };
    }

}
