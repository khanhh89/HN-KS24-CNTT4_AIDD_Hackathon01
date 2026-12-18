package com.deskhub.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class BookingExtensionSchemaInitializer implements ApplicationRunner {
  private final JdbcTemplate jdbcTemplate;

  public BookingExtensionSchemaInitializer(JdbcTemplate jdbcTemplate) {
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public void run(ApplicationArguments args) {
    jdbcTemplate.execute(
        """
        CREATE TABLE IF NOT EXISTS booking_extensions (
          id BIGINT AUTO_INCREMENT PRIMARY KEY,
          booking_id BIGINT NOT NULL,
          previous_end_date DATE NOT NULL,
          new_end_date DATE NOT NULL,
          extra_days INT NOT NULL,
          fee BIGINT NOT NULL,
          extended_date DATE NOT NULL
        )
        """);
  }
}
