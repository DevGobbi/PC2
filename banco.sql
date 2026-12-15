CREATE DATABASE IF NOT EXISTS banco_digital;
USE banco_digital;

CREATE TABLE IF NOT EXISTS contas (
    numero INT PRIMARY KEY,
    titular VARCHAR(100) NOT NULL,
    saldo DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    CONSTRAINT chk_contas_saldo CHECK (saldo >= 0)
);

-- Contas de demonstracao. INSERT IGNORE evita duplicar os registros
-- e preserva o saldo caso o script seja executado novamente.
INSERT IGNORE INTO contas (numero, titular, saldo) VALUES
(1001, 'Conta de Teste 1', 1000.00),
(1002, 'Conta de Teste 2', 500.00);
