--liquibase formatted sql

--changeset hmd:002-seed-roles
INSERT INTO roles (id, code, name) VALUES
    ('00000000-0000-0000-0000-000000000001', 'ADMIN', 'Administrator'),
    ('00000000-0000-0000-0000-000000000002', 'WAREHOUSE_MANAGER', 'Warehouse Manager'),
    ('00000000-0000-0000-0000-000000000003', 'OPERATOR', 'Operator');

--changeset hmd:002-seed-demo-users
INSERT INTO users (id, username, password, full_name, status, created_at, updated_at, created_by, updated_by) VALUES
    ('b0000000-0000-0000-0000-000000000001', 'admin',    '$2a$10$XLejoVWbR4JoHm0e/M6ASulOb8DUQC02gQ6ggHKewGH5y7cKJuU9S', 'Warehouse Admin',    'ACTIVE', NOW(), NOW(), 'liquibase', 'liquibase'),
    ('b0000000-0000-0000-0000-000000000002', 'manager',  '$2a$10$biUmxccNangWoEydrNQqSeQnJOGZnZUmtAjrGIJNg0QLCJQ4dlVP2', 'Warehouse Manager',  'ACTIVE', NOW(), NOW(), 'liquibase', 'liquibase'),
    ('b0000000-0000-0000-0000-000000000003', 'operator', '$2a$10$5J3JsVnro.lhj/RC3PTi.eBWlKUap2PQJxk2b34kV4LCAITgWwF3e', 'Warehouse Operator', 'ACTIVE', NOW(), NOW(), 'liquibase', 'liquibase');

INSERT INTO user_roles (user_id, role_id) VALUES
    ('b0000000-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001'),
    ('b0000000-0000-0000-0000-000000000002', '00000000-0000-0000-0000-000000000002'),
    ('b0000000-0000-0000-0000-000000000003', '00000000-0000-0000-0000-000000000003');
