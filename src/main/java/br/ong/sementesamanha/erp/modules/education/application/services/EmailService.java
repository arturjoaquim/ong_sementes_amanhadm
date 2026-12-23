package br.ong.sementesamanha.erp.modules.education.application.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;
    private final boolean mailEnabled;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                        @Value("${app.mail.from:noreply.ajobrsis@gmail.com}") String fromAddress,
                        @Value("${app.mail.enabled:true}") boolean mailEnabled) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
        this.mailEnabled = mailEnabled;
    }

    public void sendUserCredentials(String recipientEmail, String login, String rawPassword) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("E-mail do destinatário é obrigatório para envio de credenciais.");
        }

        if (!mailEnabled) {
            log.info("Envio de e-mail desabilitado (app.mail.enabled=false). Credenciais geradas para o usuário '{}'.", login);
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("Serviço de e-mail (JavaMailSender) não está configurado.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipientEmail.trim());
        message.setSubject("ONG Sementes do Amanhã - Suas credenciais de acesso");
        message.setText(
                "Olá,\n\n" +
                "Seu acesso ao sistema da ONG Sementes do Amanhã foi criado.\n\n" +
                "Usuário (login): " + login + "\n" +
                "Senha inicial: " + rawPassword + "\n\n" +
                "Por segurança, mantenha esta senha em sigilo e não a compartilhe com terceiros.\n\n" +
                "Atenciosamente,\n" +
                "Equipe ONG Sementes do Amanhã"
        );

        mailSender.send(message);
        log.info("E-mail com credenciais iniciais enviado com sucesso para o usuário '{}'.", login);
    }

    public void sendPasswordResetLink(String recipientEmail, String login, String resetUrl, int expirationMinutes) {
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("E-mail do destinatário é obrigatório para recuperação de senha.");
        }

        if (!mailEnabled) {
            log.info("Envio de e-mail desabilitado (app.mail.enabled=false). Link de recuperação gerado para o usuário '{}'.", login);
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new IllegalStateException("Serviço de e-mail (JavaMailSender) não está configurado.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipientEmail.trim());
        message.setSubject("ONG Sementes do Amanhã - Redefinição de senha");
        message.setText(
                "Olá,\n\n" +
                "Recebemos uma solicitação para redefinir a senha da conta '" + login + "'.\n\n" +
                "Acesse o link abaixo para cadastrar uma nova senha (válido por " + expirationMinutes + " minutos):\n" +
                resetUrl + "\n\n" +
                "Se você não solicitou esta alteração, ignore este e-mail.\n\n" +
                "Atenciosamente,\n" +
                "Equipe ONG Sementes do Amanhã"
        );

        mailSender.send(message);
        log.info("E-mail de redefinição de senha enviado com sucesso para o usuário '{}'.", login);
    }
}
