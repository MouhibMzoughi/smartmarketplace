CREATE TABLE IF NOT EXISTS user_audit_logs (
  id BIGINT NOT NULL AUTO_INCREMENT,
  actor_email VARCHAR(255),
  target_user_id BIGINT NOT NULL,
  action VARCHAR(100) NOT NULL,
  old_value VARCHAR(255),
  new_value VARCHAR(255),
  details TEXT,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_user_audit_target FOREIGN KEY (target_user_id) REFERENCES users(id),
  INDEX idx_user_audit_target (target_user_id),
  INDEX idx_user_audit_created (created_at)
);
