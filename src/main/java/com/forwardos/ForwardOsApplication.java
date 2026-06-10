package com.forwardos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ForwardOsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ForwardOsApplication.class, args);
    }
}
