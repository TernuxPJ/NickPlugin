package com.nickplugin.service;

import com.nickplugin.NickPlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.logging.Level;

/**
 * Stores per-player nickname data in plugins/NickPlugin/data.yml with async debounced writes
 * so config.yml comments are never overwritten and disk I/O stays off the main server thread.
 */
public final class NickStorage {
    private final NickPlugin plugin;
    private final File dataFile;
    private final Object fileLock = new Object();

    private YamlConfiguration data;
    private BukkitTask pendingSave;

    public NickStorage(NickPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        load();
    }

    public synchronized void load() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        if (dataFile.exists()) {
            data = YamlConfiguration.loadConfiguration(dataFile);
        } else {
            data = new YamlConfiguration();
            migrateLegacyConfigData();
        }
    }

    private void migrateLegacyConfigData() {
        ConfigurationSection legacy = plugin.getConfig().getConfigurationSection("players");
        if (legacy == null) {
            return;
        }
        Map<String, Object> values = legacy.getValues(true);
        if (values.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (!(entry.getValue() instanceof ConfigurationSection)) {
                data.set("players." + entry.getKey(), entry.getValue());
            }
        }
        saveSync();
        plugin.getLogger().info("Migrated existing player nickname data from config.yml into data.yml.");
    }

    public synchronized String getString(String path, String def) {
        return data.getString(path, def);
    }

    public synchronized boolean getBoolean(String path, boolean def) {
        return data.getBoolean(path, def);
    }

    public synchronized void set(String path, Object value) {
        data.set(path, value);
        scheduleAsyncSave();
    }

    public synchronized void scheduleAsyncSave() {
        if (!plugin.isEnabled()) {
            saveSync();
            return;
        }
        if (pendingSave != null) {
            return;
        }
        pendingSave = Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            String snapshot;
            synchronized (NickStorage.this) {
                pendingSave = null;
                snapshot = data.saveToString();
            }
            writeStringToDisk(snapshot);
        }, 20L);
    }

    public synchronized void saveSync() {
        if (pendingSave != null) {
            pendingSave.cancel();
            pendingSave = null;
        }
        if (data == null) {
            return;
        }
        writeStringToDisk(data.saveToString());
    }

    private void writeStringToDisk(String content) {
        synchronized (fileLock) {
            File temp = new File(plugin.getDataFolder(), "data.yml.tmp");
            try {
                if (!plugin.getDataFolder().exists()) {
                    plugin.getDataFolder().mkdirs();
                }
                try (OutputStreamWriter writer = new OutputStreamWriter(new FileOutputStream(temp), StandardCharsets.UTF_8)) {
                    writer.write(content);
                }
                if (dataFile.exists() && !dataFile.delete()) {
                    // Fallback overwrite directly if Windows holds a short lock.
                    try (OutputStreamWriter direct = new OutputStreamWriter(new FileOutputStream(dataFile), StandardCharsets.UTF_8)) {
                        direct.write(content);
                    }
                    temp.delete();
                } else if (!temp.renameTo(dataFile)) {
                    try (OutputStreamWriter direct = new OutputStreamWriter(new FileOutputStream(dataFile), StandardCharsets.UTF_8)) {
                        direct.write(content);
                    }
                    temp.delete();
                }
            } catch (Throwable ex) {
                plugin.getLogger().log(Level.WARNING, "[NickPlugin] Could not write data.yml", ex);
            }
        }
    }
}
