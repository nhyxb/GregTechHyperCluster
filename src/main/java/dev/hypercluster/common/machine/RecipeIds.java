package dev.hypercluster.common.machine;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * 0.6.6 · recipe id helpers.
 *
 * <p>
 * GTCEu prefixes every built recipe's id with its recipe type's path
 * ({@code GTRecipeBuilder#build} → {@code id.withPrefix(recipeType.registryName.getPath() + "/")}),
 * so the recipe registered as {@code hypercluster:engrave_mining_lora_card} is looked up as
 * {@code hypercluster:lora_engraving/engrave_mining_lora_card}. Code that decides "is this my
 * recipe?" must therefore compare the <b>name</b> (the last path segment), never the whole path —
 * this was the 0.6.5 quantise stamp's silent no-op and every 0.6.6 batch contract's first bug.
 */
public final class RecipeIds {

    private RecipeIds() {}

    /** The last path segment of {@code id} ({@code "lora_engraving/merge_lora_cards"} → {@code "merge_lora_cards"}). */
    public static String name(@Nullable ResourceLocation id) {
        if (id == null) {
            return "";
        }
        String path = id.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    /** True when {@code id} belongs to {@code namespace} and its name equals {@code name}. */
    public static boolean is(@Nullable ResourceLocation id, String namespace, String name) {
        return id != null && namespace.equals(id.getNamespace()) && name.equals(name(id));
    }
}
