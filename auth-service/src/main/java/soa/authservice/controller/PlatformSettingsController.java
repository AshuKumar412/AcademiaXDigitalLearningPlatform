package soa.authservice.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import soa.authservice.model.PlatformSetting;
import soa.authservice.service.PlatformSettingsService;

@RestController
@RequestMapping("/admin/settings")
public class PlatformSettingsController {

    private final PlatformSettingsService settingsService;

    public PlatformSettingsController(PlatformSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<List<PlatformSetting>> getAllSettings() {
        return ResponseEntity.ok(settingsService.getAllSettings());
    }

    @GetMapping("/{key}")
    public ResponseEntity<PlatformSetting> getSetting(@PathVariable String key) {
        return ResponseEntity.ok(settingsService.getSetting(key));
    }

    @PutMapping("/{key}")
    public ResponseEntity<PlatformSetting> updateSetting(
            @PathVariable String key,
            @RequestBody Map<String, String> body) {
        String value = body != null ? body.get("value") : null;
        String description = body != null ? body.get("description") : null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String adminUsername = (auth != null) ? auth.getName() : "admin";
        return ResponseEntity.ok(settingsService.updateSetting(key, value, description, adminUsername));
    }
}
