# DiskFaxinas — Sistema de Gestão de Limpeza e Agendamentos

Sistema web desenvolvido para o gerenciamento operacional da **DiskFaxinas**, centralizando o controle de agendamentos de limpeza, cadastro de imóveis, equipes, agentes de faxina e mural de avisos com controle de acesso por perfil.

## Funcionalidades

- **Controle de Acesso por Perfil:**
  - **Administrador:** acesso total a todas as telas, cadastros, usuários e configurações.
  - **Anfitrião:** visualização e agendamento restritos aos apartamentos e avisos vinculados ao seu domínio.
  - **Agente de Limpeza (Faxineira):** acesso em modo visualização às faxinas, avisos e imóveis atribuídos à sua equipe.
- **Agenda de Faxinas Inteligente:** atualização automática de status conforme data e horário (*Agendada*, *Dia de Faxina*, *Em andamento* e *Concluída*), com fluxo de validação final.
- **Gestão de Apartamentos:** cadastro completo de imóveis (endereço, condomínio, número, instruções/senha de acesso e Wi-Fi) integrado ao MySQL, com pesquisa em tempo real e cópia rápida de credenciais.
- **Equipes e Agentes:** cadastro de agentes de limpeza e montagem de times vinculados às operações.
- **Mural de Avisos e Perfil:** comunicados segmentados por imóvel/equipe e página de perfil personalizada com foto e resumo de atividades.

## Tecnologias Utilizadas

- **Back-end:** Java (`com.sun.net.httpserver.HttpServer`, JDBC)
- **Banco de Dados:** MySQL / MariaDB
- **Front-end:** HTML5, CSS3 e JavaScript (Vanilla)

## Estrutura do Projeto

- `APP/Telas/` — Servidor HTTP (`Main.java`) e classes de domínio em Java.
- `Banco/` — Configuração de conexão com o banco de dados.
- `database/diskfaxinas.sql` — Script de criação das tabelas e carga inicial.
- `web/` — Interfaces HTML e scripts do front-end (`app.html`, `sidebar.js` e telas internas).
- `lib/` — Driver JDBC do MySQL.

## Como Executar

1. Inicie o serviço do MySQL e importe o banco de dados:
   ```bash
   sudo service mariadb start || sudo service mysql start
   sudo mysql < database/diskfaxinas.sql
