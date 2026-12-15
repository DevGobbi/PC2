import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicInteger;

public class Servidor {

    private static final int PORTA = 5000;

    public static void main(String[] args) {
        int porta = PORTA;
        if (args.length > 0) {
            try {
                porta = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Porta invalida. Usando " + PORTA + ".");
                porta = PORTA;
            }
        }

        // IMPORTANTE: uma unica instancia compartilhada entre todas as Threads.
        BancoService banco = new BancoService();
        AtomicInteger contadorClientes = new AtomicInteger(0);

        try (ServerSocket servidor = new ServerSocket(porta)) {
            System.out.println("Servidor bancario iniciado na porta " + porta + ".");
            System.out.println("Aguardando clientes...");

            while (true) {
                // accept() bloqueia ate um cliente estabelecer conexao.
                Socket socket = servidor.accept();
                int id = contadorClientes.incrementAndGet();

                ClienteHandler atendimento = new ClienteHandler(socket, banco);
                Thread thread = new Thread(atendimento, "cliente-" + id);
                thread.start();

                System.out.println("Atendimento iniciado na Thread " + thread.getName());
            }
        } catch (IOException e) {
            System.out.println("Erro no servidor: " + e.getMessage());
        }
    }
}
