import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;

/*
 * Trata uma conexao de cliente. Cada objeto roda em uma Thread independente.
 *
 * Protocolo:
 * SALDO|numero
 * DEPOSITAR|numero|valor
 * SACAR|numero|valor
 * SAIR
 */
public class ClienteHandler implements Runnable {

    private final Socket socket;
    private final BancoService banco;

    public ClienteHandler(Socket socket, BancoService banco) {
        this.socket = socket;
        this.banco = banco;
    }

    @Override
    public void run() {
        System.out.println("Cliente conectado: " + socket.getRemoteSocketAddress());

        try (Socket conexao = socket;
             BufferedReader entrada = new BufferedReader(new InputStreamReader(
                     conexao.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter saida = new PrintWriter(conexao.getOutputStream(), true,
                     StandardCharsets.UTF_8)) {

            String linha;
            while ((linha = entrada.readLine()) != null) {
                if (linha.trim().equalsIgnoreCase("SAIR")) {
                    saida.println("OK|Conexao encerrada.");
                    break;
                }

                saida.println(processarComando(linha));
            }
        } catch (IOException e) {
            System.out.println("Conexao encerrada: " + e.getMessage());
        } finally {
            System.out.println("Cliente desconectado.");
        }
    }

    private String processarComando(String linha) {
        String[] partes = linha.trim().split("\\|", -1);

        try {
            if (partes.length == 2 && partes[0].equalsIgnoreCase("SALDO")) {
                int numero = Integer.parseInt(partes[1]);
                double saldo = banco.consultarSaldo(numero);
                return "OK|Saldo: R$ " + String.format(java.util.Locale.US, "%.2f", saldo);
            }

            if (partes.length == 3 && partes[0].equalsIgnoreCase("DEPOSITAR")) {
                int numero = Integer.parseInt(partes[1]);
                double valor = Double.parseDouble(partes[2]);
                banco.depositar(numero, valor);
                return "OK|Deposito realizado.";
            }

            if (partes.length == 3 && partes[0].equalsIgnoreCase("SACAR")) {
                int numero = Integer.parseInt(partes[1]);
                double valor = Double.parseDouble(partes[2]);
                banco.sacar(numero, valor);
                return "OK|Saque realizado.";
            }

            return "ERRO|Comando invalido. Use SALDO, DEPOSITAR, SACAR ou SAIR.";
        } catch (NumberFormatException e) {
            return "ERRO|Numero da conta ou valor invalido.";
        } catch (SQLException e) {
            return "ERRO|" + e.getMessage().replace('|', '/');
        }
    }
}
