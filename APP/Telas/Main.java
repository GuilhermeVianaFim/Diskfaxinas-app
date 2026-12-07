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
import java.security.MessageDigest;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    private static final String DB_URL = "jdbc:mysql://localhost:3306/diskfaxinas?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=America/Sao_Paulo";
    private static final String DB_USER = "diskfaxinas";
    private static final String DB_PASS = "123456";

    private static final Map<String, Sessao> SESSOES = new ConcurrentHashMap<>();

    static class Sessao {
        String nome, email, perfil, dominio, equipe;
        Sessao(String nome, String email, String perfil, String dominio, String equipe) {
            this.nome = nome; this.email = email; this.perfil = perfil;
            this.dominio = dominio; this.equipe = equipe;
        }
    }

    private static Connection conectar() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    private static String hashSenha(String senha) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(senha.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Sessao validarSessao(HttpExchange exchange) throws IOException {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookieHeader != null) {
            for (String parte : cookieHeader.split(";")) {
                String[] kv = parte.trim().split("=", 2);
                if (kv.length == 2 && "dfx_token".equals(kv[0])) {
                    Sessao s = SESSOES.get(kv[1]);
                    if (s != null) return s;
                }
            }
        }
        enviarResposta(exchange, 401, "text/plain", "Não autorizado. Faça login novamente.");
        return null;
    }

    public static void main(String[] args) throws IOException {
        int porta = 8080;
        HttpServer servidor = HttpServer.create(new InetSocketAddress(porta), 0);

        // Rotas das telas HTML e arquivos estáticos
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
        servidor.createContext("/theme.css", exchange -> enviarArquivo(exchange, "web/theme.css", "text/css"));

        // API de Login (gera cookie de sessão e valida senha em texto ou SHA-256)
        servidor.createContext("/api/login", exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                enviarResposta(exchange, 405, "text/plain", "Método não permitido");
                return;
            }
            Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String email = dados.getOrDefault("usuario", "").trim().toLowerCase();
            String senha = dados.getOrDefault("senha", "");
            String senhaHash = hashSenha(senha);

            String sql = "SELECT nome, email, senha, perfil, dominio, sigla, equipe, faxinas_realizadas FROM usuarios WHERE LOWER(email) = ?";
            try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String senhaDb = rs.getString("senha");
                        if (!senhaDb.equals(senhaHash) && !senhaDb.equals(senha)) {
                            enviarResposta(exchange, 401, "text/plain", "E-mail ou senha inválidos.");
                            return;
                        }
                        String token = UUID.randomUUID().toString();
                        SESSOES.put(token, new Sessao(
                            rs.getString("nome"), rs.getString("email"), rs.getString("perfil"),
                            rs.getString("dominio"), rs.getString("equipe")
                        ));
                        exchange.getResponseHeaders().add("Set-Cookie", "dfx_token=" + token + "; Path=/; SameSite=Lax");
                        String json = String.format(
                            "{\"nome\":\"%s\",\"email\":\"%s\",\"perfil\":\"%s\",\"dominio\":\"%s\",\"sigla\":\"%s\",\"equipe\":\"%s\",\"faxinasRealizadas\":%d}",
                            esc(rs.getString("nome")), esc(rs.getString("email")), esc(rs.getString("perfil")),
                            esc(rs.getString("dominio")), esc(rs.getString("sigla")), esc(rs.getString("equipe")),
                            rs.getInt("faxinas_realizadas")
                        );
                        enviarResposta(exchange, 200, "application/json", json);
                    } else {
                        enviarResposta(exchange, 401, "text/plain", "E-mail ou senha inválidos.");
                    }
                }
            } catch (SQLException e) {
                enviarResposta(exchange, 500, "text/plain", "Erro ao conectar no banco: " + e.getMessage());
            }
        });

        // API de Resumo do Perfil (dados reais do MySQL)
        servidor.createContext("/api/perfil", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            try (Connection conn = conectar()) {
                int totalAptos = 0, totalFaxinas = 0;
                if ("ANFITRIAO".equals(s.perfil)) {
                    try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM apartamentos WHERE dominio = ?")) {
                        ps.setString(1, s.dominio);
                        try (ResultSet rs = ps.executeQuery()) { if (rs.next()) totalAptos = rs.getInt(1); }
                    }
                    try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM faxinas WHERE dominio = ?")) {
                        ps.setString(1, s.dominio);
                        try (ResultSet rs = ps.executeQuery()) { if (rs.next()) totalFaxinas = rs.getInt(1); }
                    }
                } else if ("FAXINEIRA".equals(s.perfil)) {
                    try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM faxinas WHERE equipe_nome = ? AND concluida = TRUE")) {
                        ps.setString(1, s.equipe);
                        try (ResultSet rs = ps.executeQuery()) { if (rs.next()) totalFaxinas = rs.getInt(1); }
                    }
                } else {
                    try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM apartamentos")) {
                        if (rs.next()) totalAptos = rs.getInt(1);
                    }
                    try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM faxinas WHERE concluida = TRUE")) {
                        if (rs.next()) totalFaxinas = rs.getInt(1);
                    }
                }
                String json = String.format("{\"totalApartamentos\":%d,\"totalFaxinas\":%d}", totalAptos, totalFaxinas);
                enviarResposta(exchange, 200, "application/json", json);
            } catch (SQLException e) {
                enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
            }
        });

        // API de Apartamentos (GET, POST, PUT, DELETE)
        servidor.createContext("/api/apartamentos", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                String filtroDominio = "ANFITRIAO".equals(s.perfil) ? s.dominio : params.get("dominio");
                boolean filtrar = filtroDominio != null && !filtroDominio.isEmpty() && !"ALL".equals(filtroDominio);

                String sql = "SELECT a.id, c.nome AS cliente, a.dominio, a.condominio, a.endereco, a.bairro, a.numero_apto, a.tipo_acesso, a.senha_porta, a.wifi_rede, a.wifi_senha, a.observacoes "
                           + "FROM apartamentos a JOIN clientes c ON c.id = a.cliente_id "
                           + (filtrar ? "WHERE a.dominio = ? " : "")
                           + "ORDER BY c.nome, a.condominio, a.endereco, a.numero_apto";

                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    if (filtrar) ps.setString(1, filtroDominio);
                    StringBuilder sb = new StringBuilder("[");
                    try (ResultSet rs = ps.executeQuery()) {
                        boolean primeiro = true;
                        while (rs.next()) {
                            if (!primeiro) sb.append(",");
                            primeiro = false;
                            sb.append(String.format(
                                "{\"id\":%d,\"cliente\":\"%s\",\"dominio\":\"%s\",\"condominio\":\"%s\",\"endereco\":\"%s\",\"bairro\":\"%s\",\"numero\":\"%s\",\"tipoAcesso\":\"%s\",\"senhaPorta\":\"%s\",\"wifiRede\":\"%s\",\"wifiSenha\":\"%s\",\"observacoes\":\"%s\"}",
                                rs.getInt("id"), esc(rs.getString("cliente")), esc(rs.getString("dominio")),
                                esc(rs.getString("condominio")), esc(rs.getString("endereco")), esc(rs.getString("bairro")),
                                esc(rs.getString("numero_apto")), esc(rs.getString("tipo_acesso")), esc(rs.getString("senha_porta")),
                                esc(rs.getString("wifi_rede")), esc(rs.getString("wifi_senha")), esc(rs.getString("observacoes"))
                            ));
                        }
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String dominio = dados.getOrDefault("dominio", "DOM-BRA01").trim().toUpperCase();
                try (Connection conn = conectar()) {
                    int clienteId = 1;
                    try (PreparedStatement psCli = conn.prepareStatement("SELECT id FROM clientes WHERE dominio = ? LIMIT 1")) {
                        psCli.setString(1, dominio);
                        try (ResultSet rs = psCli.executeQuery()) { if (rs.next()) clienteId = rs.getInt("id"); }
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
                    enviarResposta(exchange, 201, "text/plain", "Imóvel salvo!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao salvar: " + e.getMessage());
                }
                return;
            }

            if ("PUT".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String sql = "UPDATE apartamentos SET condominio=?, endereco=?, numero_apto=?, senha_porta=?, wifi_rede=?, wifi_senha=?, observacoes=? WHERE id=?";
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, dados.getOrDefault("condominio", "").trim());
                    ps.setString(2, dados.getOrDefault("endereco", "").trim());
                    ps.setString(3, dados.getOrDefault("numero", "").trim());
                    ps.setString(4, dados.getOrDefault("senhaPorta", "").trim());
                    ps.setString(5, dados.getOrDefault("wifiRede", "").trim());
                    ps.setString(6, dados.getOrDefault("wifiSenha", "").trim());
                    ps.setString(7, dados.getOrDefault("observacoes", "").trim());
                    ps.setInt(8, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Apartamento atualizado!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao atualizar: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM apartamentos WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removido");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }
            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        // API de Faxinas (com LEFT JOIN para trazer senha/Wi-Fi/observações do apartamento)
        servidor.createContext("/api/faxinas", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                String dominio = "ANFITRIAO".equals(s.perfil) ? s.dominio : params.get("dominio");
                String equipe = "FAXINEIRA".equals(s.perfil) ? s.equipe : params.get("equipe");

                StringBuilder sql = new StringBuilder(
                    "SELECT f.id, f.apartamento_id, f.endereco_manual, f.dominio, f.equipe_nome, " +
                    "DATE_FORMAT(f.data_hora, '%Y-%m-%dT%H:%i') AS data_iso, f.concluida, " +
                    "a.senha_porta, a.wifi_rede, a.wifi_senha, a.observacoes " +
                    "FROM faxinas f LEFT JOIN apartamentos a ON a.id = f.apartamento_id WHERE 1=1 "
                );
                if (dominio != null && !dominio.isEmpty() && !"ALL".equals(dominio)) sql.append("AND f.dominio = ? ");
                if (equipe != null && !equipe.isEmpty()) sql.append("AND f.equipe_nome = ? ");
                sql.append("ORDER BY f.data_hora DESC");

                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    int idx = 1;
                    if (dominio != null && !dominio.isEmpty() && !"ALL".equals(dominio)) ps.setString(idx++, dominio);
                    if (equipe != null && !equipe.isEmpty()) ps.setString(idx++, equipe);

                    StringBuilder sb = new StringBuilder("[");
                    try (ResultSet rs = ps.executeQuery()) {
                        boolean primeiro = true;
                        while (rs.next()) {
                            if (!primeiro) sb.append(",");
                            primeiro = false;
                            sb.append(String.format(
                                "{\"id\":%d,\"apartamentoId\":%d,\"endereco\":\"%s\",\"dominio\":\"%s\",\"equipe\":\"%s\",\"dataHoraIso\":\"%s\",\"concluida\":%b,\"senhaPorta\":\"%s\",\"wifiRede\":\"%s\",\"wifiSenha\":\"%s\",\"observacoes\":\"%s\"}",
                                rs.getInt("id"), rs.getInt("apartamento_id"), esc(rs.getString("endereco_manual")),
                                esc(rs.getString("dominio")), esc(rs.getString("equipe_nome")), esc(rs.getString("data_iso")),
                                rs.getBoolean("concluida"), esc(rs.getString("senha_porta")), esc(rs.getString("wifi_rede")),
                                esc(rs.getString("wifi_senha")), esc(rs.getString("observacoes"))
                            ));
                        }
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String dataIso = dados.getOrDefault("dataHora", "").replace("T", " ");
                if (dataIso.length() == 16) dataIso += ":00";
                String aptoIdStr = dados.getOrDefault("apartamentoId", "").trim();

                String sql = "INSERT INTO faxinas (apartamento_id, endereco_manual, dominio, equipe_nome, data_hora) VALUES (?, ?, ?, ?, ?)";
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    if (!aptoIdStr.isEmpty()) ps.setInt(1, Integer.parseInt(aptoIdStr));
                    else ps.setNull(1, Types.INTEGER);
                    ps.setString(2, dados.getOrDefault("endereco", "").trim());
                    ps.setString(3, dados.getOrDefault("dominio", "DOM-BRA01").trim().toUpperCase());
                    ps.setString(4, dados.getOrDefault("equipe", "Equipe Alfa").trim());
                    ps.setString(5, dataIso);
                    ps.executeUpdate();
                    enviarResposta(exchange, 201, "text/plain", "Faxina agendada!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao agendar: " + e.getMessage());
                }
                return;
            }

            if ("PUT".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("UPDATE faxinas SET concluida = TRUE, validacao_ia = TRUE, confirmacao_agente = TRUE WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Faxina concluída!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao concluir: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM faxinas WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removida");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }
            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        // API de Avisos
        servidor.createContext("/api/avisos", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                String dominio = "ANFITRIAO".equals(s.perfil) ? s.dominio : params.get("dominio");
                String equipe = "FAXINEIRA".equals(s.perfil) ? s.equipe : params.get("equipe");

                StringBuilder sql = new StringBuilder(
                    "SELECT id, titulo, prioridade, mensagem, dominio, equipe_nome, DATE_FORMAT(criado_em, '%d/%m/%Y') AS data_fmt FROM avisos WHERE 1=1 "
                );
                if (dominio != null && !dominio.isEmpty() && !"ALL".equals(dominio)) sql.append("AND dominio = ? ");
                if (equipe != null && !equipe.isEmpty()) sql.append("AND equipe_nome = ? ");
                sql.append("ORDER BY criado_em DESC");

                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                    int idx = 1;
                    if (dominio != null && !dominio.isEmpty() && !"ALL".equals(dominio)) ps.setString(idx++, dominio);
                    if (equipe != null && !equipe.isEmpty()) ps.setString(idx++, equipe);

                    StringBuilder sb = new StringBuilder("[");
                    try (ResultSet rs = ps.executeQuery()) {
                        boolean primeiro = true;
                        while (rs.next()) {
                            if (!primeiro) sb.append(",");
                            primeiro = false;
                            sb.append(String.format(
                                "{\"id\":%d,\"titulo\":\"%s\",\"prioridade\":\"%s\",\"mensagem\":\"%s\",\"dominio\":\"%s\",\"equipe\":\"%s\",\"data\":\"%s\"}",
                                rs.getInt("id"), esc(rs.getString("titulo")), esc(rs.getString("prioridade")),
                                esc(rs.getString("mensagem")), esc(rs.getString("dominio")), esc(rs.getString("equipe_nome")),
                                esc(rs.getString("data_fmt"))
                            ));
                        }
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String sql = "INSERT INTO avisos (titulo, prioridade, mensagem, dominio, equipe_nome) VALUES (?, ?, ?, ?, ?)";
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, dados.getOrDefault("titulo", "").trim());
                    ps.setString(2, dados.getOrDefault("prioridade", "NORMAL").trim());
                    ps.setString(3, dados.getOrDefault("mensagem", "").trim());
                    ps.setString(4, dados.getOrDefault("dominio", "DOM-BRA01").trim().toUpperCase());
                    ps.setString(5, dados.getOrDefault("equipe", "Equipe Alfa").trim());
                    ps.executeUpdate();
                    enviarResposta(exchange, 201, "text/plain", "Aviso publicado!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao publicar: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM avisos WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removido");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }
            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        // API de Agentes
        servidor.createContext("/api/agentes", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("SELECT id, nome_completo, rg, numero, email_login FROM agentes ORDER BY nome_completo"); ResultSet rs = ps.executeQuery()) {
                    StringBuilder sb = new StringBuilder("[");
                    boolean primeiro = true;
                    while (rs.next()) {
                        if (!primeiro) sb.append(",");
                        primeiro = false;
                        sb.append(String.format("{\"id\":%d,\"nome\":\"%s\",\"rg\":\"%s\",\"numero\":\"%s\",\"email\":\"%s\"}",
                            rs.getInt("id"), esc(rs.getString("nome_completo")), esc(rs.getString("rg")),
                            esc(rs.getString("numero")), esc(rs.getString("email_login"))));
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("INSERT INTO agentes (nome_completo, rg, numero, email_login) VALUES (?, ?, ?, ?)")) {
                    ps.setString(1, dados.getOrDefault("nome", "").trim());
                    ps.setString(2, dados.getOrDefault("rg", "").trim());
                    ps.setString(3, dados.getOrDefault("numero", "").trim());
                    ps.setString(4, dados.getOrDefault("email", "").trim().toLowerCase());
                    ps.executeUpdate();
                    enviarResposta(exchange, 201, "text/plain", "Agente cadastrada!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao cadastrar: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM agentes WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removida");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }
            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        // API de Equipes
        servidor.createContext("/api/equipes", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                String filtroNome = "FAXINEIRA".equals(s.perfil) ? s.equipe : params.get("equipe");
                String sqlEq = "SELECT id, nome FROM equipes " + (filtroNome != null && !filtroNome.isEmpty() ? "WHERE nome = ? " : "") + "ORDER BY nome";
                try (Connection conn = conectar(); PreparedStatement psEq = conn.prepareStatement(sqlEq)) {
                    if (filtroNome != null && !filtroNome.isEmpty()) psEq.setString(1, filtroNome);
                    StringBuilder sb = new StringBuilder("[");
                    boolean primeiro = true;
                    try (ResultSet rsEq = psEq.executeQuery()) {
                        while (rsEq.next()) {
                            if (!primeiro) sb.append(",");
                            primeiro = false;
                            int eqId = rsEq.getInt("id");
                            StringBuilder membros = new StringBuilder("[");
                            try (PreparedStatement psM = conn.prepareStatement(
                                "SELECT a.id, a.nome_completo, a.numero FROM agentes a JOIN equipe_agentes ea ON ea.agente_id = a.id WHERE ea.equipe_id = ?")) {
                                psM.setInt(1, eqId);
                                try (ResultSet rsM = psM.executeQuery()) {
                                    boolean pM = true;
                                    while (rsM.next()) {
                                        if (!pM) membros.append(",");
                                        pM = false;
                                        membros.append(String.format("{\"id\":%d,\"nome\":\"%s\",\"numero\":\"%s\"}",
                                            rsM.getInt("id"), esc(rsM.getString("nome_completo")), esc(rsM.getString("numero"))));
                                    }
                                }
                            }
                            membros.append("]");
                            sb.append(String.format("{\"id\":%d,\"nome\":\"%s\",\"membros\":%s}", eqId, esc(rsEq.getString("nome")), membros));
                        }
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String nome = dados.getOrDefault("nome", "").trim();
                String membrosCsv = dados.getOrDefault("membrosIds", "").trim();
                try (Connection conn = conectar();
                     PreparedStatement ps = conn.prepareStatement("INSERT INTO equipes (nome) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, nome);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next() && !membrosCsv.isEmpty()) {
                            int eqId = keys.getInt(1);
                            try (PreparedStatement psV = conn.prepareStatement("INSERT INTO equipe_agentes (equipe_id, agente_id) VALUES (?, ?)")) {
                                for (String idStr : membrosCsv.split(",")) {
                                    if (!idStr.isBlank()) { psV.setInt(1, eqId); psV.setInt(2, Integer.parseInt(idStr.trim())); psV.addBatch(); }
                                }
                                psV.executeBatch();
                            }
                        }
                    }
                    enviarResposta(exchange, 201, "text/plain", "Equipe criada!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao criar equipe: " + e.getMessage());
                }
                return;
            }

            if ("PUT".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                int eqId = Integer.parseInt(idStr);
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String nome = dados.getOrDefault("nome", "").trim();
                String membrosCsv = dados.getOrDefault("membrosIds", "").trim();
                try (Connection conn = conectar()) {
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE equipes SET nome = ? WHERE id = ?")) {
                        ps.setString(1, nome); ps.setInt(2, eqId); ps.executeUpdate();
                    }
                    try (PreparedStatement psDel = conn.prepareStatement("DELETE FROM equipe_agentes WHERE equipe_id = ?")) {
                        psDel.setInt(1, eqId); psDel.executeUpdate();
                    }
                    if (!membrosCsv.isEmpty()) {
                        try (PreparedStatement psV = conn.prepareStatement("INSERT INTO equipe_agentes (equipe_id, agente_id) VALUES (?, ?)")) {
                            for (String mId : membrosCsv.split(",")) {
                                if (!mId.isBlank()) { psV.setInt(1, eqId); psV.setInt(2, Integer.parseInt(mId.trim())); psV.addBatch(); }
                            }
                            psV.executeBatch();
                        }
                    }
                    enviarResposta(exchange, 200, "text/plain", "Equipe atualizada!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao atualizar: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM equipes WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
                    ps.executeUpdate();
                    enviarResposta(exchange, 200, "text/plain", "Removida");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao excluir: " + e.getMessage());
                }
                return;
            }
            enviarResposta(exchange, 405, "text/plain", "Método não permitido");
        });

        // API de Usuários (restrita a ADMIN + salva senha com hash SHA-256)
        servidor.createContext("/api/usuarios", exchange -> {
            Sessao s = validarSessao(exchange);
            if (s == null) return;
            if (!"ADMIN".equals(s.perfil)) {
                enviarResposta(exchange, 403, "text/plain", "Acesso restrito a administradores.");
                return;
            }
            String metodo = exchange.getRequestMethod().toUpperCase();
            Map<String, String> params = parseQuery(exchange.getRequestURI().getRawQuery());

            if ("GET".equals(metodo)) {
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("SELECT id, nome, email, perfil, dominio, sigla, equipe FROM usuarios ORDER BY perfil, nome"); ResultSet rs = ps.executeQuery()) {
                    StringBuilder sb = new StringBuilder("[");
                    boolean primeiro = true;
                    while (rs.next()) {
                        if (!primeiro) sb.append(",");
                        primeiro = false;
                        sb.append(String.format("{\"id\":%d,\"nome\":\"%s\",\"email\":\"%s\",\"perfil\":\"%s\",\"dominio\":\"%s\",\"sigla\":\"%s\",\"equipe\":\"%s\"}",
                            rs.getInt("id"), esc(rs.getString("nome")), esc(rs.getString("email")),
                            esc(rs.getString("perfil")), esc(rs.getString("dominio")), esc(rs.getString("sigla")), esc(rs.getString("equipe"))));
                    }
                    sb.append("]");
                    enviarResposta(exchange, 200, "application/json", sb.toString());
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro SQL: " + e.getMessage());
                }
                return;
            }

            if ("POST".equals(metodo)) {
                Map<String, String> dados = parseForm(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String perfil = dados.getOrDefault("perfil", "FAXINEIRA").trim();
                String sql = "INSERT INTO usuarios (nome, email, senha, perfil, dominio, sigla, equipe) VALUES (?, ?, ?, ?, ?, ?, ?)";
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, dados.getOrDefault("nome", "").trim());
                    ps.setString(2, dados.getOrDefault("email", "").trim().toLowerCase());
                    ps.setString(3, hashSenha(dados.getOrDefault("senha", "12345678")));
                    ps.setString(4, perfil);
                    ps.setString(5, "ANFITRIAO".equals(perfil) ? dados.getOrDefault("dominio", "").trim().toUpperCase() : ("ADMIN".equals(perfil) ? "ALL" : null));
                    ps.setString(6, "ANFITRIAO".equals(perfil) ? dados.getOrDefault("sigla", "").trim().toUpperCase() : null);
                    ps.setString(7, "FAXINEIRA".equals(perfil) ? dados.getOrDefault("equipe", "Equipe Alfa").trim() : null);
                    ps.executeUpdate();
                    enviarResposta(exchange, 201, "text/plain", "Usuário criado com senha criptografada!");
                } catch (SQLException e) {
                    enviarResposta(exchange, 500, "text/plain", "Erro ao criar usuário: " + e.getMessage());
                }
                return;
            }

            if ("DELETE".equals(metodo)) {
                String idStr = params.get("id");
                if (idStr == null) { enviarResposta(exchange, 400, "text/plain", "ID obrigatório"); return; }
                try (Connection conn = conectar(); PreparedStatement ps = conn.prepareStatement("DELETE FROM usuarios WHERE id = ?")) {
                    ps.setInt(1, Integer.parseInt(idStr));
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
        System.out.println("DiskFaxinas rodando em http://localhost:" + porta + " (MySQL + Sessão Segura)");
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "");
    }

    private static void enviarArquivo(HttpExchange exchange, String caminho, String contentType) throws IOException {
        Path arquivo = Path.of(caminho);
        if (!Files.exists(arquivo)) { enviarResposta(exchange, 404, "text/plain", "Arquivo não encontrado: " + caminho); return; }
        byte[] conteudo = Files.readAllBytes(arquivo);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        exchange.sendResponseHeaders(200, conteudo.length);
        try (OutputStream os = exchange.getResponseBody()) { os.write(conteudo); }
    }

    private static void enviarResposta(HttpExchange exchange, int status, String contentType, String mensagem) throws IOException {
        byte[] bytes = mensagem.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType + "; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> mapa = new HashMap<>();
        if (query == null || query.isEmpty()) return mapa;
        for (String par : query.split("&")) {
            String[] partes = par.split("=", 2);
            if (partes.length == 2) mapa.put(URLDecoder.decode(partes[0], StandardCharsets.UTF_8), URLDecoder.decode(partes[1], StandardCharsets.UTF_8));
        }
        return mapa;
    }

    private static Map<String, String> parseForm(String corpo) {
        Map<String, String> mapa = new HashMap<>();
        for (String par : corpo.split("&")) {
            String[] partes = par.split("=", 2);
            if (partes.length == 2) mapa.put(URLDecoder.decode(partes[0], StandardCharsets.UTF_8), URLDecoder.decode(partes[1], StandardCharsets.UTF_8));
        }
        return mapa;
    }
}