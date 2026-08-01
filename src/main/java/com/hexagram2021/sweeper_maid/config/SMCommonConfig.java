package com.hexagram2021.sweeper_maid.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 清洁女仆模组通用配置类喵~
 * <p>
 * 定义所有可配置选项，包括：
 * <ul>
 *     <li>清理间隔和时间设置喵~</li>
 *     <li>物品白名单和黑名单喵~</li>
	 *     <li>未命名非玩家生物实体清理喵~</li>
 *     <li>消息模板和提示语喵~</li>
 *     <li>垃圾箱数量和权限等级喵~</li>
 *     <li>独立的区块过载检测和点击传送喵~</li>
 * </ul>
 * </p>
 *
 * @author liudongyu
 */
@SuppressWarnings("java:S4968")
public final class SMCommonConfig {
	/**
	 * 私有构造方法，防止实例化喵~
	 */
	private SMCommonConfig() {
	}

	private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
	private static final ForgeConfigSpec SPEC;

	/**
	 * 物品清理间隔（秒），0 表示禁用自动清理喵~
	 */
	public static final ForgeConfigSpec.IntValue ITEM_SWEEP_INTERVAL;
	/**
	 * 物品白名单，列表中的物品不会被清理喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ITEM_WHITELIST;
	/**
	 * 物品黑名单，列表中的物品会被清理但不存入垃圾箱喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ITEM_BLACKLIST;
	/**
	 * 实体白名单，列表中的实体类型不会被清理喵~
	 * <p>对所有掉落物以外的实体有效，便于发现有实体被误清时进行补救。</p>
	 */
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENTITY_WHITELIST;
	/**
	 * 清理前 15/30/60 秒的提示消息模板喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> MESSAGE_BEFORE_SWEEP_15_30_60;
	/**
	 * 清理前 1-10 秒的提示消息模板喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> MESSAGE_BEFORE_SWEEP_1_10;
	/**
	 * 清理完成后的 ActionBar 消息模板喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> MESSAGE_AFTER_SWEEP;
	/**
	 * 打开错误垃圾箱时的提示消息模板喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> MESSAGE_WRONG_DUSTBIN;
	/**
	 * 垃圾箱名称前缀喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> DUSTBIN_NAME;
	/**
	 * 垃圾箱数量喵~
	 */
	public static final ForgeConfigSpec.IntValue DUSTBIN_COUNT;
	/**
	 * 清理完成后的聊天消息模板喵~
	 */
	public static final ForgeConfigSpec.ConfigValue<String> CHAT_MESSAGE_AFTER_SWEEP;
	/**
	 * 打开垃圾箱所需的权限等级喵~
	 */
	public static final ForgeConfigSpec.IntValue PERMISSION_LEVEL_DUSTBIN;
	/**
	 * 立即清理所需的权限等级喵~
	 */
	public static final ForgeConfigSpec.IntValue PERMISSION_LEVEL_CLEAN;
	/**
	 * 手动清空垃圾箱所需的权限等级喵~
	 */
	public static final ForgeConfigSpec.IntValue PERMISSION_LEVEL_CLEAR_DUSTBIN;
	/**
	 * 区块过载独立检查间隔（秒），0 表示禁用区块过载检测喵~
	 */
	public static final ForgeConfigSpec.IntValue CHUNK_OVERLOAD_CHECK_INTERVAL;
	/**
	 * 单区块掉落物品实体数量阈值，超过即触发该区块清理喵~
	 */
	public static final ForgeConfigSpec.IntValue CHUNK_OVERLOAD_ENTITY_THRESHOLD;
	/**
	 * 区块过载触发后发送的聊天消息模板喵~
	 * <p>$1 = 区块 X 坐标，$2 = 区块 Z 坐标，$3 = 清理的物品实体数。坐标文字会带有点击传送事件。</p>
	 */
	public static final ForgeConfigSpec.ConfigValue<String> CHUNK_OVERLOAD_MESSAGE;
	/**
	 * 点击区块过载消息中坐标后执行传送所需的权限等级喵~
	 */
	public static final ForgeConfigSpec.IntValue PERMISSION_LEVEL_TP;

