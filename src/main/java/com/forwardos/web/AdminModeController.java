package com.forwardos.web;

import com.forwardos.config.LocalModeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.env.Environment;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminModeController {

    private final LocalModeService localModeService;
    private final Environment env;

    public AdminModeController(LocalModeService localModeService, Environment env) {
        this.localModeService = localModeService;
        this.env = env;
    }

    @GetMapping("/local-mode")
    public ResponseEntity<Map<String, Object>> getMode() {
        return ResponseEntity.ok(Map.of("localMode", localModeService.isLocalMode()));
    }

    @PostMapping("/local-mode")
    public ResponseEntity<Map<String, Object>> setMode(@RequestBody Map<String, Object> body,
                                                       HttpServletRequest request,
                                                       @RequestHeader(value = "X-ADMIN-SECRET", required = false) String headerSecret) {
        // Authorization: check ADMIN_SECRET if configured, otherwise allow only from localhost
        String adminSecret = env.getProperty("ADMIN_SECRET");
        boolean allowed = false;
        if (adminSecret != null && !adminSecret.isBlank()) {
            allowed = adminSecret.equals(headerSecret);
        } else {
            String remote = request.getRemoteAddr();
            allowed = "127.0.0.1".equals(remote) || "0:0:0:0:0:0:0:1".equals(remote) || "::1".equals(remote);
        }

        if (!allowed) return ResponseEntity.status(403).body(Map.of("error", "unauthorized"));

        Object val = body.get("localMode");
        boolean on = false;
        if (val instanceof Boolean) on = (Boolean) val;
        else if (val instanceof String) on = Boolean.parseBoolean((String) val);

        localModeService.setLocalMode(on);
        return ResponseEntity.ok(Map.of("localMode", localModeService.isLocalMode()));
    }
}

