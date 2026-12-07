# DiskFaxinas

Sistema web de gestão operacional para serviços de limpeza e faxinas, desenvolvido com **Java (HttpServer)** no back-end, **MySQL/MariaDB** no banco de dados e **HTML, CSS e JavaScript** no front-end.

---

## Funcionalidades

* **Controle de Acesso por Perfil**
  * **Administrador (`ADMIN`):** acesso total a imóveis, agenda, avisos, equipes, agentes e gestão de usuários.
  * **Anfitrião (`ANFITRIAO`):** visualização e gestão filtradas exclusivamente pelo seu domínio de imóveis.
  * **Faxineira (`FAXINEIRA`):** visualização das faxinas, detalhes de acesso e avisos direcionados à sua equipe.
* **Visão Geral (Dashboard):** indicadores em tempo real direto do MySQL (faxinas listadas, em andamento, concluídas e avisos ativos).
* **Agenda de Faxinas:** agendamento vinculado aos imóveis cadastrados, atualização automática de status (*Agendada*, *Dia de Faxina*, *Em andamento* e *Concluída*), checklist de conclusão, modal com senha da porta/Wi-Fi/observações e envio rápido de resumo pelo **WhatsApp**.
* **Mural de Avisos:** publicação de recados com prioridade (*Normal* ou *Urgente*) direcionados por equipe e domínio.
* **Cadastro de Apartamentos:** busca em tempo real, edição de dados e senhas, e cópia rápida de senhas de fechadura e Wi-Fi com um clique.
* **Equipes e Agentes:** cadastro de agentes de limpeza, montagem de times e edição de nome e participantes.
* **Segurança:** autenticação via cookie de sessão (`dfx_token`) validado no servidor e armazenamento de senhas com hash **SHA-256**.
* **Interface Responsiva:** layout clean com *glassmorphism*, papéis de parede alternáveis e menu lateral adaptável para celular.

---

## Tecnologias Utilizadas

* **Back-end:** Java (`com.sun.net.httpserver.HttpServer`) + JDBC (`mysql-connector-j-8.3.0.jar`)
* **Banco de Dados:** MySQL / MariaDB
* **Front-end:** HTML5, CSS3 (`web/theme.css`) e JavaScript puro (Fetch API)

---

## Estrutura do Projeto

```text
Diskfaxinas-app/
├── APP/
│   └── Telas/
│       └── Main.java           # Servidor HTTP e API REST integrada ao MySQL
├── database/
│   └── diskfaxinas.sql         # Schema e dados iniciais do banco
├── lib/
│   └── mysql-connector-j-8.3.0.jar
└── web/
    ├── index.html              # Tela de Login
    ├── app.html                # Layout principal e sidebar responsiva
    ├── dashboard.html          # Visão Geral
    ├── faxinas.html            # Agenda de Faxinas
    ├── avisos.html             # Mural de Avisos
    ├── apartamentos.html       # Cadastro de Imóveis
    ├── equipes.html            # Gestão de Equipes e Agentes
    ├── usuarios.html           # Gestão de Usuários (Admin)
    ├── perfil.html             # Perfil e estatísticas do usuário
    ├── theme.css               # Tema visual global
    └── sidebar.js              # Injeção automática do tema
