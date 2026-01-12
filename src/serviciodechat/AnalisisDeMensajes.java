package serviciodechat;

public class AnalisisDeMensajes
{
    public String formatoAMensaje(String mensaje) {
        if (mensaje == null) return "";

        String m = mensaje;

        // Unicode (tus replaces)
        m = m.replace(">:(", "😡");
        m = m.replace(":(", "☹️");
        m = m.replace("xD", "😆");
        m = m.replace(":D", "😃");
        m = m.replace(":P", "😛");
        m = m.replace(";P", "😜");
        m = m.replace(":o", "😮");
        m = m.replace(":)", "🙂");
        m = m.replace("<3", "💚");

        // Convertir a HTML base
        String html = "<html><body style='font-family:sans-serif; font-size:12px;'>"
                + escapeHtml(m).replace("\n", "<br>")
                + "</body></html>";



        // ✅ Stickers (sobre html)

        html = reemplazarSticker(html, ":patito:", "/Emojis/Patito.gif");
        html = reemplazarSticker(html, ":fantasma:", "/Emojis/fantasma.gif");
        html = reemplazarSticker(html, ":fuego:", "/Emojis/fuego.gif");
        html = reemplazarSticker(html, ":pastel:", "/Emojis/pastel.gif");
        html = reemplazarSticker(html, ":noche:", "/Emojis/noche.gif");
        html = reemplazarSticker(html, ":trofeo:", "/Emojis/trofeo.gif");
        html = reemplazarSticker(html, ":amor:", "/Emojis/amor.png");

        
        return html; // ✅ regresa HTML, no m
    }



    // Si sigues usando un componente que soporta HTML, puedes dejarlo en HTML.
    // Si estás usando JTextArea, te conviene que sea texto normal con saltos \n.
    public String formatoDescripcion(String descripcion, int tope)
    {
        if (descripcion == null) return "";

        // Versión simple: corta en líneas de longitud "tope"
        StringBuilder sb = new StringBuilder();
        int i = 0;

        while (i < descripcion.length())
        {
            int fin = Math.min(i + tope, descripcion.length());

            // intenta cortar en espacio para no partir palabras (si se puede)
            int corte = fin;
            if (fin < descripcion.length())
            {
                int ultimoEspacio = descripcion.lastIndexOf(' ', fin);
                if (ultimoEspacio > i) corte = ultimoEspacio;
            }

            sb.append(descripcion, i, corte).append("\n");

            // saltar espacios
            i = corte;
            while (i < descripcion.length() && descripcion.charAt(i) == ' ') i++;
        }

        return sb.toString().trim();
    }
    
    private String reemplazarSticker(String html, String token, String recurso) {
        try {
            java.net.URL url = getClass().getResource(recurso);
            if (url == null) return html;

            String img = "<img src=\"" + url.toExternalForm()
                    + "\" width=\"28\" height=\"28\" alt=\"" + token
                    + "\" style=\"vertical-align:middle;\" />";

            return html.replace(token, img);
        } catch (Exception e) {
            return html;
        }
    }
    
    private String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
    
}
