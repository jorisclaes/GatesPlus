package be.jorisclaes.gatesplus.util;

import java.net.URI;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerPlayer;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.config.GatesPlusConfig.TipMoment;
import be.jorisclaes.gatesplus.network.Network;

/** Tells players without the client mod where to download it, at most once per login. */
public final class ClientModTip {
	public static final URI DOWNLOAD = URI.create("https://www.curseforge.com/minecraft/mc-mods/gatesplus");
	private static final Set<UUID> SHOWN = new HashSet<>();

	private ClientModTip() {}

	/** Shows the tip when the config wants it at this moment and the player hasn't seen it since logging in. */
	public static void show(ServerPlayer player, TipMoment moment) {
		if (GatesPlus.get().config().clientMod().tip() != moment || Network.hasClientMod(player)) return;
		if (!SHOWN.add(player.getUUID())) return;
		Component link = Messages.get(player, "client_mod.link").copy().withStyle(s -> s
				.withClickEvent(new ClickEvent.OpenUrl(DOWNLOAD))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(DOWNLOAD.toString()))));
		player.sendSystemMessage(Messages.get(player, "client_mod.tip").copy().append(" ").append(link));
	}

	public static void forget(UUID player) {
		SHOWN.remove(player);
	}
}
