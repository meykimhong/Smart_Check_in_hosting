package com.uc.systemcheckin;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SystemCheckInApplication {

    public static void main(String[] args) {

        TimeZone.setDefault(
            TimeZone.getTimeZone("Asia/Phnom_Penh")
        );

        SpringApplication.run(
            SystemCheckInApplication.class, args
        );
    }
}