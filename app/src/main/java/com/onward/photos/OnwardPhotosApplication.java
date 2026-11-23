package com.onward.photos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OnwardPhotosApplication {
    public static void main(String[] args) {
        SpringApplication.run(OnwardPhotosApplication.class, args);
    }
}
