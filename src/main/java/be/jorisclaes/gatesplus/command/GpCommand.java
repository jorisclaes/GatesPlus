package be.jorisclaes.gatesplus.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.config.ConfigLoader;
import be.jorisclaes.gatesplus.config.GatesPlusConfig;
import be.jorisclaes.gatesplus.gate.BlockFilter;
import be.jorisclaes.gatesplus.gate.Gate;
import be.jorisclaes.gatesplus.gate.GateDirection;
import be.jorisclaes.gatesplus.gate.GateGeometry;
import be.jorisclaes.gatesplus.gate.GateManager;
import be.jorisclaes.gatesplus.gate.GateService;
import be.jorisclaes.gatesplus.gate.InfoPanel;
import be.jorisclaes.gatesplus.gate.Materials;
import be.jorisclaes.gatesplus.marker.MarkerBlocks;
import be.jorisclaes.gatesplus.group.Group;
import be.jorisclaes.gatesplus.session.CreateSession;
import be.jorisclaes.gatesplus.util.ClientModTip;
import be.jorisclaes.gatesplus.util.Messages;
import be.jorisclaes.gatesplus.util.Perms;

/** /gp (alias /gatesplus). */
public final class GpCommand {
	private GpCommand() {}

	private static GateService gates() {
		return GatesPlus.get().gates();
	}

	/** Without the "minecraft:" prefix, unless the player is typing it. */
	private static final SuggestionProvider<CommandSourceStack> ALLOWED_BLOCKS = (c, b) ->
			SharedSuggestionProvider.suggest(BlockFilter.allowedIds().stream()
					.map(id -> b.getRemaining().startsWith("minecraft:") ? id : shortId(id)), b);

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralCommandNode<CommandSourceStack> root = dispatcher.register(literal("gp")
				.requires(Perms.USE.require())
				.executes(GpCommand::help)
				.then(literal("help").executes(GpCommand::help))
				.then(literal("create").executes(GpCommand::create))
				.then(literal("cancel").executes(GpCommand::cancel))
				.then(literal("confirm")
						.executes(c -> confirm(c, null))
						.then(argument("name", StringArgumentType.word()).executes(c -> confirm(c, str(c, "name")))))
				.then(literal("edit").then(argument("gate", StringArgumentType.word()).suggests(EDITABLE_GATES)
						.executes(GpCommand::edit)))
				.then(literal("set")
						.then(literal("block").then(argument("block", StringArgumentType.greedyString())
								.suggests(ALLOWED_BLOCKS)
								.executes(GpCommand::setBlock)))
						.then(literal("animation")
								.then(literal("enabled").executes(c -> setAnimation(c, true)))
								.then(literal("disabled").executes(c -> setAnimation(c, false))))
						.then(directions())
						.then(literal("trigger").executes(GpCommand::setTrigger))
						.then(literal("redstone")
								.then(literal("normal").executes(c -> setRedstone(c, false)))
								.then(literal("inverted").executes(c -> setRedstone(c, true))))
						.then(literal("indestructible")
								.then(literal("on").executes(c -> setIndestructible(c, true)))
								.then(literal("off").executes(c -> setIndestructible(c, false))))
						.then(literal("fireproof")
								.then(literal("on").executes(c -> setFireproof(c, true)))
								.then(literal("off").executes(c -> setFireproof(c, false))))
						.then(literal("group").then(argument("group", StringArgumentType.word()).suggests(MY_GROUPS_OR_NONE)
								.executes(GpCommand::setGroup))))
				.then(literal("get").requires(Perms.GET_MARKER.require())
						.then(literal("markerblock").executes(GpCommand::getMarkers)))
				.then(literal("list")
						.executes(GpCommand::list)
						.then(literal("blocks").executes(GpCommand::listBlocks))
						.then(literal("all").requires(Perms.ADMIN_EDIT.require()).executes(GpCommand::listAll)))
				.then(literal("info")
						.executes(GpCommand::infoSession)
						.then(argument("gate", StringArgumentType.word()).suggests(VISIBLE_GATES)
								.executes(GpCommand::info)))
				.then(literal("remove").requires(Perms.REMOVE.require())
						.executes(GpCommand::removeSession)
						.then(argument("gate", StringArgumentType.word()).suggests(REMOVABLE_GATES).executes(c -> remove(c, null))
								.then(argument("player", StringArgumentType.word()).requires(Perms.ADMIN_REMOVE.require())
										.suggests(RECIPIENTS).executes(c -> remove(c, str(c, "player"))))))
				.then(literal("repair")
						.executes(GpCommand::repairSession)
						.then(argument("gate", StringArgumentType.word()).suggests(EDITABLE_GATES)
								.executes(GpCommand::repair)))
				.then(literal("claim").executes(GpCommand::claim))
				.then(GroupCommands.build())
				.then(literal("config").requires(Perms.ADMIN_RELOAD.require())
						.then(literal("reload").executes(GpCommand::reload))
						.then(literal("export")
								.executes(c -> exportConfig(c, null))
								.then(literal("en").executes(c -> exportConfig(c, "en")))
								.then(literal("nl").executes(c -> exportConfig(c, "nl")))))
				.then(literal("devstats").requires(Perms.ADMIN_DEVSTATS.require()).executes(GpCommand::devstats)));

