package com.campussphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CampuSphereApplication {

    public static void main(String[] args) {
        SpringApplication.run(CampuSphereApplication.class, args);
    }
}