	static {
		BUILDER.push("sweeper_maid-common-config");
		ITEM_SWEEP_INTERVAL = BUILDER.comment("If 0, disable item sweeping. If > 0, cool down (in seconds) between two item sweeping.")
				.defineInRange("ITEM_SWEEP_INTERVAL", 600, 0, 360000);

		ITEM_WHITELIST = BUILDER.comment("Items in this list will never be cleaned and will be kept as item entity until it disappear.")
				.defineListAllowEmpty("ITEM_WHITELIST", List.of(
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "nether_star").toString(),
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "heavy_core").toString()
				), o -> o instanceof String str && ResourceLocation.isValidResourceLocation(str));
		ITEM_BLACKLIST = BUILDER.comment("Items in this list will be cleaned but not added to the dustbin.")
				.defineListAllowEmpty("ITEM_BLACKLIST", List.of(
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "cobblestone").toString(),
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "sand").toString()
				), o -> o instanceof String str && ResourceLocation.isValidResourceLocation(str));
		ENTITY_WHITELIST = BUILDER.comment("Entities whose EntityType id is in this list will never be cleaned. Applies to all non-item entities (living entities, vehicles, etc.). Useful for whitelisting entities found to be wrongly swept.")
				.defineListAllowEmpty("ENTITY_WHITELIST", List.of(
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "villager").toString(),
						new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, "allay").toString()
				), o -> o instanceof String str && ResourceLocation.isValidResourceLocation(str));
		MESSAGE_BEFORE_SWEEP_15_30_60 = BUILDER.comment("What message will be sent to players when there's 15s, 30s and 60s left to sweep. \"$1\" stands for the remaining time (in seconds).")
				.define("MESSAGE_BEFORE_SWEEP_15_30_60", "[Sweeper Maid]: I'll sweep the floor in $1 seconds!");
		MESSAGE_BEFORE_SWEEP_1_10 = BUILDER.comment("What message will be sent to players when there's 1s~10s left to sweep. \"$1\" stands for the remaining time (in seconds).")
				.define("MESSAGE_BEFORE_SWEEP_1_10", "[Sweeper Maid]: I'll sweep the floor in $1 seconds!");
		MESSAGE_AFTER_SWEEP = BUILDER.comment("What message will be sent to players after a sweep. \"$1\" stands for the number of killed dropped items, \"$2\" stands for the number of killed entities, and \"$3\" stands for the number of blacklisted items.")
				.define("MESSAGE_AFTER_SWEEP", "[Sweeper Maid]: $1 dropped items, $2 unnecessary entities and $3 blacklist items are cleaned during this sweeping.");
		MESSAGE_WRONG_DUSTBIN = BUILDER.comment("What message will be sent to players when open a wrong dustbin.")
				.define("MESSAGE_WRONG_DUSTBIN", "[Sweeper Maid]: Wrong dustbin.");
		DUSTBIN_NAME = BUILDER.comment("Name of dustbins.").define("DUSTBIN_NAME", "Dustbin ");
		DUSTBIN_COUNT = BUILDER.comment("Count of dustbins").defineInRange("DUSTBIN_COUNT", 8, 1, 64);
		CHAT_MESSAGE_AFTER_SWEEP = BUILDER.comment("What chat message will be sent to players after a sweep. Command will be appended to the end of the chat message.")
				.define("CHAT_MESSAGE_AFTER_SWEEP", "[Sweeper Maid]: Anything's missing? Let's checkout the dustbin:");
		PERMISSION_LEVEL_DUSTBIN = BUILDER.comment("Permission level of a player to open the dustbin.").defineInRange("PERMISSION_LEVEL_DUSTBIN", 0, 0, 4);
		PERMISSION_LEVEL_CLEAN = BUILDER.comment("Permission level of a player to clean immediately.").defineInRange("PERMISSION_LEVEL_CLEAN", 2, 0, 4);
		PERMISSION_LEVEL_CLEAR_DUSTBIN = BUILDER.comment("Permission level of a player to manually clear dustbins via /sweepermaid clear-dustbin [index].")
				.defineInRange("PERMISSION_LEVEL_CLEAR_DUSTBIN", 2, 0, 4);
		CHUNK_OVERLOAD_CHECK_INTERVAL = BUILDER.comment("Independent chunk overload check interval (in seconds). If 0, disable independent chunk overload detection.")
				.defineInRange("CHUNK_OVERLOAD_CHECK_INTERVAL", 30, 0, 360000);
		CHUNK_OVERLOAD_ENTITY_THRESHOLD = BUILDER.comment("Dropped item entity count in a single chunk before triggering an independent cleanup of that chunk.")
				.defineInRange("CHUNK_OVERLOAD_ENTITY_THRESHOLD", 200, 1, 6400000);
		CHUNK_OVERLOAD_MESSAGE = BUILDER.comment("Chat message sent when a chunk overload is independently detected. \"$1\" stands for chunk X position, \"$2\" stands for chunk Z position, \"$3\" stands for the number of item entities cleaned. The coordinate text will have a click-to-teleport event.")
				.define("CHUNK_OVERLOAD_MESSAGE", "[Sweeper Maid]: Chunk ($1, $2) overloaded, $3 dropped items cleaned.");
		PERMISSION_LEVEL_TP = BUILDER.comment("Permission level of a player to use the click-to-teleport in chunk overload message.").defineInRange("PERMISSION_LEVEL_TP", 2, 0, 4);
		BUILDER.pop();
		SPEC = BUILDER.build();
	}

	/**
	 * 获取配置规范实例喵~
	 *
	 * @return 配置规范对象喵~
	 */
	public static ForgeConfigSpec getConfig() {
		return SPEC;
	}

	/**
	 * 所有允许通过游戏内命令修改的配置键及其 ConfigValue 喵~
	 * <p>
	 * 不包含以 {@code MESSAGE_} 或 {@code _MESSAGE} 结尾的消息模板字段（按用户要求，
	 * 提示消息只通过文件编辑）。
	 * </p>
	 * <p>使用 {@link LinkedHashMap} 保持声明顺序，便于命令列出。</p>
	 */
	private static final Map<String, ForgeConfigSpec.ConfigValue<?>> EDITABLE = new LinkedHashMap<>();
	static {
		EDITABLE.put("ITEM_SWEEP_INTERVAL", ITEM_SWEEP_INTERVAL);
		EDITABLE.put("ITEM_WHITELIST", ITEM_WHITELIST);
		EDITABLE.put("ITEM_BLACKLIST", ITEM_BLACKLIST);
		EDITABLE.put("ENTITY_WHITELIST", ENTITY_WHITELIST);
		EDITABLE.put("DUSTBIN_NAME", DUSTBIN_NAME);
		EDITABLE.put("DUSTBIN_COUNT", DUSTBIN_COUNT);
		EDITABLE.put("PERMISSION_LEVEL_DUSTBIN", PERMISSION_LEVEL_DUSTBIN);
		EDITABLE.put("PERMISSION_LEVEL_CLEAN", PERMISSION_LEVEL_CLEAN);
		EDITABLE.put("PERMISSION_LEVEL_CLEAR_DUSTBIN", PERMISSION_LEVEL_CLEAR_DUSTBIN);
		EDITABLE.put("CHUNK_OVERLOAD_CHECK_INTERVAL", CHUNK_OVERLOAD_CHECK_INTERVAL);
		EDITABLE.put("CHUNK_OVERLOAD_ENTITY_THRESHOLD", CHUNK_OVERLOAD_ENTITY_THRESHOLD);
		EDITABLE.put("PERMISSION_LEVEL_TP", PERMISSION_LEVEL_TP);
	}

	/**
	 * 获取所有可通过命令修改的配置键 → ConfigValue 映射喵~
	 *
	 * @return 不可变视图喵~
	 */
	public static Map<String, ForgeConfigSpec.ConfigValue<?>> getEditableConfig() {
		return EDITABLE;
	}

	/**
	 * 写入值并刷新缓存，随后调用 {@link ForgeConfigSpec#save()} 持久化到磁盘喵~
	 * <p>
	 * 若修改的是间隔型配置（如 {@code ITEM_SWEEP_INTERVAL} / {@code CHUNK_OVERLOAD_CHECK_INTERVAL}），
	 * 会再调用 {@link #intervalClampHook}（如已注入）以让运行中的计时器按"取 min"策略尽快响应当前值。
	 * </p>
	 *
	 * @param key   配置键（必须在 {@link #getEditableConfig()} 中）
	 * @param value 新值
	 * @return 操作是否成功喵~
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static boolean setAndSave(String key, Object value) {
		ForgeConfigSpec.ConfigValue<?> cv = EDITABLE.get(key);
		if (cv == null) {
			return false;
		}
		try {
			((ForgeConfigSpec.ConfigValue) cv).set(value);
		} catch (ClassCastException ex) {
			return false;
		}
		SPEC.save();
		if (intervalClampHook != null) {
			intervalClampHook.run();
		}
		return true;
	}

	/**
	 * 间隔型配置热改后的计时器 clamp 钩子喵~
	 * <p>由 SweeperMaid 构造时注入，使 {@link #setAndSave} 能立即缩短正在运行的倒计时。</p>
	 */
	public static Runnable intervalClampHook;
}
