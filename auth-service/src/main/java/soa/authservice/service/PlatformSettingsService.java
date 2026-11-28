package soa.authservice.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import soa.authservice.model.PlatformSetting;
import soa.authservice.repository.PlatformSettingRepository;

@Service
public class PlatformSettingsService {

    private static final Map<String, String[]> DEFAULTS = Map.of(
            "gst_rate", new String[]{"0.18", "GST / Tax rate applied to paid course purchases (0.0 to 1.0)"},
            "max_seats_default", new String[]{"50", "Default seat capacity for newly created courses"},
            "enrollment_expiry_minutes", new String[]{"30", "Minutes before unpaid pending enrollments expire"},
            "manual_upi_id", new String[]{"academiax@upi", "Default UPI VPA for manual UPI tuition payments"},
            "manual_upi_payee", new String[]{"AcademiaX Education", "Payee name displayed for manual UPI payments"}
    );

    private final PlatformSettingRepository repository;

    public PlatformSettingsService(PlatformSettingRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    public void seedDefaultsIfMissing() {
        for (Map.Entry<String, String[]> entry : DEFAULTS.entrySet()) {
            if (!repository.existsById(entry.getKey())) {
                repository.save(new PlatformSetting(entry.getKey(), entry.getValue()[0], entry.getValue()[1]));
            }
        }
    }

    public List<PlatformSetting> getAllSettings() {
        return repository.findAll();
    }

    public PlatformSetting getSetting(String key) {
        return repository.findById(key)
                .orElseThrow(() -> new IllegalArgumentException("Platform setting not found: " + key));
    }

    @Transactional
    public PlatformSetting updateSetting(String key, String value, String description, String adminUsername) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Setting key is required");
        }
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Setting value cannot be blank");
        }

        String normalizedKey = key.trim();
        String trimmedVal = value.trim();
        validateSettingValue(normalizedKey, trimmedVal);

        PlatformSetting setting = repository.findById(normalizedKey)
                .orElse(new PlatformSetting(normalizedKey, trimmedVal, description));
        setting.setSettingValue(trimmedVal);
        if (description != null && !description.isBlank()) {
            setting.setDescription(description.trim());
        }
        setting.setUpdatedAt(LocalDateTime.now());
        setting.setUpdatedBy(adminUsername != null ? adminUsername : "admin");
        return repository.save(setting);
    }

    private void validateSettingValue(String key, String value) {
        switch (key) {
            case "gst_rate" -> {
                BigDecimal rate = new BigDecimal(value);
                if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
                    throw new IllegalArgumentException("gst_rate must be between 0.0 and 1.0");
                }
            }
            case "max_seats_default" -> {
                int seats = Integer.parseInt(value);
                if (seats <= 0) {
                    throw new IllegalArgumentException("max_seats_default must be greater than 0");
                }
            }
            case "enrollment_expiry_minutes" -> {
                int mins = Integer.parseInt(value);
                if (mins < 1) {
                    throw new IllegalArgumentException("enrollment_expiry_minutes must be at least 1");
                }
            }
            default -> {
                // Other string settings allowed
            }
        }
    }
}
