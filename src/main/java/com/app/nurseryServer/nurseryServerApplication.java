package com.app.nurseryServer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class nurseryServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(nurseryServerApplication.class, args);
    }

}
