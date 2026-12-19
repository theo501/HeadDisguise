package dev.headdisguise;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.event.player.PlayerArmorChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class HeadDisguise extends JavaPlugin implements Listener {

    // Le vrai profil de chaque joueur déguisé, pour le remettre après.
    private final Map<UUID, PlayerProfile> originals = new HashMap<>();

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("HeadDisguise est actif.");
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            restore(p);
        }
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        if (event.getSlotType() != PlayerArmorChangeEvent.SlotType.HEAD) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack newItem = event.getNewItem();

        if (newItem != null && newItem.getType() == Material.PLAYER_HEAD
                && newItem.getItemMeta() instanceof SkullMeta skull) {
            PlayerProfile headProfile = skull.getPlayerProfile();
            if (headProfile != null) {
                disguise(player, headProfile);
                return;
            }
        }
        // Plus de tête de joueur sur la tête : on redevient soi-même.
        restore(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        restore(event.getPlayer());
    }

    private void disguise(Player player, PlayerProfile headProfile) {
        // On copie le profil de la tête, puis on va chercher la peau si elle manque.
        PlayerProfile copy = Bukkit.createProfile(headProfile.getId(), headProfile.getName());
        copy.setProperties(headProfile.getProperties());

        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            if (!copy.hasTextures()) {
                copy.complete(true); // appel réseau : donc pas sur le thread principal
            }
            Bukkit.getScheduler().runTask(this, () -> apply(player, copy));
        });
    }

    private void apply(Player player, PlayerProfile source) {
        if (!player.isOnline()) {
            return;
        }
        // Le joueur a peut-être enlevé la tête pendant qu'on cherchait la peau.
        ItemStack helmet = player.getInventory().getHelmet();
        if (helmet == null || helmet.getType() != Material.PLAYER_HEAD) {
            return;
        }
        if (!source.hasTextures()) {
            return; // tête sans peau connue (Steve) : on ne change rien
        }

        originals.putIfAbsent(player.getUniqueId(), player.getPlayerProfile());

        String name = source.getName() != null ? source.getName() : player.getName();
        // On garde le VRAI UUID du joueur, on change juste le nom et la peau.
        PlayerProfile disguised = Bukkit.createProfile(player.getUniqueId(), name);
        disguised.setProperties(source.getProperties());
        player.setPlayerProfile(disguised);
    }

    private void restore(Player player) {
        PlayerProfile original = originals.remove(player.getUniqueId());
        if (original != null) {
            player.setPlayerProfile(original);
        }
    }
}
