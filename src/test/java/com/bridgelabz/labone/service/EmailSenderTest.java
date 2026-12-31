package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bridgelabz.labone.config.EmailProperties;
import com.bridgelabz.labone.dto.email.TimesheetReturnedEmail;
import com.bridgelabz.labone.entity.AppUser;
import com.bridgelabz.labone.repository.AppUserRepository;
import com.bridgelabz.labone.service.impl.EmailSender;
import com.bridgelabz.labone.service.impl.EmailServiceImpl;
import com.bridgelabz.labone.service.impl.EmailTemplateRenderer;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class EmailSenderTest {

    private static final String ADDRESS = "ravi@example.test";
    private static final TimesheetReturnedEmail EMAIL =
            new TimesheetReturnedEmail("user-1", LocalDate.of(2027, 1, 5), "Priya Shah", "Add the task");

    @Mock AppUserRepository appUserRepository;
    @Mock JavaMailSender mailSender;
    @Mock ApplicationEventPublisher eventPublisher;

    private EmailSender sender;

    @BeforeEach
    void setUp() {
        EmailProperties properties = properties(true);
        sender = new EmailSender(properties, new EmailTemplateRenderer(properties), appUserRepository, mailSender);
        lenient().when(mailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void inactiveUser_getsNoEmail() {
        recipient("INACTIVE");

        sender.onNotification(EMAIL);

        verifyNoInteractions(mailSender);
    }

    @Test
    void missingUser_getsNoEmail() {
        when(appUserRepository.findById("user-1")).thenReturn(Optional.empty());

        sender.onNotification(EMAIL);

        verifyNoInteractions(mailSender);
    }

    @Test
    void shortOutage_isRetriedUntilSent(CapturedOutput output) {
        recipient("ACTIVE");
        doThrow(new MailSendException("down")).doThrow(new MailSendException("down")).doNothing()
                .when(mailSender).send(any(MimeMessage.class));

        sender.onNotification(EMAIL);

        verify(mailSender, times(3)).send(any(MimeMessage.class));
        assertThat(output).contains("Sent TimesheetReturnedEmail to user id=user-1");
    }

    @Test
    void longOutage_isLoggedWithoutTheAddress_andNeverThrown(CapturedOutput output) {
        recipient("ACTIVE");
        doThrow(new MailSendException("550 <" + ADDRESS + "> rejected")).when(mailSender).send(any(MimeMessage.class));

        assertThatCode(() -> sender.onNotification(EMAIL)).doesNotThrowAnyException();

        verify(mailSender, times(3)).send(any(MimeMessage.class));
        assertThat(output).contains("Could not send TimesheetReturnedEmail to user id=user-1", "550 <<recipient>> rejected")
                .doesNotContain(ADDRESS);
    }

    @Test
    void wrongPassword_isNotRetried() {
        recipient("ACTIVE");
        doThrow(new MailAuthenticationException("bad login")).when(mailSender).send(any(MimeMessage.class));

        sender.onNotification(EMAIL);

        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void service_queuesTheEmailOnlyWhenEmailIsOn() {
        new EmailServiceImpl(properties(false), eventPublisher).send(EMAIL);
        verify(eventPublisher, never()).publishEvent(any(Object.class));

        new EmailServiceImpl(properties(true), eventPublisher).send(EMAIL);
        verify(eventPublisher).publishEvent((Object) EMAIL);
    }

    @Test
    void turningEmailOn_needsASenderAndTheFrontendAddress() {
        assertThatIllegalStateException()
                .isThrownBy(() -> new EmailProperties(true, "", "https://labone.example.test", Duration.ZERO));
        assertThatIllegalStateException()
                .isThrownBy(() -> new EmailProperties(true, "labone@example.test", " ", Duration.ZERO));
        assertThatCode(() -> new EmailProperties(false, "", "", Duration.ZERO)).doesNotThrowAnyException();
    }

    private void recipient(String status) {
        AppUser user = new AppUser();
        user.setId("user-1");
        user.setFullName("Ravi Rao");
        user.setEmail(ADDRESS);
        user.setStatus(status);
        when(appUserRepository.findById("user-1")).thenReturn(Optional.of(user));
    }

    private static EmailProperties properties(boolean enabled) {
        return new EmailProperties(enabled, "labone@example.test", "https://labone.example.test", Duration.ZERO);
    }
}
