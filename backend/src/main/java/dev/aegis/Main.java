package dev.aegis;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class Main {
  public static void main(String[] args) {
    SpringApplication.run(Main.class, args);
  }
}
