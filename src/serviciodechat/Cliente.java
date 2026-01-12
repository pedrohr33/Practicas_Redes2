package serviciodechat;

import Interfaz.PanelFondo;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 *
 *  @author Pedro Hernandez Rosario
 */
public class Cliente extends javax.swing.JFrame implements Runnable, ActionListener, DocumentListener {

    public final static String GRUPO = "GRUPO";

    private String nombre = null;
    private String nombreDestino = "";

    // ✅ NUEVO: sala actual y estructuras por sala
    private String salaActual = "main";

    // Historial del chat público por sala
    private final Map<String, String> historialGrupoPorSala = new LinkedHashMap<>();

    // Usuarios conectados por sala: sala -> (usuario -> JButton)
    private final Map<String, Map<String, JButton>> usuariosPorSala = new LinkedHashMap<>();

    // Botones de salas: sala -> JButton "#sala"
    private final Map<String, JButton> botonesSala = new LinkedHashMap<>();

    private AnalisisDeMensajes am;

    // Privados: K = usuario, V = historial privado
    HashMap<String, String> conversaciones = new HashMap<>();

    JButton grupo;
    private final PanelFondo contenedor = new PanelFondo("/Interfaz/cuadro-blanco.png");

    public Cliente() throws IOException {

    setContentPane(contenedor);
    initComponents();

    // =========================================================
    // CHAT HTML (estable) + evita crashes FlowView/BoxView
    // =========================================================

    // 1) Primero define el tipo (esto hace que Swing cree EditorKit + Document correctos)
    Conversacion.setContentType("text/html");

    // 2) Toma el Document ya creado por Swing (NO crees uno nuevo a mano)
    javax.swing.text.html.HTMLDocument doc =
            (javax.swing.text.html.HTMLDocument) Conversacion.getDocument();

    // Opcional recomendado
    doc.putProperty("IgnoreCharsetDirective", Boolean.TRUE);

    // 3) Config general del chat
    Conversacion.setEditable(false);
    Conversacion.putClientProperty(javax.swing.JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);

    // 4) MUY IMPORTANTE: desactiva auto-update del caret (evita NPE/AIOOBE en FlowView)
    javax.swing.text.DefaultCaret caret = (javax.swing.text.DefaultCaret) Conversacion.getCaret();
    caret.setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);

    // 5) HTML inicial bien formado
    Conversacion.setText("<html><body style='font-family:sans-serif; font-size:12px;'></body></html>");

    // =========================================================
    // Inicialización de AnalisisDeMensajes + lógica del chat
    // =========================================================
    am = new AnalisisDeMensajes();
    init();

    // =========================================================
    // UI general
    // =========================================================
    this.setResizable(false);
    this.setLocationRelativeTo(null);
    this.setTitle(nombre);

    // Fuente emoji (opcional)
    try {
        Conversacion.setFont(new java.awt.Font("Segoe UI Emoji", java.awt.Font.PLAIN, 14));
    } catch (Exception ignore) {}

