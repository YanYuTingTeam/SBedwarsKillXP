package cn.mcyyt.sbedwarskillxp;

import io.github.bedwarsrel.BedwarsRel;
import io.github.bedwarsrel.events.BedwarsGameOverEvent;
import io.github.bedwarsrel.events.BedwarsGameStartEvent;
import io.github.bedwarsrel.events.BedwarsPlayerJoinedEvent;
import io.github.bedwarsrel.events.BedwarsPlayerKilledEvent;
import io.github.bedwarsrel.events.BedwarsPlayerLeaveEvent;
import io.github.bedwarsrel.game.Game;
import io.github.bedwarsrel.game.Team;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * SBedwarsKillXP: 击杀敌人时掠夺对方经验, 并在掠夺量大时全服播报.
 *
 * 逻辑参考 KillXp (作者: 暗淡 / LinMoyu), 改成适配 ScreamingBedwars + SBedwarsAddon + SBedwarsXP.
 */
public class Main extends JavaPlugin implements Listener {

    private static Main instance;

    private final Set<UUID> titleEnabled = new HashSet<UUID>();
    private boolean xpAvailable;
    private String bwPrefix = "";
    private String prefix = "§b§lSBedwarsKillXP §7>> ";

    public static Main getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        getLogger().info("SBedwarsKillXP v" + getDescription().getVersion()
                + " | 作者: NanChi765 (原作者: 暗淡 / LinMoyu)");
        saveDefaultConfig();
        reloadConfig();

        xpAvailable = Bukkit.getPluginManager().isPluginEnabled("SBedwarsXP");
        if (xpAvailable) {
            getLogger().info("已发现 SBedwarsXP, 击杀掠夺经验功能可用");
            // 经验扣除统一由本插件按 steal-percent 处理, 关掉 SBedwarsXP 自带的死亡扣经验,
            // 否则"死亡扣一半 + 击杀掠夺一半"会变成两处分别扣, 玩家会觉得经验直接清零
            disableBedwarsXPDeathCost();
        } else {
            getLogger().warning("未发现 SBedwarsXP, 本插件不会掠夺经验(只保留提示功能)");
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("SBedwarsAddon")) {
            getLogger().warning("未发现 SBedwarsAddon, 将收不到击杀事件(本插件需要它提供兼容事件)");
        }

        try {
            String chatPrefix = BedwarsRel.getInstance().getConfig().getString("chat-prefix", "");
            bwPrefix = (chatPrefix == null ? "" : chatPrefix).replace("&", "§");
        } catch (Throwable ignored) {
            bwPrefix = "";
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        if (getCommand("killxpreload") != null) {
            getCommand("killxpreload").setExecutor(this);
        }
        if (getCommand("kp") != null) {
            getCommand("kp").setExecutor(this);
        }
        getLogger().info("SBedwarsKillXP v" + getDescription().getVersion()
                + " 加载成功 | 作者: NanChi765 (原作者: 暗淡 / LinMoyu)");
    }

    @Override
    public void onDisable() {
        titleEnabled.clear();
        getLogger().info("SBedwarsKillXP 已卸载");
    }

    /**
     * 把 SBedwarsXP 的死亡扣经验比例设为 0(本插件接管扣经验), 避免两边各扣一次导致经验清零.
     */
    private void disableBedwarsXPDeathCost() {
        try {
            Class<?> configClass = Class.forName("ldcr.BedwarsXP.Config");
            java.lang.reflect.Field field = configClass.getField("deathCost");
            field.setDouble(null, 0.0D);
            getLogger().info("已接管死亡扣经验(steal-percent), SBedwarsXP 的 DeathCostXP 不再重复扣除");
        } catch (Throwable throwable) {
            getLogger().warning("无法关闭 SBedwarsXP 的死亡扣经验: " + throwable);
        }
    }

