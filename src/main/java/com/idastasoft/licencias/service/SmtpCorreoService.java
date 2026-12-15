package com.idastasoft.licencias.service;

import com.idastasoft.licencias.model.ClienteCodigo;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Properties;

/**
 * REQ-HUB-RECUP-01 / HUB-CUENTA-BAJA-01: SMTP configurable por HUB_SMTP_*.
 * Sin host configurado NO se guarda codigo: el llamador decide responder con
 * honestidad. Nunca se registra el codigo en logs (ni el correo completo).
 */
@Service
public class SmtpCorreoService implements CorreoService {

    private static final Logger log = LoggerFactory.getLogger(SmtpCorreoService.class);

    @Value("${HUB_SMTP_HOST:}")
    private String host;

    @Value("${HUB_SMTP_PORT:587}")
    private int puerto;

    @Value("${HUB_SMTP_USER:}")
    private String usuario;

    @Value("${HUB_SMTP_PASS:}")
    private String clave;

    @Value("${HUB_SMTP_STARTTLS:true}")
    private boolean starttls;

    @Value("${HUB_SMTP_AUTH:}")
    private String auth;

    @Value("${HUB_SMTP_FROM:}")
    private String remitente;

    @Override
    public boolean enviarCodigo(String correo, String codigo, String tipo) {
        if (host == null || host.isBlank()) {
            log.warn("SMTP sin configurar: no se envia codigo a {}", mascara(correo));
            return false;
        }
        boolean recuperacion = ClienteCodigo.TIPO_RECUPERACION.equals(tipo);
        String asunto = recuperacion
                ? "Tu codigo de recuperacion de KUSKA"
                : "Confirma la baja de tu cuenta del Hub";
        String cuerpo = recuperacion
                ? "Usa este codigo para restablecer tu contraseña del Hub: " + codigo
                  + ". Caduca en 10 minutos y sirve una sola vez. Si no lo solicitaste, ignora este correo."
                : "Usa este codigo para confirmar la eliminacion de tus datos personales del Hub: " + codigo
                  + ". Caduca en 10 minutos y sirve una sola vez. Tu licencia y tus dispositivos NO se eliminan.";
        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", host);
            props.put("mail.smtp.port", String.valueOf(puerto));
            boolean conAuth = (auth == null || auth.isBlank())
                    ? (usuario != null && !usuario.isBlank())
                    : Boolean.parseBoolean(auth);
            props.put("mail.smtp.auth", String.valueOf(conAuth));
            props.put("mail.smtp.starttls.enable", String.valueOf(starttls));
            props.put("mail.smtp.connectiontimeout", "5000");
            props.put("mail.smtp.timeout", "5000");
            Session sesion = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(usuario == null ? "" : usuario, clave == null ? "" : clave);
                }
            });
            MimeMessage mensaje = new MimeMessage(sesion);
            String de = (remitente != null && !remitente.isBlank()) ? remitente : usuario;
            if (de == null || de.isBlank()) {
                log.warn("SMTP sin remitente: no se envia codigo a {}", mascara(correo));
                return false;
            }
            mensaje.setFrom(new InternetAddress(de));
            mensaje.setRecipients(Message.RecipientType.TO, InternetAddress.parse(correo));
            mensaje.setSubject(asunto, "UTF-8");
            mensaje.setText(cuerpo, "UTF-8");
            Transport.send(mensaje);
            return true;
        } catch (Exception e) {
            // Best-effort aislado: nunca se traga un error dentro de una transaccion
            // ajena; aqui solo reportamos y el llamador decide no persistir nada.
            log.warn("Fallo al enviar correo a {}: {}", mascara(correo), e.getClass().getSimpleName());
            return false;
        }
    }

    private static String mascara(String correo) {
        if (correo == null || correo.isBlank()) return "-";
        int arroba = correo.indexOf('@');
        if (arroba <= 1) return "***";
        return correo.substring(0, 1) + "***" + correo.substring(arroba);
    }
}
