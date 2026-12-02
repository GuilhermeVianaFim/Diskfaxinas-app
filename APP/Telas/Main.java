package APP.Telas;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

public class Main {
    private static final String DB_URL = "jdbc:mysql://localhost:3306/diskfaxinas?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Sao_Paulo";
    private static final String DB_USER = "diskfaxinas";
    private static final String DB_PASS = "123456";

    private static Connection conectar() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    public static void main(String[] args) throws IOException {
        int porta = 8080;
        HttpServer servidor = HttpServer.create(new InetSocketAddress(porta), 0);

        // Rotas das telas HTML
        servidor.createContext("/", exchange -> enviarArquivo(exchange, "web/index.html", "text/html"));
        servidor.createContext("/app", exchange -> enviarArquivo(exchange, "web/app.html", "text/html"));
        servidor.createContext("/dashboard", exchange -> enviarArquivo(exchange, "web/dashboard.html", "text/html"));
        servidor.createContext("/faxinas", exchange -> enviarArquivo(exchange, "web/faxinas.html", "text/html"));
        servidor.createContext("/avisos", exchange -> enviarArquivo(exchange, "web/avisos.html", "text/html"));
        servidor.createContext("/equipes", exchange -> enviarArquivo(exchange, "web/equipes.html", "text/html"));
        servidor.createContext("/apartamentos", exchange -> enviarArquivo(exchange, "web/apartamentos.html", "text/html"));
        servidor.createContext("/usuarios", exchange -> enviarArquivo(exchange, "web/usuarios.html", "text/html"));
        servidor.createContext("/perfil", exchange -> enviarArquivo(exchange, "web/perfil.html", "text/html"));
        servidor.createContext("/sidebar.js", exchange -> enviarArquivo(exchange, "web/sidebar.js", "application/javascript"));

        // API de Login (consulta a tabela usuarios no MySQL)
        servidor.createContext("/api/login", exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarResposta(exchange, 405, "text/plain", "Método não permitido");
                return;
            }

            String corpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> dados = parseForm(corpo);
            String email = dados.getOrDefault("usuario", "").trim().toLowerCase();
            String senha = dados.getOrDefault("senha", "");

            String sql = "SELECT nome, email, perfil, dominio, sigla, equipe, faxinas_realizadas FROM usuarios WHERE LOWER(email) = ? AND senha = ?";
            try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                ps.setString(2, senha);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String json = String.format(
                            "{\"nome\":\"%s\",\"email\":\"%s\",\"perfil\":\"%s\",\"dominio\":\"%s\",\"sigla\":\"%s\",\"equipe\":\"%s\",\"faxinasRealizadas\":%d}",
                            esc(rs.getString("nome")),
                            esc(rs.getString("email")),
                            esc(rs.getString("perfil")),
                            esc(rs.getString("dominio")),
                            esc(rs.getString("sigla")),
                            esc(rs.getString("equipe")),
                            rs.getInt("faxinas_realizadas")
                        );
                        enviarResposta(exchange, 200, "application/json", json);
                    } else {
                        enviarResposta(exchange, 401, "text/plain", "E-mail ou senha inválidos.");
                    }
                }
            } catch (SQLException e) {
                e.printStackTrace();
                enviarResposta(exchange, 500, "text/plain", "Erro ao conectar no banco: " + e.getMessage());
            }
        });

        // API de Apartamentos (GET, POST, DELETE no MySQL)
        servidor.createContext("/api/apartamentos", exchange -> {
            String metodo = exchange.getRequestMethod().toUpperCase();

            if ("GET".equals(metodo)) {
                String query = exchange.getRequestURI().getQuery();
                String filtroDominio = null;
                if (query != null && query.startsWith("dominio=")) {
                    filtroDominio = URLDecoder.decode(query.substring("dominio=".length()), StandardCharsets.UTF_8).trim();
                }

                String sql = "SELECT a.id, c.nome AS cliente, a.dominio, a.condominio, a.endereco, a.bairro, a.numero_apto, a.tipo_acesso, a.senha_porta, a.wifi_rede, a.wifi_senha, a.observacoes "
                           + "FROM apartamentos a JOIN clientes c ON c.id = a.cliente_id "
                           + (filtroDominio != null && !filtroDominio.isEmpty() && !"ALL".equals(filtroDominio) ? "WHERE a.dominio = ? " : "")
                           + "ORDER BY c.nome, a.condominio, a.endereco, a.numero_apto";

                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    if (filtroDominio != null && !filtroDominio.isEmpty() && !"ALL".equals(filtroDominio)) {
                        ps.setString(1, filtroDominio);
                    }
                    StringBuilder sb = new StringBuilder("[");
                    try (ResultSet rs = ps.executeQuery()) {
                        boolean primeiro = true;
                        while (rs.next()) {
                            if (!primeiro) sb.append(",");
                            primeiro = false;
                            sb.append(String.format(
                                "{\"id\":%d,\"cliente\":\"%s\",\"dominio\":\"%s\",\"condominio\":\"%s\",\"endereco\":\"%s\",\"bairro\":\"%s\",\"numero\":\"%s\",\"tipoAcesso\":\"%s\",\"senhaPorta\":\"%s\",\"wifiRede\":\"%s\",\"wifiSenha\":\"%s\",\"observacoes\":\"%s\"}",
                                rs.getInt("id"),
                                esc(rs.getString("cliente")),
                                esc(rs.getString("dominio")),
                                esc(rs.getString("condominio")),
                                esc(rs.getString("endereco")),
                                esc(rs.getString("bairro")),
                                esc(rs.getString("numero_apto")),
                                esc(rs.getString("tipo_acesso")),
                                esc(rs.getString("senha_porta")),
                                esc(rs.getString("wifi_rede")),
                                esc(rs.getString("wifi_senha")),
                                esc(rs.getString("observacoes"))
                            ));
                        }
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    e.printStackTrace();
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                String corpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                Map<String, String> dados = parseForm(corpo);
                String dominio = dados.getOrDefault("dominio", "DOM-BRA01").trim().toUpperCase();

                try (Connection conn = conectar()) {
                    int clienteId = 1;
                    try (PreparedStatement psCli = conn.prepareStatement("SELECT id FROM clientes WHERE dominio = ? LIMIT 1")) {
                        psCli.setString(1, dominio);
                        try (ResultSet rs = psCli.executeQuery()) {
                            if (rs.next()) clienteId = rs.getInt("id");
                        }
                    }

                    String sql = "INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, clienteId);
                        ps.setString(2, dominio);
                        ps.setString(3, dados.getOrDefault("condominio", "").trim());
                        ps.setString(4, dados.getOrDefault("endereco", "").trim());
                        ps.setString(5, dados.getOrDefault("numero", "").trim());
                        ps.setString(6, "Fechadura eletrônica");
                        ps.setString(7, dados.getOrDefault("senhaPorta", "").trim());
                        ps.setString(8, dados.getOrDefault("wifiRede", "").trim());
                        ps.setString(9, dados.getOrDefault("wifiSenha", "").trim());
                        ps.setString(10, dados.getOrDefault("observacoes", "").trim());
                        ps.executeUpdate();
                    }
                    enviarResposta(exchange, 201, "text/plain", "Imóvel salvo no banco!");
                } catch (SQLException e) {
                    e.printStackTrace();
                    enviarResposta(exchange, 500, "text/plain", "Erro ao salvar: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String query = exchange.getRequestURI().getQuery();
                if (query == null || !query.startsWith("id=")) {
                    enviarResposta(exchange, 400, "text/plain", "ID obrigatório");
                    return;
                }
                int id = Integer.parseInt(query.substring("id=".length()));
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM apartamentos WHERE id = ?")) {
                    ps.setInt(1, id);
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removido");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }

            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        servidor.start();
        System.out.println("DiskFaxinas rodando em http://localhost:" + porta + " (conectado ao MySQL)");
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "");
    }

    private static void enviarArquivo(HttpExchange exchange, String caminho, String contentType) throws IOException {
        Path arquivo = Path.of(caminho);
        if (!Files.exists(arquivo)) {
            enviarResposta(exchange, 404, "text/plain", "Arquivo não encontrado: " + caminho);
            return;
        }
        byte[] conteudo = Files.readAllBytes(arquivo);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        exchange.sendResponseHeaders(200, conteudo.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(conteudo);
        }
    }

    private static void enviarResposta(HttpExchange exchange, int status, String contentType, String mensagem) throws IOException {
        byte[] bytes = mensagem.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, String> parseForm(String corpo) {
        Map<String, String> mapa = new HashMap<>();
        for (String par : corpo.split("&")) {
            String[] partes = par.split("=", 2);
            if (partes.length == 2) {
                String chave = URLDecoder.decode(partes[0], StandardCharsets.UTF_8);
                String valor = URLDecoder.decode(partes[1], StandardCharsets.UTF_8);
                mapa.put(chave, valor);
            }
        }
        return mapa;
    }
}