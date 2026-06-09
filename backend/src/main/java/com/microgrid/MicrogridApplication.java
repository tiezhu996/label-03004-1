package com.microgrid;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.microgrid.mapper")
@EnableScheduling
@EnableAspectJAutoProxy
public class MicrogridApplication {
    public static void main(String[] args) {
        SpringApplication.run(MicrogridApplication.class, args);
    }
}
