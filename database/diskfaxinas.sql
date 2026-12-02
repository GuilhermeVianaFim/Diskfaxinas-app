CREATE DATABASE IF NOT EXISTS diskfaxinas
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE diskfaxinas;

-- 1. Tabela de Clientes / Empresas Anfitriãs
CREATE TABLE IF NOT EXISTS clientes (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nome VARCHAR(120) NOT NULL,
  dominio VARCHAR(30) NOT NULL UNIQUE,
  sigla VARCHAR(20) NOT NULL,
  criado_em TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Tabela de Usuários (Admin, Anfitriões e Faxineiras)
CREATE TABLE IF NOT EXISTS usuarios (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nome VARCHAR(120) NOT NULL,
  email VARCHAR(120) NOT NULL UNIQUE,
  senha VARCHAR(255) NOT NULL,
  perfil ENUM('ADMIN', 'ANFITRIAO', 'FAXINEIRA') NOT NULL,
  dominio VARCHAR(30) DEFAULT NULL,
  sigla VARCHAR(20) DEFAULT NULL,
  equipe VARCHAR(80) DEFAULT NULL,
  faxinas_realizadas INT DEFAULT 0,
  criado_em TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. Tabela de Apartamentos / Imóveis (senhas e números como texto para preservar símbolos e zeros)
CREATE TABLE IF NOT EXISTS apartamentos (
  id INT AUTO_INCREMENT PRIMARY KEY,
  cliente_id INT NOT NULL,
  dominio VARCHAR(30) NOT NULL,
  condominio VARCHAR(120) DEFAULT NULL,
  endereco VARCHAR(200) NOT NULL,
  bairro VARCHAR(100) DEFAULT NULL,
  cidade VARCHAR(100) DEFAULT 'São Paulo/SP',
  cep VARCHAR(20) DEFAULT NULL,
  numero_apto VARCHAR(40) NOT NULL,
  tipo_acesso VARCHAR(100) NOT NULL,
  senha_porta VARCHAR(100) DEFAULT NULL,
  wifi_rede VARCHAR(150) DEFAULT NULL,
  wifi_senha VARCHAR(150) DEFAULT NULL,
  observacoes TEXT DEFAULT NULL,
  FOREIGN KEY (cliente_id) REFERENCES clientes(id) ON DELETE CASCADE
);

-- 4. Tabela de Agentes de Faxina
CREATE TABLE IF NOT EXISTS agentes (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nome_completo VARCHAR(120) NOT NULL,
  rg VARCHAR(30) NOT NULL,
  numero VARCHAR(30) NOT NULL,
  email_login VARCHAR(120) NOT NULL UNIQUE
);

-- 5. Tabela de Equipes
CREATE TABLE IF NOT EXISTS equipes (
  id INT AUTO_INCREMENT PRIMARY KEY,
  nome VARCHAR(80) NOT NULL UNIQUE
);

-- 6. Vínculo Equipes x Agentes
CREATE TABLE IF NOT EXISTS equipe_agentes (
  equipe_id INT NOT NULL,
  agente_id INT NOT NULL,
  PRIMARY KEY (equipe_id, agente_id),
  FOREIGN KEY (equipe_id) REFERENCES equipes(id) ON DELETE CASCADE,
  FOREIGN KEY (agente_id) REFERENCES agentes(id) ON DELETE CASCADE
);

-- 7. Tabela de Faxinas (Agendamentos)
CREATE TABLE IF NOT EXISTS faxinas (
  id INT AUTO_INCREMENT PRIMARY KEY,
  apartamento_id INT DEFAULT NULL,
  endereco_manual VARCHAR(220) NOT NULL,
  dominio VARCHAR(30) NOT NULL,
  equipe_nome VARCHAR(80) NOT NULL,
  data_hora DATETIME NOT NULL,
  concluida BOOLEAN DEFAULT FALSE,
  validacao_ia BOOLEAN DEFAULT FALSE,
  confirmacao_agente BOOLEAN DEFAULT FALSE,
  FOREIGN KEY (apartamento_id) REFERENCES apartamentos(id) ON DELETE SET NULL
);

-- 8. Tabela de Avisos
CREATE TABLE IF NOT EXISTS avisos (
  id INT AUTO_INCREMENT PRIMARY KEY,
  titulo VARCHAR(150) NOT NULL,
  prioridade ENUM('URGENTE', 'NORMAL') DEFAULT 'NORMAL',
  mensagem TEXT NOT NULL,
  dominio VARCHAR(30) NOT NULL,
  equipe_nome VARCHAR(80) DEFAULT NULL,
  criado_em TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================================
-- POPULANDO USUÁRIOS DE TESTE
-- =========================================================================
INSERT INTO usuarios (nome, email, senha, perfil, dominio, sigla, equipe, faxinas_realizadas) VALUES
('Guilherme Viana', 'guilegal@gmail.com', '12345678', 'ADMIN', 'ALL', 'DFX', NULL, 0),
('BR Anfitriões (Teste)', 'anfitriao@teste.com', '12345678', 'ANFITRIAO', 'DOM-BRA01', 'BRA', NULL, 0),
('Maria Aparecida Oliveira', 'faxineira@teste.com', '12345678', 'FAXINEIRA', NULL, NULL, 'Equipe Alfa', 28);

-- =========================================================================
-- POPULANDO OS 10 CLIENTES / GRUPOS DE ANFITRIÕES
-- =========================================================================
INSERT INTO clientes (id, nome, dominio, sigla) VALUES
(1, 'Diogo', 'DOM-DIO01', 'DIO'),
(2, 'Samara', 'DOM-SAM01', 'SAM'),
(3, 'BR Anfitriões', 'DOM-BRA01', 'BRA'),
(4, 'Casa Retrô', 'DOM-RET01', 'RET'),
(5, 'Arthur e Tiago', 'DOM-ART01', 'ART'),
(6, 'Cláudio Cappatti', 'DOM-CLA01', 'CLA'),
(7, 'Guilherme', 'DOM-GUI01', 'GUI'),
(8, 'Nilton', 'DOM-NIL01', 'NIL'),
(9, 'Henrique', 'DOM-HEN01', 'HEN'),
(10, 'Thomaz', 'DOM-THO01', 'THO');

-- =========================================================================
-- POPULANDO TODOS OS 57 IMÓVEIS DO CADASTRO
-- =========================================================================

-- 1. Diogo (2 imóveis)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(1, 'DOM-DIO01', NULL, 'Haddock Lobo, 807', 'Cerqueira César', 'São Paulo/SP', NULL, '144', 'Chave na portaria', 'Chave na portaria', 'usuário (AP 144)', '11041992', 'Retirar a chave na portaria do prédio.'),
(1, 'DOM-DIO01', NULL, 'Artur Prado, 489', 'Bela Vista', 'São Paulo/SP', NULL, '101', 'Chave na portaria', 'Chave na portaria', 'usuário (AP 101)', '11041992', 'Retirar a chave na portaria do prédio.');

-- 2. Samara (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(2, 'DOM-SAM01', NULL, 'Rua Tabatinguera, 462', 'Sé', 'São Paulo/SP', NULL, '2006', 'Fechadura eletrônica', '387259#', 'Studio2006', 'Studio68', 'Digitar a senha e pressionar a campainha/tecla #.');

-- 3. BR Anfitriões - Demais Condomínios (9 imóveis)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(3, 'DOM-BRA01', 'Home Paulista', 'Av. Carlos Sampaio, 201', 'Bela Vista', 'São Paulo/SP', NULL, '26', 'Cartão na recepção', 'Cartão na recepção', 'Anfitriaobr26', 'Anfitriaobr26', NULL),
(3, 'DOM-BRA01', 'Home Paulista', 'Av. Carlos Sampaio, 201', 'Bela Vista', 'São Paulo/SP', NULL, '41', 'Cartão na recepção', 'Cartão na recepção', 'homepaulista', '#home1357#', NULL),
(3, 'DOM-BRA01', 'Home Paulista', 'Av. Carlos Sampaio, 201', 'Bela Vista', 'São Paulo/SP', NULL, '65', 'Cartão na recepção', 'Cartão na recepção', 'homepaulista', '#home1357#', NULL),
(3, 'DOM-BRA01', 'Home Paulista', 'Av. Carlos Sampaio, 201', 'Bela Vista', 'São Paulo/SP', NULL, '88', 'Cartão na recepção', 'Cartão na recepção', 'homepaulista', '#home1357#', NULL),
(3, 'DOM-BRA01', 'JML', 'Rua José Maria Lisboa, 696', 'Jardins', 'São Paulo/SP', NULL, '81', 'Fechadura eletrônica', '2025 1781 V', 'Anfitriaobr81', 'anfitriaobr81', NULL),
(3, 'DOM-BRA01', 'Arouche', 'Largo do Arouche, 77', 'República', 'São Paulo/SP', NULL, '2105', 'Fechadura eletrônica', '2026 2307', 'Arouche2105', 'arouche772105', NULL),
(3, 'DOM-BRA01', 'Arouche', 'Largo do Arouche, 77', 'República', 'São Paulo/SP', NULL, '2107', 'Fechadura eletrônica', '2107 404 007V', 'Arouche2107', 'arouche772107', 'Levantar a capa da fechadura e digitar a senha.'),
(3, 'DOM-BRA01', 'Vila Madalena', 'Rua Harmonia, 1323', 'Vila Madalena', 'São Paulo/SP', NULL, '427', 'Fechadura eletrônica', '4271#', 'Anfitriaabr427', 'Anfitriaabr427@', NULL),
(3, 'DOM-BRA01', 'Perdizes', 'Av. Sumaré, 179', 'Perdizes', 'São Paulo/SP', NULL, '1408', 'Fechadura eletrônica', '1408360#', 'Anfitriaabr1408', 'anfitriaabr1408', NULL);

-- 3. BR Anfitriões - Pamplona Studios (31 imóveis)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '206 NR', 'Fechadura eletrônica', '235045#', 'Anfitriaobr206', 'anfitriaobr206', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '209 NR', 'Fechadura eletrônica', '209 2025#', 'Anfitriaobr209', 'anfitriaobr209', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '312 NR', 'Fechadura eletrônica', '2025312#', 'CLARO 26CF36', 'aptharpetyV', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '403 NR', 'Fechadura eletrônica', '239920#', 'Anfitriaobr403', 'anfitriaobr403', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '405 NR', 'Fechadura eletrônica', '238504#', 'Anfitriaobr405', 'anfitriaobr405', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '406 NR', 'Fechadura eletrônica', '211284#', 'CLARO_C20027', '22XhYH7SAx', 'Identificação NR mantida conforme ficha original.'),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '501', 'Fechadura eletrônica', '239080#', 'PAMPLONAFK', '6066606', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '510', 'Fechadura eletrônica', '258369#', 'HUAWEI-2.4G-7C5 / HUAWEI-5G-7C5', 'u2DNN43v', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '608', 'Fechadura eletrônica', '212394#', 'Anfitriaobr608', 'Anfitriaobr608@', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '707', 'Fechadura eletrônica', '232385#', 'Anfitriaobr707', 'anfitriaobr707', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '704', 'Fechadura eletrônica', '232310#', 'Audi704 / CLARO_2G', 'Audi704#', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1206', 'Fechadura eletrônica', '232337#', 'Anfitriaobr1206', 'anfitriaobr1206', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1303', 'Fechadura eletrônica', '212325#', 'Anfitriaobr1303', 'anfitriaobr1303', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1310', 'Fechadura eletrônica', '202331#', 'Anfitriaobr', 'anfitriaobr1310', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1510', 'Fechadura eletrônica', '84197#', 'VIVO FIBRA-8E70 / VIVO FIBRA-8E70-5G', '889FFFE7C9', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1607', 'Fechadura eletrônica', '200589#', 'Anfitriaobr1607', 'anfitriaobr1607', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1702', 'Fechadura eletrônica', '232926#', 'Anfitriaobr1702', 'anfitriaobr1702', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1707', 'Fechadura eletrônica', '232343#', 'Anfitriaobr1707', 'anfitriaobr1707', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1714', 'Fechadura eletrônica', '212352#', 'Anfitriaobr', 'anfitriaobr1714', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '814', 'Fechadura eletrônica', '150999#', 'Anfitriaobr814', 'anfitriaobr814', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '906', 'Fechadura eletrônica', '202314#', '906', 'Nobre2323', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1013', 'Fechadura eletrônica', '814 814 24 #', 'Anfitriaobr', 'anfitriaobr1013', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '714', 'Fechadura eletrônica', '223251#', 'Fernandes1106', 'Fernandes1106', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '812', 'Fechadura eletrônica', '0850#', 'Apto812', 'pamp1973', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '914', 'Fechadura eletrônica', '232302#', 'Anfitriaobr', 'anfitriaobr914', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1014', 'Fechadura eletrônica', '251308#', 'Anfitriaobr1014', 'anfitriaobr1014', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1103', 'Fechadura eletrônica', '834015#', 'PAMP', 'Pamp0311', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1109', 'Fechadura eletrônica', '202330#', 'Anfitriaobr1109', 'anfitriaobr1109', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1111', 'Fechadura eletrônica', '202411#', 'Anfitriaobr1111', 'anfitriaobr1111', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1205', 'Fechadura eletrônica', '202388#', 'Anfitriaobr1205', 'anfitriaobr1205', NULL),
(3, 'DOM-BRA01', 'Pamplona Studios', 'Rua Pamplona, 834', 'Jardim Paulista', 'São Paulo/SP', NULL, '1002', 'Fechadura eletrônica', '100200#', 'Anfitriaobr_1002', 'Anfitriaobr1002@', 'AP 1002: novo.');

-- 4. Casa Retrô (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(4, 'DOM-RET01', 'Casa Retrô', 'Rua Coronel Diogo, 912', 'Jardim da Glória', 'São Paulo/SP', NULL, 'Casa', 'Chave guardada no cofre', 'Combinação 246', 'Perla', 'Poeta121314', 'Abrir a caixinha de correio; alinhar 2-4-6 na reta central; girar a rodinha e abrir o cofre. Ao finalizar, devolver a chave ao cofre e girar a rodinha.');

-- 5. Arthur e Tiago (6 imóveis)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(5, 'DOM-ART01', NULL, 'Rua Bela Cintra, 521', 'Consolação', 'São Paulo/SP', NULL, '1208', 'Cartão na recepção', 'Cartão na recepção', 'Arthur', 'Abacate27*', 'Retirar cartão na recepção do hotel e usar o dispositivo da parede para ligar a energia.'),
(5, 'DOM-ART01', NULL, 'Rua Bela Cintra, 521', 'Consolação', 'São Paulo/SP', NULL, '704', 'Cartão na recepção', 'Cartão na recepção', 'Arthur', 'Abacate27*', 'Retirar cartão na recepção do hotel e usar o dispositivo da parede para ligar a energia.'),
(5, 'DOM-ART01', NULL, 'Rua Bela Cintra, 521', 'Consolação', 'São Paulo/SP', NULL, '1605', 'Fechadura eletrônica', '160550 + V', 'Arthur', 'Abacate27*', 'Apertar V após digitar a senha.'),
(5, 'DOM-ART01', NULL, 'Rua Bela Cintra, 521', 'Consolação', 'São Paulo/SP', NULL, '2407', 'Fechadura eletrônica', '2407550 + V', 'Arthur', 'Abacate27*', 'Apertar V após digitar a senha.'),
(5, 'DOM-ART01', NULL, 'Rua Haddock Lobo, 807', 'Jardins', 'São Paulo/SP', NULL, '141', 'Fechadura eletrônica', '1415522 + V', 'Arthur', 'Abacate27*', 'Apertar V após digitar a senha.'),
(5, 'DOM-ART01', NULL, 'Rua Haddock Lobo, 807', 'Jardins', 'São Paulo/SP', NULL, '63', 'Fechadura eletrônica', '635522 + V', 'Arthur', 'Abacate27*', 'Apertar V após digitar a senha.');

-- 6. Cláudio Cappatti (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(6, 'DOM-CLA01', 'Composite', 'Av. dos Carinás, 64', 'Moema', 'São Paulo/SP', '04086-010', '310', 'Fechadura eletrônica', '912864', 'Ape Eucalptus', '310Eucaliptus', '1 quarto, varanda, sofá-cama na sala, armários planejados na cozinha e no quarto, banheiro sem móveis. Conferir a senha na chegada.');

-- 7. Guilherme (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(7, 'DOM-GUI01', NULL, 'Rua Lomas Valentinas, 365', 'Bela Vista', 'São Paulo/SP', NULL, '5007', 'Fechadura eletrônica', '1867234#', 'ORBI_5007', 'Lomas04138S', 'Digitar a senha, apertar #, aguardar a luz verde e girar a maçaneta.');

-- 8. Nilton (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(8, 'DOM-NIL01', NULL, 'Av. dos Eucaliptos, 815', 'Moema', 'São Paulo/SP', '04517-050', '223', 'Cartão na recepção / Fechadura', '9569#', 'Charlie223_5G', 'CasaCharlie 1', 'Confirmar com a gestão como os dois métodos de acesso são utilizados.');

-- 9. Henrique (1 imóvel)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(9, 'DOM-HEN01', 'Studio 62', 'Rua Purpurina, 390', 'Vila Madalena', 'São Paulo/SP', NULL, '62', 'Fechadura eletrônica', '9767795#', 'Studio62 5G / Studio62 2G', 'studio39062 / studio39062!', 'Digitar # ao final da senha da porta.');

-- 10. Thomaz (3 imóveis)
INSERT INTO apartamentos (cliente_id, dominio, condominio, endereco, bairro, cidade, cep, numero_apto, tipo_acesso, senha_porta, wifi_rede, wifi_senha, observacoes) VALUES
(10, 'DOM-THO01', NULL, 'Rua Nova Cidade, 147', 'Vila Olímpia', 'São Paulo/SP', NULL, '171', 'Cartão na portaria', 'Cartão na portaria', 'apartamento171', 'apartamento171', 'Solicitar o cartão correspondente ao apartamento agendado e usá-lo na fechadura eletrônica.'),
(10, 'DOM-THO01', NULL, 'Rua Nova Cidade, 147', 'Vila Olímpia', 'São Paulo/SP', NULL, '172', 'Cartão na portaria', 'Cartão na portaria', 'RT172', 'RT102030', 'Solicitar o cartão correspondente ao apartamento agendado e usá-lo na fechadura eletrônica.'),
(10, 'DOM-THO01', NULL, 'Rua Nova Cidade, 147', 'Vila Olímpia', 'São Paulo/SP', NULL, '173', 'Cartão na portaria', 'Cartão na portaria', 'Apartamento173@', 'Apartamento173@', 'Solicitar o cartão correspondente ao apartamento agendado e usá-lo na fechadura eletrônica.');