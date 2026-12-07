package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController 
public class GreetServiceApplication {

	@GetMapping("/greet-me/{name}")
	public String greetMe(@PathVariable String name) {
		return "Hello, " + name + "!";
	}

	public static void main(String[] args) {
		SpringApplication.run(GreetServiceApplication.class, args);
	}

}
