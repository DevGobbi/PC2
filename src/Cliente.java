import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class Cliente {

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int porta = 5000;

        if (args.length > 1) {
            try {
                porta = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                System.out.println("Porta invalida.");
                return;
            }
        }

        try (Socket socket = new Socket(host, porta);
             BufferedReader entrada = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter saida = new PrintWriter(socket.getOutputStream(), true,
                     StandardCharsets.UTF_8);
             Scanner teclado = new Scanner(System.in)) {

            System.out.println("Conectado ao servidor bancario " + host + ":" + porta);
            System.out.println("Comandos: SALDO|1001, DEPOSITAR|1001|100, SACAR|1001|50, SAIR");

            while (true) {
                System.out.print("> ");
                String comando = teclado.nextLine();

                saida.println(comando);
                String resposta = entrada.readLine();

                if (resposta == null) {
                    System.out.println("Servidor encerrou a conexao.");
                    break;
                }

                System.out.println(resposta);

                if (comando.trim().equalsIgnoreCase("SAIR")) {
                    break;
                }
            }
        } catch (IOException e) {
            System.out.println("Nao foi possivel conectar ao servidor: " + e.getMessage());
            System.out.println("Confira se o servidor esta ativo e se a porta esta correta.");
        }
    }
}
