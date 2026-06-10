package com.forwardos.controller;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.ShareLink;
import com.forwardos.service.ShareLinkService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/s")
public class PublicShareLinkController {

    private final ShareLinkService shareLinkService;

    public PublicShareLinkController(ShareLinkService shareLinkService) {
        this.shareLinkService = shareLinkService;
    }

    @GetMapping("/{token}")
    public ResponseEntity<?> getSharedDocument(@PathVariable String token) {
        Optional<ShareLink> linkOpt = shareLinkService.getAndIncrementView(token);
        
        if (linkOpt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Link not found"));
        }

        ShareLink link = linkOpt.get();
        if (link.getExpiresAt() != null && link.getExpiresAt().isBefore(Instant.now())) {
            return ResponseEntity.status(HttpStatus.GONE)
                    .body(Map.of("error", "Link has expired"));
        }

        DocumentProcessingState state = shareLinkService.getDocumentState(link.getDocumentId());
        
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(state);
    }
}
