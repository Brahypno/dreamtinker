package org.brahypno.dreamtinker.library.LootModifier;

import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.AlternativesEntry;
import net.minecraft.world.level.storage.loot.entries.CompositeEntryBase;
import net.minecraft.world.level.storage.loot.entries.DynamicLoot;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.EntryGroup;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootTableReference;
import net.minecraft.world.level.storage.loot.entries.SequentialEntry;
import net.minecraft.world.level.storage.loot.entries.TagEntry;
import net.minecraft.world.level.storage.loot.predicates.AllOfCondition;
import net.minecraft.world.level.storage.loot.predicates.AnyOfCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;

/** Proves that a loot table cannot produce a stack without rolling any part of the table. */
public final class BlockLootEmptiness {
    private BlockLootEmptiness() {}

    public static boolean isGuaranteedEmpty(LootTable table, LootContext context) {
        if (table.getClass() != LootTable.class) {
            return false;
        }
        for (LootPool pool : table.pools) {
            if (pool.getClass() != LootPool.class) {
                return false;
            }
            if (matchConditions(pool.conditions, context, true) == Match.NO) {
                continue;
            }
            for (LootPoolEntryContainer entry : pool.entries) {
                if (inspectEntry(entry, context) == EntryResult.MAY_DROP) {
                    return false;
                }
            }
        }
        return true;
    }

    private static EntryResult inspectEntry(LootPoolEntryContainer entry, LootContext context) {
        Class<?> type = entry.getClass();
        // CompositeEntryBase checks its conditions in a final method. Other custom entries may bypass them.
        if (!(entry instanceof CompositeEntryBase) && type != EmptyLootItem.class && type != LootItem.class
            && type != TagEntry.class && type != DynamicLoot.class && type != LootTableReference.class) {
            return EntryResult.MAY_DROP;
        }

        Match conditions = matchConditions(entry.conditions, context, true);
        if (conditions == Match.NO) {
            return EntryResult.NO_MATCH;
        }

        EntryResult result;
        if (type == EmptyLootItem.class) {
            result = EntryResult.EMPTY_MATCH;
        } else if (type == AlternativesEntry.class) {
            result = inspectChildren(((AlternativesEntry) entry).children, context, EntryResult.EMPTY_MATCH, EntryResult.NO_MATCH);
        } else if (type == SequentialEntry.class) {
            result = inspectChildren(((SequentialEntry) entry).children, context, EntryResult.NO_MATCH, EntryResult.EMPTY_MATCH);
        } else if (type == EntryGroup.class) {
            result = inspectGroup(((EntryGroup) entry).children, context);
        } else {
            return EntryResult.MAY_DROP;
        }

        return conditions == Match.UNKNOWN && result == EntryResult.EMPTY_MATCH ? EntryResult.EMPTY_MAY_MATCH : result;
    }

    private static EntryResult inspectChildren(LootPoolEntryContainer[] children, LootContext context,
                                               EntryResult stop, EntryResult otherwise) {
        EntryResult result = otherwise;
        for (LootPoolEntryContainer child : children) {
            EntryResult childResult = inspectEntry(child, context);
            if (childResult == stop || childResult == EntryResult.MAY_DROP) {
                return childResult;
            }
            if (childResult == EntryResult.EMPTY_MAY_MATCH) {
                result = childResult;
            }
        }
        return result;
    }

    private static EntryResult inspectGroup(LootPoolEntryContainer[] children, LootContext context) {
        if (children.length == 1) {
            return inspectEntry(children[0], context);
        }
        for (LootPoolEntryContainer child : children) {
            if (inspectEntry(child, context) == EntryResult.MAY_DROP) {
                return EntryResult.MAY_DROP;
            }
        }
        return EntryResult.EMPTY_MATCH;
    }

    private static Match matchConditions(LootItemCondition[] conditions, LootContext context, boolean all) {
        Match decisive = all ? Match.NO : Match.YES;
        Match result = all ? Match.YES : Match.NO;
        for (LootItemCondition condition : conditions) {
            Match match = matchCondition(condition, context);
            if (match == decisive) {
                return match;
            }
            if (match == Match.UNKNOWN) {
                result = match;
            }
        }
        return result;
    }

    private static Match matchCondition(LootItemCondition condition, LootContext context) {
        Class<?> type = condition.getClass();
        if ((type == MatchTool.class && ((MatchTool) condition).predicate.getClass() == ItemPredicate.class)
            || type == LootItemBlockStatePropertyCondition.class) {
            return condition.test(context) ? Match.YES : Match.NO;
        }
        if (type == InvertedLootItemCondition.class) {
            return switch (matchCondition(((InvertedLootItemCondition) condition).term, context)) {
                case YES -> Match.NO;
                case NO -> Match.YES;
                case UNKNOWN -> Match.UNKNOWN;
            };
        }
        if (type == AllOfCondition.class) {
            return matchConditions(((AllOfCondition) condition).terms, context, true);
        }
        if (type == AnyOfCondition.class) {
            return matchConditions(((AnyOfCondition) condition).terms, context, false);
        }
        return Match.UNKNOWN;
    }

    private enum Match { YES, NO, UNKNOWN }

    private enum EntryResult { MAY_DROP, EMPTY_MATCH, EMPTY_MAY_MATCH, NO_MATCH }
}
