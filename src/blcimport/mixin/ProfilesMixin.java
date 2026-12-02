package blcimport.mixin;

import blcimport.NativeImport;
import java.nio.file.Path;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets="org.polyfrost.oneconfig.internal.ui.screens.ProfilesKt",remap=false)
public abstract class ProfilesMixin {
    @Inject(method="Profiles$lambda$36$0",at=@At("RETURN"),cancellable=true,require=0,remap=false)
    private static void blc$addImport(CallbackInfoReturnable<List<?>> cir){
        cir.setReturnValue(NativeImport.addMenuAction(cir.getReturnValue()));
    }
    @Inject(method="importProfileArchive(Ljava/nio/file/Path;)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private static void blc$importArchive(Path zip,CallbackInfo ci){
        try{if(!NativeImport.importZip(zip,true,false).isEmpty())ci.cancel();}
        catch(Exception e){throw new IllegalArgumentException("Badlion profile import failed: "+e.getMessage(),e);}
    }
}
