package com.hexagram2021.sweeper_maid;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.hexagram2021.sweeper_maid.command.SMCommands;
import com.hexagram2021.sweeper_maid.config.SMCommonConfig;
import com.hexagram2021.sweeper_maid.save.SMSavedData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 清洁女仆模组主类，负责定期清理服务器中的掉落物品和多余实体喵~
 * <p>
 * 主要功能：
 * <ul>
 *     <li>定期扫描并清理服务器中的掉落物品</li>
 *     <li>将清理的物品存储到垃圾箱中供玩家查询</li>
	 *     <li>清理未命名的非玩家生物实体</li>
 *     <li>提供倒计时提示和清理结果反馈</li>
 *     <li>支持物品黑名单和白名单配置</li>
 *     <li>检测并清理掉落物品过载的区块，坐标可点击传送到对应区块</li>
 * </ul>
 * </p>
 *
 * @author liudongyu
 */
@SuppressWarnings({"unused", "java:S1104", "java:S1444", "java:S3010"})
@Mod(SweeperMaid.MODID)
public class SweeperMaid {
	/**
	 * 模组 ID 喵~
	 */
	public static final String MODID = "sweeper_maid";
	/**
	 * 模组名称喵~
	 */
	public static final String MODNAME = "Sweeper Maid";
	/**
	 * 模组版本号喵~
	 */
	public static final String VERSION = ModList.get().getModFileById(MODID).versionString();

	/**
	 * 立即清理回调函数，用于命令执行时触发清理喵~
	 */
	public static Runnable clean = () -> {};

	/**
	 * 计时器 clamp 回调，由 SMCommonConfig.setAndSave 在热改间隔后调用喵~
	 * 在 SweeperMaid 构造时被赋值为 this::clampTimers。
	 */
	public static Runnable clampTimers = () -> {};

