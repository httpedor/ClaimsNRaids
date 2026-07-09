package com.httpedro.claimsnraids;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration for ClaimsNRaids.
 *
 * <p>Terminology note: a claim's size is expressed as a <em>radius</em> in chunks. A radius of
 * {@code 0} claims only the chunk the cupboard is in, a radius of {@code 1} claims a 3x3 area
 * (9 chunks), {@code 2} claims 5x5 (25 chunks), and so on. The upkeep cost is computed from the
 * total number of claimed chunks.</p>
 */
@EventBusSubscriber(modid = ClaimsNRaids.MODID, bus = EventBusSubscriber.Bus.MOD)
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // --- Protection toggles -------------------------------------------------
    private static final ModConfigSpec.BooleanValue DISALLOW_BLOCK_BREAK = BUILDER
            .comment("If true, players who are not allowed by a claim cannot break blocks inside it.")
            .define("disallowBlockBreak", true);

    private static final ModConfigSpec.BooleanValue DISALLOW_BLOCK_PLACE = BUILDER
            .comment("If true, players who are not allowed by a claim cannot place blocks inside it.")
            .define("disallowBlockPlace", true);

    private static final ModConfigSpec.BooleanValue DISALLOW_BLOCK_INTERACT = BUILDER
            .comment("If true, players who are not allowed by a claim cannot interact with (right-click) blocks inside it.")
            .define("disallowBlockInteract", false);

    // --- Claim sizing -------------------------------------------------------
    private static final ModConfigSpec.IntValue DEFAULT_CLAIM_RADIUS = BUILDER
            .comment("Claim radius (in chunks) a Chunk Cupboard starts with when placed.")
            .defineInRange("defaultClaimRadius", 1, 0, 32);

    private static final ModConfigSpec.IntValue MAX_CLAIM_RADIUS = BUILDER
            .comment("Maximum claim radius (in chunks) a Chunk Cupboard can be set to.")
            .defineInRange("maxClaimRadius", 8, 0, 32);

    private static final ModConfigSpec.IntValue CLAIM_VERTICAL_RADIUS = BUILDER
            .comment("How far (in blocks) above and below the Chunk Cupboard the claim protects.",
                    "-1 (default) protects the whole chunk column at any height.",
                    "For example, 16 protects from 16 blocks below the cupboard to 16 blocks above it.")
            .defineInRange("claimVerticalRadius", -1, -1, 4096);

    // --- Upkeep cost --------------------------------------------------------
    private static final ModConfigSpec.DoubleValue COST_PER_CHUNK = BUILDER
            .comment("How much upkeep cost each claimed chunk adds.")
            .defineInRange("costPerChunk", 10.0, 0.0, Double.MAX_VALUE);

    private static final ModConfigSpec.DoubleValue COST_MULTIPLIER_PER_CHUNK = BUILDER
            .comment("Multiplier applied per chunk (compounding). 1.0 = linear cost.",
                    "Total upkeep = costPerChunk * (1 + m + m^2 + ... + m^(chunks-1)), where m is this value.")
            .defineInRange("costMultiplierPerChunk", 1.0, 0.0, 1000.0);

    private static final ModConfigSpec.IntValue CHECK_INTERVAL_SECONDS = BUILDER
            .comment("How often (in seconds) a Chunk Cupboard consumes items to keep its claim valid.")
            .defineInRange("checkIntervalSeconds", 300, 1, 60 * 60 * 24);

    private static final ModConfigSpec.ConfigValue<List<? extends String>> ITEM_COSTS = BUILDER
            .comment("Items usable as upkeep and how much cost value each one provides.",
                    "Format: \"modid:item=value\", e.g. \"minecraft:diamond=100\".")
            .defineListAllowEmpty("itemCosts",
                    List.of("minecraft:diamond=100", "minecraft:iron_ingot=10", "minecraft:coal=1"),
                    Config::validateItemCost);

    static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean disallowBlockBreak;
    public static boolean disallowBlockPlace;
    public static boolean disallowBlockInteract;
    public static int defaultClaimRadius;
    public static int maxClaimRadius;
    public static int claimVerticalRadius;
    public static double costPerChunk;
    public static double costMultiplierPerChunk;
    public static int checkIntervalSeconds;
    public static Map<Item, Double> itemCosts = new HashMap<>();

    /** Interval between upkeep checks, expressed in game ticks. */
    public static int checkIntervalTicks() {
        return checkIntervalSeconds * 20;
    }

    /** Total upkeep cost required per cycle for a claim covering {@code chunks} chunks. */
    public static double costForChunks(int chunks) {
        if (chunks <= 0) return 0.0;
        double m = costMultiplierPerChunk;
        if (m == 1.0) {
            return costPerChunk * chunks;
        }
        // geometric series: costPerChunk * (m^chunks - 1) / (m - 1)
        return costPerChunk * (Math.pow(m, chunks) - 1.0) / (m - 1.0);
    }

    /** Cost value provided by a single item of the given type (0 if the item is not configured). */
    public static double costOf(Item item) {
        return itemCosts.getOrDefault(item, 0.0);
    }

    private static boolean validateItemCost(final Object obj) {
        if (!(obj instanceof String s)) return false;
        int eq = s.lastIndexOf('=');
        if (eq <= 0 || eq == s.length() - 1) return false;
        ResourceLocation id = ResourceLocation.tryParse(s.substring(0, eq).trim());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return false;
        try {
            Double.parseDouble(s.substring(eq + 1).trim());
        } catch (NumberFormatException e) {
            return false;
        }
        return true;
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        disallowBlockBreak = DISALLOW_BLOCK_BREAK.get();
        disallowBlockPlace = DISALLOW_BLOCK_PLACE.get();
        disallowBlockInteract = DISALLOW_BLOCK_INTERACT.get();
        defaultClaimRadius = DEFAULT_CLAIM_RADIUS.get();
        maxClaimRadius = MAX_CLAIM_RADIUS.get();
        claimVerticalRadius = CLAIM_VERTICAL_RADIUS.get();
        costPerChunk = COST_PER_CHUNK.get();
        costMultiplierPerChunk = COST_MULTIPLIER_PER_CHUNK.get();
        checkIntervalSeconds = CHECK_INTERVAL_SECONDS.get();

        // keep the default radius within the max
        if (defaultClaimRadius > maxClaimRadius) {
            defaultClaimRadius = maxClaimRadius;
        }

        Map<Item, Double> parsed = new HashMap<>();
        for (String s : ITEM_COSTS.get()) {
            int eq = s.lastIndexOf('=');
            if (eq <= 0 || eq == s.length() - 1) continue;
            ResourceLocation id = ResourceLocation.tryParse(s.substring(0, eq).trim());
            if (id == null) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR) continue;
            try {
                parsed.put(item, Double.parseDouble(s.substring(eq + 1).trim()));
            } catch (NumberFormatException ignored) {
                // skip malformed entries
            }
        }
        itemCosts = parsed;
    }
}
