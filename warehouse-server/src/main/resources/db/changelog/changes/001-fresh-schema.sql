--liquibase formatted sql

--changeset hmd:001-fresh-schema
CREATE TABLE roles (
    id   UUID         PRIMARY KEY,
    code VARCHAR(32)  NOT NULL,
    name VARCHAR(128) NOT NULL,
    CONSTRAINT uk_roles_code UNIQUE (code)
);

CREATE TABLE users (
    id            UUID                     PRIMARY KEY,
    username      VARCHAR(255)             NOT NULL,
    password      VARCHAR(255)             NOT NULL,
    full_name     VARCHAR(255)             NOT NULL,
    status        VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    last_login_at TIMESTAMP WITH TIME ZONE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by    VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by    VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE user_roles (
    user_id UUID NOT NULL,
    role_id UUID NOT NULL,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
);

CREATE TABLE layouts (
    id                       UUID                     PRIMARY KEY,
    name                     VARCHAR(128)             NOT NULL,
    matrix                   JSONB                    NOT NULL,
    vehicle_start_pos_x      INTEGER                  NOT NULL,
    vehicle_start_pos_y      INTEGER                  NOT NULL,
    vehicle_drop_pos_x       INTEGER                  NOT NULL,
    vehicle_drop_pos_y       INTEGER                  NOT NULL,
    vehicle_area_width       INTEGER                  NOT NULL,
    vehicle_area_height      INTEGER                  NOT NULL,
    vehicle_cell_moving_time DOUBLE PRECISION         NOT NULL DEFAULT 0,
    vehicle_picking_time     DOUBLE PRECISION         NOT NULL DEFAULT 0,
    created_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by               VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by               VARCHAR(64)              NOT NULL DEFAULT 'system'
);

CREATE UNIQUE INDEX uk_layouts_name_lower ON layouts (lower(name));

CREATE TABLE blocks (
    id                 UUID                     PRIMARY KEY,
    layout_id          UUID                     NOT NULL,
    root_x_coordinate  INTEGER                  NOT NULL,
    root_y_coordinate  INTEGER                  NOT NULL,
    direction          VARCHAR(32)              NOT NULL,
    number_of_shelf    INTEGER                  NOT NULL,
    block_order        INTEGER                  NOT NULL,
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by         VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by         VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT fk_blocks_layout FOREIGN KEY (layout_id) REFERENCES layouts(id) ON DELETE CASCADE,
    CONSTRAINT uk_blocks_layout_order UNIQUE (layout_id, block_order),
    CONSTRAINT ck_blocks_direction CHECK (direction IN ('VERTICAL', 'HORIZONTAL'))
);

CREATE INDEX idx_blocks_layout_order ON blocks (layout_id, block_order);

CREATE TABLE products (
    id          UUID                     PRIMARY KEY,
    sku         VARCHAR(64)              NOT NULL,
    name        VARCHAR(255)             NOT NULL,
    description TEXT,
    unit        VARCHAR(32)              NOT NULL DEFAULT 'pcs',
    quantity    INTEGER                  NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by  VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by  VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT uk_products_sku UNIQUE (sku)
);

CREATE TABLE cartons (
    id           UUID                     PRIMARY KEY,
    sku          VARCHAR(64)              NOT NULL,
    quantity     INTEGER                  NOT NULL,
    block_order  INTEGER                  NOT NULL,
    shelf_order  INTEGER                  NOT NULL,
    cell_order   INTEGER                  NOT NULL,
    cell_level   INTEGER                  NOT NULL,
    coordinate_x INTEGER,
    coordinate_y INTEGER,
    coordinate_z INTEGER,
    layout_id    UUID,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by   VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by   VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT fk_cartons_layout FOREIGN KEY (layout_id) REFERENCES layouts(id) ON DELETE CASCADE
);

CREATE INDEX idx_cartons_sku ON cartons (sku);
CREATE INDEX idx_cartons_loc ON cartons (block_order, shelf_order, cell_order, cell_level);
CREATE INDEX idx_cartons_layout ON cartons (layout_id);

CREATE TABLE vehicles (
    id                      UUID                     PRIMARY KEY,
    code                    VARCHAR(32)              NOT NULL,
    status                  VARCHAR(32)              NOT NULL DEFAULT 'AVAILABLE',
    start_pos_x             INTEGER                  NOT NULL,
    start_pos_y             INTEGER                  NOT NULL,
    max_speed_cells_per_sec DOUBLE PRECISION,
    layout_id               UUID                     NOT NULL,
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by              VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by              VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT fk_vehicles_layout FOREIGN KEY (layout_id) REFERENCES layouts(id) ON DELETE CASCADE,
    CONSTRAINT uk_vehicles_layout_code UNIQUE (layout_id, code),
    CONSTRAINT ck_vehicles_status CHECK (status IN ('AVAILABLE', 'PICKING', 'MAINTENANCE', 'OFFLINE'))
);

CREATE INDEX idx_vehicles_layout ON vehicles (layout_id);

CREATE TABLE waves (
    id                               UUID                     PRIMARY KEY,
    code                             VARCHAR(64),
    status                           VARCHAR(32)              NOT NULL DEFAULT 'DRAFT',
    number_of_orders                 INTEGER                  NOT NULL DEFAULT 0,
    source                           VARCHAR(32)              NOT NULL DEFAULT 'MANUAL',
    estimated_picking_time           DOUBLE PRECISION         NOT NULL DEFAULT 0,
    avg_order_completion_time        DOUBLE PRECISION         NOT NULL DEFAULT 0,
    estimated_vehicles_stopping_time DOUBLE PRECISION         NOT NULL DEFAULT 0,
    layout_id                        UUID,
    created_at                       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at                       TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by                       VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by                       VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT uk_waves_code UNIQUE (code),
    CONSTRAINT fk_waves_layout FOREIGN KEY (layout_id) REFERENCES layouts(id) ON DELETE CASCADE,
    CONSTRAINT ck_waves_status CHECK (status IN ('DRAFT', 'PLANNING', 'READY', 'EXECUTING', 'FULFILLED', 'FAILED')),
    CONSTRAINT ck_waves_source CHECK (source IN ('MANUAL', 'AUTO'))
);

CREATE INDEX idx_waves_status ON waves (status, created_at DESC);
CREATE INDEX idx_waves_layout ON waves (layout_id);

CREATE TABLE wave_vehicles (
    wave_id    UUID NOT NULL,
    vehicle_id UUID NOT NULL,
    PRIMARY KEY (wave_id, vehicle_id),
    CONSTRAINT fk_wave_vehicles_wave FOREIGN KEY (wave_id) REFERENCES waves(id) ON DELETE CASCADE,
    CONSTRAINT fk_wave_vehicles_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE
);

CREATE INDEX idx_wave_vehicles_vehicle ON wave_vehicles (vehicle_id);

CREATE TABLE orders (
    id           UUID                     PRIMARY KEY,
    code         VARCHAR(64)              NOT NULL,
    arrival_time TIMESTAMP WITH TIME ZONE NOT NULL,
    status       VARCHAR(32)              NOT NULL DEFAULT 'PENDING',
    wave_id      UUID,
    layout_id    UUID,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by   VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by   VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT uk_orders_code UNIQUE (code),
    CONSTRAINT fk_orders_wave FOREIGN KEY (wave_id) REFERENCES waves(id),
    CONSTRAINT fk_orders_layout FOREIGN KEY (layout_id) REFERENCES layouts(id) ON DELETE CASCADE,
    CONSTRAINT ck_orders_status CHECK (status IN ('PENDING', 'PROCESSING', 'FULFILLED', 'CANCELLED'))
);

CREATE INDEX idx_orders_status_arrival ON orders (status, arrival_time);
CREATE INDEX idx_orders_wave ON orders (wave_id);
CREATE INDEX idx_orders_layout ON orders (layout_id);

CREATE TABLE order_lines (
    id       UUID        PRIMARY KEY,
    order_id UUID        NOT NULL,
    sku      VARCHAR(64) NOT NULL,
    quantity INTEGER     NOT NULL,
    CONSTRAINT fk_order_lines_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    CONSTRAINT ck_order_lines_quantity CHECK (quantity > 0)
);

CREATE INDEX idx_order_lines_order ON order_lines (order_id);

CREATE TABLE jobs_previews (
    id                              UUID                     PRIMARY KEY,
    wave_id                         UUID                     NOT NULL,
    without_collision_handling_data JSONB                    NOT NULL,
    algo_details                    JSONB,
    active                          BOOLEAN                  NOT NULL DEFAULT TRUE,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by                      VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by                      VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT fk_jobs_previews_wave FOREIGN KEY (wave_id) REFERENCES waves(id) ON DELETE CASCADE
);

CREATE INDEX idx_jobs_previews_wave ON jobs_previews (wave_id, active);

CREATE TABLE jobs (
    id          UUID                     PRIMARY KEY,
    wave_id     UUID                     NOT NULL,
    vehicle_id  UUID                     NOT NULL,
    status      VARCHAR(32)              NOT NULL DEFAULT 'PROCESSING',
    algo        VARCHAR(16),
    cartons     JSONB,
    steps       JSONB,
    conflicts   JSONB,
    is_active   BOOLEAN                  NOT NULL DEFAULT TRUE,
    started_at  TIMESTAMP WITH TIME ZONE,
    finished_at TIMESTAMP WITH TIME ZONE,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by  VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by  VARCHAR(64)              NOT NULL DEFAULT 'system',
    CONSTRAINT fk_jobs_wave FOREIGN KEY (wave_id) REFERENCES waves(id) ON DELETE CASCADE,
    CONSTRAINT fk_jobs_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles(id),
    CONSTRAINT ck_jobs_status CHECK (status IN ('PROCESSING', 'FULFILLED', 'CANCELLED'))
);

CREATE INDEX idx_jobs_wave_active ON jobs (wave_id, is_active);
CREATE INDEX idx_jobs_vehicle_active ON jobs (vehicle_id, is_active);

CREATE TABLE scheduler_policies (
    id                    UUID                     PRIMARY KEY,
    enabled               BOOLEAN                  NOT NULL DEFAULT FALSE,
    max_orders_per_wave   INTEGER                  NOT NULL DEFAULT 10,
    max_vehicles_per_wave INTEGER                  NOT NULL DEFAULT 4,
    auto_preview          BOOLEAN                  NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by            VARCHAR(64)              NOT NULL DEFAULT 'system',
    updated_by            VARCHAR(64)              NOT NULL DEFAULT 'system'
);

CREATE INDEX idx_scheduler_policies_created ON scheduler_policies (created_at DESC);
