package com.loadpulse.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LoadpulseApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(LoadpulseApiApplication.class, args);
	}

}
