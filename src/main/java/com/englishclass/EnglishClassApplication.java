package com.englishclass;

import com.englishclass.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class EnglishClassApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnglishClassApplication.class, args);
    }
}
