package com.solvixon_healthcare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;

// @EnableAsync — IMPORTANT: iske bina @Async annotation (NotificationService
// me email bhejne ke liye use hoti hai) silently ignore ho jaata hai aur method
// SYNCHRONOUSLY chalta hai. Isi wajah se payment verify hone ke baad frontend ka
// "Processing" spinner tab tak atka rehta tha jab tak Gmail SMTP round-trip
// complete na ho jaaye — kabhi-kabhi bahut der tak ya hang ho jaata tha.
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