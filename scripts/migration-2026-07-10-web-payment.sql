-- DrinkUp overseas web checkout order ledger.
-- Apply once to the production MySQL database before enabling Stripe webhooks.
-- provider_payment_id is unique so Stripe retries cannot grant membership twice.

CREATE TABLE IF NOT EXISTS web_payment_order (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  provider VARCHAR(32) NOT NULL,
  provider_payment_id VARCHAR(255) NOT NULL,
  plan_code VARCHAR(32) NOT NULL,
  amount_total BIGINT NULL,
  currency VARCHAR(8) NULL,
  granted_days INT NOT NULL,
  create_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_web_provider_payment_id (provider_payment_id),
  KEY idx_web_payment_user_id (user_id),
  KEY idx_web_payment_create_date (create_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
