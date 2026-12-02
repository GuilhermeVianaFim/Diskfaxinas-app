package APP.Telas;

public class Apartamento {
    private String endereco;
    private String numero;
    private Usuario anfitriao;

    public Apartamento(String endereco, String numero, Usuario anfitriao) {
        this.endereco = endereco;
        this.numero = numero;
        this.anfitriao = anfitriao;
    }

    public String getEndereco() { return endereco; }
    public String getNumero() { return numero; }
    public Usuario getAnfitriao() { return anfitriao; }
}