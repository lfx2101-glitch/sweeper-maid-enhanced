package com.hexagram2021.sweeper_maid.command;

import com.hexagram2021.sweeper_maid.SweeperMaid;
import com.hexagram2021.sweeper_maid.config.SMCommonConfig;
import com.hexagram2021.sweeper_maid.save.SMSavedData;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 清洁女仆模组命令注册类喵~
 * <p>
 * 提供以下命令：
 * <ul>
 *     <li>{@code /sweepermaid dustbin [index]} - 打开指定索引的垃圾箱界面喵~</li>
 *     <li>{@code /sweepermaid clean} - 立即执行清理操作喵~</li>
 *     <li>{@code /sweepermaid clear-dustbin [index]} - 手动清空指定索引的垃圾箱；不传 index 则清空全部喵~</li>
 *     <li>{@code /sweepermaid tp <x> <z>} - 传送到区块中心顶部（用于区块过载消息中的点击事件）喵~</li>
 *     <li>{@code /sweepermaid config list} - 列出所有可通过命令修改的配置键喵~</li>
 *     <li>{@code /sweepermaid config get <key>} - 查询指定配置键的当前值喵~</li>
 *     <li>{@code /sweepermaid config set <key> <value>} - 热修改并持久化配置（消息模板除外）喵~</li>
 * </ul>
 * </p>
 *
 * @author liudongyu
 */
public final class SMCommands {
	/**
	 * 默认权限等级（config 命令）喵~ 与 server 命令反馈线一致，设为 2（op）。
	 */
	private static final int CONFIG_PERMISSION_LEVEL = 2;

	/**
	 * 补全：所有可通过命令修改的配置键喵~
	 */
	private static final SuggestionProvider<CommandSourceStack> KEY_SUGGESTION_ALL =
			(ctx, builder) -> SharedSuggestionProvider.suggest(SMCommonConfig.getEditableConfig().keySet(), builder);

	/**
	 * 补全：仅非列表键（int / String）喵~用于 {@code config set <key>}。
	 */
	private static final SuggestionProvider<CommandSourceStack> KEY_SUGGESTION_NON_LIST =
			(ctx, builder) -> SharedSuggestionProvider.suggest(
					SMCommonConfig.getEditableConfig().entrySet().stream()
							.filter(e -> !(e.getValue() == SMCommonConfig.ITEM_WHITELIST
									|| e.getValue() == SMCommonConfig.ITEM_BLACKLIST
									|| e.getValue() == SMCommonConfig.ENTITY_WHITELIST))
							.map(Map.Entry::getKey),
					builder);

	/**
	 * 补全：仅列表键喵~用于 {@code config add <key>} / {@code config remove <key>}。
	 */
	private static final SuggestionProvider<CommandSourceStack> KEY_SUGGESTION_LIST =
			(ctx, builder) -> SharedSuggestionProvider.suggest(
					new String[]{ "ITEM_WHITELIST", "ITEM_BLACKLIST", "ENTITY_WHITELIST" }, builder);

