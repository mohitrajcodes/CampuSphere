package com.campussphere.service;

import com.campussphere.entity.PlatformSetting;
import com.campussphere.entity.User;

import java.util.List;
import java.util.Map;

public interface PlatformSettingService {

    String getSetting(String key, String defaultValue);

    boolean getBooleanSetting(String key, boolean defaultValue);

    int getIntSetting(String key, int defaultValue);

    List<PlatformSetting> getAllSettings();

    Map<String, String> getAllSettingsMap();

    void updateSetting(String key, String value, User updatedBy);

    void updateSettings(Map<String, String> updates, User updatedBy);

    boolean isEmailEligibleForStudentRegistration(String email);
}
