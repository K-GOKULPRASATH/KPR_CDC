package com.kpr.pip.compiler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CompilerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompilerServiceApplication.class, args);
    }
}
