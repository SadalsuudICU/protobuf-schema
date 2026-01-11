package com.sadalsuud.tracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class ProtobufSchemaApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProtobufSchemaApplication.class, args);
    }

}
