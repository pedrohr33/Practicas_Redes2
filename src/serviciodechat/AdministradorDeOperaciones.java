package serviciodechat;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.MulticastSocket;
import java.nio.charset.StandardCharsets;
import java.net.DatagramSocket;
import java.net.SocketException;

public class AdministradorDeOperaciones
{
    // ---- Servidor de presencia (unicast) ----
    private final String SERVER_IP = "127.0.0.1";
    private final int SERVER_PORT = 5000;
    private DatagramSocket presenciaSocket;
    private InetAddress serverAddr;

    // Mi puerto unicast para recibir LIST (único por ventana)
    private int puertoPresenciaCliente;

    
    private final String IP = "230.1.1.1";
    private final int PUERTO = 4000;

    private MulticastSocket cl;
    private InetAddress grupo = null;

    public final int TAM_BUFFER = 4096;

    // Etiquetas
    private final String JOIN  = "<join>";
    private final String JOINR = "<joinr>";   // ✅ NUEVO (respuesta)
    private final String LEAVE = "<leave>";
    private final String MENSAJE_PRIVADO = "<privado>";
    private final String MENSAJE_PUBLICO = "<msj>";

    // IDs
    public final int DESCONOCIDO_ID     = 0;
    public final int JOIN_ID            = 1;
    public final int JOINR_ID = 5; // ✅ NUEVO
    public final int LEAVE_ID           = 2;
    public final int MENSAJE_PRIVADO_ID = 3;
    public final int MENSAJE_PUBLICO_ID = 4;

    private AdministradorDeOperaciones()
    {
        try
        {
            cl = new MulticastSocket(PUERTO);
            cl.setReuseAddress(true);
            cl.setTimeToLive(1);
            grupo = InetAddress.getByName(IP);
            cl.joinGroup(grupo);
            System.out.println("Cliente conectado desde: " + cl.getLocalPort());
            serverAddr = InetAddress.getByName(SERVER_IP);
            presenciaSocket = new DatagramSocket(0); // puerto libre
            puertoPresenciaCliente = presenciaSocket.getLocalPort();
            System.out.println("Presencia socket en puerto: " + puertoPresenciaCliente);

        }
        catch(IOException e)
        {
            e.printStackTrace();
        }
    }

    public static AdministradorDeOperaciones getInstance() {
        return Holder.INSTANCE;
    }

    private static class Holder {
        private static final AdministradorDeOperaciones INSTANCE = new AdministradorDeOperaciones();
    }

