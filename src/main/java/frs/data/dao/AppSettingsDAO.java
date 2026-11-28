package frs.data.dao;

import java.util.Optional;

public interface AppSettingsDAO {
    Optional<String> get(String key);
    void set(String key, String value);
}
