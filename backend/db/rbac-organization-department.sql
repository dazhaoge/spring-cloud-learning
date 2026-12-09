-- Existing database migration for organization/department assignment.
-- Run once in HexHub against the account-service database before restarting account-service.
CREATE TABLE IF NOT EXISTS sys_organization (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(80) NOT NULL UNIQUE,
  name VARCHAR(120) NOT NULL,
  parent_id BIGINT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  KEY idx_sys_organization_parent_sort (parent_id, sort_order),
  CONSTRAINT fk_sys_organization_parent FOREIGN KEY (parent_id) REFERENCES sys_organization(id)
);

CREATE TABLE IF NOT EXISTS sys_department (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  organization_id BIGINT NOT NULL,
  parent_id BIGINT NULL,
  code VARCHAR(80) NOT NULL,
  name VARCHAR(120) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 1,
  UNIQUE KEY uk_sys_department_org_code (organization_id, code),
  KEY idx_sys_department_parent_sort (organization_id, parent_id, sort_order),
  CONSTRAINT fk_sys_department_organization FOREIGN KEY (organization_id) REFERENCES sys_organization(id),
  CONSTRAINT fk_sys_department_parent FOREIGN KEY (parent_id) REFERENCES sys_department(id)
);

INSERT IGNORE INTO sys_organization (id, code, name, parent_id, sort_order, enabled)
VALUES (1, 'LEARNING', '学习示例组织', NULL, 0, 1);

INSERT IGNORE INTO sys_department (id, organization_id, parent_id, code, name, sort_order, enabled)
VALUES (1, 1, NULL, 'ENGINEERING', '研发部', 0, 1);

ALTER TABLE demo_user
  ADD COLUMN organization_id BIGINT NULL,
  ADD COLUMN department_id BIGINT NULL,
  ADD KEY idx_demo_user_org_department (organization_id, department_id),
  ADD CONSTRAINT fk_demo_user_organization FOREIGN KEY (organization_id) REFERENCES sys_organization(id),
  ADD CONSTRAINT fk_demo_user_department FOREIGN KEY (department_id) REFERENCES sys_department(id);

UPDATE demo_user
SET organization_id = 1, department_id = 1
WHERE organization_id IS NULL AND department_id IS NULL;
