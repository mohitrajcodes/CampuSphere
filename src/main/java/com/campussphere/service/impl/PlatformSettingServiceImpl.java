package com.campussphere.service.impl;

import com.campussphere.entity.PlatformSetting;
import com.campussphere.entity.User;
import com.campussphere.repository.PlatformSettingRepository;
import com.campussphere.service.PlatformSettingService;
import com.campussphere.util.InputSanitizer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PlatformSettingServiceImpl implements PlatformSettingService {

    private final PlatformSettingRepository settingRepository;

    public PlatformSettingServiceImpl(PlatformSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public String getSetting(String key, String defaultValue) {
        return settingRepository.findBySettingKey(key)
                .map(PlatformSetting::getSettingValue)
                .orElse(defaultValue);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean getBooleanSetting(String key, boolean defaultValue) {
        String val = getSetting(key, Boolean.toString(defaultValue));
        return Boolean.parseBoolean(val.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public int getIntSetting(String key, int defaultValue) {
        String val = getSetting(key, Integer.toString(defaultValue));
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformSetting> getAllSettings() {
        return settingRepository.findAll();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> getAllSettingsMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (PlatformSetting setting : settingRepository.findAll()) {
            map.put(setting.getSettingKey(), setting.getSettingValue());
        }
        return map;
    }

    @Override
    @Transactional
    public void updateSetting(String key, String value, User updatedBy) {
        PlatformSetting setting = settingRepository.findBySettingKey(key)
                .orElseGet(() -> {
                    PlatformSetting ps = new PlatformSetting();
                    ps.setSettingKey(key);
                    return ps;
                });
        String cleaned = InputSanitizer.sanitizeText(value);
        setting.setSettingValue(cleaned != null ? cleaned : "");
        setting.setUpdatedBy(updatedBy);
        settingRepository.save(setting);
    }

    @Override
    @Transactional
    public void updateSettings(Map<String, String> updates, User updatedBy) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            updateSetting(entry.getKey(), entry.getValue(), updatedBy);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEmailEligibleForStudentRegistration(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        String approvedEmailsRaw = getSetting("approved_email_addresses", "");
        if (!approvedEmailsRaw.isBlank()) {
            Set<String> approved = parseCsvLower(approvedEmailsRaw);
            if (approved.contains(normalized)) {
                return true;
            }
        }

        String allowedDomainsRaw = getSetting("allowed_email_domains", "");
        if (allowedDomainsRaw.isBlank()) {
            return true;
        }
        Set<String> domains = parseCsvLower(allowedDomainsRaw);
        if (domains.isEmpty() || domains.contains("*")) {
            return true;
        }
        String domain = normalized.substring(normalized.indexOf('@') + 1);
        return domains.contains(domain);
    }

    private Set<String> parseCsvLower(String raw) {
        Set<String> set = new HashSet<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) {
                set.add(trimmed);
            }
        }
        return set;
    }
}
