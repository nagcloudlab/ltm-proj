package com.ltm;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

@RestController 
@RequestMapping("/hello")
public class HelloController {

    @Value("${ltm.location:unknown location}")
    private String ltmLocation;

    @RequestMapping(method = RequestMethod.GET)
    public String sayHello() {
        return "Hello, from " + ltmLocation;
    }
    
}
