package ch.giuruss.boatapp;

import org.springframework.boot.SpringApplication;

public class TestBoatAppApplication {

	public static void main(String[] args) {
		SpringApplication.from(BoatAppApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
