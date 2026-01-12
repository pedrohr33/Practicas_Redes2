package serviciodechat;

public class Mensaje
{
    private int id;
    private String sala;          // ✅ NUEVO: sala del mensaje (para punto 2)
    private String nombreOrigen;
    private String nombreDestino;
    private String mensaje;

    public Mensaje() {}

    public Mensaje(int id, String nombreOrigen, String nombreDestino, String mensaje)
    {
        this.id = id;
        this.nombreOrigen = nombreOrigen;
        this.nombreDestino = nombreDestino;
        this.mensaje = mensaje;
    }

    // ✅ Constructor opcional con sala (útil para mensajes de sala)
    public Mensaje(int id, String sala, String nombreOrigen, String nombreDestino, String mensaje)
    {
        this.id = id;
        this.sala = sala;
        this.nombreOrigen = nombreOrigen;
        this.nombreDestino = nombreDestino;
        this.mensaje = mensaje;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    // ✅ getters/setters de sala
    public String getSala() {
        return sala;
    }

    public void setSala(String sala) {
        this.sala = sala;
    }

    public String getNombreOrigen() {
        return nombreOrigen;
    }

    public void setNombreOrigen(String nombreOrigen) {
        this.nombreOrigen = nombreOrigen;
    }

    public String getNombreDestino() {
        return nombreDestino;
    }

    public void setNombreDestino(String nombreDestino) {
        this.nombreDestino = nombreDestino;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }
}
