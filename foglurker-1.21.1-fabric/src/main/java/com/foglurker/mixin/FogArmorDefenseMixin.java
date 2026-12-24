package com.foglurker.mixin;

import com.foglurker.armor.FogArmor;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Every handler is optional (require = 0, and the whole mixin is in the optional config): if another mod changes these
// methods, that part of Armour of the Fog stops working and a warning is logged, instead of the game not starting.
@Mixin(LivingEntity.class)
public abstract class FogArmorDefenseMixin {
   @Inject(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"), cancellable = true, require = 0)
   private void foglurker$absorbDamage(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
      float vanilla = cir.getReturnValueF();
      float adjusted = FogArmor.absorption((LivingEntity) (Object) this, source, damage, vanilla);
      if (adjusted != vanilla) {
         cir.setReturnValue(adjusted);
      }
   }

   /** The damage being reduced by enchantments right now (set at the start of getDamageAfterMagicAbsorb). */
   @Unique
   private DamageSource foglurker$magicSource;

   @Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), require = 0)
   private void foglurker$rememberSource(DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
      this.foglurker$magicSource = source;
   }

   /**
    * Protection enchantments on Armour of the Fog count for less (its own absorption already covers most of it).
    * Only the protection argument is changed (@ModifyArg): other mods can change the same call too, which a
    * @Redirect would not allow.
    */
   @ModifyArg(
      method = "getDamageAfterMagicAbsorb",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterMagicAbsorb(FF)F"),
      index = 1,
      require = 0
   )
   private float foglurker$adjustProtection(float protection) {
      DamageSource source = this.foglurker$magicSource;
      if (source != null && !source.is(DamageTypeTags.BYPASSES_ARMOR)) {
         int pieces = FogArmor.protectedPieces((LivingEntity) (Object) this);
         protection = Math.max(0.0F, protection - 4 * pieces);
      }
      return protection;
   }

   @Inject(method = "tick", at = @At("HEAD"), require = 0)
   private void foglurker$tickFogArmor(CallbackInfo ci) {
      FogArmor.tick((LivingEntity) (Object) this);
   }
}