    // Cierre limpio
    addWindowListener(new java.awt.event.WindowAdapter() {
        @Override
        public void windowClosing(java.awt.event.WindowEvent evt) {
            try {
                close();
            } catch (IOException ex) {
                java.util.logging.Logger.getLogger(Cliente.class.getName())
                        .log(java.util.logging.Level.SEVERE, null, ex);
            }
        }
    });
}


    
    private void close() throws IOException {
    if (JOptionPane.showConfirmDialog(
            rootPane,
            "¿Deseas salir?",
            "Salir",
            JOptionPane.YES_NO_OPTION
    ) == JOptionPane.YES_OPTION) {

        // Avisar al servidor de presencia que salgo de TODAS las salas
        for (String sala : new java.util.ArrayList<>(botonesSala.keySet())) {

            // ✅ AQUÍ va el if
            if (sala != null && !sala.isEmpty()) {
                try {
                    AdministradorDeOperaciones.getInstance()
                            .leaveSalaServidor(sala, nombre);
                } catch (IOException ex) {
                    Logger.getLogger(Cliente.class.getName())
                            .log(Level.SEVERE, null, ex);
                }
            }
        }

        System.exit(0);
    }
}

    
    private void iniciarChat() throws IOException {
        LogIn login = new LogIn(new javax.swing.JFrame(), true);
        login.setVisible(true);
        nombre = login.getNombre();

        if (nombre == null) {
            System.exit(0);
        } else {
            nombre = nombre.trim();
        }
    }

    private void init() throws IOException {
        Image icon = Toolkit.getDefaultToolkit().getImage(getClass().getResource("/Interfaz/icono.png"));
        setIconImage(icon);

        iniciarChat();

        Enviar.addActionListener(this);
        Enviar.setEnabled(false);

        Texto.getDocument().addDocumentListener(this);

        grupo = new JButton("GRUPO");
        grupo.addActionListener(this);

        // Local
        joinSalaLocal("main");

        // ✅ 1) Arrancar listener ANTES de pedir LIST al servidor
        Thread listenerListas = new Thread(() -> {
            while (true) {
                try {
                    String raw = AdministradorDeOperaciones.getInstance().recibeListaServidor();
                    System.out.println("[LIST recibido] " + raw);
                    procesarListaServidor(raw);
                } catch (IOException ex) {
                    Logger.getLogger(Cliente.class.getName()).log(Level.SEVERE, null, ex);
                }
            }
        });
        listenerListas.setDaemon(true);
        listenerListas.start();

        // ✅ 2) Ahora sí: JOIN al servidor (él responderá con LIST y ya lo estarás escuchando)
        AdministradorDeOperaciones.getInstance().joinSalaServidor("main", nombre);

        nombreDestino = GRUPO;
        salaActual = "main";
        setTitle(nombre + " - #main (GRUPO)");
        setConversacionTextoSeguro(historialGrupoPorSala.getOrDefault("main", ""));

        BtnStickers.addActionListener(e -> mostrarStickerPicker());

        
        
        actualizarBotones();
    }

    
    private void mostrarStickerPicker() {
    javax.swing.JDialog dlg = new javax.swing.JDialog(this, "Stickers", false);

    JPanel grid = new JPanel(new java.awt.GridLayout(0, 3, 6, 6));
    grid.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 10, 10, 10));

    agregarSticker(grid, ":patito:",   "/Emojis/Patito.gif",   dlg);
    agregarSticker(grid, ":amor:",     "/Emojis/amor.png",     dlg);
    agregarSticker(grid, ":fantasma:", "/Emojis/fantasma.gif", dlg);
    agregarSticker(grid, ":fuego:",    "/Emojis/fuego.gif",    dlg);
    agregarSticker(grid, ":pastel:",   "/Emojis/pastel.gif",   dlg);
    agregarSticker(grid, ":noche:",    "/Emojis/noche.gif",    dlg);
    agregarSticker(grid, ":trofeo:",   "/Emojis/trofeo.gif",   dlg);

    javax.swing.JScrollPane sp = new javax.swing.JScrollPane(grid);
    sp.setPreferredSize(new java.awt.Dimension(260, 220)); // 👈 tamaño fijo real del picker
    dlg.setContentPane(sp);

    dlg.pack();
    dlg.setLocationRelativeTo(this);

    // Fuerza repintado final (ya con tamaño real)
    dlg.validate();
    dlg.repaint();

    dlg.setVisible(true);
}



    private void agregarSticker(javax.swing.JPanel grid, String token, String recurso, javax.swing.JDialog dlg) {
    java.net.URL url = getClass().getResource(recurso);
    System.out.println("Sticker: " + token + " recurso=" + recurso + " -> url=" + url);
    if (url == null) return;

    java.awt.Image thumbImg;

    try {
        // ✅ Método más estable: ImageIO (materializa a BufferedImage)
        java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(url);

        if (bi == null) {
            // fallback si ImageIO no pudo leerlo
            javax.swing.ImageIcon icon = new javax.swing.ImageIcon(url);
            thumbImg = icon.getImage();
        } else {
            thumbImg = bi;
        }
    } catch (Exception ex) {
        // fallback final
        javax.swing.ImageIcon icon = new javax.swing.ImageIcon(url);
        thumbImg = icon.getImage();
    }

    // Thumbnail fijo
    java.awt.Image thumb = thumbImg.getScaledInstance(48, 48, java.awt.Image.SCALE_SMOOTH);
    javax.swing.JButton btn = new javax.swing.JButton(new javax.swing.ImageIcon(thumb));

    btn.setPreferredSize(new java.awt.Dimension(64, 64));
    btn.setMargin(new java.awt.Insets(0, 0, 0, 0));
    btn.setFocusPainted(false);
    btn.setToolTipText(token);

    btn.addActionListener(e -> {
        Texto.setText(Texto.getText() + token + " ");
        dlg.dispose();
        Texto.requestFocusInWindow();
    });

    grid.add(btn);
}







    private void insertarTokenSticker(String token) {
        // inserta en el TextArea donde escribes el mensaje
        String actual = Texto.getText();
        if (actual == null) actual = "";
        if (!actual.isEmpty() && !actual.endsWith(" ")) actual += " ";
        Texto.setText(actual + token + " ");
        Texto.requestFocus();
    }

    
    
     // ------------------ SALAS ------------------

    private void joinSalaLocal(String sala) {
        sala = sala.trim();
        if (sala.isEmpty()) return;

        usuariosPorSala.putIfAbsent(sala, new LinkedHashMap<>());
        historialGrupoPorSala.putIfAbsent(sala, "");
        crearBotonSalaSiNoExiste(sala);

        // agregarme a mí mismo a la sala
        Map<String, JButton> map = usuariosPorSala.get(sala);
        map.putIfAbsent(nombre, crearBotonUsuario(nombre, true));
    }

    private void crearBotonSalaSiNoExiste(String sala) {
        if (botonesSala.containsKey(sala)) return;

        JButton bs = new JButton("#" + sala);
        bs.setForeground(Color.white);
        bs.setBackground(new Color(120, 120, 120));
        bs.addActionListener(this);
        botonesSala.put(sala, bs);
    }

    private void leaveSalaLocal(String sala) {
        sala = sala.trim();
        if (sala.isEmpty()) return;

        usuariosPorSala.remove(sala);
        historialGrupoPorSala.remove(sala);
        botonesSala.remove(sala);

        // si estaba en esa sala, moverme a main si existe
        if (sala.equals(salaActual)) {
            if (botonesSala.containsKey("main")) {
                salaActual = "main";
            } else if (!botonesSala.isEmpty()) {
                salaActual = botonesSala.keySet().iterator().next();
            } else {
                salaActual = "main";
                joinSalaLocal("main");
            }
            nombreDestino = GRUPO;
            setTitle(nombre + " - #" + salaActual + " (GRUPO)");
            setConversacionTextoSeguro(historialGrupoPorSala.getOrDefault(salaActual, ""));
        }
    }
    
     // ------------------ UI Helpers ------------------

    private void setConversacionTextoSeguro(String texto) {
        String finalText = (texto == null) ? "" : texto;

        SwingUtilities.invokeLater(() -> {
            if (am == null) {
                Conversacion.setText(finalText);
            } else {
                Conversacion.setText(am.formatoAMensaje(finalText));
            }

            // NO forzar caretPosition aquí (provoca layout/caret bugs con HTML + imágenes)
            // Si quieres bajar al final, hazlo con el scrollbar del JScrollPane (más seguro):
            try {
                javax.swing.JScrollPane sp = (javax.swing.JScrollPane) javax.swing.SwingUtilities.getAncestorOfClass(
                        javax.swing.JScrollPane.class, Conversacion);
                if (sp != null) {
                    javax.swing.JScrollBar bar = sp.getVerticalScrollBar();
                    bar.setValue(bar.getMaximum());
                }
            } catch (Exception ignore) {}
        });
    }



    private JButton crearBotonUsuario(String user, boolean esYo) {
        JButton b = new JButton(user);
        b.setForeground(Color.white);
        b.setBackground(esYo ? new Color(59, 89, 152) : new Color(234, 161, 27));
        b.addActionListener(this);
        return b;
    }

    private void actualizarBotones() {
        JPanel panel = new JPanel(new GridLayout(70, 0));
        panel.setBackground(Color.WHITE);

        // Botones de salas
        for (JButton bs : botonesSala.values()) panel.add(bs);

        // separador visual
        JButton sep = new JButton("----");
        sep.setEnabled(false);
        panel.add(sep);

        // Grupo (chat público)
        panel.add(grupo);

        // Usuarios de la sala actual
        Map<String, JButton> usuariosSala = usuariosPorSala.getOrDefault(salaActual, new LinkedHashMap<>());
        for (Map.Entry<String, JButton> entry : usuariosSala.entrySet()) {
            String user = entry.getKey();
            JButton btn = entry.getValue();

            // ✅ no mostrarme a mí mismo
            if (user.equals(nombre)) continue;

            panel.add(btn);
        }

        UsuariosConectados.setViewportView(panel);
    }
    
    private void procesarListaServidor(String raw) {
        // LIST|sala|u1,u2,u3
        if (raw == null || !raw.startsWith("LIST|")) return;

        String[] parts = raw.split("\\|", 3);
        if (parts.length < 3) return;

        String sala = parts[1];
        String lista = parts[2];

        // asegurar estructuras locales (sin auto-unirte a salas ajenas)
        joinSalaLocal(sala);

        Map<String, JButton> map = usuariosPorSala.get(sala);
        if (map == null) return;

        // usuarios que deben existir
        java.util.Set<String> deben = new java.util.HashSet<>();
        if (!lista.trim().isEmpty()) {
            for (String u : lista.split(",")) {
                String user = u.trim();
                if (!user.isEmpty()) deben.add(user);
            }
        }

        // agregar faltantes
        for (String u : deben) {
            map.putIfAbsent(u, crearBotonUsuario(u, u.equals(nombre)));
        }

        // remover los que ya no están
        map.keySet().removeIf(u -> !deben.contains(u));

        javax.swing.SwingUtilities.invokeLater(this::actualizarBotones);
    }

    
    // ------------------ RECEPCIÓN ------------------

    private void actualizar() throws IOException {
        Mensaje mensaje = AdministradorDeOperaciones.getInstance().recibe();

        switch (mensaje.getId()) {

            case 1: // JOIN_ID
            if (mensaje.getSala() != null && mensaje.getNombreOrigen() != null) {
                String sala = mensaje.getSala();
                String user = mensaje.getNombreOrigen();

                joinSalaLocal(sala);

                Map<String, JButton> map = usuariosPorSala.get(sala);
                map.putIfAbsent(user, crearBotonUsuario(user, user.equals(nombre)));

                actualizarBotones();

                // ✅ Respuesta controlada: contestar con JOINR (no genera eco)
                if (!user.equals(nombre)) {
                    try {
                        AdministradorDeOperaciones.getInstance().joinSalaRespuesta(sala, nombre);
                    } catch (IOException ex) {
                        Logger.getLogger(Cliente.class.getName()).log(Level.SEVERE, null, ex);
                    }
                }
            }
            break;

            case 2: // LEAVE_ID
                if (mensaje.getSala() != null && mensaje.getNombreOrigen() != null) {
                    String sala = mensaje.getSala();
                    String user = mensaje.getNombreOrigen();

                    Map<String, JButton> map = usuariosPorSala.get(sala);
                    if (map != null) {
                        map.remove(user);
                        actualizarBotones();
                    }
                }
                break;

            case 4: // MENSAJE_PUBLICO_ID
                if (mensaje.getSala() != null && mensaje.getNombreOrigen() != null) {
                    String sala = mensaje.getSala();
                    String origen = mensaje.getNombreOrigen();
                    String contenido = (mensaje.getMensaje() == null) ? "" : mensaje.getMensaje();

                    String linea = (origen.equals(nombre) ? "Tú" : origen) + ": " + contenido;

                    String hist = historialGrupoPorSala.getOrDefault(sala, "");
                    String nuevo = hist + (hist.isEmpty() ? "" : "\n") + linea;
                    historialGrupoPorSala.put(sala, nuevo);

                    if (sala.equals(salaActual) && nombreDestino.equals(GRUPO)) {
                        setConversacionTextoSeguro(nuevo);
                        grupo.setForeground(Color.white);
                        grupo.setBackground(new Color(59, 89, 152));
                    } else {
                        // si llega msg de otra sala, marca el botón de la sala como pendiente
                        JButton bs = botonesSala.get(sala);
                        if (bs != null) {
                            bs.setForeground(Color.white);
                            bs.setBackground(new Color(234, 161, 27));
                        }
                    }
                }
                break;
                
                case 5: // JOINR_ID
                if (mensaje.getSala() != null && mensaje.getNombreOrigen() != null) {
                    String sala = mensaje.getSala();
                    String user = mensaje.getNombreOrigen();

                    joinSalaLocal(sala);

                    Map<String, JButton> map = usuariosPorSala.get(sala);
                    map.putIfAbsent(user, crearBotonUsuario(user, user.equals(nombre)));

                    actualizarBotones();
                    // ✅ NO responder aquí
                }
                break;

            case 3: // MENSAJE_PRIVADO_ID
                manejarPrivado(mensaje);
                break;

            default:
                break;
        }
    }

    // ------------------ PRIVADOS (mantiene tu fix 1 y 2) ------------------

    private void manejarPrivado(Mensaje mensaje) {
        if (mensaje.getNombreOrigen() == null) return;

        // mostrar si:
        // - yo soy origen (para que yo también lo vea)
        // - o yo soy destino
        if (mensaje.getNombreOrigen().equals(nombre) ||
                (mensaje.getNombreDestino() != null && mensaje.getNombreDestino().equals(nombre))) {
            visualizarMensajePrivado(mensaje);
        }
    }

    private void visualizarMensajePrivado(Mensaje mensaje) {

        String chatCon;
        boolean yoSoyElOrigen = mensaje.getNombreOrigen().equals(nombre);

        if (yoSoyElOrigen) {
            chatCon = mensaje.getNombreDestino();
            mensaje.setNombreOrigen("Tú");
        } else {
            chatCon = mensaje.getNombreOrigen();
        }

        if (chatCon == null) return;

        String historial = conversaciones.getOrDefault(chatCon, "");
        String nuevo = historial + (historial.isEmpty() ? "" : "\n")
                + mensaje.getNombreOrigen() + ": " + (mensaje.getMensaje() == null ? "" : mensaje.getMensaje());

        conversaciones.put(chatCon, nuevo);

        // si estoy viendo ese chat, mostrar; si no, pendiente
        if (nombreDestino.equals(chatCon)) {
            setConversacionTextoSeguro(nuevo);
        } else {
            // marcar el usuario como pendiente en la sala actual (si está)
            Map<String, JButton> map = usuariosPorSala.get(salaActual);
            if (map != null) {
                JButton b = map.get(chatCon);
                if (b != null) {
                    b.setForeground(Color.white);
                    b.setBackground(new Color(234, 161, 27));
                }
            }
        }
    }

    
    
    
    

    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jScrollPane2 = new javax.swing.JScrollPane();
        jScrollPane1 = new javax.swing.JScrollPane();
        Conversacion = new javax.swing.JEditorPane();
        UsuariosConectados = new javax.swing.JScrollPane();
        jScrollPane3 = new javax.swing.JScrollPane();
        Texto = new javax.swing.JTextArea();
        Enviar = new javax.swing.JButton();
        BtnStickers = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        setBackground(new java.awt.Color(254, 254, 254));

        jScrollPane1.setViewportView(Conversacion);

        jScrollPane2.setViewportView(jScrollPane1);

        UsuariosConectados.setBackground(new java.awt.Color(254, 254, 254));

        Texto.setColumns(20);
        Texto.setRows(5);
        jScrollPane3.setViewportView(Texto);

        Enviar.setText("Enviar");
        Enviar.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                EnviarActionPerformed(evt);
            }
        });

        BtnStickers.setText("Stickers");

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addGroup(layout.createSequentialGroup()
                        .addGap(114, 114, 114)
                        .addComponent(BtnStickers)
                        .addGap(127, 127, 127)
                        .addComponent(Enviar, javax.swing.GroupLayout.DEFAULT_SIZE, 94, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING, false)
                            .addComponent(jScrollPane3, javax.swing.GroupLayout.Alignment.LEADING)
                            .addComponent(jScrollPane2, javax.swing.GroupLayout.DEFAULT_SIZE, 309, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(UsuariosConectados)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(UsuariosConectados)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(Enviar))
            .addGroup(layout.createSequentialGroup()
                .addComponent(jScrollPane2, javax.swing.GroupLayout.PREFERRED_SIZE, 253, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jScrollPane3, javax.swing.GroupLayout.PREFERRED_SIZE, 52, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addComponent(BtnStickers)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void EnviarActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_EnviarActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_EnviarActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
    try {
        for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
            if ("Nimbus".equals(info.getName())) {
                javax.swing.UIManager.setLookAndFeel(info.getClassName());
                break;
            }
        }
    } catch (Exception ex) {
        java.util.logging.Logger.getLogger(Cliente.class.getName())
                .log(java.util.logging.Level.SEVERE, null, ex);
    }

    javax.swing.SwingUtilities.invokeLater(() -> {
        try {
            Cliente c = new Cliente();
            c.setVisible(true);

            Thread thread = new Thread(c);
            thread.start();
        } catch (IOException ex) {
            java.util.logging.Logger.getLogger(Cliente.class.getName())
                    .log(java.util.logging.Level.SEVERE, null, ex);
        }
    });
}


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton BtnStickers;
    private javax.swing.JEditorPane Conversacion;
    private javax.swing.JButton Enviar;
    private javax.swing.JTextArea Texto;
    private javax.swing.JScrollPane UsuariosConectados;
    private javax.swing.JScrollPane jScrollPane1;
    private javax.swing.JScrollPane jScrollPane2;
    private javax.swing.JScrollPane jScrollPane3;
    // End of variables declaration//GEN-END:variables

    
    static class StickerButton extends javax.swing.JButton {
    private final javax.swing.Icon icono;

    StickerButton(javax.swing.Icon icono) {
        this.icono = icono;
        setPreferredSize(new java.awt.Dimension(64, 64));
        setMinimumSize(new java.awt.Dimension(64, 64));
        setMaximumSize(new java.awt.Dimension(64, 64));
        setMargin(new java.awt.Insets(0, 0, 0, 0));
        setFocusPainted(false);
        setContentAreaFilled(true);
        setBorderPainted(true);
    }

    @Override
    protected void paintComponent(java.awt.Graphics g) {
        super.paintComponent(g);
        if (icono != null) {
            int x = (getWidth() - icono.getIconWidth()) / 2;
            int y = (getHeight() - icono.getIconHeight()) / 2;
            icono.paintIcon(this, g, Math.max(0, x), Math.max(0, y));
        }
    }
}

    
    
    @Override
    public void run() {
        while (true) {
            try {
                actualizar();
            } catch (IOException ex) {
                Logger.getLogger(Cliente.class.getName()).log(Level.SEVERE, null, ex);
            }
        }
    }

    @Override
    public void actionPerformed(ActionEvent ae) {

        if (ae.getSource().equals(Enviar)) {
            try {
                String texto = Texto.getText().trim();
                if (texto.isEmpty()) return;

                // comandos
                if (texto.startsWith("/join ")) {
                    String sala = texto.substring(6).trim();
                    if (!sala.isEmpty()) {
                        joinSalaLocal(sala);
                        AdministradorDeOperaciones.getInstance().joinSalaServidor(sala, nombre);
                        salaActual = sala;
                        nombreDestino = GRUPO;
                        setTitle(nombre + " - #" + salaActual + " (GRUPO)");
                        actualizarBotones();
                        setConversacionTextoSeguro(historialGrupoPorSala.getOrDefault(salaActual, ""));
                    }
                    Texto.setText("");
                    return;
                }

                if (texto.startsWith("/leave ")) {
                    String sala = texto.substring(7).trim();
                    if (!sala.isEmpty() && !sala.equals("main")) {
                        AdministradorDeOperaciones.getInstance().leaveSalaServidor(sala, nombre);
                        leaveSalaLocal(sala);
                        actualizarBotones();
                    }
                    Texto.setText("");
                    return;
                }

                // enviar normal
                String msgFinal = texto; // <-- NO formato aquí

                if (nombreDestino.equals(GRUPO)) {
                    AdministradorDeOperaciones.getInstance().mensajeASala(salaActual, msgFinal, nombre);
                } else {
                    AdministradorDeOperaciones.getInstance().mensajePrivado(nombre, nombreDestino, msgFinal);
                }

                Texto.setText("");

            } catch (IOException ex) {
                Logger.getLogger(Cliente.class.getName()).log(Level.SEVERE, null, ex);
            }
        } else {
            JButton b = (JButton) ae.getSource();
            String txt = b.getText();

            // botón sala
            if (txt.startsWith("#")) {
                salaActual = txt.substring(1);
                nombreDestino = GRUPO;

                // quitar pendiente de sala
                b.setForeground(Color.white);
                b.setBackground(new Color(120, 120, 120));

                setTitle(nombre + " - #" + salaActual + " (GRUPO)");
                setConversacionTextoSeguro(historialGrupoPorSala.getOrDefault(salaActual, ""));
                actualizarBotones();
                habilitarEnvio();
                return;
            }

            // grupo
            if (txt.equals("GRUPO")) {
                nombreDestino = GRUPO;
                grupo.setForeground(Color.white);
                grupo.setBackground(new Color(59, 89, 152));
                setTitle(nombre + " - #" + salaActual + " (GRUPO)");
                setConversacionTextoSeguro(historialGrupoPorSala.getOrDefault(salaActual, ""));
                habilitarEnvio();
                return;
            }

            // usuario (privado)
            nombreDestino = txt;

            // quitar pendiente de usuario (si existe en sala actual)
            b.setForeground(Color.white);
            b.setBackground(new Color(59, 89, 152));

            setTitle(nombre + " - " + nombreDestino);
            setConversacionTextoSeguro(conversaciones.getOrDefault(nombreDestino, ""));
            habilitarEnvio();
        }
    }

    private boolean analizarTextoAEnviar(String Mensaje) {
        int tam = Mensaje.length();
        if (tam > 0) {
            char c;
            for (int i = 0; i < tam; i++) {
                c = Mensaje.charAt(i);
                if (c != ' ' && c != 10)
                    return true;
            }
        }
        return false;
    }

    private void habilitarEnvio() {
        if (analizarTextoAEnviar(Texto.getText()) && (nombreDestino.length() > 0 || nombreDestino.equals(GRUPO)))
            Enviar.setEnabled(true);
        else
            Enviar.setEnabled(false);
    }

    @Override
    public void insertUpdate(DocumentEvent de) {
        habilitarEnvio();
    }

    @Override
    public void removeUpdate(DocumentEvent de) {
        habilitarEnvio();
    }

    @Override
    public void changedUpdate(DocumentEvent de) {
        habilitarEnvio();
    }
    
    // Convierte cualquier Image ya cargada a BufferedImage
    private static java.awt.image.BufferedImage toBufferedImage(java.awt.Image img) {
        int w = img.getWidth(null);
        int h = img.getHeight(null);

        if (w <= 0) w = 48;
        if (h <= 0) h = 48;

        java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(
                w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB
        );
        java.awt.Graphics2D g2 = b.createGraphics();
        g2.drawImage(img, 0, 0, null);
        g2.dispose();
        return b;
    }

    // Carga una imagen (incluye GIF) de forma BLOQUEANTE usando MediaTracker
    private static java.awt.Image loadImageBlocking(java.net.URL url) {
        java.awt.Image img = java.awt.Toolkit.getDefaultToolkit().createImage(url);

        java.awt.MediaTracker mt = new java.awt.MediaTracker(new java.awt.Canvas());
        mt.addImage(img, 0);
        try {
            mt.waitForAll();
        } catch (InterruptedException ignored) {}

        return img;
    }
    
    
    // ======================================================
    // Helpers Stickers (no chocan con otros nombres)
    // ======================================================
    private static java.awt.Image stickerLoadImageBlocking(java.net.URL url) {
        java.awt.Image img = java.awt.Toolkit.getDefaultToolkit().createImage(url);

        java.awt.MediaTracker mt = new java.awt.MediaTracker(new java.awt.Canvas());
        mt.addImage(img, 0);
        try {
            mt.waitForAll();
        } catch (InterruptedException ignored) {}

        return img;
    }

    private static java.awt.image.BufferedImage stickerToBufferedImage(java.awt.Image img) {
        int w = img.getWidth(null);
        int h = img.getHeight(null);

        if (w <= 0) w = 48;
        if (h <= 0) h = 48;

        java.awt.image.BufferedImage bimg =
                new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);

        java.awt.Graphics2D g2 = bimg.createGraphics();
        g2.drawImage(img, 0, 0, null);
        g2.dispose();

        return bimg;
    }


}