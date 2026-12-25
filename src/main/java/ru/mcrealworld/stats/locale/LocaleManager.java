package ru.mcrealworld.stats.locale;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.mcrealworld.stats.MCRWStatsPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class LocaleManager {

    private final MCRWStatsPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private YamlConfiguration langConfig;

    public LocaleManager(MCRWStatsPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        saveDefaultLang("lang/ru_RU.yml");
        saveDefaultLang("lang/en_US.yml");

        String lang = plugin.getConfig().getString("language", "ru_RU");
        File file = new File(plugin.getDataFolder(), "lang/" + lang + ".yml");
        if (!file.exists()) {
            file = new File(plugin.getDataFolder(), "lang/ru_RU.yml");
        }
        langConfig = YamlConfiguration.loadConfiguration(file);
    }

    private void saveDefaultLang(String path) {
        File target = new File(plugin.getDataFolder(), path);
        if (!target.exists()) {
            plugin.saveResource(path, false);
        }
    }

    public String raw(String path, String def) {
        return langConfig.getString(path, def);
    }

    public Component component(String path, Map<String, String> placeholders) {
        String text = langConfig.getString(path, "<red>Missing key: " + path + "</red>");
        String prefix = langConfig.getString("prefix", "");
        text = text.replace("<prefix>", prefix);

        TagResolver[] resolvers = buildResolvers(placeholders);
        return miniMessage.deserialize(text, resolvers)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public List<Component> componentList(String path, Map<String, String> placeholders) {
        List<String> lines = langConfig.getStringList(path);
        List<Component> result = new ArrayList<>(lines.size());
        TagResolver[] resolvers = buildResolvers(placeholders);

        for (String line : lines) {
            if (line.isEmpty()) {
                result.add(Component.empty());
            } else {
                result.add(miniMessage.deserialize(line, resolvers)
                        .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
        }
        return result;
    }

    public void send(CommandSender sender, String path) {
        send(sender, path, Map.of());
    }

    public void send(CommandSender sender, String path, Map<String, String> placeholders) {
        sender.sendMessage(component(path, placeholders));
    }

    private TagResolver[] buildResolvers(Map<String, String> placeholders) {
        if (placeholders == null || placeholders.isEmpty()) {
            return new TagResolver[0];
        }
        TagResolver[] arr = new TagResolver[placeholders.size()];
        int i = 0;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            arr[i++] = Placeholder.parsed(entry.getKey(), entry.getValue());
        }
        return arr;
    }
}

