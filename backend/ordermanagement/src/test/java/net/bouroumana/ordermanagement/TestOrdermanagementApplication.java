package net.bouroumana.ordermanagement;

import org.springframework.boot.SpringApplication;

public class TestOrdermanagementApplication {

	public static void main(String[] args) {
		SpringApplication.from(OrdermanagementApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
