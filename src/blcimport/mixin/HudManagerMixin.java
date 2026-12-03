package blcimport.mixin;

import blcimport.LiveHudImport;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="org.polyfrost.oneconfig.api.hud.v1.HudManager",remap=false)
public abstract class HudManagerMixin {
    @Inject(method="loadFromActiveProfile(Ljava/util/Collection;)V",at=@At("RETURN"),require=0,remap=false)
    private void blc$reapplyImportedHudValues(Collection<?> trees,CallbackInfo ci){LiveHudImport.afterReload();}
    @Inject(method="render(Lorg/polyfrost/compose/render/RenderContext;FFLorg/polyfrost/compose/render/RenderContext;)V",at=@At("RETURN"),require=0,remap=false)
    private void blc$placeAfterFrame(CallbackInfo ci){LiveHudImport.afterFrame();}
}