		dispatcher.register(literal("gatesplus").requires(Perms.USE.require()).redirect(root));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> directions() {
		LiteralArgumentBuilder<CommandSourceStack> node = literal("direction");
		for (GateDirection d : GateDirection.values()) node.then(literal(d.id()).executes(c -> setDirection(c, d)));
		return node;
	}

	static String str(CommandContext<CommandSourceStack> c, String name) {
		return StringArgumentType.getString(c, name);
	}

	static ServerPlayer player(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		return c.getSource().getPlayerOrException();
	}

	// ------------------------------------------------------------------ suggestions

	private static List<String> gateNames(CommandSourceStack src, boolean onlyRemovable) {
		ServerPlayer p = src.getPlayer();
		if (p == null) return List.of();
		UUID uuid = p.getUUID();
		List<String> out = new ArrayList<>();
		for (Gate g : gates().manager().all()) {
			boolean ok = onlyRemovable ? gates().groups().canRemove(g, uuid) : gates().groups().canSee(g, uuid);
			if (ok) out.add(g.name());
		}
		return out;
	}

	private static final SuggestionProvider<CommandSourceStack> VISIBLE_GATES =
			(c, b) -> SharedSuggestionProvider.suggest(gateNames(c.getSource(), false), b);
	private static final SuggestionProvider<CommandSourceStack> EDITABLE_GATES = VISIBLE_GATES;
	private static final SuggestionProvider<CommandSourceStack> REMOVABLE_GATES =
			(c, b) -> SharedSuggestionProvider.suggest(gateNames(c.getSource(), true), b);
	/** Admins: online players, and the owner of the gate even when offline. */
	private static final SuggestionProvider<CommandSourceStack> RECIPIENTS = (c, b) -> {
		java.util.Set<String> names = new java.util.TreeSet<>(List.of(c.getSource().getServer().getPlayerNames()));
		String arg = str(c.getLastChild(), "gate"); // last child: also behind the /gatesplus redirect
		for (Gate g : gates().manager().all()) {
			if (g.name().equals(arg) || String.valueOf(g.id()).equals(arg)) names.add(g.ownerName());
		}
		return SharedSuggestionProvider.suggest(names, b);
	};
	private static final SuggestionProvider<CommandSourceStack> MY_GROUPS_OR_NONE = (c, b) -> {
		List<String> names = new ArrayList<>();
		names.add("none");
		ServerPlayer p = c.getSource().getPlayer();
		if (p != null) for (Group g : gates().groups().groupsOf(p.getUUID())) names.add(g.name());
		return SharedSuggestionProvider.suggest(names, b);
	};

