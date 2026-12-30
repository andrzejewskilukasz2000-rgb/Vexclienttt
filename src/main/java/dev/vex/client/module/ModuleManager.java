package dev.vex.client.module;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class ModuleManager {
    private final Map<String, ClientModule> modules = new LinkedHashMap<>();

    public void register(ClientModule module) {
        String key = module.getName().toLowerCase(java.util.Locale.ROOT);
        if (modules.putIfAbsent(key, module) != null) {
            throw new IllegalArgumentException("A module named '" + module.getName() + "' is already registered");
        }
    }

    public Optional<ClientModule> get(String name) {
        return Optional.ofNullable(modules.get(name.toLowerCase(java.util.Locale.ROOT)));
    }

    public Collection<ClientModule> all() {
        return java.util.Collections.unmodifiableCollection(modules.values());
    }
}
