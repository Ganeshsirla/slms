package com.slms.service;

import com.slms.domain.entity.SystemSetting;
import com.slms.exception.ApiException;
import com.slms.repository.SystemSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * All business thresholds (loan limits, fine rate, hold window) come from the
 * system_settings table. Values are cached in memory and refreshed on write, so
 * a librarian can change a rule without restarting the application.
 */
@Service
public class SettingsService {

    private final SystemSettingRepository repository;
    private volatile Map<String, String> cache;
    private volatile boolean loaded = false;

    public SettingsService(SystemSettingRepository repository) {
        this.repository = repository;
    }

    public int getInt(String key, int fallback) {
        String raw = values().get(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public long getLong(String key, long fallback) {
        return getInt(key, (int) fallback);
    }

    public BigDecimal getDecimal(String key, BigDecimal fallback) {
        String raw = values().get(key);
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public String get(String key, String fallback) {
        return values().getOrDefault(key, fallback);
    }

    @Transactional(readOnly = true)
    public List<SystemSetting> all() {
        return repository.findAll().stream()
                .sorted((a, b) -> a.getKey().compareTo(b.getKey()))
                .toList();
    }

    @Transactional
    public SystemSetting update(String key, String value) {
        SystemSetting setting = repository.findByKey(key)
                .orElseThrow(() -> ApiException.notFound("Unknown setting: " + key));
        setting.setValue(value);
        SystemSetting saved = repository.save(setting);
        reload();
        return saved;
    }

    /** Called after seeding so newly inserted settings are visible immediately. */
    public void refresh() {
        reload();
    }

    private Map<String, String> values() {
        if (!loaded) {
            reload();
        }
        return cache;
    }

    private synchronized void reload() {
        Map<String, String> fresh = new HashMap<>();
        repository.findAll().forEach(s -> fresh.put(s.getKey(), s.getValue()));
        cache = Map.copyOf(fresh);
        loaded = true;
    }
}
