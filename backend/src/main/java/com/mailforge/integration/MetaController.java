package com.mailforge.integration;

import com.mailforge.config.MailForgeProperties;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MetaController {

    public record Meta(String mailHostname, List<String> modules, int submissionPort, int submissionsPort, int imapsPort) {}

    private final MailForgeProperties properties;

    public MetaController(MailForgeProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/api/public/meta")
    public Meta meta() {
        return new Meta(properties.mailHostname(), properties.installedModules().stream().sorted().toList(), 587, 465, 993);
    }
}