    /**
     * 玩家进入游戏: 默认开启 Title 提示(和原版 KillXp 一致).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoined(BedwarsPlayerJoinedEvent event) {
        if (event.getPlayer() == null) {
            return;
        }
        titleEnabled.add(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerLeave(BedwarsPlayerLeaveEvent event) {
        if (event.getPlayer() != null) {
            titleEnabled.remove(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameStart(BedwarsGameStartEvent event) {
        final Game game = event.getGame();
        if (game == null) {
            return;
        }
        // 延迟 2 秒提示, 避免和开局标题打架
        Bukkit.getScheduler().runTaskLater(this, new Runnable() {
            @Override
            public void run() {
                if (!isEnabled() || game.getPlayers() == null) {
                    return;
                }
                String tip = color(bwPrefix + " §a§l掠夺经验提示已自动开启，§e/kp§a 可以关闭或者开启此功能!");
                for (Player player : game.getPlayers()) {
                    player.sendMessage(tip);
                }
            }
        }, 2 * 20L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onGameOver(BedwarsGameOverEvent event) {
        if (event.getGame() == null || event.getGame().getPlayers() == null) {
            return;
        }
        for (Player player : event.getGame().getPlayers()) {
            titleEnabled.remove(player.getUniqueId());
        }
    }

    /**
     * 击杀: 把被杀玩家身上的经验按比例转给击杀者.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerKilled(BedwarsPlayerKilledEvent event) {
        Game game = event.getGame();
        Player victim = event.getPlayer();
        Player killer = event.getKiller();
        if (game == null || victim == null || killer == null || victim.equals(killer)) {
            return;
        }
        if (!xpAvailable) {
            return;
        }

        try {
            int victimXp = xpGet(game, victim);
            if (victimXp <= 0) {
                return;
            }
            int percent = Math.max(0, Math.min(100, getConfig().getInt("steal-percent", 50)));
            int stolen = percent >= 100 ? victimXp : (int) Math.floor(victimXp * percent / 100.0D);
            if (stolen <= 0) {
                return;
            }

            xpTake(game, victim, stolen);
            xpAdd(game, killer, stolen);

            int golbal = getConfig().getInt("golbal", 2000);
            if (stolen >= golbal) {
                String message = getConfig().getString("message", "");
                if (message != null && !message.isEmpty()) {
                    Team killerTeam = game.getPlayerTeam(killer);
                    Team victimTeam = game.getPlayerTeam(victim);
                    String killerColor = (killerTeam != null && killerTeam.getChatColor() != null)
                            ? killerTeam.getChatColor().toString() : "§f";
                    String victimColor = (victimTeam != null && victimTeam.getChatColor() != null)
                            ? victimTeam.getChatColor().toString() : "§f";
                    String killerTeamName = killerTeam != null ? killerTeam.getName() : "";
                    String victimTeamName = victimTeam != null ? victimTeam.getName() : "";
                    String rendered = color(message
                            .replace("{bwprefix}", bwPrefix)
                            .replace("{killer_color}", killerColor)
                            .replace("{victim_color}", victimColor)
                            .replace("{killer_team}", killerTeamName)
                            .replace("{victim_team}", victimTeamName)
                            .replace("{killer}", killerColor + killer.getName())
                            .replace("{victim}", victimColor + victim.getName())
                            .replace("{xp}", stolen + ""));
                    List<Player> players = game.getPlayers();
                    if (players != null) {
                        for (Player player : players) {
                            player.sendMessage(rendered);
                        }
                    }
                }
            }

            playSound(killer);
            sendTitle(killer, stolen);
        } catch (Throwable throwable) {
            getLogger().warning("处理击杀经验时出错: " + throwable);
            if (getConfig().getBoolean("debug", false)) {
                throwable.printStackTrace();
            }
        }
    }

    private void sendTitle(Player killer, int stolen) {
        if (!getConfig().getBoolean("title-enabled", true)) {
            return;
        }
        if (!titleEnabled.contains(killer.getUniqueId())) {
            return;
        }
        String title = getConfig().getString("title", "&a+{xp} &f经验");
        String subtitle = getConfig().getString("subtitle", "");
        if (title == null) {
            title = "";
        }
        if (subtitle == null) {
            subtitle = "";
        }
        title = color(title.replace("{xp}", stolen + ""));
        subtitle = color(subtitle.replace("{xp}", stolen + ""));
        try {
            killer.sendTitle(title, subtitle, 0, 20, 5);
        } catch (Throwable throwable) {
            // 旧版本可能不支持 5 参数 sendTitle
            killer.sendMessage(title);
        }
    }

    private void playSound(Player player) {
        String name = getConfig().getString("sound", "ENTITY_EXPERIENCE_ORB_PICKUP");
        if (name == null || name.isEmpty()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(name.toUpperCase().replace("-", "_"));
            player.playSound(player.getLocation(), sound, 10.0F, 1.0F);
        } catch (Throwable ignored) {
            // 1.8 的服务端没有 ENTITY_ 前缀, 这里静默忽略
        }
    }

    // ---------------- 经验读写(反射到 SBedwarsXP, 避免缺少插件时崩) ----------------

    private Object xpManager(Game game) throws Exception {
        Class<?> clazz = Class.forName("ldcr.BedwarsXP.api.XPManager");
        Method method = clazz.getMethod("getXPManager", String.class);
        return method.invoke(null, game.getName());
    }

    private int xpGet(Game game, Player player) throws Exception {
        Object manager = xpManager(game);
        Method method = manager.getClass().getMethod("getXP", Player.class);
        return (Integer) method.invoke(manager, player);
    }

    private void xpAdd(Game game, Player player, int amount) throws Exception {
        Object manager = xpManager(game);
        Method method = manager.getClass().getMethod("addXP", Player.class, int.class);
        method.invoke(manager, player, amount);
    }

    private void xpTake(Game game, Player player, int amount) throws Exception {
        Object manager = xpManager(game);
        Method method = manager.getClass().getMethod("takeXP", Player.class, int.class);
        method.invoke(manager, player, amount);
    }

    private String color(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "§");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("killxpreload")) {
            if (!sender.hasPermission("sbedwarskillxp.reload") && !sender.isOp()) {
                sender.sendMessage(prefix + "§c你没有权限这样做");
                return true;
            }
            reloadConfig();
            sender.sendMessage(prefix + "§a配置已重新加载");
            return true;
        }
        if (command.getName().equalsIgnoreCase("kp")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(prefix + "§c只有玩家才能使用该指令");
                return true;
            }
            Player player = (Player) sender;
            boolean nowEnabled = titleEnabled.contains(player.getUniqueId());
            if (nowEnabled) {
                titleEnabled.remove(player.getUniqueId());
            } else {
                titleEnabled.add(player.getUniqueId());
            }
            player.sendMessage(prefix + "§a成功" + (nowEnabled ? "关闭" : "开启")
                    + "击杀 Title，再次输入§e/kp§a可以" + (nowEnabled ? "开启" : "关闭") + "。");
            return true;
        }
        return false;
    }
}
