import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ContaDAO {

    public void inserir(ContaCorrente conta) {
        String sql = "INSERT INTO contas (numero, titular, saldo) VALUES (?, ?, ?)";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setInt(1, conta.getNumero());
            stmt.setString(2, conta.getTitular());
            stmt.setDouble(3, conta.getSaldo());
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("Erro ao inserir conta: " + e.getMessage());
        }
    }

    public List<ContaCorrente> listar() {
        List<ContaCorrente> contas = new ArrayList<>();
        String sql = "SELECT numero, titular, saldo FROM contas";
        try (Connection conexao = Conexao.abrir();
             Statement stmt = conexao.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                contas.add(new ContaCorrente(
                        rs.getInt("numero"),
                        rs.getString("titular"),
                        rs.getDouble("saldo")));
            }
        } catch (SQLException e) {
            System.out.println("Erro ao listar contas: " + e.getMessage());
        }
        return contas;
    }

    public ContaCorrente buscarPorNumero(int numero) {
        String sql = "SELECT numero, titular, saldo FROM contas WHERE numero = ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setInt(1, numero);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return new ContaCorrente(
                            rs.getInt("numero"),
                            rs.getString("titular"),
                            rs.getDouble("saldo"));
                }
            }
        } catch (SQLException e) {
            System.out.println("Erro ao buscar conta: " + e.getMessage());
        }
        return null;
    }

    public void atualizarSaldo(int numero, double novoSaldo) {
        String sql = "UPDATE contas SET saldo = ? WHERE numero = ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setDouble(1, novoSaldo);
            stmt.setInt(2, numero);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("Erro ao atualizar saldo: " + e.getMessage());
        }
    }

    // Consulta usada pelo atendimento remoto. A excecao permite ao servidor
    // diferenciar falha de banco de dados de uma conta inexistente.
    public double consultarSaldo(int numero) throws SQLException {
        String sql = "SELECT saldo FROM contas WHERE numero = ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setInt(1, numero);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("saldo");
                }
                throw new SQLException("Conta nao encontrada.");
            }
        }
    }

    // A operacao e feita diretamente no banco para evitar lost update.
    public void depositar(int numero, double valor) throws SQLException {
        validarValor(valor, "deposito");

        String sql = "UPDATE contas SET saldo = saldo + ? WHERE numero = ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setDouble(1, valor);
            stmt.setInt(2, numero);

            if (stmt.executeUpdate() == 0) {
                throw new SQLException("Conta nao encontrada.");
            }
        }
    }

    // O saldo e verificado e debitado na mesma instrucao SQL.
    public void sacar(int numero, double valor) throws SQLException {
        validarValor(valor, "saque");

        String sql = "UPDATE contas SET saldo = saldo - ? "
                + "WHERE numero = ? AND saldo >= ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setDouble(1, valor);
            stmt.setInt(2, numero);
            stmt.setDouble(3, valor);

            if (stmt.executeUpdate() == 0) {
                // Se a consulta nao encontrar a conta, propaga "Conta nao encontrada".
                consultarSaldo(numero);
                throw new SQLException("Saldo insuficiente.");
            }
        }
    }

    private void validarValor(double valor, String operacao) throws SQLException {
        if (!Double.isFinite(valor) || valor <= 0) {
            throw new SQLException("O valor do " + operacao + " deve ser positivo.");
        }
    }

    public void transferir(int numeroOrigem, int numeroDestino, double valor, TarifaStrategy estrategia) throws SQLException {
        if (valor <= 0) {
            throw new SQLException("Valor da transferencia deve ser maior que zero.");
        }
        if (numeroOrigem == numeroDestino) {
            throw new SQLException("Conta de origem e destino nao podem ser a mesma.");
        }

        double tarifa = new TarifaService().calcularTarifa(estrategia, valor);
        double totalDebito = valor + tarifa;

        String sqlDebitar = "UPDATE contas SET saldo = saldo - ? WHERE numero = ? AND saldo >= ?";
        String sqlCreditar = "UPDATE contas SET saldo = saldo + ? WHERE numero = ?";

        Connection conexao = null;
        try {
            conexao = Conexao.abrir();
            conexao.setAutoCommit(false);

            try (PreparedStatement stmtDebito = conexao.prepareStatement(sqlDebitar)) {
                stmtDebito.setDouble(1, totalDebito);
                stmtDebito.setInt(2, numeroOrigem);
                stmtDebito.setDouble(3, totalDebito);
                int linhas = stmtDebito.executeUpdate();
                if (linhas == 0) {
                    throw new SQLException("Saldo insuficiente (valor + tarifa de R$ " + tarifa + ") ou conta de origem inexistente.");
                }
            }

            try (PreparedStatement stmtCredito = conexao.prepareStatement(sqlCreditar)) {
                stmtCredito.setDouble(1, valor);
                stmtCredito.setInt(2, numeroDestino);
                int linhas = stmtCredito.executeUpdate();
                if (linhas == 0) {
                    throw new SQLException("Conta de destino inexistente.");
                }
            }

            new TransferenciaDAO().inserir(conexao, new Transferencia(numeroOrigem, numeroDestino, valor, tarifa));
            conexao.commit();
        } catch (SQLException e) {
            if (conexao != null) {
                conexao.rollback();
            }
            throw e;
        } finally {
            if (conexao != null) {
                conexao.setAutoCommit(true);
                Conexao.fechar(conexao);
            }
        }
    }

    public void remover(int numero) {
        String sql = "DELETE FROM contas WHERE numero = ?";
        try (Connection conexao = Conexao.abrir();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setInt(1, numero);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("Erro ao remover conta: " + e.getMessage());
        }
    }
}
