-- ============================================
-- TEST DATA INITIALIZATION - H2 Schema
-- ============================================

-- Create users table (from Entity definition)
CREATE TABLE IF NOT EXISTS users (
  id CHAR(36) NOT NULL PRIMARY KEY,
  username VARCHAR(50) NOT NULL UNIQUE,
  email VARCHAR(100) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  token_version INT NOT NULL DEFAULT 0,
  account_verified BOOLEAN NOT NULL DEFAULT FALSE,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  last_login TIMESTAMP,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted_at TIMESTAMP,
  failed_attemps INT NOT NULL DEFAULT 0,
  blocked_at TIMESTAMP,
  blocked_until TIMESTAMP
);

-- Create user_profiles table (referenced by User entity)
CREATE TABLE IF NOT EXISTS user_profiles (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  first_name VARCHAR(100),
  last_name VARCHAR(100),
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_profile FOREIGN KEY (user_id) REFERENCES users(id)
);

-- Create organizations table (for other relationships)
CREATE TABLE IF NOT EXISTS organizations (
  id CHAR(36) NOT NULL PRIMARY KEY,
  name VARCHAR(255) NOT NULL,
  slug VARCHAR(255) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_organizations (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  organization_id CHAR(36) NOT NULL,
  is_default BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  deleted_at TIMESTAMP,
  CONSTRAINT fk_user_org_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_user_org_org FOREIGN KEY (organization_id) REFERENCES organizations(id)
);

-- Insert real seeded MySQL user with tokenVersion=1
-- Matches Liquibase seeder user: admin / superadmin@sqasa.co
INSERT INTO users (
  id, 
  username, 
  email, 
  password, 
  token_version, 
  account_verified, 
  active
) VALUES (
  'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380b12',
  'admin',
  'superadmin@sqasa.co',
  '$2a$10$zjHz8pubgCoaWD.9QEXS5OjfqxpRUu9R7VsoYT6i3FxRD2atO6MIu', -- Seeded hash from Liquibase
  1,  -- CRITICAL: Must match JWT tokenVersion claim
  TRUE,
  TRUE
);

-- Insert test admin user
INSERT INTO users (
  id,
  username,
  email,
  password,
  token_version,
  account_verified,
  active
) VALUES (
  '550e8400-e29b-41d4-a716-446655440002',
  'admin-user',
  'admin@test.com',
  '$2a$10$N9qo8uLOickgx2ZMRZoMye',
  1,
  TRUE,
  TRUE
);

-- Insert default organization for seeded superadmin user
INSERT INTO organizations (
  id,
  name,
  slug,
  active
) VALUES (
  'org-test-default-001',
  'SQA Test Org',
  'sqa-test-org',
  TRUE
);

INSERT INTO user_organizations (
  id,
  user_id,
  organization_id,
  is_default
) VALUES (
  'uo-test-default-001',
  'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380b12',
  'org-test-default-001',
  TRUE
);

-- Create strategies table (for FEAT-03)
CREATE TABLE IF NOT EXISTS strategies (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  input_text LONGTEXT NOT NULL,
  status VARCHAR(50) NOT NULL DEFAULT 'GENERATED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_strategy_user FOREIGN KEY (user_id) REFERENCES users(id)
);

-- Create test automation execution related tables
CREATE TABLE IF NOT EXISTS test_automation_executions (
  id CHAR(36) NOT NULL PRIMARY KEY,
  user_id CHAR(36),
  status VARCHAR(50),
  created_at TIMESTAMP,
  executed_at TIMESTAMP,
  CONSTRAINT fk_exec_user FOREIGN KEY (user_id) REFERENCES users(id)
);

COMMIT;
