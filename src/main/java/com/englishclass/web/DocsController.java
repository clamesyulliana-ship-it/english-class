package com.englishclass.web;

import com.englishclass.config.AppProperties;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DocsController {

    private final AppProperties properties;

    public DocsController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/")
    ResponseEntity<Void> root() {
        if (!properties.getOpenapi().isEnabled()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(302).location(URI.create("/swagger-ui.html")).build();
    }
}
