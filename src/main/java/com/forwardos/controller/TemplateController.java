package com.forwardos.controller;

import com.forwardos.domain.Template;
import com.forwardos.repository.TemplateRepository;
import com.forwardos.security.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/templates")
public class TemplateController {

    private final TemplateRepository templateRepository;

    public TemplateController(TemplateRepository templateRepository) {
        this.templateRepository = templateRepository;
    }

    @GetMapping
    public ResponseEntity<List<Template>> getTemplates() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        List<Template> templates = templateRepository.findByIsGlobalTrue();
        templates.addAll(templateRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
        return ResponseEntity.ok(templates);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createTemplate(@RequestBody TemplateRequest request) {
        UUID tenantId = TenantContext.requireCurrentTenant();

        // 13.2 Validate JRXML content on upload
        if (request.jasperTemplate() == null || !request.jasperTemplate().contains("<jasperReport")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid JRXML content"));
        }

        Template template = Template.builder()
                .tenantId(tenantId)
                .name(request.name())
                .docType(request.docType())
                .lane(request.lane() != null ? request.lane() : "ANY")
                .carrier(request.carrier() != null ? request.carrier() : "ANY")
                .jasperTemplate(request.jasperTemplate())
                .isCustom(true)
                .isGlobal(false)
                .build();

        return ResponseEntity.ok(templateRepository.save(template));
    }

    public record TemplateRequest(String name, String docType, String lane, String carrier, String jasperTemplate) {}
}
