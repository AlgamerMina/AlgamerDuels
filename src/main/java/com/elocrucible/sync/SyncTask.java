package com.elocrucible.sync;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class SyncTask extends BukkitRunnable {

    private final JavaPlugin plugin;
    private final CommandSender sender; // null for scheduled runs

    public SyncTask(JavaPlugin plugin) {
        this(plugin, null);
    }

    public SyncTask(JavaPlugin plugin, CommandSender sender) {
        this.plugin = plugin;
        this.sender = sender;
    }

    @Override
    public void run() {
        try {
            List<String> playerJson = readDatabase();
            if (playerJson.isEmpty()) {
                msg("§7Elo sync: no players found in database.");
                return;
            }
            int code = pushToWebsite(playerJson);
            if (code == 200) {
                msg("§aElo sync complete: " + playerJson.size() + " players pushed.");
            } else {
                msg("§cElo sync failed. HTTP " + code);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Elo sync error: " + e.getMessage());
            msg("§cElo sync error: " + e.getMessage());
        }
    }

    private List<String> readDatabase() throws Exception {
        FileConfiguration cfg = plugin.getConfig();
        String type = cfg.getString("database.type", "mysql");
        String query = cfg.getString("query");

        String url;
        if ("sqlite".equalsIgnoreCase(type)) {
            String path = cfg.getString("database.path", "");
            url = "jdbc:sqlite:" + path;
            Class.forName("org.sqlite.JDBC"); // bundled with Paper
        } else {
            String host = cfg.getString("database.host", "localhost");
            int port = cfg.getInt("database.port", 3306);
            String name = cfg.getString("database.name", "phoenixduels");
            url = "jdbc:mariadb://" + host + ":" + port + "/" + name;
            Class.forName("org.mariadb.jdbc.Driver");
        }

        Properties props = new Properties();
        props.setProperty("user", cfg.getString("database.user", "root"));
        props.setProperty("password", cfg.getString("database.password", ""));

        List<String> rows = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(url, props);
             PreparedStatement ps = conn.prepareStatement(query);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                rows.add(playerRow(rs));
            }
        }
        return rows;
    }

    private String playerRow(ResultSet rs) throws Exception {
        StringBuilder sb = new StringBuilder("{");
        appendField(sb, "username", rs.getString("username"), true);
        appendNum(sb, "elo", rs.getInt("elo"));
        appendNum(sb, "wins", rs.getInt("wins"));
        appendNum(sb, "losses", rs.getInt("losses"));
        appendNum(sb, "win_streak", rs.getInt("win_streak"));
        try { appendField(sb, "country", rs.getString("country"), false); } catch (Exception ignored) {}
        try { appendField(sb, "favorite_weapon", rs.getString("favorite_weapon"), false); } catch (Exception ignored) {}
        sb.append("}");
        return sb.toString();
    }

    private void appendField(StringBuilder sb, String key, String value, boolean first) {
        if (value == null) return;
        sb.append(first ? "" : ",")
          .append("\"").append(key).append("\":")
          .append("\"").append(escape(value)).append("\"");
    }

    private void appendNum(StringBuilder sb, String key, int value) {
        sb.append(",\"").append(key).append("\":").append(value);
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private int pushToWebsite(List<String> playerJson) throws Exception {
        FileConfiguration cfg = plugin.getConfig();
        String endpoint = cfg.getString("website.endpoint", "");
        String apiKey = cfg.getString("website.api-key", "");

        if (endpoint == null || endpoint.isEmpty() || endpoint.contains("PLACEHOLDER")) {
            throw new IllegalStateException("website.endpoint not configured in config.yml");
        }

        String payload = "{\"players\":[" + String.join(",", playerJson) + "]}";

        HttpURLConnection conn = (HttpURLConnection) URI.create(endpoint).toURL().openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        if (apiKey != null && !apiKey.isEmpty()) {
            conn.setRequestProperty("x-api-key", apiKey);
        }
        conn.setDoOutput(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload.getBytes(StandardCharsets.UTF_8));
        }

        return conn.getResponseCode();
    }

    private void msg(String m) {
        if (sender != null) {
            sender.sendMessage(m);
        } else {
            plugin.getLogger().info(m.replaceAll("§[0-9a-fk-or]", ""));
        }
    }
}
