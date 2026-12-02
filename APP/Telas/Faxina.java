package APP.Telas;

public class Faxina {
    private String dataHora;
    private Apartamento apartamento;
    private Equipe equipe;
    private String status;

    public Faxina(String dataHora, Apartamento apartamento) {
        this.dataHora = dataHora;
        this.apartamento = apartamento;
        this.status = "AGENDADA";
    }

    public void atribuirEquipe(Equipe equipe) {
        this.equipe = equipe;
    }

    public void atualizarStatus(String novoStatus) {
        this.status = novoStatus;
    }

    public String getDataHora() { return dataHora; }
    public Apartamento getApartamento() { return apartamento; }
    public Equipe getEquipe() { return equipe; }
    public String getStatus() { return status; }
}