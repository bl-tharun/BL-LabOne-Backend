package com.bridgelabz.labone.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bridgelabz.labone.config.EmailProperties;
import com.bridgelabz.labone.dto.email.EmailContent;
import com.bridgelabz.labone.dto.email.TaskAssignedEmail;
import com.bridgelabz.labone.dto.email.TaskBlockedEmail;
import com.bridgelabz.labone.dto.email.TimesheetReturnedEmail;
import com.bridgelabz.labone.service.impl.EmailTemplateRenderer;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class EmailTemplateRendererTest {

    private final EmailTemplateRenderer renderer = new EmailTemplateRenderer(
            new EmailProperties(true, "labone@example.test", "https://labone.example.test/", Duration.ZERO));

    @Test
    void taskAssigned_showsTheTaskInBothParts() {
        EmailContent email = renderer.render(assigned("Payment API"), "Ravi Rao");

        assertThat(email.subject()).isEqualTo("Task assigned to you: Payment API");
        for (String body : new String[] {email.html(), email.text()}) {
            assertThat(body).contains("Hi Ravi Rao,", "Priya Shah assigned you a task.", "Payment API", "SupportIQ",
                    "High", "Mon, 4 Jan 2027", "Fri, 8 Jan 2027", "https://labone.example.test/tasks");
            assertThat(body).doesNotContain("{{");
        }
    }

    @Test
    void taskBlocked_showsTheReasonAndTheTimeInIst() {
        // 20:00 UTC is 01:30 the next day in IST (NFR-10)
        EmailContent email = renderer.render(new TaskBlockedEmail("lead", "Payment API", "SupportIQ", null,
                "Waiting for access", Instant.parse("2027-01-04T20:00:00Z")), "Priya Shah");

        assertThat(email.subject()).isEqualTo("Task blocked for 2 days: Payment API");
        for (String body : new String[] {email.html(), email.text()}) {
            assertThat(body).contains("Waiting for access", "Tue, 5 Jan 2027, 01:30 IST", "None",
                    "https://labone.example.test/tasks");
            assertThat(body).doesNotContain("{{");
        }
    }

    @Test
    void timesheetReturned_showsTheNoteAndLinksToTheTimesheet() {
        EmailContent email = renderer.render(new TimesheetReturnedEmail("engineer", LocalDate.of(2027, 1, 5),
                "Priya Shah", "Add the task\nfor the afternoon"), "Ravi Rao");

        assertThat(email.subject()).isEqualTo("Timesheet returned: Tue, 5 Jan 2027");
        for (String body : new String[] {email.html(), email.text()}) {
            assertThat(body).contains("Priya Shah returned your timesheet for Tue, 5 Jan 2027",
                    "Add the task\nfor the afternoon", "https://labone.example.test/timesheet");
            assertThat(body).doesNotContain("{{");
        }
    }

    @Test
    void userText_isEscapedInHtml_andKeptAsTypedInPlainText() {
        EmailContent email = renderer.render(assigned("<script>alert(1)</script> & $1 {{link}}"), "Ravi Rao");

        assertThat(email.html()).doesNotContain("<script>")
                .contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; $1 {{link}}");
        assertThat(email.text()).contains("<script>alert(1)</script> & $1 {{link}}");
    }

    @Test
    void lineBreaksInATitle_cannotAddMailHeaders() {
        EmailContent email = renderer.render(assigned("Report\r\nBcc: someone@example.test"), "Ravi Rao");

        assertThat(email.subject()).isEqualTo("Task assigned to you: Report Bcc: someone@example.test");
    }

    private static TaskAssignedEmail assigned(String title) {
        return new TaskAssignedEmail("engineer", title, "SupportIQ", "Priya Shah",
                LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 8), "HIGH");
    }
}