	/**
	 * 补全：当前列表已有元素喵~用于 {@code config remove <key> <id>}，避免输入错误 id。
	 */
	@SuppressWarnings("unchecked")
	private static final SuggestionProvider<CommandSourceStack> LIST_VALUE_SUGGESTION =
			(ctx, builder) -> {
				String key = StringArgumentType.getString(ctx, "key");
				ForgeConfigSpec.ConfigValue<?> cv = SMCommonConfig.getEditableConfig().get(key);
				if (!(cv == SMCommonConfig.ITEM_WHITELIST
						|| cv == SMCommonConfig.ITEM_BLACKLIST
						|| cv == SMCommonConfig.ENTITY_WHITELIST)) {
					return Suggestions.empty();
				}
				List<String> current = (List<String>) cv.get();
				return SharedSuggestionProvider.suggest(current.stream(), builder);
			};
	/**
	 * 注册清洁女仆命令喵~
	 *
	 * @return 命令构建器喵~
	 */
	public static LiteralArgumentBuilder<CommandSourceStack> register() {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("sweepermaid");

		root.then(Commands.literal("dustbin")
				.requires(stack -> stack.hasPermission(SMCommonConfig.PERMISSION_LEVEL_DUSTBIN.get()))
				.executes(context -> dustbin(context.getSource().getPlayer(), 0))
				.then(Commands.argument("index", IntegerArgumentType.integer(0))
						.executes(context -> dustbin(context.getSource().getPlayer(),
								IntegerArgumentType.getInteger(context, "index")))));

		root.then(Commands.literal("clean")
				.requires(stack -> stack.hasPermission(SMCommonConfig.PERMISSION_LEVEL_CLEAN.get()))
				.executes(context -> clean()));

		root.then(Commands.literal("clear-dustbin")
				.requires(stack -> stack.hasPermission(SMCommonConfig.PERMISSION_LEVEL_CLEAR_DUSTBIN.get()))
				.executes(context -> clearDustbin(context.getSource(), -1))
				.then(Commands.argument("index", IntegerArgumentType.integer(0))
						.executes(context -> clearDustbin(context.getSource(),
								IntegerArgumentType.getInteger(context, "index")))));

		root.then(Commands.literal("tp")
				.requires(stack -> stack.hasPermission(SMCommonConfig.PERMISSION_LEVEL_TP.get()))
				.then(Commands.argument("x", IntegerArgumentType.integer())
						.then(Commands.argument("z", IntegerArgumentType.integer())
								.executes(context -> teleport(context.getSource().getPlayer(),
										IntegerArgumentType.getInteger(context, "x"),
										IntegerArgumentType.getInteger(context, "z"))))));

		root.then(Commands.literal("config")
				.requires(stack -> stack.hasPermission(CONFIG_PERMISSION_LEVEL))
				.then(Commands.literal("list")
						.executes(SMCommands::configList))
			.then(Commands.literal("get")
					.then(Commands.argument("key", StringArgumentType.word())
							.suggests(KEY_SUGGESTION_ALL)
							.executes(ctx -> configGet(ctx.getSource(), StringArgumentType.getString(ctx, "key")))))
			.then(Commands.literal("set")
					.then(Commands.argument("key", StringArgumentType.word())
							.suggests(KEY_SUGGESTION_NON_LIST)
							.then(Commands.argument("value", StringArgumentType.greedyString())
										.executes(ctx -> configSet(ctx.getSource(),
												StringArgumentType.getString(ctx, "key"),
												StringArgumentType.getString(ctx, "value"))))))
			.then(Commands.literal("add")
					.then(Commands.argument("key", StringArgumentType.word())
							.suggests(KEY_SUGGESTION_LIST)
							.then(Commands.argument("id", StringArgumentType.greedyString())
									.executes(ctx -> configAdd(ctx.getSource(),
											StringArgumentType.getString(ctx, "key"),
											StringArgumentType.getString(ctx, "id"))))))
			.then(Commands.literal("remove")
					.then(Commands.argument("key", StringArgumentType.word())
							.suggests(KEY_SUGGESTION_LIST)
							.then(Commands.argument("id", StringArgumentType.greedyString())
									.suggests(LIST_VALUE_SUGGESTION)
									.executes(ctx -> configRemove(ctx.getSource(),
											StringArgumentType.getString(ctx, "key"),
											StringArgumentType.getString(ctx, "id")))))));

		return root;
	}