	// ------------------------------------------------------------------ handlers

	private static int help(CommandContext<CommandSourceStack> c) {
		ServerPlayer p = c.getSource().getPlayer();
		for (String line : Messages.raw(p, "help").split("\n")) {
			c.getSource().sendSuccess(() -> Component.literal(line), false);
		}
		return 1;
	}

	private static int create(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		int max = GatesPlus.get().config().limits().maxGatesPerPlayer();
		if (!Perms.BYPASS_LIMITS.check(p) && gates().manager().ownedBy(p.getUUID()).size() >= max) {
			Messages.send(p, "create.max_gates", max);
			return 0;
		}
		gates().sessions().startCreate(p);
		Messages.send(p, GatesPlus.get().config().session().selectionTool().axe() ? "create.started" : "create.started_markers");
		ClientModTip.show(p, GatesPlusConfig.TipMoment.SESSION);
		return 1;
	}

	private static int cancel(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		if (gates().sessions().get(p) == null) {
			Messages.send(p, "session.none");
			return 0;
		}
		gates().sessions().end(p, true);
		return 1;
	}

	private static CreateSession session(ServerPlayer p) {
		CreateSession s = gates().sessions().get(p);
		if (s == null) Messages.send(p, "session.none");
		return s;
	}

	private static int confirm(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		if (editNearEnough(p, s) && gates().confirm(p, s, name)) {
			gates().sessions().end(p, false);
			return 1;
		}
		gates().sessions().sync(p);
		return 0;
	}

	private static int edit(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		boolean admin = Perms.ADMIN_EDIT.check(p);
		Gate g = gates().resolve(p, str(c, "gate"), admin);
		if (g == null) return 0;
		if (!admin && !gates().groups().canEdit(g, p.getUUID())) {
			Messages.send(p, "no_permission");
			return 0;
		}
		if (gates().sessions().isEditing(g)) {
			Messages.send(p, "edit.in_use", g.name());
			return 0;
		}
		gates().sessions().startEdit(p, g);
		Messages.send(p, "edit.started", g.name(), g.id());
		ClientModTip.show(p, GatesPlusConfig.TipMoment.SESSION);
		return 1;
	}

	/** Block ids without "minecraft:"; ids of other mods keep their prefix. */
	private static String shortId(String id) {
		return id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
	}

	private static int setBlock(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		String id = BlockFilter.normalize(str(c, "block"));
		if (BlockFilter.allowedBlock(id) == null) {
			Messages.send(p, "set.block.not_allowed", shortId(id));
			return 0;
		}
		if (s.existing() && s.type() == CreateSession.Type.CREATE) {
			Messages.send(p, "set.block.existing");
			return 0;
		}
		s.block = id;
		Messages.send(p, "set.block.done", shortId(id));
		gates().sessions().sync(p);
		return 1;
	}

