package de.neroxsmp.ranksign;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Signiert Items: schreibt den Rang des Spielers in die Beschreibung und setzt
 * den Tooltip-Style (Hintergrund- und Rahmenfarbe) passend zur Rangfarbe.
 * Die Farben selbst kommen aus dem mitgelieferten Resource Pack.
 */
public final class RankSignPlugin extends JavaPlugin implements CommandExecutor {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private record Rank(String group, String display, NamespacedKey style) {
    }

    private NamespacedKey signerKey;
    private NamespacedKey linesKey;
    private List<Rank> ranks = List.of();
    private Rank fallback;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        signerKey = new NamespacedKey(this, "signer");
        linesKey = new NamespacedKey(this, "lines");
        loadSettings();

        for (String name : List.of("sign", "unsign", "ranksign")) {
            Objects.requireNonNull(getCommand(name), "Command fehlt in plugin.yml: " + name)
                    .setExecutor(this);
        }
    }

    private void loadSettings() {
        FileConfiguration cfg = getConfig();
        String namespace = cfg.getString("namespace", "ranksign").toLowerCase(Locale.ROOT);

        List<Rank> loaded = new ArrayList<>();
        for (Map<?, ?> entry : cfg.getMapList("ranks")) {
            Object group = entry.get("group");
            Object display = entry.get("display");
            Object style = entry.get("style");
            if (group == null || display == null || style == null) {
                getLogger().warning("Rang in config.yml uebersprungen (group, display und style werden gebraucht): " + entry);
                continue;
            }
            try {
                loaded.add(new Rank(
                        group.toString().toLowerCase(Locale.ROOT),
                        display.toString(),
                        new NamespacedKey(namespace, style.toString().toLowerCase(Locale.ROOT))));
            } catch (IllegalArgumentException e) {
                getLogger().warning("Ungueltiger Style '" + style + "' bei Rang '" + group + "': " + e.getMessage());
            }
        }
        ranks = List.copyOf(loaded);

        String defaultStyle = cfg.getString("default.style", "gray").toLowerCase(Locale.ROOT);
        fallback = new Rank(
                "default",
                cfg.getString("default.display", "<gray>SPIELER"),
                new NamespacedKey(namespace, defaultStyle));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "sign" -> sign(sender, args);
            case "unsign" -> unsign(sender);
            case "ranksign" -> admin(sender, args);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void admin(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            loadSettings();
            msg(sender, "reloaded", Placeholder.unparsed("count", String.valueOf(ranks.size())));
        } else {
            msg(sender, "usage");
        }
    }

    private void sign(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            msg(sender, "only-players");
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            msg(player, "no-item");
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            msg(player, "no-item");
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (pdc.has(signerKey, PersistentDataType.STRING)) {
            msg(player, "already-signed");
            return;
        }

        String message = String.join(" ", args).trim();
        int max = getConfig().getInt("max-message-length", 60);
        if (message.length() > max) {
            msg(player, "too-long", Placeholder.unparsed("max", String.valueOf(max)));
            return;
        }

        Rank rank = rankOf(player);
        TagResolver tags = TagResolver.resolver(
                Placeholder.parsed("rank", rank.display()),
                Placeholder.unparsed("player", player.getName()),
                Placeholder.unparsed("message", message));

        List<Component> lore = new ArrayList<>();
        List<Component> existing = meta.lore();
        if (existing != null) {
            lore.addAll(existing);
        }
        int before = lore.size();
        if (getConfig().getBoolean("blank-line-before", true)) {
            lore.add(Component.empty());
        }
        lore.add(line(getConfig().getString("sign-line", "<gray>Signed by <rank> <white><player>"), tags));
        if (!message.isEmpty()) {
            lore.add(line(getConfig().getString("message-line", "<gray><italic><message>"), tags));
        }

        meta.lore(lore);
        meta.setTooltipStyle(rank.style());
        pdc.set(signerKey, PersistentDataType.STRING, player.getUniqueId().toString());
        pdc.set(linesKey, PersistentDataType.INTEGER, lore.size() - before);

        item.setItemMeta(meta);
        player.getInventory().setItemInMainHand(item);
        msg(player, "signed", tags);
    }

    private void unsign(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            msg(sender, "only-players");
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            msg(player, "no-item");
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            msg(player, "no-item");
            return;
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String signer = pdc.get(signerKey, PersistentDataType.STRING);
        if (signer == null) {
            msg(player, "not-signed");
            return;
        }
        boolean own = signer.equals(player.getUniqueId().toString());
        if (!own && !player.hasPermission("ranksign.admin")) {
            msg(player, "not-yours");
            return;
        }

        Integer added = pdc.get(linesKey, PersistentDataType.INTEGER);
        List<Component> lore = meta.lore();
        if (lore != null && added != null) {
            List<Component> kept = new ArrayList<>(lore);
            int remove = Math.min(added, kept.size());
            for (int i = 0; i < remove; i++) {
                kept.remove(kept.size() - 1);
            }
            meta.lore(kept.isEmpty() ? null : kept);
        }
        meta.setTooltipStyle(null);
        pdc.remove(signerKey);
        pdc.remove(linesKey);

        item.setItemMeta(meta);
        player.getInventory().setItemInMainHand(item);
        msg(player, "unsigned");
    }

    /** Erster Rang aus der Config, dessen Gruppe der Spieler hat (Permission "group.&lt;name&gt;"). */
    private Rank rankOf(Player player) {
        for (Rank rank : ranks) {
            if (player.hasPermission("group." + rank.group())) {
                return rank;
            }
        }
        return fallback;
    }

    /** Lore-Zeilen sind in Minecraft standardmaessig kursiv; das schalten wir ab, ausser die Config setzt es selbst. */
    private static Component line(String template, TagResolver tags) {
        return MM.deserialize(template, tags)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private void msg(CommandSender sender, String key, TagResolver... tags) {
        String raw = getConfig().getString("messages." + key, "<red>" + key);
        sender.sendMessage(MM.deserialize(raw, tags));
    }
}