	/**
	 * 打开垃圾箱界面喵~
	 * <p>
	 * 根据索引打开对应的垃圾箱容器界面，如果索引无效则发送错误消息喵~
	 * </p>
	 *
	 * @param player 玩家实例喵~
	 * @param index 垃圾箱索引喵~
	 * @return 命令执行结果码喵~
	 */
	private static int dustbin(@Nullable ServerPlayer player, int index) {
		if (player == null) {
			return 0;
		}

		if (index >= 0 && index < SMCommonConfig.DUSTBIN_COUNT.get()) {
			player.openMenu(new MenuProvider() {
				@Override
				public Component getDisplayName() {
					return Component.literal(SMCommonConfig.DUSTBIN_NAME.get() + index);
				}

				@Override
				public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player1) {
					return ChestMenu.sixRows(id, inventory, SMSavedData.getDustbinContainer(index));
				}
			});
			return 1;
		}
		player.sendSystemMessage(Component.literal(SMCommonConfig.MESSAGE_WRONG_DUSTBIN.get()));
		return 0;
	}

	/**
	 * 立即执行清理操作喵~
	 * <p>
	 * 触发清洁女仆的清理回调函数，重置清理倒计时喵~
	 * </p>
	 *
	 * @return 命令执行结果码喵~
	 */
	private static int clean() {
		SweeperMaid.clean.run();
		return 1;
	}

	/**
	 * 手动清空垃圾箱喵~
	 * <p>
	 * 不传 index（{@code index < 0}）时清空全部垃圾箱；传合法 index 时只清空该索引垃圾箱。
	 * 权限由命令注册时的 {@code PERMISSION_LEVEL_CLEAR_DUSTBIN} 控制。
	 * </p>
	 *
	 * @param source 命令源喵~
	 * @param index  垃圾箱索引；{@code -1} 表示清空全部喵~
	 * @return 命令执行结果码喵~
	 */
	private static int clearDustbin(CommandSourceStack source, int index) {
		SMSavedData instance = SMSavedData.getInstance();
		if (index < 0) {
			int cleared = instance.clearAllDustbins();
			final int bins = cleared;
			source.sendSuccess(() -> Component.literal("[Sweeper Maid] Cleared all " + bins + " dustbin(s)."), true);
			return 1;
		}
		if (index >= SMCommonConfig.DUSTBIN_COUNT.get()) {
			source.sendFailure(Component.literal(SMCommonConfig.MESSAGE_WRONG_DUSTBIN.get()));
			return 0;
		}
		int cleared = instance.clearDustbin(index);
		final int slots = cleared;
		source.sendSuccess(() -> Component.literal("[Sweeper Maid] Cleared dustbin " + index
				+ " (" + slots + " slot(s) emptied)."), true);
		return 1;
	}

	/**
	 * 把玩家传送到区块中心的顶部安全位置喵~
	 * <p>
	 * 用于响应区块过载消息中点击坐标后触发的命令喵~
	 * 传送到 (x, ~, z) 附近的最高的非空气方块上层。
	 * </p>
	 *
	 * @param player 玩家实例喵~
	 * @param chunkX 区块中心 X 坐标喵~
	 * @param chunkZ 区块中心 Z 坐标喵~
	 * @return 命令执行结果码喵~
	 */
	private static int teleport(@Nullable ServerPlayer player, int chunkX, int chunkZ) {
		if (player == null) {
			return 0;
		}
		ServerLevel level = player.serverLevel();
		BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				new BlockPos(chunkX, 0, chunkZ));
		player.teleportTo(level, chunkX + 0.5D, top.getY() + 1.0D, chunkZ + 0.5D,
				player.getYRot(), player.getXRot());
		return 1;
	}

	/**
	 * 私有构造方法，防止实例化喵~
	 */
	private SMCommands() {
	}

	// ==================== config 子命令实现 ====================

	/**
	 * 列出所有可修改的配置键喵~
	 */
	private static int configList(CommandContext<CommandSourceStack> ctx) {
		Map<String, ForgeConfigSpec.ConfigValue<?>> editable = SMCommonConfig.getEditableConfig();
		MutableComponent msg = Component.literal("[Sweeper Maid] Editable config keys:");
		for (String key : editable.keySet()) {
			msg.append("\n  - ").append(Component.literal(key));
		}
		msg.append("\n(message templates are file-only; use /sweepermaid config get <key> to view)");
		ctx.getSource().sendSuccess(() -> msg, false);
		return 1;
	}

	/**
	 * 查询指定配置键的当前值喵~
	 */
	private static int configGet(CommandSourceStack source, String key) {
		Map<String, ForgeConfigSpec.ConfigValue<?>> editable = SMCommonConfig.getEditableConfig();
		ForgeConfigSpec.ConfigValue<?> cv = editable.get(key);
		if (cv == null) {
			source.sendFailure(Component.literal("[Sweeper Maid] Unknown or non-editable key: " + key
					+ " (message templates and unknown keys are not editable via command)"));
			return 0;
		}
		Object value = cv.get();
		source.sendSuccess(() -> Component.literal("[Sweeper Maid] " + key + " = " + formatValueForDisplay(value)), false);
		return 1;
	}

	/**
	 * 热修改指定（非列表）配置键并立即落盘喵~
	 * <p>
	 * 值解析规则：
	 * <ul>
	 *     <li>整型（{@link ForgeConfigSpec.IntValue}）：按 {@link Integer#parseInt(String)} 解析；</li>
	 *     <li>字符串（如 {@code DUSTBIN_NAME}）：原样写入；</li>
	 *     <li>列表键（{@code ITEM_WHITELIST} / {@code ITEM_BLACKLIST}）
	 *         不通过此命令修改，请使用 {@code /sweepermaid config add/remove <key> <id>}。</li>
	 * </ul>
	 * </p>
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static int configSet(CommandSourceStack source, String key, String valueText) {
		Map<String, ForgeConfigSpec.ConfigValue<?>> editable = SMCommonConfig.getEditableConfig();
		ForgeConfigSpec.ConfigValue<?> cv = editable.get(key);
		if (cv == null) {
			source.sendFailure(Component.literal("[Sweeper Maid] Unknown or non-editable key: " + key
					+ " (message templates are file-only)"));
			return 0;
		}
		if (cv == SMCommonConfig.ITEM_WHITELIST
				|| cv == SMCommonConfig.ITEM_BLACKLIST
				|| cv == SMCommonConfig.ENTITY_WHITELIST) {
			source.sendFailure(Component.literal("[Sweeper Maid] List keys must be edited via "
					+ "/sweepermaid config add/remove " + key + " <id>"));
			return 0;
		}

		Object newValue;
		try {
			if (cv instanceof ForgeConfigSpec.IntValue) {
				newValue = Integer.parseInt(valueText.trim());
			} else {
				newValue = valueText;
			}
		} catch (NumberFormatException ex) {
			source.sendFailure(Component.literal("[Sweeper Maid] Invalid integer value for " + key + ": " + valueText));
			return 0;
		}

		boolean ok = SMCommonConfig.setAndSave(key, newValue);
		if (!ok) {
			source.sendFailure(Component.literal("[Sweeper Maid] Failed to set " + key
					+ " (type mismatch or save error)"));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("[Sweeper Maid] " + key + " set to "
				+ formatValueForDisplay(newValue) + " and saved."), true);
		return 1;
	}

	/**
	 * 向列表配置键追加一个元素并落盘喵~
	 * <p>
	 * 仅适用于 {@code ITEM_WHITELIST} / {@code ITEM_BLACKLIST} / {@code ENTITY_WHITELIST}。
	 * 新元素必须通过 {@link ResourceLocation#isValidResourceLocation(String)} 校验，且不在列表中已存在。
	 * </p>
	 *
	 * @param source 命令源喵~
	 * @param key    列表键名喵~
	 * @param id     要添加的 ResourceLocation 字符串喵~
	 * @return 命令执行结果码喵~
	 */
	@SuppressWarnings("unchecked")
	private static int configAdd(CommandSourceStack source, String key, String id) {
		String trimmed = id.trim();
		Map<String, ForgeConfigSpec.ConfigValue<?>> editable = SMCommonConfig.getEditableConfig();
		ForgeConfigSpec.ConfigValue<?> cv = editable.get(key);
		if (!isListConfigValue(cv)) {
			source.sendFailure(Component.literal("[Sweeper Maid] " + key + " is not a list config key."));
			return 0;
		}
		if (!ResourceLocation.isValidResourceLocation(trimmed)) {
			source.sendFailure(Component.literal("[Sweeper Maid] Invalid ResourceLocation: " + trimmed));
			return 0;
		}
		List<String> current = new ArrayList<>((List<String>) cv.get());
		if (current.contains(trimmed)) {
			source.sendFailure(Component.literal("[Sweeper Maid] " + trimmed + " already in " + key));
			return 0;
		}
		current.add(trimmed);
		boolean ok = SMCommonConfig.setAndSave(key, current);
		if (!ok) {
			source.sendFailure(Component.literal("[Sweeper Maid] Failed to add to " + key));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("[Sweeper Maid] Added " + trimmed + " to " + key
				+ ". Now: " + formatValueForDisplay(current)), true);
		return 1;
	}

	/**
	 * 从列表配置键移除一个元素并落盘喵~
	 * <p>
	 * 仅适用于 {@code ITEM_WHITELIST} / {@code ITEM_BLACKLIST} / {@code ENTITY_WHITELIST}。
	 * </p>
	 *
	 * @param source 命令源喵~
	 * @param key    列表键名喵~
	 * @param id     要移除的 ResourceLocation 字符串喵~
	 * @return 命令执行结果码喵~
	 */
	@SuppressWarnings("unchecked")
	private static int configRemove(CommandSourceStack source, String key, String id) {
		String trimmed = id.trim();
		Map<String, ForgeConfigSpec.ConfigValue<?>> editable = SMCommonConfig.getEditableConfig();
		ForgeConfigSpec.ConfigValue<?> cv = editable.get(key);
		if (!isListConfigValue(cv)) {
			source.sendFailure(Component.literal("[Sweeper Maid] " + key + " is not a list config key."));
			return 0;
		}
		List<String> current = new ArrayList<>((List<String>) cv.get());
		if (!current.remove(trimmed)) {
			source.sendFailure(Component.literal("[Sweeper Maid] " + trimmed + " is not in " + key));
			return 0;
		}
		boolean ok = SMCommonConfig.setAndSave(key, current);
		if (!ok) {
			source.sendFailure(Component.literal("[Sweeper Maid] Failed to remove from " + key));
			return 0;
		}
		source.sendSuccess(() -> Component.literal("[Sweeper Maid] Removed " + trimmed + " from " + key
				+ ". Now: " + formatValueForDisplay(current)), true);
		return 1;
	}

	/**
	 * 判断 ConfigValue 是否为列表类型喵~
	 */
	private static boolean isListConfigValue(ForgeConfigSpec.ConfigValue<?> cv) {
		return cv == SMCommonConfig.ITEM_WHITELIST
				|| cv == SMCommonConfig.ITEM_BLACKLIST
				|| cv == SMCommonConfig.ENTITY_WHITELIST;
	}

	/**
	 * 把配置值格式化为展示文本喵~
	 */
	private static String formatValueForDisplay(Object value) {
		if (value instanceof List<?> list) {
			return "[" + String.join(", ", list.stream().map(String::valueOf).toList()) + "]";
		}
		return String.valueOf(value);
	}
}
