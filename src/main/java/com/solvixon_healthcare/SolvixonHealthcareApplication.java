package com.solvixon_healthcare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@ComponentScan(basePackages = {
    "com.solvixon_healthcare",
    "config",
    "controller",
    "service",
    "security",
    "repository",
    "entity",
    "dto",
    "exception"
})
public class SolvixonHealthcareApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolvixonHealthcareApplication.class, args);
    }
}