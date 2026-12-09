package com.foglurker.mixinsupport;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Checks, as the game loads, that the optional mixins (require = 0) really went in. One that another mod's changes kept
 * out only switches a small feature off, so the game loads anyway: this logs which feature and why, instead of
 * failing silently. (Not in the mixin package: classes there cannot be loaded as ordinary classes.)
 */
public final class FogLurkerMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("foglurker");

    /** Optional handlers (by mixin), with the feature that is lost without them. */
    private static final Map<String, Map<String, String>> OPTIONAL = Map.of(
            "com.foglurker.mixin.VillageWellPlacementMixin", Map.of(
                    "foglurker$checkVillageWells", "village fog wells are not kept off water or levelled with the village"),
            "com.foglurker.mixin.FogArmorTextureMixin", Map.of(
                    "foglurker$animatedArmor", "Armour of the Fog shows its still texture instead of the drifting fog"),
            "com.foglurker.mixin.FogArmorEnchantMixin", Map.of(
                    "foglurker$lockFogArmor", "Armour of the Fog can be enchanted at an enchanting table"),
            "com.foglurker.mixin.FogArmorDefenseMixin", Map.of(
                    "foglurker$absorbDamage", "Armour of the Fog protects like ordinary armour of its tier",
                    "foglurker$rememberSource", "Protection enchantments on Armour of the Fog count in full",
                    "foglurker$adjustProtection", "Protection enchantments on Armour of the Fog count in full",
                    "foglurker$tickFogArmor", "Armour of the Fog no longer gives off mist or cures Mauled"),
            "com.foglurker.mixin.FogArmorAnvilMixin", Map.of(
                    "foglurker$finishFourthIngot", "the fourth Ingot of the Fog does not always mend Armour of the Fog fully",
                    "foglurker$lockEnchantments", "enchanted books can enchant Armour of the Fog on an anvil"));

    /** Optional handlers that did not go in (for the game tests and the log). */
    public static final Set<String> MISSING = ConcurrentHashMap.newKeySet();
    /** Optional handlers that did. */
    public static final Set<String> APPLIED = ConcurrentHashMap.newKeySet();

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        Map<String, String> handlers = OPTIONAL.get(mixinClassName);
        if (handlers == null) {
            return;
        }
        handlers.forEach((handler, lost) -> {
            if (called(targetClass, handler)) {
                APPLIED.add(handler);
            } else {
                MISSING.add(handler);
                LOG.warn("Fog Lurker: another mod changed {} so that its optional mixin {} could not go in. The game runs "
                        + "normally; only this is lost: {}.", targetClassName, handler, lost);
            }
        });
    }

    /** Is the handler called anywhere in the class (Mixin merges it under a name that ends with its own)? */
    private static boolean called(ClassNode target, String handler) {
        for (MethodNode m : target.methods) {
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(target.name)
                        && (call.name.equals(handler) || call.name.endsWith("$" + handler))) {
                    return true;
                }
            }
        }
        return false;
    }
}
