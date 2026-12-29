-- Optional explicit schema; Hibernate ddl-auto=update also creates this table on startup.
-- Run after the original init.sql. Do not invent historical rows for seeded extension totals.
USE cargo_db;
CREATE TABLE IF NOT EXISTS booking_extensions (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  booking_id BIGINT NOT NULL,
  old_end_date DATE NOT NULL,
  new_end_date DATE NOT NULL,
  added_days INT NOT NULL,
  fee INT NOT NULL,
  created_at DATE NOT NULL,
  INDEX idx_extension_booking (booking_id)
);