	/**
	 * 构造方法：注册配置和事件监听器喵~
	 */
	public SweeperMaid() {
		ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SMCommonConfig.getConfig());
		MinecraftForge.EVENT_BUS.register(this);
		FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onConfigReloading);

		clean = () -> this.sweepTickRemain = 0;
		clampTimers = this::clampTimers;
		SMCommonConfig.intervalClampHook = this::clampTimers;
	}

	/**
	 * 配置文件热重载事件喵~
	 * <p>
	 * 当玩家直接编辑 toml 文件被 Forge 文件监听器检出后触发。
	 * 按"取 min(新间隔, 当前剩余)"策略缩短计时器，使新的间隔值尽快生效。
	 * </p>
	 *
	 * @param event 配置重载事件喵~
	 */
	public void onConfigReloading(ModConfigEvent.Reloading event) {
		if (event.getConfig().getModId().equals(MODID)) {
			clampTimers();
		}
	}

	/**
	 * 把当前倒计时缩短到不超过最新配置间隔——永不延长当前剩余喵~
	 * <p>
	 * 用于热改间隔后的快速响应：
	 * <ul>
	 *     <li>若新间隔 < 当前剩余 → 直接置为新间隔；</li>
	 *     <li>若新间隔 ≥ 当前剩余 → 保持不变，下个周期自然按新间隔重设。</li>
	 * </ul>
	 * </p>
	 */
	public void clampTimers() {
		int newSweepSec = SMCommonConfig.ITEM_SWEEP_INTERVAL.get();
		if (newSweepSec > 0) {
			int newSweepTicks = newSweepSec * SharedConstants.TICKS_PER_SECOND;
			if (this.sweepTickRemain > newSweepTicks) {
				this.sweepTickRemain = newSweepTicks;
			}
		}
		int newCheckSec = SMCommonConfig.CHUNK_OVERLOAD_CHECK_INTERVAL.get();
		if (newCheckSec > 0) {
			int newCheckTicks = newCheckSec * SharedConstants.TICKS_PER_SECOND;
			if (this.overloadCheckTickRemain > newCheckTicks) {
				this.overloadCheckTickRemain = newCheckTicks;
			}
		}
	}

	/**
	 * 距离下次清理的剩余刻数喵~
	 */
	private int sweepTickRemain = 0;
	/**
	 * 是否需要在下一刻执行清理喵~
	 */
	private boolean toSweep = false;
	/**
	 * 是否为首次刻 tick 喵~
	 */
	private boolean firstTick = true;
	/**
	 * 距离下次独立区块过载检查的剩余刻数喵~
	 */
	private int overloadCheckTickRemain = 0;

	/**
	 * 注册模组命令事件处理喵~
	 * <p>
	 * 将清洁女仆的命令注册到命令分发器中喵~
	 * </p>
	 *
	 * @param event 命令注册事件喵~
	 */
	@SubscribeEvent
	public void registerCommands(RegisterCommandsEvent event) {
		final CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
		dispatcher.register(SMCommands.register());
	}

	/**
	 * 服务器刻 tick 处理：发送倒计时消息和执行清理逻辑喵~
	 * <p>
	 * 在 START 阶段发送倒计时消息，在 END 阶段执行清理操作喵~
	 * 倒计时节点：60 秒、30 秒、15 秒以及 10 秒以内每秒喵~
	 * </p>
	 *
	 * @param event 服务器刻 tick 事件喵~
	 */
	@SubscribeEvent
	public void onTick(TickEvent.ServerTickEvent event) {
		MinecraftServer server = event.getServer();
		if (event.phase == TickEvent.Phase.END) {
			if (this.firstTick) {
				this.firstTick = false;
				this.toSweep = false;
				this.overloadCheckTickRemain = 0;
				SMSavedData.initialize();
			} else if (this.toSweep) {
				this.toSweep = false;
				doSweeping(server);
			}
			// Independent chunk-overload check — runs on its own cadence,
			// decoupled from ITEM_SWEEP_INTERVAL.
			if (SMCommonConfig.CHUNK_OVERLOAD_CHECK_INTERVAL.get() > 0) {
				if (this.overloadCheckTickRemain <= 0) {
					this.overloadCheckTickRemain = SMCommonConfig.CHUNK_OVERLOAD_CHECK_INTERVAL.get() * SharedConstants.TICKS_PER_SECOND;
					checkChunkOverload(server);
				} else {
					this.overloadCheckTickRemain -= 1;
				}
			}
			return;
		}
		// START phase: countdown messages only when sweep is enabled.
		if (SMCommonConfig.ITEM_SWEEP_INTERVAL.get() == 0) {
			return;
		}
		this.prepareAndSendCountdownMessage(server);
	}

	/**
	 * 服务器启动后事件处理：初始化存档数据喵~
	 * <p>
	 * 在服务器启动后，从世界数据存储中加载或创建清洁女仆的存档数据喵~
	 * </p>
	 *
	 * @param event 服务器启动事件喵~
	 */
	@SubscribeEvent
	public void onServerStarted(ServerStartedEvent event) {
		ServerLevel world = event.getServer().getLevel(Level.OVERWORLD);
		assert world != null;
		if (!world.isClientSide) {
			SMSavedData worldData = world.getDataStorage().computeIfAbsent(SMSavedData::new, SMSavedData::new, SMSavedData.SAVED_DATA_NAME);
			SMSavedData.setInstance(worldData);
		}
	}

	/**
	 * 创建命令源堆栈喵~
	 * <p>
	 * 用于在发送消息时模拟命令执行上下文喵~
	 * </p>
	 *
	 * @param player 玩家实例喵~
	 * @param level 世界实例喵~
	 * @param blockPos 方块位置喵~
	 * @return 命令源堆栈喵~
	 */
	private static CommandSourceStack createCommandSourceStack(Player player, Level level, BlockPos blockPos) {
		return new CommandSourceStack(CommandSource.NULL, Vec3.atCenterOf(blockPos), Vec2.ZERO, (ServerLevel) level, 2, player.getName().getString(), player.getDisplayName(), level.getServer(), player);
	}

	/**
	 * 准备并发送倒计时消息给所有玩家喵~
	 * <p>
	 * 更新清理倒计时，并在特定时间点（60/30/15 秒和 10 秒内）向玩家发送 ActionBar 消息喵~
	 * 当倒计时归零时标记需要执行清理喵~
	 * </p>
	 *
	 * @param server 服务器实例喵~
	 */
	private void prepareAndSendCountdownMessage(MinecraftServer server) {
		this.sweepTickRemain -= 1;
		if (this.sweepTickRemain <= 0) {
			this.toSweep = true;
			this.sweepTickRemain = SMCommonConfig.ITEM_SWEEP_INTERVAL.get() * SharedConstants.TICKS_PER_SECOND;
		} else if (this.sweepTickRemain == 15 * SharedConstants.TICKS_PER_SECOND || this.sweepTickRemain == 30 * SharedConstants.TICKS_PER_SECOND || this.sweepTickRemain == 60 * SharedConstants.TICKS_PER_SECOND) {
			server.getPlayerList().getPlayers().forEach(player -> {
				try {
					player.connection.send(new ClientboundSetActionBarTextPacket(ComponentUtils.updateForEntity(
							createCommandSourceStack(player, player.level(), player.blockPosition()),
							Component.literal(SMCommonConfig.MESSAGE_BEFORE_SWEEP_15_30_60.get().replace("$1", String.valueOf(this.sweepTickRemain / SharedConstants.TICKS_PER_SECOND))).withStyle(ChatFormatting.GRAY),
							player, 0
					)));
				} catch (CommandSyntaxException ignored) {
					// Ignored
				}
			});
		} else if (this.sweepTickRemain % SharedConstants.TICKS_PER_SECOND == 0 && this.sweepTickRemain / SharedConstants.TICKS_PER_SECOND <= 10) {
			server.getPlayerList().getPlayers().forEach(player -> {
				try {
					player.connection.send(new ClientboundSetActionBarTextPacket(ComponentUtils.updateForEntity(
							createCommandSourceStack(player, player.level(), player.blockPosition()),
							Component.literal(SMCommonConfig.MESSAGE_BEFORE_SWEEP_1_10.get().replace("$1", String.valueOf(this.sweepTickRemain / SharedConstants.TICKS_PER_SECOND))).withStyle(ChatFormatting.GOLD),
							player, 0
					)));
				} catch (CommandSyntaxException ignored) {
					// Ignored
				}
			});
		}
	}

	/**
	 * 执行清理操作喵~
	 * <p>
	 * 扫描所有维度的实体，清理掉落物品和未命名的生物实体，并将物品存入垃圾箱喵~
	 * 清理完成后向玩家发送统计信息和垃圾箱访问提示喵~
	 * </p>
	 *
	 * @param server 服务器实例喵~
	 */
	private static void doSweeping(MinecraftServer server) {
		SMSavedData instance = SMSavedData.getInstance();

		AtomicInteger droppedItems = new AtomicInteger();
		AtomicInteger extraEntities = new AtomicInteger();
		AtomicInteger blacklistedItems = new AtomicInteger();

		server.getAllLevels().forEach(serverLevel -> {
			Iterable<Entity> entities = serverLevel.getAllEntities();
			List<Entity> killedEntities = Lists.newArrayList();

			for (Entity entity : entities) {
				checkAndCollectEntity(server, entity, killedEntities, blacklistedItems, instance, droppedItems, extraEntities);
			}

			killedEntities.forEach(Entity::discard);
		});

		server.getPlayerList().getPlayers().forEach(player -> {
			try {
				player.connection.send(new ClientboundSetActionBarTextPacket(ComponentUtils.updateForEntity(
						createCommandSourceStack(player, player.level(), player.blockPosition()),
						Component.literal(SMCommonConfig.MESSAGE_AFTER_SWEEP.get()
										.replace("$1", droppedItems.toString())
										.replace("$2", extraEntities.toString())
										.replace("$3", blacklistedItems.toString()))
								.withStyle(ChatFormatting.AQUA),
						player, 0
				)));
			} catch (CommandSyntaxException ignored) {
				// Ignored
			}
		});

		// Generate all dustbin messages and links
		server.getPlayerList().getPlayers().forEach(player -> {
			MutableComponent message = Component.literal(SMCommonConfig.CHAT_MESSAGE_AFTER_SWEEP.get());

			instance.accessDustbins(dustbins -> {
				if (dustbins.isEmpty()) {
					return;
				}
				boolean first = true;
				for (int i = 0; i < dustbins.size(); ++i) {
					if (SMSavedData.getDustbinContainer(i).isEmpty()) {
						continue;
					}
					if (first) {
						first = false;
					} else {
						message.append(Component.literal(", "));
					}
					final int dustbinIndex = i;
					message.append(Component.literal("[" + SMCommonConfig.DUSTBIN_NAME.get() + dustbinIndex + "]")
							.withStyle(style -> style.withColor(ChatFormatting.GREEN)
									.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/sweepermaid dustbin " + dustbinIndex))));
				}
			});

			player.sendSystemMessage(message);
		});

		instance.setDirty();
	}

	/**
	 * 独立检查区块过载并触发该区块的清理喵~
	 * <p>
	 * 与 {@link #doSweeping} 不同，此方法<b>不</b>受 {@code ITEM_SWEEP_INTERVAL} 控制，
	 * 而是按 {@code CHUNK_OVERLOAD_CHECK_INTERVAL} 周期独立执行。
	 * 对每个维度的所有加载区块，统计其中的 {@link ItemEntity} 数量，
	 * 超过 {@code CHUNK_OVERLOAD_ENTITY_THRESHOLD} 阈值时：
	 * </p>
	 * <ol>
	 *     <li>清理该单区块内的掉落物品（存入垃圾箱）；</li>
	 *     <li>向所有在线玩家发送聊天消息，坐标文字带 {@link ClickEvent.Action#RUN_COMMAND}
	 *         事件，点击执行 {@code /sweepermaid tp <x> <z>} 传送过去。</li>
	 * </ol>
	 *
	 * @param server 服务器实例喵~
	 */
	private static void checkChunkOverload(MinecraftServer server) {
		SMSavedData instance = SMSavedData.getInstance();
		int threshold = SMCommonConfig.CHUNK_OVERLOAD_ENTITY_THRESHOLD.get();
		if (threshold <= 0) {
			return;
		}

		for (ServerLevel serverLevel : server.getAllLevels()) {
			// Iterate loaded chunks. getAllEntities is entity-wide; we need a per-chunk count,
			// so we group ItemEntities by their hosting chunk.
			Map<LevelChunk, List<ItemEntity>> byChunk = Maps.newIdentityHashMap();
			for (Entity entity : serverLevel.getAllEntities()) {
				if (entity instanceof ItemEntity itemEntity) {
					LevelChunk chunk = serverLevel.getChunkAt(itemEntity.blockPosition());
					byChunk.computeIfAbsent(chunk, c -> Lists.newArrayList()).add(itemEntity);
				}
			}

			byChunk.forEach((chunk, items) -> {
				if (items.size() < threshold) {
					return;
				}
				BlockPos chunkPos = chunk.getPos().getWorldPosition();
				int cleaned = cleanSingleChunk(server, serverLevel, chunk, instance);
				if (cleaned <= 0) {
					return;
				}
				// Send chat message with click-to-teleport coordinates (RUN_COMMAND).
				// The (x, z) coordinate fragment inside CHUNK_OVERLOAD_MESSAGE is
				// the clickable element itself — splitting the template by $1/$2
				// lets us bind the click event to the literal coordinate text.
				int cx = chunkPos.getX();
				int cz = chunkPos.getZ();
				String teleportCommand = "/sweepermaid tp " + cx + " " + cz;
				ClickEvent click = new ClickEvent(ClickEvent.Action.RUN_COMMAND, teleportCommand);

				String template = SMCommonConfig.CHUNK_OVERLOAD_MESSAGE.get();
				MutableComponent message = Component.empty();
				int idx1 = template.indexOf("$1");
				int idx2 = template.indexOf("$2");
				if (idx1 < 0 || idx2 < 0) {
					// Template missing $1 or $2 — fall back to plain flat text (no click).
					String flat = template.replace("$3", String.valueOf(cleaned));
					message.append(Component.literal(flat).withStyle(ChatFormatting.GOLD));
				} else {
					// Order $1 then $2 in the template is assumed; swap if user reversed them.
					int a = Math.min(idx1, idx2);
					int b = Math.max(idx1, idx2);
					String idFirst = (a == idx1) ? String.valueOf(cx) : String.valueOf(cz);
					String idSecond = (b == idx2) ? String.valueOf(cz) : String.valueOf(cx);

					String head = template.substring(0, a);
					String mid = template.substring(a + 2, b);
					String tail = template.substring(b + 2).replace("$3", String.valueOf(cleaned));

					message.append(Component.literal(head).withStyle(ChatFormatting.GOLD));
					message.append(Component.literal(idFirst).withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(click)));
					message.append(Component.literal(mid).withStyle(ChatFormatting.GOLD));
					message.append(Component.literal(idSecond).withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(click)));
					message.append(Component.literal(tail).withStyle(ChatFormatting.GOLD));
				}
				server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(message));
			});
		}
		instance.setDirty();
	}

	/**
	 * 清理单个区块内的掉落物品和额外实体喵~
	 * <p>
	 * 对指定区块应用与 {@link #doSweeping} 相同的黑白名单和垃圾箱策略，但仅作用于该区块。
	 * 返回被清理（写入垃圾箱或计入黑名单）的掉落物品实体数量。
	 * </p>
	 *
	 * @param server      服务器实例喵~
	 * @param serverLevel 维度喵~
	 * @param chunk       目标区块喵~
	 * @param instance    存档实例喵~
	 * @return 清理的掉落物品实体数量喵~
	 */
	private static int cleanSingleChunk(MinecraftServer server, ServerLevel serverLevel, LevelChunk chunk, SMSavedData instance) {
		List<ItemEntity> toKill = Lists.newArrayList();
		int dropped = 0;
		for (Entity entity : serverLevel.getAllEntities()) {
			if (!(entity instanceof ItemEntity itemEntity)) {
				continue;
			}
			// Filter to entities whose chunk is the target chunk.
			LevelChunk entChunk = serverLevel.getChunkAt(itemEntity.blockPosition());
			if (entChunk != chunk) {
				continue;
			}
			ItemStack itemStack = itemEntity.getItem();
			ResourceLocation itemKey = server.registryAccess().registryOrThrow(Registries.ITEM).getKey(itemStack.getItem());
			if (itemKey == null) {
				continue;
			}
			String item = itemKey.toString();
			if (SMCommonConfig.ITEM_BLACKLIST.get().contains(item)) {
				toKill.add(itemEntity);
			} else if (!SMCommonConfig.ITEM_WHITELIST.get().contains(item)) {
				instance.addItemToDustbin(itemStack);
				toKill.add(itemEntity);
				dropped += 1;
			}
		}
		toKill.forEach(Entity::discard);
		return dropped;
	}

	private static void checkAndCollectEntity(MinecraftServer server, @Nullable Entity entity, List<Entity> killedEntities, AtomicInteger blacklistedItems, SMSavedData instance, AtomicInteger droppedItems, AtomicInteger extraEntities) {
		if (entity instanceof ItemEntity itemEntity) {
			ItemStack itemStack = itemEntity.getItem();
			ResourceLocation itemKey = server.registryAccess().registryOrThrow(Registries.ITEM).getKey(itemStack.getItem());

			if (itemKey != null) {
				String item = itemKey.toString();

				// Make sure each entity will be processed only once.
				if (!killedEntities.contains(entity)) {
					if (SMCommonConfig.ITEM_BLACKLIST.get().contains(item)) {
						blacklistedItems.addAndGet(itemStack.getCount());
						killedEntities.add(itemEntity);
					} else if (!SMCommonConfig.ITEM_WHITELIST.get().contains(item)) {
						instance.addItemToDustbin(itemStack);
						droppedItems.addAndGet(itemStack.getCount());
						killedEntities.add(itemEntity);
					}
				}
			}
		} else if (entity instanceof LivingEntity living
				&& !(entity instanceof Player)
				&& !(entity instanceof ArmorStand)
				&& !entity.hasCustomName()) {
			// Entity whitelist applies to all non-item entities (living ones here; vehicles/
			// decorations are already excluded by the instanceof LivingEntity check above).
			ResourceLocation entityKey = server.registryAccess()
					.registryOrThrow(Registries.ENTITY_TYPE).getKey(entity.getType());
			if (entityKey == null || SMCommonConfig.ENTITY_WHITELIST.get().contains(entityKey.toString())) {
				return;
			}
			extraEntities.incrementAndGet();
			killedEntities.add(entity);
		}
	}
}
