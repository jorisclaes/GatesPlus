package be.jorisclaes.gatesplus.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import be.jorisclaes.gatesplus.GatesPlus;
import be.jorisclaes.gatesplus.session.CreateSession;
import be.jorisclaes.gatesplus.util.Messages;

/**
 * A player on the server without a real client (so also without the client mod). Clicks go through
 * the same game code as the packets of a real client; chat and packets are kept for assertions.
 */
public final class TestPlayer extends ServerPlayer {
	private static final AtomicInteger COUNTER = new AtomicInteger();

	private final List<String> messages = new ArrayList<>();
	private EmbeddedChannel channel;
	private net.minecraft.network.Connection network;

	private TestPlayer(ServerLevel level, GameProfile profile) {
		super(level.getServer(), level, profile, ClientInformation.createDefault());
	}

	static TestPlayer join(ServerLevel level, BlockPos at, GameType mode) {
		String name = "Tester" + COUNTER.incrementAndGet();
		return join(level, at, mode, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
	}

	static TestPlayer join(ServerLevel level, BlockPos at, GameType mode, GameProfile profile) {
		TestPlayer p = new TestPlayer(level, profile);
		net.minecraft.network.Connection connection = new net.minecraft.network.Connection(PacketFlow.SERVERBOUND);
		p.network = connection;
		p.channel = new EmbeddedChannel(connection);
		level.getServer().getPlayerList().placeNewPlayer(connection, p, CommonListenerCookie.createInitial(profile, false));
		p.setGameMode(mode);
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket()); // until then nothing hurts the player
		p.setNoGravity(true);
		p.getInventory().clearContent();
		p.standAt(at);
		return p;
	}

	void standAt(BlockPos pos) {
		teleportTo(level(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, java.util.Set.of(), 0, 0, false);
	}

	void leave() {
		if (level().getServer().getPlayerList().getPlayer(getUUID()) == this) {
			channel.close();
			network.handleDisconnection();
		}
	}

	void op() {
		level().getServer().getPlayerList().op(new NameAndId(getGameProfile()),
				Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty()); // the test server gives an op nothing by default
	}

	// ---- chat ----

	@Override
	public void sendSystemMessage(Component message, boolean overlay) {
		messages.add(message.getString());
		super.sendSystemMessage(message, overlay);
	}

	List<String> messages() {
		return messages;
	}

	/** Whether this message (filled in with exactly these values) was received since {@link #forget}. */
	boolean got(String key, Object... args) {
		return messages.contains(Messages.raw(this, key, args));
	}

	/** Whether a message with this key was received, whatever its values are. */
	boolean gotAny(String key) {
		StringBuilder regex = new StringBuilder();
		for (String part : Messages.raw(this, key).split("\\{\\d+}", -1)) {
			if (!regex.isEmpty()) regex.append(".*");
			regex.append(java.util.regex.Pattern.quote(part));
		}
		var pattern = java.util.regex.Pattern.compile(regex.toString(), java.util.regex.Pattern.DOTALL);
		return messages.stream().anyMatch(m -> pattern.matcher(m).matches());
	}

	void forget() {
		messages.clear();
		channel.outboundMessages().clear();
	}

	/** Packets of this type sent to the player since {@link #forget}. */
	<T extends Packet<?>> List<T> packets(Class<T> type) {
		channel.runPendingTasks();
		channel.flushOutbound();
		List<T> out = new ArrayList<>();
		for (Object o : channel.outboundMessages()) if (type.isInstance(o)) out.add(type.cast(o));
		return out;
	}

	// ---- input ----

	/** Types a command, without the slash. */
	void command(String command) {
		level().getServer().getCommands().performPrefixedCommand(createCommandSourceStack(), command);
	}

	/** Left-click on a block, as the start-breaking packet of a client. */
	void leftClick(BlockPos pos, Direction face) {
		CreateSession s = GatesPlus.get().gates().sessions().get(this);
		if (s != null) allowNextClick(s);
		standNear(pos);
		gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, face,
				level().getMaxY(), 0);
	}

	/** Right-click on a block with the item in the main hand. */
	InteractionResult rightClick(BlockPos pos, Direction face) {
		standNear(pos);
		Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
		return gameMode.useItemOn(this, level(), getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(hit, face, pos, false));
	}

	/** Moves next to the block, but not inside the space right in front of it. */
	private void standNear(BlockPos pos) {
		if (!isWithinBlockInteractionRange(pos, 0)) standAt(pos.offset(0, 0, 3));
	}

	/** The 200 ms between two clicks are real time; tests don't wait for the clock. */
	public static void allowNextClick(CreateSession s) {
		setField(s, "lastClickMillis", 0L);
	}

	static void setField(Object target, String name, Object value) {
		try {
			Field f = target.getClass().getDeclaredField(name);
			f.setAccessible(true);
			f.set(target, value);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Field " + name + " of " + target.getClass().getName(), e);
		}
	}

	// ---- inventory ----

	void give(Item item, int count) {
		int max = new ItemStack(item).getMaxStackSize();
		for (int left = count; left > 0; left -= max) getInventory().add(new ItemStack(item, Math.min(max, left)));
	}

	int count(Item item) {
		int n = 0;
		for (int i = 0; i < getInventory().getContainerSize(); i++) {
			ItemStack s = getInventory().getItem(i);
			if (s.is(item)) n += s.getCount();
		}
		return n;
	}

	/** Puts the first item that matches in the main hand. */
	void hold(java.util.function.Predicate<ItemStack> which) {
		for (int i = 0; i < getInventory().getContainerSize(); i++) {
			ItemStack s = getInventory().getItem(i);
			if (s.isEmpty() || !which.test(s)) continue;
			ItemStack hand = getMainHandItem();
			getInventory().setItem(i, hand);
			getInventory().setItem(getInventory().getSelectedSlot(), s);
			return;
		}
		throw new IllegalStateException("Item not in the inventory of " + getGameProfile().name());
	}

	/** Selects an empty hotbar slot. */
	void emptyHandSlot() {
		for (int i = 0; i < 9; i++) {
			if (!getInventory().getItem(i).isEmpty()) continue;
			getInventory().setSelectedSlot(i);
			return;
		}
		throw new IllegalStateException("No empty hotbar slot");
	}
}
