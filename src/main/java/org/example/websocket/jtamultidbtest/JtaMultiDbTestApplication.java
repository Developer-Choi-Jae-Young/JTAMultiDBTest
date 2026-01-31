package org.example.websocket.jtamultidbtest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

@SpringBootApplication
public class JtaMultiDbTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(JtaMultiDbTestApplication.class, args);
    }

}
