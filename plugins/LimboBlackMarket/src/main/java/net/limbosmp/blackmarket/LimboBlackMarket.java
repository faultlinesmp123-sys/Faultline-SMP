package net.limbosmp.blackmarket;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

public final class LimboBlackMarket extends JavaPlugin {
    /** Adds a recipe, replacing any copy left over from before a reload ("Duplicate recipe" would stop the plugin from starting). */
    static void addRecipeSafely(org.bukkit.inventory.Recipe recipe) {
        if (recipe instanceof org.bukkit.Keyed keyed) org.bukkit.Bukkit.removeRecipe(keyed.getKey());
        try {
            org.bukkit.Bukkit.addRecipe(recipe);
        } catch (IllegalStateException e) {
            org.bukkit.Bukkit.getLogger().warning("Couldn't add a recipe: " + e.getMessage());
        }
    }


    private TierManager tierManager;
    private MarketConfig marketConfig;
    private StatsManager statsManager;
    StreakFx streakFx;
    private KillStreakConfig killStreakConfig;
    private QuestRegistry questRegistry;
    private QuestDataManager questDataManager;
    private QuestService questService;
    private KingdomDataReader kingdomDataReader;
    private AntiFarmManager antiFarmManager;
    private FriendlyFireLogger friendlyFireLogger;
    private Bounties bounties;
    private MissionBoard missionBoard;
    private Ranked ranked;
    private NamespacedKey headTierKey;
    private NamespacedKey questBookKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.headTierKey = new NamespacedKey(this, "head_tier");
        this.questBookKey = new NamespacedKey(this, "quest_book");
        this.tierManager = new TierManager(this);
        this.marketConfig = new MarketConfig(this);
        this.statsManager = new StatsManager(this);
        this.killStreakConfig = new KillStreakConfig(this);
        this.questRegistry = new QuestRegistry(this);
        this.questDataManager = new QuestDataManager(this);
        this.questService = new QuestService(this, questRegistry, questDataManager);
        this.kingdomDataReader = new KingdomDataReader(this);
        this.antiFarmManager = new AntiFarmManager(this);
        this.friendlyFireLogger = new FriendlyFireLogger(this);

        getServer().getPluginManager().registerEvents(new HeadTagger(this), this);
        getServer().getPluginManager().registerEvents(new StatsListener(this), this);
        streakFx = new StreakFx(this); // 1.2.0: fire trail at 5 kills, crown at 10
        getServer().getPluginManager().registerEvents(streakFx, this);
        this.bounties = new Bounties(this);
        getServer().getPluginManager().registerEvents(bounties, this);
        getCommand("bounty").setExecutor(bounties);
        getCommand("bounty").setTabCompleter(bounties);
        this.missionBoard = new MissionBoard(this); // 2.0.0: player-posted jobs
        getServer().getPluginManager().registerEvents(missionBoard, this);
        getCommand("missions").setExecutor(missionBoard);
        getCommand("missions").setTabCompleter(missionBoard);

        // Quests — opened with the craftable Quest Book (the /quest command is gone).
        QuestMenuListener questMenu = new QuestMenuListener(this, questService);
        getServer().getPluginManager().registerEvents(questMenu, this);
        getServer().getPluginManager().registerEvents(new QuestProgressListener(this, questService), this);
        getServer().getPluginManager().registerEvents(new QuestBook(this, questMenu), this);
        if (getCommand("questbook") != null) getCommand("questbook").setExecutor((sender, c, l, args) -> { // 2.0: the Quest Book's menu without the book
            if (!(sender instanceof org.bukkit.entity.Player qp)) { sender.sendMessage("Players only."); return true; }
            int page = 0;
            if (args.length > 0) try { page = Math.max(0, Integer.parseInt(args[0]) - 1); } catch (NumberFormatException ignored) { }
            qp.openInventory(new QuestMenuHolder(page).build(questService, qp));
            return true;
        });
        getServer().removeRecipe(questBookKey); // no-op normally; prevents a crash on /reload
        LimboBlackMarket.addRecipeSafely(QuestBook.recipe(this));
        getServer().getOnlinePlayers().forEach(p -> p.discoverRecipe(questBookKey));

        this.ranked = new Ranked(this); // 2.0: tiers 1-8 earned in PvP
        getServer().getPluginManager().registerEvents(ranked, this);
        getServer().getScheduler().runTaskTimer(this, ranked::decay, 1200L, 12000L); // top tiers slip without ranked kills
        if (getCommand("rank") != null) { getCommand("rank").setExecutor(ranked); getCommand("rank").setTabCompleter(ranked); }
        TierCommand tierCommand = new TierCommand(this);
        getCommand("tier").setExecutor(tierCommand);
        getCommand("tier").setTabCompleter(tierCommand);
        getCommand("givequestbook").setExecutor(new GiveQuestBookCommand(this));
        getCommand("markethelp").setExecutor(new MarketHelpCommand());
        getCommand("stats").setExecutor(new StatsCommand(this));
        getCommand("leaderboard").setExecutor(new LeaderboardCommand(this));
        getCommand("tierleaderboard").setExecutor(new TierLeaderboardCommand(this));
        getCommand("faultlinereload").setExecutor(new FaultlineReloadCommand(this));

        // Stats/quest progress update in memory on every kill/death to avoid
        // blocking disk I/O during PvP — this periodically flushes those
        // changes to disk instead, plus a final save in onDisable.
        getServer().getScheduler().runTaskTimerAsynchronously(this, statsManager::save, 20L * 60L * 5L, 20L * 60L * 5L);
        // Quest progress: main thread only (accept/complete/abandon also save instantly).
        getServer().getScheduler().runTaskTimer(this, questDataManager::save, 20L * 60L, 20L * 60L);

        getLogger().info("Faultline Black Market enabled — " + marketConfig.getTierNames().size() + " tiers loaded.");
    }

    @Override
    public void onDisable() {
        if (streakFx != null) try { streakFx.removeAll(); } catch (RuntimeException ignored) { }
        if (missionBoard != null) try { missionBoard.save(); } catch (RuntimeException ignored) { }
        if (ranked != null) ranked.save();
        if (tierManager != null) {
            tierManager.save();
        }
        if (statsManager != null) {
            statsManager.save();
        }
        if (questDataManager != null) {
            questDataManager.save();
        }
        if (bounties != null) {
            bounties.save();
        }
        SafeYaml.flush(); // let data files still being written finish
    }

    public Ranked getRanked() { return ranked; }

    public TierManager getTierManager() {
        return tierManager;
    }

    public MarketConfig getMarketConfig() {
        return marketConfig;
    }

    public StatsManager getStatsManager() {
        return statsManager;
    }

    public KillStreakConfig getKillStreakConfig() {
        return killStreakConfig;
    }

    public QuestService getQuestService() {
        return questService;
    }

    public NamespacedKey getQuestBookKey() {
        return questBookKey;
    }

    public KingdomDataReader getKingdomDataReader() {
        return kingdomDataReader;
    }

    public AntiFarmManager getAntiFarmManager() {
        return antiFarmManager;
    }

    public FriendlyFireLogger getFriendlyFireLogger() {
        return friendlyFireLogger;
    }

    public MissionBoard getMissionBoard() {
        return missionBoard;
    }

    public Bounties getBounties() {
        return bounties;
    }

    public NamespacedKey getHeadTierKey() {
        return headTierKey;
    }
}
