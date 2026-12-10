-- StockFácil: esquema inicial
CREATE TABLE businesses (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    sale_sequence BIGINT       NOT NULL DEFAULT 0,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE users (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id   BIGINT       NOT NULL,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_business FOREIGN KEY (business_id) REFERENCES businesses (id),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'EMPLOYEE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE refresh_tokens (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE categories (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id BIGINT      NOT NULL,
    name        VARCHAR(80) NOT NULL,
    active      BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  DATETIME(6) NOT NULL,
    updated_at  DATETIME(6) NOT NULL,
    CONSTRAINT uk_categories_name UNIQUE (business_id, name),
    CONSTRAINT fk_categories_business FOREIGN KEY (business_id) REFERENCES businesses (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE products (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id    BIGINT         NOT NULL,
    category_id    BIGINT         NULL,
    sku            VARCHAR(40)    NOT NULL,
    name           VARCHAR(150)   NOT NULL,
    description    VARCHAR(500)   NULL,
    purchase_price DECIMAL(12, 2) NOT NULL DEFAULT 0,
    sale_price     DECIMAL(12, 2) NOT NULL,
    stock          INT            NOT NULL DEFAULT 0,
    min_stock      INT            NOT NULL DEFAULT 0,
    active         BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at     DATETIME(6)    NOT NULL,
    updated_at     DATETIME(6)    NOT NULL,
    CONSTRAINT uk_products_sku UNIQUE (business_id, sku),
    CONSTRAINT fk_products_business FOREIGN KEY (business_id) REFERENCES businesses (id),
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_stock CHECK (stock >= 0),
    CONSTRAINT ck_products_min_stock CHECK (min_stock >= 0),
    CONSTRAINT ck_products_prices CHECK (purchase_price >= 0 AND sale_price >= 0),
    INDEX ix_products_name (business_id, name),
    INDEX ix_products_active (business_id, active)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE suppliers (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id  BIGINT       NOT NULL,
    name         VARCHAR(150) NOT NULL,
    contact_name VARCHAR(120) NULL,
    phone        VARCHAR(30)  NULL,
    email        VARCHAR(160) NULL,
    notes        VARCHAR(500) NULL,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   DATETIME(6)  NOT NULL,
    updated_at   DATETIME(6)  NOT NULL,
    CONSTRAINT uk_suppliers_name UNIQUE (business_id, name),
    CONSTRAINT fk_suppliers_business FOREIGN KEY (business_id) REFERENCES businesses (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE sales (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id BIGINT         NOT NULL,
    folio       BIGINT         NOT NULL,
    user_id     BIGINT         NOT NULL,
    subtotal    DECIMAL(14, 2) NOT NULL,
    total       DECIMAL(14, 2) NOT NULL,
    item_count  INT            NOT NULL,
    created_at  DATETIME(6)    NOT NULL,
    CONSTRAINT uk_sales_folio UNIQUE (business_id, folio),
    CONSTRAINT fk_sales_business FOREIGN KEY (business_id) REFERENCES businesses (id),
    CONSTRAINT fk_sales_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_sales_totals CHECK (subtotal >= 0 AND total >= 0),
    INDEX ix_sales_date (business_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE sale_items (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    sale_id      BIGINT         NOT NULL,
    product_id   BIGINT         NOT NULL,
    product_name VARCHAR(150)   NOT NULL,
    product_sku  VARCHAR(40)    NOT NULL,
    quantity     INT            NOT NULL,
    unit_price   DECIMAL(12, 2) NOT NULL,
    line_total   DECIMAL(14, 2) NOT NULL,
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT ck_sale_items_qty CHECK (quantity > 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE inventory_movements (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    business_id  BIGINT         NOT NULL,
    product_id   BIGINT         NOT NULL,
    type         VARCHAR(20)    NOT NULL,
    quantity     INT            NOT NULL,
    stock_before INT            NOT NULL,
    stock_after  INT            NOT NULL,
    reason       VARCHAR(255)   NOT NULL,
    unit_cost    DECIMAL(12, 2) NULL,
    supplier_id  BIGINT         NULL,
    sale_id      BIGINT         NULL,
    user_id      BIGINT         NOT NULL,
    created_at   DATETIME(6)    NOT NULL,
    CONSTRAINT fk_mov_business FOREIGN KEY (business_id) REFERENCES businesses (id),
    CONSTRAINT fk_mov_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_mov_supplier FOREIGN KEY (supplier_id) REFERENCES suppliers (id),
    CONSTRAINT fk_mov_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_mov_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_mov_type CHECK (type IN ('INITIAL', 'ENTRY', 'EXIT', 'SALE')),
    CONSTRAINT ck_mov_qty CHECK (quantity > 0),
    CONSTRAINT ck_mov_stock CHECK (stock_before >= 0 AND stock_after >= 0),
    INDEX ix_mov_date (business_id, created_at),
    INDEX ix_mov_product (product_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
