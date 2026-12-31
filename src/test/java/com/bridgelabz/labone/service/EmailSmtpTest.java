package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.config.AsyncConfig;
import com.bridgelabz.labone.dto.email.TaskAssignedEmail;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.impl.EmailSender;
import com.bridgelabz.labone.service.impl.EmailServiceImpl;
import com.bridgelabz.labone.service.impl.EmailTemplateRenderer;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends real SMTP messages to a fake mail server with the settings from application.yml. Needs no Docker.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, classes = {
        AsyncConfig.class, EmailServiceImpl.class, EmailSender.class, EmailTemplateRenderer.class,
        EmailSmtpTest.Transactions.class})
@ImportAutoConfiguration({MailSenderAutoConfiguration.class, TaskExecutionAutoConfiguration.class})
@ExtendWith(OutputCaptureExtension.class)
class EmailSmtpTest {

    private static final GreenMail MAIL_SERVER = new GreenMail(ServerSetupTest.SMTP.dynamicPort());

    @Autowired EmailService emailService;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean AppUserRepository appUserRepository;

    @DynamicPropertySource
    static void mailSettings(DynamicPropertyRegistry registry) {
        MAIL_SERVER.setUser("labone", "test-password");
        MAIL_SERVER.start();
        registry.add("MAIL_ENABLED", () -> "true");
        registry.add("MAIL_HOST", () -> "127.0.0.1");
        registry.add("MAIL_PORT", () -> MAIL_SERVER.getSmtp().getPort());
        registry.add("MAIL_USERNAME", () -> "labone");
        registry.add("MAIL_PASSWORD", () -> "test-password");
        // TLS stays required, as in production; only the fake server's self-signed certificate is trusted here.
        registry.add("spring.mail.properties.mail.smtp.ssl.trust", () -> "127.0.0.1");
        registry.add("spring.mail.properties.mail.smtp.ssl.checkserveridentity", () -> "false");
        registry.add("MAIL_FROM", () -> "labone@example.test");
        registry.add("FRONTEND_URL", () -> "https://labone.example.test");
    }

    @AfterAll
    static void stopServer() {
        MAIL_SERVER.stop();
    }

    @BeforeEach
    void setUp() throws Exception {
        MAIL_SERVER.purgeEmailFromAllMailboxes();
        AppUser user = new AppUser();
        user.setFullName("Ravi Rao");
        user.setEmail("ravi@example.test");
        when(appUserRepository.findById(anyString())).thenReturn(Optional.of(user));
    }

    @Test
    void email_arrivesWithBothPartsAndTheSender(CapturedOutput output) throws Exception {
        MDC.put("requestId", "request-1");
        try {
            emailService.send(email("Payment API – phase 1"));
        } finally {
            MDC.remove("requestId");
        }

        MimeMessage message = receiveOne();
        assertThat(message.getSubject()).isEqualTo("Task assigned to you: Payment API – phase 1");
        assertThat(message.getAllRecipients()).containsExactly(new InternetAddress("ravi@example.test"));
        assertThat(message.getFrom()[0]).hasToString("LabOne <labone@example.test>");
        assertThat(message.getHeader("Auto-Submitted")).containsExactly("auto-generated");
        assertThat(GreenMailUtil.getBody(message)).contains("text/plain", "text/html");
        await(() -> output.getOut().lines()
                .anyMatch(line -> line.contains("Sent TaskAssignedEmail") && line.contains("[request-1]")));
    }

    @Test
    void insideATransaction_theEmailWaitsForTheCommit() throws Exception {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            emailService.send(email("Committed"));
            assertThat(MAIL_SERVER.waitForIncomingEmail(500, 1)).isFalse();
        });

        assertThat(receiveOne().getSubject()).endsWith("Committed");
    }

    @Test
    void rolledBackTransaction_sendsNothing() throws Exception {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            emailService.send(email("Rolled back"));
            status.setRollbackOnly();
        });
        emailService.send(email("Next"));

        assertThat(receiveOne().getSubject()).endsWith("Next");
        assertThat(MAIL_SERVER.waitForIncomingEmail(500, 2)).isFalse();
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 50 && !condition.getAsBoolean(); i++) {
            Thread.sleep(100);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private static MimeMessage receiveOne() {
        assertThat(MAIL_SERVER.waitForIncomingEmail(10_000, 1)).isTrue();
        assertThat(MAIL_SERVER.getReceivedMessages()).hasSize(1);
        return MAIL_SERVER.getReceivedMessages()[0];
    }

    private static TaskAssignedEmail email(String title) {
        return new TaskAssignedEmail("user-1", title, "SupportIQ", "Priya Shah",
                LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 8), "HIGH");
    }

    /** Commits and rolls back like a real one, without a database. */
    @TestConfiguration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class Transactions {

        @Bean
        PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                }

                @Override
                protected void doRollback(DefaultTransactionStatus status) {
                }
            };
        }
    }
}
