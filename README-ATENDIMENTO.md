# Atendimento Bancario TCP - Versao de prova

Implementacao didatica de atendimento bancario remoto usando Java 17, sockets TCP, Threads e JDBC/MySQL.

## Funcionalidades

- Multiplos clientes conectados simultaneamente.
- Consulta de saldo.
- Deposito.
- Saque com validacao de saldo.
- Persistencia no MySQL.
- Operacoes Swing e TCP passam pela mesma camada de servico e persistencia.
- Saques e depositos usam transacao JDBC com bloqueio da linha (`SELECT ... FOR UPDATE`) e aplicam as regras de `ContaCorrente`.
- A interface Swing continua disponivel e atualiza os saldos consultando o banco.
- Protocolo de texto simples, uma solicitacao por linha.

## Estrutura

- `Servidor.java`: abre o ServerSocket e cria uma Thread para cada cliente.
- `ClienteHandler.java`: recebe e interpreta os comandos de um cliente.
- `Cliente.java`: cliente de terminal TCP para demonstrar conexoes simultaneas.
- `GerenciadorContas.java`: interface Swing original, integrada ao mesmo servico bancario.
- `BancoService.java`: camada de servico usada pela GUI e pelas Threads do servidor.
- `ContaDAO.java`: acesso ao MySQL via JDBC.
- `DatabaseConfig.java`: configuracao da conexao.
- `banco.sql`: cria o banco, a tabela e duas contas para teste.

## 1. Preparar o MySQL

No terminal do Windows, execute:

```powershell
cmd /c "mysql -u root -p < banco.sql"
```

Se o comando `mysql` nao estiver no PATH, abra o MySQL Workbench e execute o conteudo de `banco.sql`.

O script cria as contas 1001 (R$ 1.000,00) e 1002 (R$ 500,00). Ele usa INSERT IGNORE, portanto nao reseta o saldo se for executado novamente.

## 2. Configurar o Connector/J

Coloque o arquivo JAR do MySQL Connector/J dentro da pasta `lib`.

Exemplo de nome: `lib\mysql-connector-j-9.x.x.jar`.

Ajuste o nome do JAR nos comandos abaixo para corresponder ao arquivo que voce baixou.

## 3. Configurar usuario e senha

O padrao em `DatabaseConfig.java` e:

- URL: jdbc:mysql://localhost:3306/banco_digital
- Usuario: root
- Senha: senha

Se a senha do MySQL for diferente, defina a variavel de ambiente antes de iniciar o servidor:

```powershell
$env:DB_PASSWORD = "SUA_SENHA"
```

Tambem e possivel definir `DB_USER` e `DB_URL`. As variaveis de ambiente substituem os valores padrao.

## 4. Compilar no Windows (Java 17)

Na raiz do projeto, no terminal PowerShell do VS Code:

```powershell
New-Item -ItemType Directory -Force out | Out-Null
New-Item -ItemType Directory -Force lib | Out-Null
$sources = (Get-ChildItem -Path src -Filter *.java).FullName
javac --release 17 -encoding UTF-8 -cp "lib\\mysql-connector-j-9.x.x.jar" -d out $sources
```

Ajuste o nome do JAR no comando para corresponder ao arquivo que voce baixou.

## 5. Iniciar o servidor

Em um terminal:

```powershell
java -cp "out;lib\mysql-connector-j-9.x.x.jar" Servidor
```

O servidor fica aguardando conexoes na porta 5000. Para usar outra porta, informe o numero como argumento.

## 6. Abrir a interface Swing

Com o servidor MySQL configurado e o projeto compilado, execute em outro terminal:

```powershell
java -cp "out;lib\\mysql-connector-j-9.x.x.jar" GerenciadorContas
```

A interface original continua funcionando. Saques e depositos consultam o saldo atual no banco, aplicam as regras da classe `ContaCorrente` e recarregam a conta apos a operacao. Use o botao **Atualizar saldos** para refletir operacoes feitas por clientes TCP enquanto a janela estiver aberta.

## 7. Conectar clientes

Abra outro terminal para cada cliente:

```powershell
java -cp "out;lib\mysql-connector-j-9.x.x.jar" Cliente
```

O cliente aceita os comandos:

```text
SALDO|1001
DEPOSITAR|1001|200
SACAR|1001|100
SAIR
```

Use ponto como separador decimal nos valores, por exemplo `150.50`.

## 8. Demonstrar concorrencia na prova

1. Consulte o saldo da conta 1001 (inicialmente R$ 1.000,00).
2. Abra dois clientes em terminais diferentes.
3. Nos dois clientes, tente executar `SACAR|1001|700`.
4. Apenas um saque deve ser aprovado; o outro recebe saldo insuficiente.
5. Consulte novamente o saldo: deve ser R$ 300,00.

A protecao principal esta no SQL:

```sql
UPDATE contas
SET saldo = saldo - ?
WHERE numero = ? AND saldo >= ?
```

O banco verifica e debita na mesma instrucao, evitando que duas requisicoes consumam o mesmo saldo.

## Conceitos para explicar

- `ServerSocket`: fica escutando conexoes.
- `accept()`: espera uma conexao chegar.
- `Socket`: representa a comunicacao com um cliente.
- `Thread`: permite atender clientes em paralelo.
- `Runnable`: define o trabalho executado pela Thread.
- `synchronized`: serializa chamadas dentro da mesma instancia de `BancoService`.
- `SELECT ... FOR UPDATE`: bloqueia a linha da conta durante a transacao, coordenando alteracoes feitas pela GUI e por clientes TCP, mesmo em instancias diferentes do servico.
- `PreparedStatement`: envia comandos SQL com parametros.
- `try-with-resources`: fecha sockets e recursos JDBC automaticamente.

## Observacoes

- O `BancoService` deve ser criado uma unica vez no servidor e compartilhado com todos os handlers. Criar um servico por cliente faria com que o `synchronized` nao coordenasse as Threads.
- O bloqueio transacional da linha e a validacao feita por `ContaCorrente` mantem o saldo consistente entre a GUI e os clientes TCP.
- Para um sistema financeiro real, prefira `DECIMAL` no banco e `BigDecimal` em Java. Esta versao mantem `double` para acompanhar o projeto didatico existente.
- O JAR do Connector/J nao e versionado no repositorio; mantenha-o localmente em `lib`.
