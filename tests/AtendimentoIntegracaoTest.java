import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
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

    // Cada tarefa cria seu proprio BancoService/ContaDAO: nao compartilham synchronized.
    private static void executarDuasInstanciasEmParalelo(boolean deposito) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch pronto = new CountDownLatch(2);
        CountDownLatch disparar = new CountDownLatch(1);
        List<Future<?>> tarefas = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            tarefas.add(pool.submit(() -> {
                pronto.countDown();
                if (!disparar.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Timeout aguardando operacoes simultaneas.");
                }
                BancoService servicoIndependente = new BancoService();
                try {
                    if (deposito) servicoIndependente.depositar(1002, 100);
                    else servicoIndependente.sacar(1002, 600);
                } catch (SQLException e) {
                    if (deposito) throw new RuntimeException(e);
                    // Um dos saques deve falhar por saldo insuficiente.
                    if (!e.getMessage().contains("Saldo insuficiente")) throw new RuntimeException(e);
                }
                return null;
            }));
        }

        exigir(pronto.await(5, TimeUnit.SECONDS), "Instancias nao ficaram prontas.");
        disparar.countDown();
        for (Future<?> tarefa : tarefas) tarefa.get(10, TimeUnit.SECONDS);
        pool.shutdownNow();
    }

    public static void main(String[] args) throws Exception {
        // Consultas por conexoes TCP independentes.
        String saldo1 = comando("SALDO|1001");
        String saldo2 = comando("SALDO|1002");
        exigir(saldo1.startsWith("OK|"), "Consulta da conta 1001 falhou: " + saldo1);
        exigir(saldo2.startsWith("OK|"), "Consulta da conta 1002 falhou: " + saldo2);
        System.out.println("PASSOU: dois clientes consultaram contas distintas.");

        // Entradas invalidas e conta inexistente devem ser recusadas pelo servidor.
        exigir(comando("DEPOSITAR|1001|0").startsWith("ERRO|"), "Deposito zero deveria ser recusado.");
        exigir(comando("SACAR|1001|-10").startsWith("ERRO|"), "Saque negativo deveria ser recusado.");
        exigir(comando("DEPOSITAR|9999|10").startsWith("ERRO|"), "Conta inexistente deveria ser recusada.");
        exigir(comando("DEPOSITAR|abc|10").startsWith("ERRO|"), "Numero de conta invalido deveria ser recusado.");
        exigir(comando("COMANDO_INVALIDO").startsWith("ERRO|"), "Comando invalido deveria ser recusado.");
        exigir(comando("SAIR").startsWith("OK|"), "Comando SAIR deveria encerrar corretamente.");
        System.out.println("PASSOU: validacao de valores, conta, comando e encerramento.");

        // Concorrencia entre quatro clientes TCP usando a instancia compartilhada do servidor.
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
        System.out.println("PASSOU: clientes TCP concorrentes mantiveram saldo consistente (R$ 500,00).");

        // Duas instancias BancoService independentes testam o bloqueio no proprio MySQL.
        executarDuasInstanciasEmParalelo(true);  // 500 + 100 + 100 = 700
        executarDuasInstanciasEmParalelo(false); // um saque de 600 passa; o outro e recusado
        String saldoIndependente = comando("SALDO|1002");
        exigir(saldoIndependente.contains("100.00"),
                "Saldo da conta 1002 deveria ser R$ 100,00, resposta: " + saldoIndependente);
        System.out.println("PASSOU: transacoes concorrentes de instancias independentes (R$ 100,00).");
    }
}