	private static int setAnimation(CommandContext<CommandSourceStack> c, boolean enabled) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		var cfg = GatesPlus.get().config().animation();
		if (!cfg.enabled()) {
			Messages.send(p, "set.animation.global_off");
			return 0;
		}
		if (!cfg.allowPlayerToggle() || !Perms.SET_ANIMATION.check(p)) {
			Messages.send(p, "set.animation.not_allowed");
			return 0;
		}
		s.animationEnabled = enabled;
		Messages.send(p, enabled ? "set.animation.on" : "set.animation.off");
		gates().sessions().sync(p);
		return 1;
	}

	private static int setDirection(CommandContext<CommandSourceStack> c, GateDirection d) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		s.direction = d;
		Messages.send(p, "set.direction." + d.id());
		gates().sessions().sync(p);
		return 1;
	}

	private static int setTrigger(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		if (!s.hasBox()) {
			Messages.send(p, "set.trigger.need_corners");
			return 0;
		}
		// config session.selection-tool: markers = no axe; the block the player looks at becomes the trigger
		if (!GatesPlus.get().config().session().selectionTool().axe()) {
			return gates().sessions().setTriggerLookedAt(p) ? 1 : 0;
		}
		be.jorisclaes.gatesplus.wand.Wand.give(p);
		Messages.send(p, "set.trigger.mode", GatesPlus.get().config().limits().maxTriggerDistance());
		gates().sessions().sync(p);
		return 1;
	}

	/** Breakable or not; for an existing gate: /gp edit <gate>, this command, /gp confirm. */
	private static int setIndestructible(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		if (!Perms.SET_INDESTRUCTIBLE.check(p)) {
			Messages.send(p, "no_permission");
			return 0;
		}
		if (on && s.existing() && !GatesPlus.get().config().existingBlocks().allowIndestructible()) {
			Messages.send(p, "set.indestructible.existing");
			return 0;
		}
		s.indestructible = on;
		Messages.send(p, on ? "set.indestructible.on" : "set.indestructible.off");
		gates().sessions().sync(p);
		return 1;
	}

	/** Fireproof or not; for an existing gate: /gp edit <gate>, this command, /gp confirm. */
	private static int setFireproof(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		if (!Perms.SET_FIREPROOF.check(p)) {
			Messages.send(p, "no_permission");
			return 0;
		}
		s.fireproof = on;
		Messages.send(p, on ? "set.fireproof.on" : "set.fireproof.off");
		gates().sessions().sync(p);
		return 1;
	}

	private static int setRedstone(CommandContext<CommandSourceStack> c, boolean inverted) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		if (inverted && (!GatesPlus.get().config().redstone().allowInverted() || !Perms.SET_INVERTED.check(p))) {
			Messages.send(p, "set.redstone.not_allowed");
			return 0;
		}
		s.redstoneInverted = inverted;
		Messages.send(p, inverted ? "set.redstone.inverted" : "set.redstone.normal");
		gates().sessions().sync(p);
		return 1;
	}

	private static int setGroup(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = session(p);
		if (s == null) return 0;
		String name = str(c, "group");
		if (name.equalsIgnoreCase("none")) {
			s.groupId = null;
			Messages.send(p, "set.group.none");
		} else {
			Group g = gates().groups().byName(name);
			if (g == null) {
				Messages.send(p, "group.not_found", name);
				return 0;
			}
			if (!g.contains(p.getUUID()) && !Perms.ADMIN_EDIT.check(p)) {
				Messages.send(p, "set.group.not_member");
				return 0;
			}
			s.groupId = g.id();
			Messages.send(p, "set.group.done", g.name());
		}
		gates().sessions().sync(p);
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		List<Gate> visible = new ArrayList<>();
		for (Gate g : gates().manager().all()) if (gates().groups().canSee(g, p.getUUID())) visible.add(g);
		visible.sort(Comparator.comparingInt(Gate::id));
		if (visible.isEmpty()) {
			Messages.send(p, "list.empty");
			if (Perms.ADMIN_EDIT.check(p) && gates().manager().count() > 0) {
				Messages.send(p, "list.others_exist", gates().manager().count());
			}
			return 1;
		}
		Messages.send(p, "list.header", visible.size(), gates().manager().ownedBy(p.getUUID()).size(),
				GatesPlus.get().config().limits().maxGatesPerPlayer());
		for (Gate g : visible) sendGateLine(p, g);
		return visible.size();
	}

	/** Admins: every gate on the server, with its owner. */
	private static int listAll(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		List<Gate> all = new ArrayList<>(gates().manager().all());
		all.sort(Comparator.comparingInt(Gate::id));
		Messages.send(p, "list.header_all", all.size());
		for (Gate g : all) {
			sendGateLine(p, g);
			Messages.send(p, "list.owner", g.ownerName());
		}
		return all.size();
	}

	static void sendGateLine(ServerPlayer p, Gate g) {
		String group = gates().groups().scopeLabel(g);
		// name green when the gate works, red when it doesn't (broken, incomplete, trigger missing)
		String name = (g.status() == be.jorisclaes.gatesplus.gate.GateStatus.OK ? "§a" : "§c") + g.name();
		Messages.send(p, "list.line", g.id(), name, group == null ? Messages.raw(p, "list.personal") : group,
				g.minX() + " " + g.minY() + " " + g.minZ(), g.block(),
				Messages.raw(p, g.isOpen() ? "panel.open" : "panel.closed"), InfoPanel.statusLabel(p, g.status()));
	}

	/** Gives the marker blocks: top-left (corner 1), bottom-right (corner 2) and trigger (3). */
	private static int getMarkers(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		// marker blocks are a selection tool: only while creating or editing a gate
		var cfg = GatesPlus.get().config().session();
		if (!cfg.selectionTool().markers()) {
			Messages.send(p, "get.marker.disabled");
			return 0;
		}
		if (gates().sessions().get(p) == null) {
			Messages.send(p, "get.marker.no_session");
			return 0;
		}
		MarkerBlocks.giveSet(p);
		Messages.send(p, cfg.markersSetCorner() ? "get.marker.done" : "get.marker.done_click");
		return 1;
	}

	private static int listBlocks(CommandContext<CommandSourceStack> c) {
		ServerPlayer p = c.getSource().getPlayer();
		List<String> ids = BlockFilter.allowedIds();
		c.getSource().sendSuccess(() -> Messages.get(p, "list.blocks", ids.size(), String.join(", ", ids)), false);
		return ids.size();
	}

	private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		Gate g = gates().resolve(p, str(c, "gate"), Perms.ADMIN_EDIT.check(p));
		if (g == null) return 0;
		Messages.send(p, "info.header", g.name());
		for (String row : InfoPanel.forGate(p, g)) p.sendSystemMessage(Component.literal("§7" + row.replace("\t", ": §f")));
		return 1;
	}

	/** /gp info without a name: the gate of the player's session (with its unsaved changes). */
	private static int infoSession(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		CreateSession s = gates().sessions().get(p);
		if (s == null) {
			Messages.send(p, "info.need_gate");
			return 0;
		}
		var panel = InfoPanel.forSession(p, s);
		p.sendSystemMessage(Component.literal("§6" + panel.title()));
		for (String row : panel.rows()) p.sendSystemMessage(Component.literal("§7" + row.replace("\t", ": §f")));
		return 1;
	}

	/** /gp remove without a name: the gate of the player's own edit session. */
	private static int removeSession(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		Gate g = sessionGate(p, "rm.need_gate", "rm.new_gate");
		return g == null ? 0 : doRemove(p, g, null);
	}

	/** @param recipient admins: the player who gets the blocks, or null */
	private static int remove(CommandContext<CommandSourceStack> c, String recipient) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		Gate g = gates().resolve(p, str(c, "gate"), Perms.ADMIN_REMOVE.check(p));
		return g == null ? 0 : doRemove(p, g, recipient);
	}

	/**
	 * Same dimension and within max blocks (0 = any distance), otherwise a message. Keeps players from
	 * moving blocks across the world with a command.
	 */
	private static boolean nearEnough(ServerPlayer p, Gate g, int max, String otherDimensionKey, String tooFarKey) {
		if (!GateManager.dimensionId(p.level()).equals(g.dimension())) {
			if (otherDimensionKey != null) Messages.send(p, otherDimensionKey, g.name(), g.dimension());
			return false;
		}
		BlockPos at = p.blockPosition();
		if (max <= 0 || GateGeometry.distanceToBox(g, at.getX(), at.getY(), at.getZ()) <= max) return true;
		if (tooFarKey != null) Messages.send(p, tooFarKey, g.name(), max);
		return false;
	}

	/**
	 * Confirming an edit gives back and takes blocks, and can move the gate: the player must be near the
	 * gate as it is and near its new place (config edit.max-distance; admins always may).
	 */
	private static boolean editNearEnough(ServerPlayer p, CreateSession s) {
		Gate g = s.type() == CreateSession.Type.EDIT ? gates().manager().byId(s.gateId()) : null;
		if (g == null || Perms.ADMIN_EDIT.check(p) || Perms.BYPASS_LIMITS.check(p)) return true;
		int max = GatesPlus.get().config().edit().maxDistance();
		if (!nearEnough(p, g, max, "edit.other_dimension", "edit.too_far")) return false;
		if (!s.hasBox()) return true; // confirm reports the missing corners
		Gate target = be.jorisclaes.gatesplus.session.SessionManager.boxOf(s);
		target.setName(g.name());
		target.setDimension(s.dimension());
		return nearEnough(p, target, max, "edit.other_dimension", "edit.too_far_new");
	}

	private static int doRemove(ServerPlayer p, Gate g, String recipient) {
		boolean admin = Perms.ADMIN_REMOVE.check(p);
		if (!admin && !gates().groups().canRemove(g, p.getUUID())) {
			Messages.send(p, "rm.not_owner", g.name());
			return 0;
		}
		int max = GatesPlus.get().config().remove().maxDistance();
		boolean near = nearEnough(p, g, max, admin ? null : "rm.other_dimension", admin ? null : "rm.too_far");
		if (!near && !admin) return 0;
		// the blocks go to the player the admin chose, otherwise to the remover; an admin who isn't
		// near finds them in chests at the gate
		Materials.Recipient to;
		if (recipient != null) {
			ServerPlayer target = p.level().getServer().getPlayerList().getPlayerByName(recipient);
			if (target != null) {
				to = Materials.Recipient.of(target);
			} else if (g.ownerName().equalsIgnoreCase(recipient)) {
				to = Materials.Recipient.offlineOwner(g);
			} else {
				Messages.send(p, "rm.player_not_found", recipient);
				return 0;
			}
		} else {
			var level = gates().level(g);
			to = near || level == null ? Materials.Recipient.of(p) : Materials.Recipient.atGate(p, level, g);
		}
		// own edit session of this gate: end it quietly first (markers give gate blocks back)
		CreateSession own = gates().sessions().get(p);
		// (a gate of existing blocks has no such markers and may refuse, so its session stays)
		if (own != null && own.type() == CreateSession.Type.EDIT && own.gateId() == g.id() && !g.existingBlocks()) {
			gates().sessions().end(p, false);
		}
		int given = gates().remove(g, to, admin);
		if (given < 0) {
			Messages.send(p, "rm.blocked", g.name());
			return 0;
		}
		Messages.send(p, g.existingBlocks() ? "rm.done_existing" : "rm.done", g.name(), g.id());
		if (recipient != null) {
			if (given == 0) Messages.send(p, "rm.nothing_given", recipient);
			else Messages.send(p, to.player() == null ? "rm.given_kept" : "rm.given", given, recipient);
			if (given > 0 && to.player() != null && to.player() != p) Messages.send(to.player(), "rm.received", given, g.name());
		}
		return 1;
	}

	/** /gp repair without a name: repairs the gate of the player's own edit session. */
	private static int repairSession(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		if (!repairCommandAllowed(p)) return 0;
		Gate g = sessionGate(p, "repair.need_gate", "repair.new_gate");
		return g == null ? 0 : doRepair(p, g);
	}

	/**
	 * The gate of the player's edit session, or null (with a message): noSession when there is no
	 * session, newGate when the session creates a gate that doesn't exist yet.
	 */
	private static Gate sessionGate(ServerPlayer p, String noSession, String newGate) {
		CreateSession s = gates().sessions().get(p);
		if (s == null) {
			Messages.send(p, noSession);
			return null;
		}
		if (s.type() == CreateSession.Type.CREATE) {
			Messages.send(p, newGate);
			return null;
		}
		Gate g = gates().manager().byId(s.gateId());
		if (g == null) Messages.send(p, "edit.gone");
		return g;
	}

	/** Config repair.command-enabled: false = gates are only repaired by hand. */
	private static boolean repairCommandAllowed(ServerPlayer p) {
		if (GatesPlus.get().config().repair().commandEnabled()) return true;
		Messages.send(p, "repair.command_disabled");
		return false;
	}

	private static int repair(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		if (!repairCommandAllowed(p)) return 0;
		Gate g = gates().resolve(p, str(c, "gate"), Perms.ADMIN_EDIT.check(p));
		return g == null ? 0 : doRepair(p, g);
	}

	private static int doRepair(ServerPlayer p, Gate g) {
		if (!Perms.ADMIN_EDIT.check(p) && !gates().groups().canEdit(g, p.getUUID())) {
			Messages.send(p, "no_permission");
			return 0;
		}
		// a gate being edited may only be repaired by the player editing it
		CreateSession own = gates().sessions().get(p);
		boolean ownEdit = own != null && own.type() == CreateSession.Type.EDIT && own.gateId() == g.id();
		if (gates().isLocked(g) && !ownEdit) {
			Messages.send(p, "edit.in_use", g.name());
			return 0;
		}
		if (!Perms.ADMIN_EDIT.check(p) && !Perms.BYPASS_LIMITS.check(p)
				&& !nearEnough(p, g, GatesPlus.get().config().repair().maxDistance(), "repair.other_dimension", "repair.too_far")) {
			return 0;
		}
		gates().repair(p, g);
		if (own != null) gates().sessions().sync(p); // refresh "blocks x / y" in the info panel
		return 1;
	}

	/** Blocks that found no room in a return chest: chests here for as many as fit, the rest keeps waiting. */
	private static int claim(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		return gates().returnChests().claim(p.level(), p);
	}

	private static int reload(CommandContext<CommandSourceStack> c) {
		List<String> warnings = GatesPlus.get().reload();
		ServerPlayer p = c.getSource().getPlayer();
		c.getSource().sendSuccess(() -> Messages.get(p, "reload.done", BlockFilter.allowedIds().size()), true);
		for (String w : warnings) c.getSource().sendSuccess(() -> Component.literal("§e⚠ " + w), false);
		return 1;
	}

	/** Writes config.yml again with comments in the chosen language (default: the server language), keeping the values. */
	private static int exportConfig(CommandContext<CommandSourceStack> c, String language) {
		ServerPlayer p = c.getSource().getPlayer();
		try {
			ConfigLoader.Export r = ConfigLoader.export(GatesPlus.get().configDir(), language, Messages.languageOf(p));
			c.getSource().sendSuccess(() -> Messages.get(p, "config.exported", r.language()), true);
			if (!r.dropped().isEmpty()) {
				c.getSource().sendSuccess(() -> Messages.get(p, "config.dropped", String.join(", ", r.dropped())), false);
			}
			return 1;
		} catch (IOException e) {
			GatesPlus.LOGGER.error("Could not export config.yml", e);
			c.getSource().sendFailure(Messages.get(p, "config.export_failed", e.getMessage()));
			return 0;
		}
	}

	private static int devstats(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer p = player(c);
		GatesPlus.get().devStats().print(p);
		boolean on = GatesPlus.get().devStats().toggle(p);
		Messages.send(p, on ? "dev.panel_on" : "dev.panel_off");
		return 1;
	}

	static Map.Entry<UUID, String> memberByName(Group g, String name) {
		if (g.ownerName().equalsIgnoreCase(name)) return Map.entry(g.ownerUuid(), g.ownerName());
		for (var e : g.members().entrySet()) if (e.getValue().equalsIgnoreCase(name)) return e;
		return null;
	}
}
