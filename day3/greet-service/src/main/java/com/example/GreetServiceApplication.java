package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;


class Service{
	public void m(){
		System.out.println("Hello from Service.m()");
		
	}
}

@SpringBootApplication
@RestController 
public class GreetServiceApplication {

	Service service = null;

	@GetMapping("/greet-me/{name}")
	public String greetMe(@PathVariable String name) {
		service.m();
		return "Hi, " + name + "!";
	}

	public static void main(String[] args) {
		SpringApplication.run(GreetServiceApplication.class, args);
	}

}
