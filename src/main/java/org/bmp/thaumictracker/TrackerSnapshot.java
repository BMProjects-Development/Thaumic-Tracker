package org.bmp.thaumictracker;

import com.leclowndu93150.thaumaturge.api.aspect.AspectComponents;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearch;
import com.leclowndu93150.thaumaturge.api.capability.PlayerResearchAccess;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.ResearchRequirement;
import com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess;
import com.leclowndu93150.thaumaturge.client.screen.TTTooltips;
import com.leclowndu93150.thaumaturge.content.research.ResearchManager;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNoteData;
import com.leclowndu93150.thaumaturge.content.research.note.ResearchNotes;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A fresh view of the authoritative client mirror; never changes knowledge or sends packets. */
public record TrackerSnapshot(Component title, Component status, List<Row> rows, boolean ready) {
    public record Row(Component text, ItemStack icon, boolean met, String count) {
        public Row(Component text, ItemStack icon, boolean met) { this(text, icon, met, ""); }
    }

    public static TrackerSnapshot read(Player player, ResourceLocation id) {
        var holder = player.registryAccess().lookup(IResearchEntry.REGISTRY_KEY)
                .flatMap(registry -> registry.get(ResourceKey.create(IResearchEntry.REGISTRY_KEY, id)));
        if (holder.isEmpty()) return new TrackerSnapshot(Component.literal(id.toString()),
                tr("missing"), List.of(), false);
        var entry = holder.get().value();
        var knowledge = PlayerResearchAccess.of(player);
        Component title = Component.translatable(entry.nameKey());
        if (knowledge.hasCompleted(id)) return new TrackerSnapshot(title, tr("complete"), List.of(), false);
        if (!knowledge.knows(id)) return new TrackerSnapshot(title, tr("locked"), List.of(), false);
        int index = Math.clamp(knowledge.stageOf(id), 0, entry.stages().size() - 1);
        var stage = entry.stages().get(index);
        List<Row> rows = new ArrayList<>();
        for (ResourceLocation required : stage.requiredResearch()) {
            Component name = player.level().isClientSide() && required.getPath().startsWith("scanned/aspect/")
                    ? TTTooltips.prereqEntryName(required)
                    : ResearchNotes.entryName(player.registryAccess(), required);
            rows.add(new Row(tr("research", name), ItemStack.EMPTY, prerequisiteMet(player, knowledge, required)));
        }
        for (ResearchRequirement required : stage.obtain()) {
            int have = ResearchManager.countMatching(player, required);
            ItemStack icon = representative(required);
            rows.add(new Row(tr("obtain", itemName(icon)), icon, have >= required.amount(),
                    Math.min(have, required.amount()) + " / " + required.amount()));
        }
        for (ResearchRequirement required : stage.craft()) {
            ItemStack icon = representative(required);
            rows.add(new Row(tr("craft", itemName(icon)), icon,
                    ResearchManager.isCraftSatisfied(player, knowledge, required)));
        }
        int ordinal = ResearchNotes.theoryRowsBefore(entry, index);
        for (var required : stage.requiredKnowledge()) {
            if (required.type() == KnowledgeType.THEORY) {
                ResourceLocation learnKey = ResearchNoteData.learnKey(id, ordinal++);
                rows.add(new Row(tr("theory", ordinal), ItemStack.EMPTY, knowledge.knows(learnKey)));
            }
        }
        // Observations spend aspect-pool points; theory requires learned notes, not knowledge levels.
        for (var cost : ResearchNotes.stageObservationCost(entry, stage).entries()) {
            boolean discovered = AspectPoolAccess.isDiscovered(player, cost.aspect());
            int have = AspectPoolAccess.amount(player, cost.aspect());
            Component name = discovered ? AspectComponents.name(cost.aspect())
                    : Component.translatable("tooltip.thaumaturge.aspect.unknown");
            rows.add(new Row(tr("aspect", name), ItemStack.EMPTY, discovered && have >= cost.amount(),
                    Math.min(have, cost.amount()) + " / " + cost.amount()));
        }
        boolean ready = ResearchManager.stageRequirementsMet(player, knowledge, entry, id, index);
        return new TrackerSnapshot(title, tr("stage", index + 1, entry.stages().size()), List.copyOf(rows), ready);
    }

    // Thaumaturge 1.1.0 only checks completion. Later versions also accept discovered
    // compound aspects without a scan flag. Resolve the optional native check once.
    private static final Method PREREQUISITE = findPrerequisiteCheck();

    private static Method findPrerequisiteCheck() {
        try {
            return ResearchManager.class.getMethod("requirementSatisfied", Player.class, PlayerResearch.class, ResourceLocation.class);
        } catch (NoSuchMethodException absentOnLegacy) {
            return null;
        }
    }

    private static boolean prerequisiteMet(Player player, PlayerResearch knowledge, ResourceLocation required) {
        if (PREREQUISITE == null) return knowledge.hasCompleted(required);
        try {
            return (boolean) PREREQUISITE.invoke(null, player, knowledge, required);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot check research prerequisite " + required, error);
        }
    }

    public static ItemStack representative(ResearchRequirement requirement) {
        return requirement.items().size() == 0 ? ItemStack.EMPTY
                : new ItemStack(requirement.items().get(0), 1, requirement.components());
    }
    private static Component itemName(ItemStack stack) {
        return stack.isEmpty() ? tr("no_items") : stack.getHoverName();
    }
    public static Component tr(String suffix, Object... args) {
        return Component.translatable("gui.thaumictracker." + suffix, args);
    }
}
