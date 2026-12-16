package com.demo.agentic;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AgenticJavaDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgenticJavaDemoApplication.class, args);
    }
}
