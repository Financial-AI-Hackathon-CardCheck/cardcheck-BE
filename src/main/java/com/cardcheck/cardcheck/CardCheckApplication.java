package com.cardcheck.cardcheck;

import com.cardcheck.cardcheck.config.CodefProperties;
import com.cardcheck.cardcheck.config.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, CodefProperties.class})
public class CardCheckApplication {

    public static void main(String[] args) {
        SpringApplication.run(CardCheckApplication.class, args);
    }

}
