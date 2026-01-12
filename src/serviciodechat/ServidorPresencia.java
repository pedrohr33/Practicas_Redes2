package serviciodechat;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Servidor de Presencia (Punto 1 / 4):
 * - Solo maneja JOIN/LEAVE por sala.
 * - Cada cambio, reenvía LIST|sala|u1,u2,u3 a todos los clientes de esa sala.
 */
public class ServidorPresencia {

    private static final int PUERTO = 5000;

    // sala -> (usuario -> endpoint donde escuchar LIST)
    private static final Map<String, Map<String, InetSocketAddress>> salas = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        DatagramSocket server = new DatagramSocket(PUERTO);
        System.out.println("ServidorPresencia UDP en puerto " + PUERTO);

        byte[] buf = new byte[4096];

        while (true) {
            DatagramPacket p = new DatagramPacket(buf, buf.length);
            server.receive(p);

            String msg = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).trim();
            System.out.println("[RX] " + msg + " from " + p.getAddress() + ":" + p.getPort());

            // Formato: JOIN|sala|usuario|puertoCliente
            //          LEAVE|sala|usuario|puertoCliente

            String[] parts = msg.split("\\|");
            if (parts.length < 4) continue;

            String op = parts[0];
            String sala = parts[1];
            String user = parts[2];
            int puertoCliente;

            try {
                puertoCliente = Integer.parseInt(parts[3]);
            } catch (NumberFormatException e) {
                continue;
            }

            InetAddress ipCliente = p.getAddress();
            InetSocketAddress endpoint = new InetSocketAddress(ipCliente, puertoCliente);

            if (op.equalsIgnoreCase("JOIN")) {
                salas.putIfAbsent(sala, new ConcurrentHashMap<>());
                salas.get(sala).put(user, endpoint);

                System.out.println("[JOIN] sala=" + sala + " user=" + user + " -> " + endpoint);
                broadcastLista(server, sala);

            } else if (op.equalsIgnoreCase("LEAVE")) {
                Map<String, InetSocketAddress> map = salas.get(sala);
                if (map != null) {
                    map.remove(user);
                    System.out.println("[LEAVE] sala=" + sala + " user=" + user);

                    if (map.isEmpty()) {
                        salas.remove(sala);
                    } else {
                        broadcastLista(server, sala);
                    }
                }
            }
        }
    }

    private static void broadcastLista(DatagramSocket server, String sala) throws IOException {
        Map<String, InetSocketAddress> map = salas.get(sala);
        if (map == null) return;

        // LIST|sala|u1,u2,u3
        List<String> usuarios = new ArrayList<>(map.keySet());
        Collections.sort(usuarios);
        String payload = "LIST|" + sala + "|" + String.join(",", usuarios);
        System.out.println("[LIST enviado] " + payload);

        byte[] data = payload.getBytes(StandardCharsets.UTF_8);

        for (InetSocketAddress endpoint : map.values()) {
            DatagramPacket out = new DatagramPacket(data, data.length, endpoint.getAddress(), endpoint.getPort());
            server.send(out);
        }
    }
}
