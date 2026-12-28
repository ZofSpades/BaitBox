CREATE TABLE employees (
    id VARCHAR(16) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    department VARCHAR(64) NOT NULL,
    title VARCHAR(100) NOT NULL,
    email VARCHAR(128) NOT NULL
);

CREATE TABLE salary (
    employee_id VARCHAR(16) PRIMARY KEY,
    base_salary INT NOT NULL,
    bonus INT NOT NULL,
    review_ref VARCHAR(64) NOT NULL
);

CREATE TABLE customers (
    id VARCHAR(16) PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(128) NOT NULL,
    country VARCHAR(64) NOT NULL
);

CREATE TABLE invoices (
    id VARCHAR(16) PRIMARY KEY,
    customer_id VARCHAR(16) NOT NULL,
    invoice_no VARCHAR(32) NOT NULL,
    quarter VARCHAR(4) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    status VARCHAR(16) NOT NULL,
    due_date DATE NOT NULL,
    notes VARCHAR(1000)
);