    private void send(String msj) throws IOException
    {
        byte[] b = msj.getBytes(StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(b, b.length, grupo, PUERTO);
        cl.send(packet);
    }

    // ✅ SALAS
    public void joinSala(String sala, String usuario) throws IOException
    {
        send(JOIN + "<" + sala + ">" + "<" + usuario + ">");
    }

    public void joinSalaRespuesta(String sala, String usuario) throws IOException {
    send(JOINR + "<" + sala + ">" + "<" + usuario + ">");
    }
    
    public void leaveSala(String sala, String usuario) throws IOException
    {
        send(LEAVE + "<" + sala + ">" + "<" + usuario + ">");
    }

    public void mensajeASala(String sala, String mensaje, String nombreOrigen) throws IOException
    {
        // espacios por compatibilidad con parseo simple
        String msj = MENSAJE_PUBLICO + "<" + sala + ">" + "<" + nombreOrigen + ">" + " " + mensaje + " ";
        send(msj);
    }

    public void mensajePrivado(String nombreOrigen , String nombreDestino, String mensaje)
            throws IOException
    {
        String msj = MENSAJE_PRIVADO + "<" + nombreOrigen + ">" + "<" + nombreDestino + ">"
                + " " + mensaje + " ";
        send(msj);
    }

    public Mensaje recibe() throws IOException
    {
        DatagramPacket packet = new DatagramPacket(new byte[TAM_BUFFER], TAM_BUFFER);
        cl.receive(packet);

        // ✅ solo lo que llegó + UTF-8
        String raw = new String(packet.getData(), 0, packet.getLength(), StandardCharsets.UTF_8);
        return parseMensaje(raw);
    }

    // ------------------ PARSER ------------------

    private Mensaje parseMensaje(String raw)
    {
        Mensaje m = new Mensaje();
        String etiqueta = getEtiqueta(raw);

        switch (etiqueta)
        {
            case JOIN: {
                m.setId(JOIN_ID);
                int idx = JOIN.length();
                String sala = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);
                String user = readToken(raw, idx);
                m.setSala(sala);
                m.setNombreOrigen(user);
                break;
            }
            case JOINR: {
                m.setId(JOINR_ID);
                int idx = JOINR.length();
                String sala = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);
                String user = readToken(raw, idx);
                m.setSala(sala);
                m.setNombreOrigen(user);
                break;
            }
            case LEAVE: {
                m.setId(LEAVE_ID);
                int idx = LEAVE.length();
                String sala = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);
                String user = readToken(raw, idx);
                m.setSala(sala);
                m.setNombreOrigen(user);
                break;
            }
            case MENSAJE_PUBLICO: {
                m.setId(MENSAJE_PUBLICO_ID);
                int idx = MENSAJE_PUBLICO.length();
                String sala = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);
                String user = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);

                String msg = (idx < raw.length()) ? raw.substring(idx).trim() : "";
                m.setSala(sala);
                m.setNombreOrigen(user);
                m.setMensaje(msg);
                break;
            }
            case MENSAJE_PRIVADO: {
                m.setId(MENSAJE_PRIVADO_ID);
                int idx = MENSAJE_PRIVADO.length();
                String origen = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);
                String destino = readToken(raw, idx);
                idx = idxAfterToken(raw, idx);

                String msg = (idx < raw.length()) ? raw.substring(idx).trim() : "";
                m.setNombreOrigen(origen);
                m.setNombreDestino(destino);
                m.setMensaje(msg);
                break;
            }
            default:
                m.setId(DESCONOCIDO_ID);
                break;
        }

        return m;
    }

    private String getEtiqueta(String raw)
    {
        if (raw == null || raw.isEmpty() || raw.charAt(0) != '<') return "";
        int end = raw.indexOf('>');
        if (end == -1) return "";
        return raw.substring(0, end + 1);
    }

    private String readToken(String raw, int start)
    {
        if (start >= raw.length() || raw.charAt(start) != '<') return null;
        int end = raw.indexOf('>', start);
        if (end == -1) return null;
        return raw.substring(start + 1, end);
    }

    private int idxAfterToken(String raw, int start)
    {
        int end = raw.indexOf('>', start);
        return (end == -1) ? raw.length() : (end + 1);
    }
    
    public int getPuertoPresenciaCliente() {
        return puertoPresenciaCliente;
    }

    public void joinSalaServidor(String sala, String usuario) throws IOException {
    String msg = "JOIN|" + sala + "|" + usuario + "|" + puertoPresenciaCliente;
    byte[] data = msg.getBytes(StandardCharsets.UTF_8);
    DatagramPacket p = new DatagramPacket(data, data.length, serverAddr, SERVER_PORT);

    presenciaSocket.send(p);
    System.out.println("[JOIN enviado] " + msg); // ✅ DEBUG
}


    public void leaveSalaServidor(String sala, String usuario) throws IOException {
        String msg = "LEAVE|" + sala + "|" + usuario + "|" + puertoPresenciaCliente;
        byte[] data = msg.getBytes(StandardCharsets.UTF_8);
        DatagramPacket p = new DatagramPacket(data, data.length, serverAddr, SERVER_PORT);
        presenciaSocket.send(p);
        System.out.println("[LEAVE enviado] " + msg);

    }

    // Bloquea hasta recibir un LIST del servidor
    public String recibeListaServidor() throws IOException {
        byte[] buf = new byte[4096];
        DatagramPacket p = new DatagramPacket(buf, buf.length);
        presenciaSocket.receive(p);
        return new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).trim();
    }

    
}
