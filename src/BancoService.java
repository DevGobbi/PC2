import java.sql.SQLException;

/*
 * Fachada das operacoes bancarias usada pela interface Swing e pelos clientes TCP.
 * Uma unica instancia deve ser compartilhada por todas as Threads do servidor.
 */
public class BancoService {

    private final ContaDAO dao;

    public BancoService() {
        this.dao = new ContaDAO();
    }

    public synchronized double consultarSaldo(int numero) throws SQLException {
        return dao.consultarSaldo(numero);
    }

    public synchronized void depositar(int numero, double valor) throws SQLException {
        dao.depositar(numero, valor);
    }

    public synchronized void sacar(int numero, double valor) throws SQLException {
        dao.sacar(numero, valor);
    }
}
