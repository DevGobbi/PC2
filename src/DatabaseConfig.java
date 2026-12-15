public class DatabaseConfig {
    // Pode alterar estes valores ou definir as variaveis de ambiente abaixo.
    public static final String URL = System.getenv().getOrDefault(
            "DB_URL", "jdbc:mysql://localhost:3306/banco_digital");
    public static final String USER = System.getenv().getOrDefault(
            "DB_USER", "root");
    public static final String PASSWORD = System.getenv().getOrDefault(
            "DB_PASSWORD", "senha");
}
