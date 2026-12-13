package net.faultlinesmp.index;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * "WHAT DO I DO HERE?" (2.0; /start, aliases /whattodo /todo /bored /newplayer; config `welcome:`). A chest menu (Bedrock: a
 * form) of everything there is to do on the server, each with a few lines on how to begin and a click that takes you
 * there (it runs that feature's own command). It opens BY ITSELF for a brand-new player, 20 s after their first join
 * (after the resource pack has loaded), and they're told /start brings it back.
 */
final class Welcome implements Listener, CommandExecutor {

    record Topic(Material icon, String title, String command, String... lines) { }

    static final Topic[] TOPICS = {
            new Topic(Material.WHITE_BANNER, "Join a faction", "faction",
                    "Five factions share the world: the Mountain, the Jungle,", "the Ice, the Ocean and the Sky. Staff put you in one.",
                    "No faction = you're an Outlaw. /fc is faction chat.", "Each faction has an abandoned home to find and rebuild."),
            new Topic(Material.BOOK, "Fill the Faultline Index", "index",
                    "Your Index is a codex of every item, creature and boss.", "Find or fight something new and its page unlocks.",
                    "It also tells you HOW to get everything.", "Achievements (with rewards) are in it too."),
            new Topic(Material.WRITABLE_BOOK, "Take a quest", "questbook",
                    "Pages of quests from Easy to Extreme:", "kill mobs, mine ores, win raids, hunt players.",
                    "Rewards: diamonds, Goodie Bags, Mythic Bags, netherite.", "One quest at a time. /questbook 2 = the next page."),
            new Topic(Material.PLAYER_HEAD, "Hunt heads for the Black Market", "markethelp",
                    "Player HEADS are the currency here.", "Every player has a tier (1-8). Kill them, take the head,",
                    "and trade it at the Black Market for shulker boxes.", "/tier, /stats and /leaderboard show where you stand."),
            new Topic(Material.PAPER, "Work the Mission Board", "missions",
                    "Players post jobs: \"bring me 64 iron, I pay 8 diamonds\".", "Deliver the items and the reward is yours.",
                    "Post your own with /missions post."),
            new Topic(Material.DIAMOND_SWORD, "Fight a boss", "guide bosses",
                    "Diamond Jacob, the Kraken, the Queen Spider and her nests,", "the Stone Golem in caves, the sea bosses of the Dark Ocean...",
                    "Bosses drop boss enchant books, accessories and", "sometimes Protection III / IV armour."),
            new Topic(Material.CROSSBOW, "Win a raid", "guide",
                    "Zombie, Skeleton and Piglin raids hit villages.", "Get an Omen (Zombie Captains, a Piglin War Horn...),",
                    "walk into a village and hold it wave by wave.", "Winning pays in Goodie Bags and Mythic Bags."),
            new Topic(Material.HEART_OF_THE_SEA, "Dive into the Dark Ocean", "whirlpool",
                    "Whirlpools open out at sea. The purple one, THE DEPTHS,", "drags you down to another ocean: glowing reefs, the dome",
                    "city of Halcyon, a mermaid den, a trench, 60+ creatures.", "Craft a Whirlpool Radar to find them."),
            new Topic(Material.ENDER_EYE, "Brave the Farlands", "",
                    "Walk far enough (3,400+ blocks out) and the world breaks:", "giant walls, glitched land, missing chunks.",
                    "Every mob out there is an Elite or a Mutant,", "and the loot chests are the best on the server."),
            new Topic(Material.OAK_BOAT, "Build a ship", "ship",
                    "Craft a blueprint (start with the Dinghy or the Sloop),", "lay it on water, place every block, and sail it.",
                    "Cannons, upgrades, skeleton pirate ships, treasure maps."),
            new Topic(Material.TOTEM_OF_UNDYING, "Gear up: accessories", "accessories",
                    "Five accessory slots on top of your armour.", "Rings, charms and gear dropped by mobs, crafted or",
                    "bought from the Caravan and the Skeleton Wanderer.", "/accessories opens your wardrobe (cosmetics too)."),
            new Topic(Material.FISHING_ROD, "Fish, race, relax", "fishing",
                    "Every fish has a weight; records become Trophy Fish.", "Fishing tournaments and elytra / boat / horse races",
                    "run for prizes. /race list, /fishing top."),
            new Topic(Material.NOTE_BLOCK, "Talk: voice chat", "vc",
                    "Simple Voice Chat works here, on Bedrock too:", "/vc gives you a link (or QR code) that turns your",
                    "phone or browser into your mic."),
            new Topic(Material.COMPASS, "Handy commands", "",
                    "/coords = a coordinates bar · /lastdeath = where you died", "/sit · /emote · /ping · /crops (what's in season)",
                    "/report <player> <why> · /suggest <idea>"),
            new Topic(Material.ENCHANTED_BOOK, "Read the full guide", "guide",
                    "Every system explained chapter by chapter.", "/guide <chapter> jumps to one."),
    };
    static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 31};

    static final class Menu implements InventoryHolder {
        Inventory inv;
        boolean first;
        @Override public Inventory getInventory() { return inv; }
    }

    private final FaultlineIndex plugin;
    Welcome(FaultlineIndex plugin) { this.plugin = plugin; }

    private boolean on() { return plugin.getConfig().getBoolean("welcome.enabled", true); }

    /** A brand-new player: one title pointing at /start. The menu only opens by itself if `welcome.auto-open` is true
     *  (it used to pop open 20 s in, on top of the grace question: too much at once for a beginner). */
    void firstJoin(Player p) {
        if (!on()) return;
        long delay = Math.max(5, plugin.getConfig().getLong("welcome.first-join-delay-seconds", 20)) * 20L;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline() || p.isDead()) return;
            p.sendTitle(ChatColor.GOLD + "Welcome to Faultline", ChatColor.YELLOW + "Type " + ChatColor.WHITE + "/start" + ChatColor.YELLOW + " for your first steps", 10, 80, 20);
            if (plugin.getConfig().getBoolean("welcome.auto-open", false)
                    && p.getOpenInventory().getTopInventory().getType() == org.bukkit.event.inventory.InventoryType.CRAFTING) open(p);
        }, delay);
    }

    record Step(Material icon, String title, String command, String... lines) { }

    /** The beginner page: five things, in order. Everything else is one click further ("More to do"). */
    static final Step[] STEPS = {
            new Step(Material.BOOK, "1. Open your Index", "index",
                    "The book in your inventory. Every item, mob and", "boss is in it, with how to get or beat it."),
            new Step(Material.WHITE_BANNER, "2. Get into a faction", "faction",
                    "Five factions share the world. Staff put you in one:", "ask in chat. Until then you're an Outlaw."),
            new Step(Material.WRITABLE_BOOK, "3. Take an Easy quest", "questbook",
                    "Quests pay in diamonds and loot bags.", "Start with an Easy one."),
            new Step(Material.RED_BED, "4. Sleep in a bed", "",
                    "Your bed is where you respawn. Craft a Magic Mirror", "(glass, gold ingots, an eye of ender) to get back to it."),
            new Step(Material.SHIELD, "5. Your PvP shield", "grace",
                    "New players can take a few days where", "no player can hurt them or take from their chests. /grace shows yours."),
    };
    static final int[] STEP_SLOTS = {11, 12, 13, 14, 15};
    static final int MORE_SLOT = 30, GUIDE_SLOT = 32;

    private int faction(Player p) {
        try {
            Class<?> c = Class.forName("net.faultlinesmp.kingdoms.FaultlineKingdoms", false,
                    Bukkit.getPluginManager().getPlugin("FaultlineKingdoms").getClass().getClassLoader());
            return (int) c.getMethod("kingdomOf", java.util.UUID.class).invoke(null, p.getUniqueId());
        } catch (Throwable t) { return -1; }
    }

    /** /start: the five first steps. */
    void open(Player p) {
        boolean hasFaction = faction(p) > 0;
        if (Edition.bedrock(p)) {
            List<String> buttons = new ArrayList<>();
            for (int i = 0; i < STEPS.length; i++) buttons.add((i == 1 && hasFaction ? "\u2714 " : "") + STEPS[i].title);
            buttons.add("More to do");
            buttons.add("Full guide");
            if (BedrockForms.menu(plugin, p, "First steps", "New here? Do these five, then pick whatever looks fun.", buttons, i -> {
                if (i >= 0 && i < STEPS.length) stepDetail(p, STEPS[i]);
                else if (i == STEPS.length) openAll(p);
                else if (i == STEPS.length + 1) p.performCommand("guide");
            }, () -> { })) return;
        }
        Menu m = new Menu();
        m.first = true;
        m.inv = Bukkit.createInventory(m, 45, ChatColor.DARK_GREEN + "First steps on Faultline");
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta pm = pane.getItemMeta(); pm.setDisplayName(" "); pane.setItemMeta(pm);
        for (int i = 0; i < 45; i++) m.inv.setItem(i, pane);
        for (int i = 0; i < STEPS.length; i++) {
            Step t = STEPS[i];
            boolean done = i == 1 && hasFaction;
            ItemStack it = new ItemStack(done ? Material.LIME_BANNER : t.icon);
            ItemMeta im = it.getItemMeta();
            im.setDisplayName((done ? ChatColor.GREEN + "\u2714 " : ChatColor.GOLD + "") + ChatColor.BOLD + t.title);
            List<String> lore = new ArrayList<>();
            for (String l : t.lines) lore.add(ChatColor.GRAY + l);
            lore.add("");
            lore.add(t.command.isEmpty() ? ChatColor.DARK_GRAY + "Just do it in the world." : ChatColor.YELLOW + "Click: " + ChatColor.WHITE + "/" + t.command);
            im.setLore(lore);
            im.addItemFlags(ItemFlag.values());
            it.setItemMeta(im);
            m.inv.setItem(STEP_SLOTS[i], it);
        }
        m.inv.setItem(4, named(Material.OAK_SIGN, ChatColor.AQUA + "New here?", ChatColor.GRAY + "Do these five, then pick whatever", ChatColor.GRAY + "looks fun. /start opens this again."));
        m.inv.setItem(MORE_SLOT, named(Material.CHEST, ChatColor.GOLD + "" + ChatColor.BOLD + "More to do", ChatColor.GRAY + "Bosses, raids, the Dark Ocean,", ChatColor.GRAY + "ships, the Farlands and more."));
        m.inv.setItem(GUIDE_SLOT, named(Material.ENCHANTED_BOOK, ChatColor.GOLD + "" + ChatColor.BOLD + "Full guide", ChatColor.GRAY + "Every system explained: /guide"));
        p.openInventory(m.inv);
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
    }

    private static ItemStack named(Material mat, String name, String... lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName(name);
        im.setLore(List.of(lore));
        im.addItemFlags(ItemFlag.values());
        it.setItemMeta(im);
        return it;
    }

    private void stepDetail(Player p, Step t) {
        String text = String.join("\n", t.lines);
        if (t.command.isEmpty()) { BedrockForms.menu(plugin, p, t.title, text, List.of("Back"), i -> open(p), () -> { }); return; }
        BedrockForms.menu(plugin, p, t.title, text, List.of("Open /" + t.command, "Back"), i -> { if (i == 0) p.performCommand(t.command); else open(p); }, () -> { });
    }

    /** "More to do": every system on the server. */
    void openAll(Player p) {
        if (Edition.bedrock(p)) {
            List<String> buttons = new ArrayList<>();
            for (Topic t : TOPICS) buttons.add(t.title);
            if (BedrockForms.menu(plugin, p, "What to do on Faultline", "Pick anything to see how to start.", buttons, i -> { if (i >= 0 && i < TOPICS.length) detail(p, TOPICS[i]); }, () -> open(p))) return;
        }
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 45, ChatColor.DARK_GREEN + "More to do on Faultline");
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta pm = pane.getItemMeta(); pm.setDisplayName(" "); pane.setItemMeta(pm);
        for (int i = 0; i < 45; i++) m.inv.setItem(i, pane);
        for (int i = 0; i < TOPICS.length; i++) {
            Topic t = TOPICS[i];
            ItemStack it = new ItemStack(t.icon);
            ItemMeta im = it.getItemMeta();
            im.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + t.title);
            List<String> lore = new ArrayList<>();
            for (String l : t.lines) lore.add(ChatColor.GRAY + l);
            lore.add("");
            lore.add(t.command.isEmpty() ? ChatColor.DARK_GRAY + "Just go and look." : ChatColor.YELLOW + "Click: " + ChatColor.WHITE + "/" + t.command);
            im.setLore(lore);
            im.addItemFlags(ItemFlag.values());
            it.setItemMeta(im);
            m.inv.setItem(SLOTS[i], it);
        }
        ItemStack tip = new ItemStack(Material.OAK_SIGN);
        ItemMeta tm = tip.getItemMeta();
        tm.setDisplayName(ChatColor.AQUA + "New here?");
        tm.setLore(List.of(ChatColor.GRAY + "A good first hour: punch a tree, open your Index,", ChatColor.GRAY + "take an Easy quest (/questbook), and ask staff",
                ChatColor.GRAY + "for a faction. Then pick whatever looks fun.", ChatColor.DARK_GRAY + "/start opens the first steps again."));
        tip.setItemMeta(tm);
        m.inv.setItem(4, tip);
        m.inv.setItem(40, named(Material.ARROW, ChatColor.YELLOW + "Back to first steps"));
        p.openInventory(m.inv);
        p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 1f);
    }

    /** Bedrock: the topic's text, with a button that takes them there. */
    private void detail(Player p, Topic t) {
        String text = String.join("\n", t.lines);
        if (t.command.isEmpty()) { BedrockForms.menu(plugin, p, t.title, text, List.of("Back"), i -> openAll(p), () -> { }); return; }
        BedrockForms.menu(plugin, p, t.title, text, List.of("Open /" + t.command, "Back"), i -> { if (i == 0) p.performCommand(t.command); else openAll(p); }, () -> { });
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        Menu m = (Menu) e.getView().getTopInventory().getHolder(false);
        String command = null;
        if (m.first) {
            for (int i = 0; i < STEPS.length; i++) if (STEP_SLOTS[i] == e.getSlot()) command = STEPS[i].command;
            if (e.getSlot() == MORE_SLOT) { Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) openAll(p); }); return; }
            if (e.getSlot() == GUIDE_SLOT) command = "guide";
        } else {
            for (int i = 0; i < TOPICS.length; i++) if (SLOTS[i] == e.getSlot()) command = TOPICS[i].command;
            if (e.getSlot() == 40) { Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) open(p); }); return; }
        }
        if (command == null) return;
        if (command.isEmpty()) { p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f); return; }
        String c = command;
        p.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) p.performCommand(c); });
    }
    @EventHandler
    public void onDrag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true); }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        open(p);
        return true;
    }
}
