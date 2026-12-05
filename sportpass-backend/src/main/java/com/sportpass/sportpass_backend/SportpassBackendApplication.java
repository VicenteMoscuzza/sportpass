package com.sportpass.sportpass_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.sportpass.sportpass_backend")
@EnableAsync
@EnableScheduling

public class SportpassBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(SportpassBackendApplication.class, args);
	}

}