import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class AtendimentoIntegracaoTest {
    private static final String HOST = "127.0.0.1";
    private static final int PORTA = 5000;

    private static String comando(String texto) throws Exception {
        try (Socket socket = new Socket(HOST, PORTA);
             BufferedReader in = new BufferedReader(new InputStreamReader(
                     socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true,
                     StandardCharsets.UTF_8)) {
            socket.setSoTimeout(5000);
            out.println(texto);
            String resposta = in.readLine();
            if (resposta == null) throw new AssertionError("Servidor encerrou sem responder.");
            return resposta;
        }
    }

    private static void exigir(boolean condicao, String mensagem) {
        if (!condicao) throw new AssertionError(mensagem);
    }

    public static void main(String[] args) throws Exception {
        // Confirma conexoes independentes e consulta de contas distintas.
        String saldo1 = comando("SALDO|1001");
        String saldo2 = comando("SALDO|1002");
        exigir(saldo1.startsWith("OK|"), "Consulta da conta 1001 falhou: " + saldo1);
        exigir(saldo2.startsWith("OK|"), "Consulta da conta 1002 falhou: " + saldo2);

        // Quatro clientes disparam operacoes ao mesmo tempo na mesma conta.
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch pronto = new CountDownLatch(4);
        CountDownLatch disparar = new CountDownLatch(1);
        List<Future<String>> respostas = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            final String operacao = i < 2
                    ? "DEPOSITAR|1001|100"
                    : "SACAR|1001|700";
            respostas.add(pool.submit(() -> {
                pronto.countDown();
                if (!disparar.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Timeout aguardando disparo simultaneo.");
                }
                return comando(operacao);
            }));
        }

        exigir(pronto.await(5, TimeUnit.SECONDS), "Clientes nao ficaram prontos.");
        disparar.countDown();

        int depositosOk = 0;
        int saquesOk = 0;
        int saquesRecusados = 0;
        for (int i = 0; i < respostas.size(); i++) {
            String resposta = respostas.get(i).get(10, TimeUnit.SECONDS);
            if (i < 2) {
                exigir(resposta.startsWith("OK|"), "Deposito deveria ser aprovado: " + resposta);
                depositosOk++;
            } else if (resposta.startsWith("OK|")) {
                saquesOk++;
            } else if (resposta.startsWith("ERRO|")) {
                saquesRecusados++;
            }
        }
        pool.shutdownNow();

        exigir(depositosOk == 2, "Esperados 2 depositos aprovados.");
        exigir(saquesOk == 1, "Esperado exatamente 1 saque aprovado; obtido " + saquesOk);
        exigir(saquesRecusados == 1, "Esperado exatamente 1 saque recusado; obtido " + saquesRecusados);

        String saldoFinal = comando("SALDO|1001");
        exigir(saldoFinal.contains("500.00"),
                "Saldo final deveria ser R$ 500,00, resposta: " + saldoFinal);

        System.out.println("PASSOU: dois clientes consultaram contas distintas.");
        System.out.println("PASSOU: dois depositos e dois saques concorrentes.");
        System.out.println("PASSOU: saldo final consistente (R$ 500,00).");
    }
}
