package Banco;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConexaoDB {
    private static final String URL = "jdbc:mysql://localhost:3306/diskfaxinas";
    private static final String USUARIO = "root";
    private static final String SENHA = "sua_senha_aqui"; 

    public static Connection conectar() {
        try {
            return DriverManager.getConnection(URL, USUARIO, SENHA);
        } catch (SQLException e) {
            System.out.println("Erro ao ligar à base de dados: " + e.getMessage());
            return null;
        }
    }
}