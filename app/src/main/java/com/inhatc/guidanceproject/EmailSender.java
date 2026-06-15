package com.inhatc.guidanceproject;

import android.os.Handler;
import android.os.Looper;

import java.io.UnsupportedEncodingException;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

public class EmailSender {

    // ─── Gmail 계정 설정 ────────────────────────────────────────────────────────
    // 1) 아래 SENDER_EMAIL 에 인증 메일을 보낼 Gmail 주소를 입력하세요.
    // 2) SENDER_PASSWORD 는 Gmail 일반 비밀번호가 아닌 '앱 비밀번호' 를 사용해야 합니다.
    //    발급 방법: myaccount.google.com → 보안 → 2단계 인증 → 앱 비밀번호
    private static final String SENDER_EMAIL    = "luckydicegood@gmail.com";
    private static final String SENDER_PASSWORD = "vgpu mmls avwt virz";

    public interface Callback {
        void onSuccess();
        void onFailure(String error);
    }

    private static final ExecutorService executor   = Executors.newSingleThreadExecutor();
    private static final Handler         mainHandler = new Handler(Looper.getMainLooper());
    private static final Random          random      = new Random();

    public static String generateCode() {
        return String.format("%06d", random.nextInt(1_000_000));
    }

    public static void sendCode(String toEmail, String code, Callback callback) {
        executor.execute(() -> {
            try {
                Properties props = new Properties();
                props.put("mail.smtp.host",            "smtp.gmail.com");
                props.put("mail.smtp.port",            "587");
                props.put("mail.smtp.auth",            "true");
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.ssl.trust",       "smtp.gmail.com");

                Session session = Session.getInstance(props, new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD);
                    }
                });

                MimeMessage msg = new MimeMessage(session);
                msg.setFrom(new InternetAddress(SENDER_EMAIL, "GuideBot"));
                msg.addRecipient(Message.RecipientType.TO, new InternetAddress(toEmail));
                msg.setSubject("[GuideBot] Email Verification Code");
                msg.setText(
                        "Hello, this is GuideBot.\n\n" +
                        "Your verification code: " + code + "\n\n" +
                        "This code will expire in 5 minutes.\n" +
                        "If you did not request this, please ignore this email."
                );

                Transport.send(msg);
                mainHandler.post(callback::onSuccess);

            } catch (MessagingException | UnsupportedEncodingException e) {
                mainHandler.post(() -> callback.onFailure(e.getMessage()));
            }
        });
    }
}

