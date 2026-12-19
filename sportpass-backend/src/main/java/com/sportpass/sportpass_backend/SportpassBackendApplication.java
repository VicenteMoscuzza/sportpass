package com.sportpass.sportpass_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication(scanBasePackages = "com.sportpass.sportpass_backend")
@EnableAsync
@EnableScheduling
public class SportpassBackendApplication {

	/**
	 * Las fechas se guardan como hora de Argentina (LocalDateTime) y el código usa LocalDateTime.now().
	 * Los servidores en la nube corren en UTC: sin esto, reservas, eventos "próximos" y el control
	 * de ingreso quedarían corridos 3 horas. Se puede cambiar con SPORTPASS_ZONA_HORARIA.
	 */
	public static final String ZONA_POR_DEFECTO = "America/Argentina/Buenos_Aires";

	public static void main(String[] args) {
		String zona = System.getenv().getOrDefault("SPORTPASS_ZONA_HORARIA", ZONA_POR_DEFECTO);
		TimeZone.setDefault(TimeZone.getTimeZone(zona));
		SpringApplication.run(SportpassBackendApplication.class, args);
	}

}
