package com.GijinkakunRestart;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;

import java.io.File;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class GijinkakunRestart extends JavaPlugin {

    private static final Sound DEFAULT_NOTIFICATION_SOUND = Sound.BLOCK_NOTE_BLOCK_PLING;
    private static final String DEFAULT_LANGUAGE = "en";
    private static final TextColor DEFAULT_WARNING_COLOR = TextColor.fromHexString("#FF5555");
    private static final TextColor DEFAULT_COUNTDOWN_COLOR = TextColor.fromHexString("#FF5555");
    private static final TextColor DEFAULT_RESTART_COLOR = TextColor.fromHexString("#FF0000");
    private static final TextColor DEFAULT_FORCED_COLOR = TextColor.fromHexString("#FF5555");
    private static final int TITLE_FADE_IN = 10;
    private static final int TITLE_STAY = 40;
    private static final int TITLE_FADE_OUT = 10;
    private static final Title.Times TITLE_TIMINGS = Title.Times.times(
            Duration.ofMillis(TITLE_FADE_IN * 50L),
            Duration.ofMillis(TITLE_STAY * 50L),
            Duration.ofMillis(TITLE_FADE_OUT * 50L)
    );

    private LocalTime configuredRestartTime;
    private LocalTime restartTime;
    private LocalTime nextForcedRestartTime;
    private boolean skipConfiguredToday;
    private Sound notificationSound = DEFAULT_NOTIFICATION_SOUND;
    private String language = DEFAULT_LANGUAGE;
    private FileConfiguration messagesConfig;
    private final Set<String> validTimes = new HashSet<>(Arrays.asList("30", "15", "10", "5", "1"));
    private final List<BukkitTask> scheduledDailyTasks = new ArrayList<>();
    private final List<BukkitTask> scheduledForcedTasks = new ArrayList<>();

    @Override
    public void onEnable() {
        // Load configuration and initialize restart time
        saveDefaultConfig();
        loadLanguage();
        loadNotificationSound();
        messagesConfig = loadMessages();
        try {
            configuredRestartTime = LocalTime.parse(getConfig().getString("restart-time", "00:00"));
            restartTime = configuredRestartTime;
            nextForcedRestartTime = null;
            scheduleConfiguredRestart();
            logToConsole("Gijinkakun Restart has been enabled!", NamedTextColor.GREEN);
        } catch (DateTimeParseException e) {
            logToConsole("Invalid time format in config.yml: " + e.getParsedString(), NamedTextColor.RED);
            getServer().getPluginManager().disablePlugin(this);
        }
        getCommand("gijinkakunrestart").setExecutor(this);
        getCommand("gijinkakunrestart").setTabCompleter(this);
    }

    @Override
    public void onDisable() {
        // Log a message when the plugin is disabled
        logToConsole("Gijinkakun Restart has been disabled!", NamedTextColor.RED);
        cancelScheduledTasks();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("gijinkakunrestart")) {
            if (args.length == 0) {
                sender.sendMessage(Component.text("Invalid argument! Use /gijinkakunrestart [30|15|10|5|1|time]", NamedTextColor.RED));
                return false;
            }

            if (args[0].equalsIgnoreCase("time")) {
                if (!hasTimePermission(sender)) {
                    sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
                    return true;
                }
                Duration duration = timeUntilNextRestart();

                long hours = duration.toHoursPart();
                long minutes = duration.toMinutesPart();
                long seconds = duration.toSecondsPart();

                String timeMessage = "Server Restart in " + hours + " hours, " + minutes + " minutes, " + seconds + " seconds.";
                sender.sendMessage(Component.text(timeMessage, NamedTextColor.YELLOW));
                return true;
            }

            if (!hasUsePermission(sender)) {
                sender.sendMessage(Component.text("You do not have permission to use this command.", NamedTextColor.RED));
                return true;
            }

            if (!validTimes.contains(args[0])) {
                sender.sendMessage(Component.text("Invalid argument! Use /gijinkakunrestart [30|15|10|5|1|time]", NamedTextColor.RED));
                return false;
            }

            int minutes = Integer.parseInt(args[0]);
            scheduleForcedRestart(minutes);
            Component forcedRestartMessage = getMessageComponent("forced_restart", "Restart scheduled in %minutes% minutes.", DEFAULT_FORCED_COLOR)
                    .replaceText(builder -> builder.matchLiteral("%minutes%").replacement(String.valueOf(minutes)));
            if (minutes == 1) {
                forcedRestartMessage = forcedRestartMessage.replaceText(builder -> builder.matchLiteral("minutes").replacement("minute"));
            }
            sender.sendMessage(forcedRestartMessage);
            return true;
        }
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("gijinkakunrestart")) {
            if (args.length == 1) {
                boolean canUseCommands = hasUsePermission(sender);
                boolean canSeeTime = hasTimePermission(sender) || canUseCommands;

                List<String> suggestions = new ArrayList<>();
                if (canUseCommands) {
                    suggestions.addAll(validTimes);
                }
                if (canSeeTime) {
                    suggestions.add("time");
                }

                String current = args[0].toLowerCase();
                return suggestions.stream()
                        .filter(option -> option.startsWith(current))
                        .collect(Collectors.toList());
            }
        }
        return null;
    }

    /**
     * Schedules a forced restart based on the specified number of minutes.
     *
     * @param minutes The number of minutes until the forced restart
     */
    private void scheduleForcedRestart(int minutes) {
        LocalTime now = LocalTime.now();
        LocalTime targetTime = now.plusMinutes(minutes);
        cancelTasks(scheduledDailyTasks); // avoid double restarts in the same day
        cancelTasks(scheduledForcedTasks);
        nextForcedRestartTime = targetTime;
        skipConfiguredToday = true;

        long secondsUntilRestart = RestartTimeUtils.secondsUntilRestart(now, targetTime);
        scheduleWarnings(secondsUntilRestart, scheduledForcedTasks);
        scheduleCountdown(secondsUntilRestart, scheduledForcedTasks);
        getLogger().info("Forced restart scheduled for " + targetTime + " (" + secondsUntilRestart + " seconds from now)");
    }

    /**
     * Schedules the configured daily restart without touching any forced restart tasks.
     */
    private void scheduleConfiguredRestart() {
        scheduleConfiguredRestart(false);
    }

    private void scheduleConfiguredRestart(boolean forceNextDay) {
        cancelTasks(scheduledDailyTasks);
        LocalTime now = LocalTime.now();
        restartTime = configuredRestartTime;
        if (!forceNextDay) {
            skipConfiguredToday = false;
        }

        long secondsUntilRestart = RestartTimeUtils.secondsUntilRestart(now, configuredRestartTime);
        if (forceNextDay && secondsUntilRestart < 24 * 60 * 60) {
            secondsUntilRestart += 24 * 60 * 60;
        }
        scheduleWarnings(secondsUntilRestart, scheduledDailyTasks);
        scheduleCountdown(secondsUntilRestart, scheduledDailyTasks);
        getLogger().info("Daily restart scheduled for " + configuredRestartTime + " (" + secondsUntilRestart + " seconds from now)");
    }

    /**
     * Schedules all warning titles leading up to the restart.
     */
    private void scheduleWarnings(long secondsUntilRestart, List<BukkitTask> taskBucket) {
        int[] warningMinutes = {30, 15, 10, 5, 1};
        for (int warning : warningMinutes) {
            long warningSeconds = warning * 60L;
            if (secondsUntilRestart >= warningSeconds) {
                String defaultTitle = warning == 1 ? "1 min" : warning + " mins";
                TitleMessage warningMessage = getTitleMessage("warning_" + warning, defaultTitle, "Until Server Restart", DEFAULT_WARNING_COLOR);
                long delay = Math.max((secondsUntilRestart - warningSeconds) * 20, 0);
                scheduleWarning(warningMessage, delay, taskBucket);
            }
        }
    }

    /**
     * Schedules a warning message to be broadcasted at a specific delay.
     *
     * @param message The warning message
     * @param delay   The delay in ticks before the message is broadcasted
     */
    private void scheduleWarning(TitleMessage message, long delay, List<BukkitTask> taskBucket) {
        if (delay <= 0) {
            broadcastTitle(message);
            playNotificationSound();
            logToConsole("[Gijinkakun Restart] " + message.plainText(), NamedTextColor.YELLOW);
            return;
        }

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                broadcastTitle(message);
                playNotificationSound();
                logToConsole("[Gijinkakun Restart] " + message.plainText(), NamedTextColor.YELLOW);
            }
        }.runTaskLater(this, delay);
        taskBucket.add(task);
    }

    /**
     * Plays the configured notification sound to all online players.
     */
    private void playNotificationSound() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), notificationSound, 1.0f, 1.0f);
        }
    }

    /**
     * Schedules a countdown from up to 10 seconds before the restart time.
     *
     * @param secondsUntilRestart Seconds until the restart occurs
     */
    private void scheduleCountdown(long secondsUntilRestart, List<BukkitTask> taskBucket) {
        boolean isForced = taskBucket == scheduledForcedTasks;
        if (secondsUntilRestart <= 0) {
            dispatchRestart(isForced);
            return;
        }

        int countdownSeconds = (int) Math.min(10, secondsUntilRestart);
        long initialDelay = Math.max(secondsUntilRestart - countdownSeconds, 0) * 20;

        BukkitTask task = new BukkitRunnable() {
            int countdown = countdownSeconds;

            @Override
            public void run() {
                if (countdown > 0) {
                    TitleMessage formattedMessage = getTitleMessage("countdown", "%seconds% seconds", "Until restart", DEFAULT_COUNTDOWN_COLOR);
                    formattedMessage = formattedMessage.withPlaceholder("%seconds%", String.valueOf(countdown));
                    broadcastTitle(formattedMessage);
                    playNotificationSound();
                    getLogger().info(formattedMessage.plainText());
                    countdown--;
                } else {
                    dispatchRestart(isForced);
                    cancel();
                }
            }
        }.runTaskTimer(this, initialDelay, 20);

        taskBucket.add(task);
    }

    private void dispatchRestart(boolean fromForced) {
        TitleMessage formattedMessage = getTitleMessage("restart", "Server Restarting", "Please reconnect shortly.", DEFAULT_RESTART_COLOR);
        broadcastTitle(formattedMessage);
        playNotificationSound();
        logToConsole(formattedMessage.plainText(), NamedTextColor.RED);
        if (fromForced) {
            nextForcedRestartTime = null;
            scheduledForcedTasks.clear();
            scheduleConfiguredRestart(true);
        }
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "restart");
    }

    /**
     * Logs a message to the console with a specified color.
     */
    private void logToConsole(String message, TextColor color) {
        Bukkit.getConsoleSender().sendMessage(Component.text(message, color));
    }

    /**
     * Sends a title (with empty subtitle) to all online players.
     *
     * @param message The title message
     */
    private void broadcastTitle(TitleMessage message) {
        Title title = message.toTitle();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showTitle(title);
        }
    }

    /**
     * Reads a message and per-message color (hex or named) from the config for the active language, then applies bold formatting.
     */
    private Component getMessageComponent(String key, String defaultText, TextColor defaultColor) {
        String text = getMessageText(key, defaultText);
        TextColor color = resolveColor(getMessageColor(key, defaultColor), defaultColor);
        return Component.text(text, color).decorate(TextDecoration.BOLD);
    }

    private String getMessageText(String key, String defaultText) {
        if (messagesConfig != null) {
            String langPath = "messages." + key + ".text";
            if (messagesConfig.isString(langPath)) {
                return messagesConfig.getString(langPath, defaultText);
            }
            // Allow title to act as text fallback
            String titlePath = "messages." + key + ".title";
            if (messagesConfig.isString(titlePath)) {
                return messagesConfig.getString(titlePath, defaultText);
            }
        }

        // Legacy fallback to old config.yml structure
        String legacySectionPath = "messages." + key + ".text";
        String legacySimplePath = "messages." + key;
        if (getConfig().isString(legacySectionPath)) {
            return getConfig().getString(legacySectionPath, defaultText);
        }
        if (getConfig().isString(legacySimplePath)) {
            return getConfig().getString(legacySimplePath, defaultText);
        }
        return defaultText;
    }

    private String getMessageColor(String key, TextColor defaultColor) {
        String fallback = defaultColor != null ? defaultColor.asHexString() : null;
        if (messagesConfig != null) {
            String langPath = "messages." + key + ".color";
            if (messagesConfig.isString(langPath)) {
                return messagesConfig.getString(langPath, fallback);
            }
        }

        // Legacy fallback to old config.yml structure
        String legacySectionPath = "messages." + key + ".color";
        String legacyGlobalPath = "colors.notifications";
        if (getConfig().isString(legacySectionPath)) {
            return getConfig().getString(legacySectionPath, fallback);
        }
        if (getConfig().isString(legacyGlobalPath)) {
            return getConfig().getString(legacyGlobalPath, fallback);
        }
        return fallback;
    }

    /**
     * Converts a hex or named color string into a TextColor, falling back if invalid.
     */
    private TextColor resolveColor(String colorCode, TextColor defaultColor) {
        if (colorCode == null || colorCode.trim().isEmpty()) {
            return defaultColor;
        }
        try {
            TextColor parsed = TextColor.fromHexString(colorCode.trim());
            return parsed == null ? defaultColor : parsed;
        } catch (IllegalArgumentException ex) {
            logToConsole("Invalid color in config.yml: " + colorCode + ". Using fallback " + defaultColor.asHexString(), NamedTextColor.RED);
            return defaultColor;
        }
    }

    /**
     * Loads the preferred language from the config, falling back to English.
     */
    private void loadLanguage() {
        String configured = getConfig().getString("language", DEFAULT_LANGUAGE);
        if (configured == null || configured.trim().isEmpty()) {
            language = DEFAULT_LANGUAGE;
            return;
        }
        language = configured.trim().toLowerCase();
    }

    /**
     * Loads the localized messages file based on the selected language, falling back to English.
     */
    private FileConfiguration loadMessages() {
        String fileName = "messages_" + language + ".yml";
        File target = new File(getDataFolder(), fileName);

        if (!target.exists()) {
            if (getResource(fileName) != null) {
                saveResource(fileName, false);
            } else {
                logToConsole("Language file " + fileName + " not found. Falling back to English.", NamedTextColor.YELLOW);
                fileName = "messages_" + DEFAULT_LANGUAGE + ".yml";
                target = new File(getDataFolder(), fileName);
                if (!target.exists() && getResource(fileName) != null) {
                    saveResource(fileName, false);
                }
            }
        }

        return YamlConfiguration.loadConfiguration(target);
    }

    /**
     * Loads the notification sound from the config, defaulting to a pling if invalid.
     */
    private void loadNotificationSound() {
        String soundName = getConfig().getString("sound", DEFAULT_NOTIFICATION_SOUND.name());
        try {
            notificationSound = Sound.valueOf(soundName.toUpperCase());
        } catch (IllegalArgumentException ex) {
            notificationSound = DEFAULT_NOTIFICATION_SOUND;
            logToConsole("Invalid sound in config.yml: " + soundName + ". Using " + DEFAULT_NOTIFICATION_SOUND.name(), NamedTextColor.RED);
        }
    }

    /**
     * Gets a title/subtitle message with color applied.
     */
    private TitleMessage getTitleMessage(String key, String defaultTitle, String defaultSubtitle, TextColor defaultColor) {
        String title = getMessagePart(key, "title", defaultTitle);
        String subtitle = getMessagePart(key, "subtitle", defaultSubtitle);
        TextColor color = resolveColor(getMessageColor(key, defaultColor), defaultColor);
        return new TitleMessage(title, subtitle, color);
    }

    private String getMessagePart(String key, String part, String defaultValue) {
        if (messagesConfig != null) {
            String path = "messages." + key + "." + part;
            if (messagesConfig.isString(path)) {
                return messagesConfig.getString(path, defaultValue);
            }
            if ("title".equals(part)) {
                String textPath = "messages." + key + ".text";
                if (messagesConfig.isString(textPath)) {
                    return messagesConfig.getString(textPath, defaultValue);
                }
            }
        }

        String legacyPath = "messages." + key + "." + part;
        if (getConfig().isString(legacyPath)) {
            return getConfig().getString(legacyPath, defaultValue);
        }
        if ("title".equals(part)) {
            String legacyText = "messages." + key;
            if (getConfig().isString(legacyText)) {
                return getConfig().getString(legacyText, defaultValue);
            }
        }
        return defaultValue;
    }

    private boolean hasUsePermission(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("gijinkakunrestart.use");
    }

    private boolean hasTimePermission(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("gijinkakunrestart.time");
    }

    /**
     * Determines the time until the next scheduled restart (forced takes precedence if sooner).
     */
    Duration timeUntilNextRestart() {
        return timeUntilNextRestart(LocalTime.now());
    }

    /**
     * Determines the time until the next scheduled restart (forced takes precedence if sooner).
     * Exposed for testing.
     */
    Duration timeUntilNextRestart(LocalTime now) {
        long configuredSeconds = RestartTimeUtils.secondsUntilRestart(now, configuredRestartTime);
        if (skipConfiguredToday && now.isBefore(configuredRestartTime)) {
            configuredSeconds += 24 * 60 * 60;
        }
        long forcedSeconds = nextForcedRestartTime != null ? RestartTimeUtils.secondsUntilRestart(now, nextForcedRestartTime) : Long.MAX_VALUE;
        restartTime = forcedSeconds < configuredSeconds ? nextForcedRestartTime : configuredRestartTime;
        long secondsUntil = Math.min(forcedSeconds, configuredSeconds);
        return Duration.ofSeconds(secondsUntil);
    }

    private void cancelScheduledTasks() {
        cancelTasks(scheduledDailyTasks);
        cancelTasks(scheduledForcedTasks);
    }

    private void cancelTasks(List<BukkitTask> tasks) {
        for (BukkitTask task : tasks) {
            task.cancel();
        }
        tasks.clear();
    }

    // Test helpers (package-private for test visibility)
    int getScheduledDailyTaskCountForTest() {
        return scheduledDailyTasks.size();
    }

    int getScheduledForcedTaskCountForTest() {
        return scheduledForcedTasks.size();
    }

    LocalTime getNextForcedRestartTimeForTest() {
        return nextForcedRestartTime;
    }

    /**
     * Container for title/subtitle pairs.
     */
    private static class TitleMessage {
        private final String titleText;
        private final String subtitleText;
        private final TextColor color;

        private TitleMessage(String titleText, String subtitleText, TextColor color) {
            this.titleText = titleText;
            this.subtitleText = subtitleText;
            this.color = color;
        }

        private TitleMessage withPlaceholder(String placeholder, String value) {
            return new TitleMessage(
                    titleText.replace(placeholder, value),
                    subtitleText.replace(placeholder, value),
                    color
            );
        }

        private Title toTitle() {
            Component title = Component.text(titleText, color).decorate(TextDecoration.BOLD);
            Component subtitle = subtitleText == null || subtitleText.isEmpty()
                    ? Component.empty()
                    : Component.text(subtitleText, color);
            return Title.title(title, subtitle, TITLE_TIMINGS);
        }

        private String plainText() {
            if (subtitleText == null || subtitleText.isEmpty()) {
                return titleText;
            }
            return titleText + " " + subtitleText;
        }
    }
}
