package com.bridgelabz.labone.service.impl;

import com.bridgelabz.labone.config.EmailProperties;
import com.bridgelabz.labone.constant.AppConstants;
import com.bridgelabz.labone.dto.email.EmailContent;
import com.bridgelabz.labone.dto.email.EmailNotification;
import com.bridgelabz.labone.dto.email.TaskAssignedEmail;
import com.bridgelabz.labone.dto.email.TaskBlockedEmail;
import com.bridgelabz.labone.dto.email.TimesheetReturnedEmail;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

/**
 * Fills in the templates in {@code resources/templates/email}. Each has an HTML part, wrapped in {@code layout.html},
 * and a plain-text part. Values are escaped in the HTML, because task titles and notes are typed by users.
 */
@Component
public class EmailTemplateRenderer {

    private static final String TEMPLATE_FOLDER = "templates/email/";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("EEE, d MMM yyyy, HH:mm 'IST'", Locale.ENGLISH)
                    .withZone(AppConstants.ZONE_IST);
    private static final String NONE = "None";

    // Frontend pages the buttons open
    private static final String TASKS_PAGE = "/tasks";
    private static final String TIMESHEET_PAGE = "/timesheet";

    private final EmailProperties properties;
    private final String layout = load("layout.html");
    private final Template taskAssigned = Template.load("task-assigned");
    private final Template taskBlocked = Template.load("task-blocked");
    private final Template timesheetReturned = Template.load("timesheet-returned");

    public EmailTemplateRenderer(EmailProperties properties) {
        this.properties = properties;
    }

    public EmailContent render(EmailNotification notification, String recipientName) {
        return switch (notification) {
            case TaskAssignedEmail email -> fill(taskAssigned, "Task assigned to you: " + email.taskTitle(),
                    TASKS_PAGE, recipientName, Map.of(
                            "taskTitle", orNone(email.taskTitle()),
                            "projectName", orNone(email.projectName()),
                            "assignedByName", orNone(email.assignedByName()),
                            "startDate", format(email.startDate()),
                            "dueDate", format(email.dueDate()),
                            "priority", StringUtils.capitalize(orNone(email.priority()).toLowerCase(Locale.ENGLISH))));
            case TaskBlockedEmail email -> fill(taskBlocked, "Task blocked for 2 days: " + email.taskTitle(),
                    TASKS_PAGE, recipientName, Map.of(
                            "taskTitle", orNone(email.taskTitle()),
                            "projectName", orNone(email.projectName()),
                            "assigneeName", orNone(email.assigneeName()),
                            "blockedReason", orNone(email.blockedReason()),
                            "blockedSince", DATE_TIME.format(email.blockedSince())));
            case TimesheetReturnedEmail email -> fill(timesheetReturned,
                    "Timesheet returned: " + format(email.workDate()),
                    TIMESHEET_PAGE, recipientName, Map.of(
                            "workDate", format(email.workDate()),
                            "returnedByName", orNone(email.returnedByName()),
                            "note", orNone(email.note())));
        };
    }

    private EmailContent fill(Template template, String subject, String page, String recipientName,
            Map<String, String> details) {
        Map<String, String> values = new HashMap<>(details);
        values.put("recipientName", recipientName);
        values.put("link", properties.frontendUrl() + page);
        String html = layout.replace("{{content}}", template.html());
        // A line break in a title would otherwise end up in the mail headers.
        return new EmailContent(subject.replaceAll("\\s+", " ").strip(),
                replace(html, values, HtmlUtils::htmlEscape), replace(template.text(), values, UnaryOperator.identity()));
    }

    /** One pass, so a value that itself looks like a placeholder is left as typed. */
    private static String replace(String template, Map<String, String> values, UnaryOperator<String> escape) {
        return PLACEHOLDER.matcher(template).replaceAll(match -> {
            String value = values.get(match.group(1));
            if (value == null) {
                throw new IllegalStateException("No value for email placeholder " + match.group(1));
            }
            return Matcher.quoteReplacement(escape.apply(value));
        });
    }

    private static String format(LocalDate date) {
        return date == null ? NONE : DATE.format(date);
    }

    private static String orNone(String value) {
        return value == null || value.isBlank() ? NONE : value;
    }

    private static String load(String file) {
        try {
            return new ClassPathResource(TEMPLATE_FOLDER + file).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing email template " + file, e);
        }
    }

    private record Template(String html, String text) {

        static Template load(String name) {
            return new Template(EmailTemplateRenderer.load(name + ".html"), EmailTemplateRenderer.load(name + ".txt"));
        }
    }
}
