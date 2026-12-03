package blcimport;

import java.lang.reflect.*;
import java.util.*;

/** Import appearance and feature options, never the sender's physical inputs. */
final class LocalControls {
    private static final String PREFIX="org.polyfrost.oneconfig.internal.ui.keybind.";
    private LocalControls(){}
    static boolean protectedKey(String key,Object value){
        String k=key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        if(k.equals("showkey")||k.equals("togglekey")||k.equals("key")||k.equals("controls")||k.equals("sharedcontrols")||k.equals("mousebtns")||k.contains("keybind")||k.contains("keycode")||k.endsWith("hotkey")||k.endsWith("shortcutkey")||k.equals("zoomkeybehaviour")||k.equals("relativesensitivity")||k.equals("mousesensitivity")||k.equals("scrollzoom"))return true;
        String type=Converter.str(Converter.obj(value).get("class"),"").toLowerCase(Locale.ROOT);
        return type.contains("keybind")||type.endsWith("bindnotinscreen");
    }
    static Map<String,Object> withoutControls(Map<String,Object> input){
        Map<String,Object> result=new LinkedHashMap<>();
        for(Map.Entry<String,Object> e:input.entrySet()){
            if(protectedKey(e.getKey(),e.getValue()))continue;
            Object v=e.getValue();if(v instanceof Map&&!Converter.obj(v).containsKey("class"))v=withoutControls(Converter.obj(v));
            result.put(e.getKey(),v);
        }
        return result;
    }
    // Call the same client-thread bridge and mapping provider as OneConfig's own
    // MinecraftKeybindProfiles. The values originate exclusively from the recipient's
    // currently live game controls; neither the ZIP nor a template is consulted.
    static final class Snapshot {
        final Object owner; final Class<?> type; final Map<String,String> controls;
        Snapshot(Object o,Class<?> t,Map<String,String> v){owner=o;type=t;controls=v;}
        void seed(String name)throws Exception{
            Field f=type.getDeclaredField("store");f.setAccessible(true);Object store=f.get(null);
            Method put=store.getClass().getMethod("putValue",String.class,String.class,String.class,Object.class);
            for(Map.Entry<String,String> e:controls.entrySet())put.invoke(store,name,"controls",e.getKey(),e.getValue());
            store.getClass().getMethod("flushOrThrow",String.class).invoke(store,name);
        }
    }
    static Snapshot capture()throws Exception{
        Class<?> type=Class.forName(PREFIX+"MinecraftKeybindProfiles");Object owner=type.getField("INSTANCE").get(null);
        Class<?> provider=Class.forName(PREFIX+"MinecraftKeybindProvider"), fn=Class.forName("kotlin.jvm.functions.Function0");
        Map<String,String> controls=new LinkedHashMap<>();Throwable[] failure={null};
        Object unit=Class.forName("kotlin.Unit").getField("INSTANCE").get(null);
        Object task=Proxy.newProxyInstance(fn.getClassLoader(),new Class<?>[]{fn},(p,m,a)->{
            if(m.getName().equals("invoke")){
                try{Object instance=provider.getField("INSTANCE").get(null);for(Object mapping:(List<?>)provider.getMethod("managedMappings").invoke(instance)){
                    String key=(String)mapping.getClass().getMethod("m_82538581").invoke(mapping);
                    String binding=(String)mapping.getClass().getMethod("saveString").invoke(mapping);
                    if(key!=null&&binding!=null)controls.put(key,binding);
                }}catch(Throwable t){failure[0]=t;}return unit;
            }
            if(m.getName().equals("toString"))return "BLC local controls snapshot";
            if(m.getName().equals("hashCode"))return System.identityHashCode(p);
            if(m.getName().equals("equals"))return p==a[0];return null;
        });
        Method onThread=type.getDeclaredMethod("runOnClientThreadAndWait",fn);onThread.setAccessible(true);onThread.invoke(owner,task);
        if(failure[0]!=null)throw new IllegalStateException("Could not preserve the current Minecraft controls",failure[0]);
        if(controls.isEmpty())throw new IllegalStateException("Minecraft controls are not ready; import from the main game after initialization");
        return new Snapshot(owner,type,controls);
    }
}
