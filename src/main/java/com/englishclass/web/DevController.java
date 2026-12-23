package com.englishclass.web;

import com.englishclass.config.AppProperties;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.mail.LocalMailbox;
import com.englishclass.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Development")
@SecurityRequirement(name = "bearer")
public class DevController {

    private final LocalMailbox mailbox;
    private final CurrentUser currentUser;
    private final AppProperties properties;

    public DevController(LocalMailbox mailbox, CurrentUser currentUser, AppProperties properties) {
        this.mailbox = mailbox;
        this.currentUser = currentUser;
        this.properties = properties;
    }

    @GetMapping("/dev/mailbox")
    @Operation(summary = "View the development mailbox", description = "Only when app.mail.expose-mailbox is on and the caller is ADMIN. It is not available in production.")
    List<LocalMailbox.Message> mailbox() {
        if (!properties.getMail().isExposeMailbox() || !currentUser.require().admin()) {
            throw ApiExceptions.notFound();
        }
        return mailbox.all();
    }
}
