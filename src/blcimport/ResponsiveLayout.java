package blcimport;

import java.lang.reflect.Method;
import java.util.*;

/** Geometry only. A completed import retains source rectangles and a native
 * position/scale fingerprint, not mod settings or control bindings. */
final class ResponsiveLayout {
    private static final String[] FINGERPRINT={"RelativeX","RelativeY","Section","GrowthAnchor","AnchorTargetId","AnchorPoint","SelfAnchorPoint","AnchorOffsetX","AnchorOffsetY","SnapEdgeX","SnapEdgeY","GroupPath","CustomScale","UseGuiScale","FixedGuiScale","StaticWidth","StaticW","StaticH","TextScale","PadTop","PadBottom","PadLeft","PadRight","Hidden"};
    private static final String[] GEOMETRY={"hudClass","__blcBox","__hotbar","__physicalScale","__sourceLogicalScale","__baseGuiScale","__bonusScale","__vanillaScale","useGuiScale","fixedGuiScale","customScale","staticWidth","staticW","staticH","textScale","layoutRefW","layoutRefH","ignoreModPosition","ignoreModScale","groupPath","section","growthAnchor","anchorPoint","selfAnchorPoint","anchorTargetId","anchorOffsetX","anchorOffsetY","relativeX","relativeY","posSchema","padTop","padBottom","padLeft","padRight"};
    static boolean sameViewport(Map<String,Object> state,double w,double h,double scale){return Math.abs(Converter.num(state.get("w"),0)-w)<.1&&Math.abs(Converter.num(state.get("h"),0)-h)<.1&&Math.abs(Converter.num(state.get("scale"),0)-scale)<.001;}
    static double scaleAtViewport(double scale,double refH,double targetH){return Math.abs(refH-targetH)<.1?scale:Converter.clamp(scale*targetH/Math.max(1,refH),.1,8);}
    static Map<String,Object> fingerprint(Object hud){
        Map<String,Object> f=new LinkedHashMap<>();
        for(String k:FINGERPRINT)try{Object v=hud.getClass().getMethod("get"+k).invoke(hud);f.put(k,String.valueOf(v));}catch(Exception ignored){}
        return f;
    }
    static boolean unchanged(Map<String,Object> old,Map<String,Object> now){return old.size()>=4&&old.equals(now);}
    static boolean eligible(Map<String,Object> v){return Converter.bool(v.get("__hotbar"),false)||HudPositionGuard.usable(Converter.sub(v,"__blcBox"))&&!Converter.bool(v.get("hidden"),false);}
    static Map<String,Object> snapshot(Map<String,Object> expected,Map<String,Object> matched,double w,double h,double scale){
        Map<String,Object> result=new LinkedHashMap<>();
        for(Map.Entry<String,Object> e:expected.entrySet()){
            Map<String,Object> v=Converter.obj(e.getValue());Object hud=matched.get(e.getKey());if(hud==null||!eligible(v))continue;
            Map<String,Object> f=fingerprint(hud);if(f.size()<4)continue;
            Map<String,Object> geo=new LinkedHashMap<>();for(String k:GEOMETRY)if(v.containsKey(k))geo.put(k,v.get(k));
            if(!Converter.bool(v.get("__hotbar"),false)){
                try{geo.put("customScale",((Number)hud.getClass().getMethod("getCustomScale").invoke(hud)).doubleValue());}catch(Exception ignored){}
                geo.put("layoutRefW",w);geo.put("layoutRefH",h);
            }
            String nativeId=e.getKey();try{nativeId=String.valueOf(hud.getClass().getMethod("getConfigId").invoke(hud));}catch(Exception ignored){}
            result.put(e.getKey(),Converter.map("geometry",geo,"native",f,"nativeId",nativeId));
        }
        return Converter.map("w",w,"h",h,"scale",scale,"huds",result);
    }
    // Never reapply a manually moved or resized HUD, or only part of an edited hotbar group.
    static Map<String,Object> select(Map<String,Object> state,Map<String,Object> nativeFingerprints){
        Map<String,Object> result=new LinkedHashMap<>();boolean hotbarEdited=false;
        for(Map.Entry<String,Object> e:Converter.sub(state,"huds").entrySet()){
            Map<String,Object> item=Converter.obj(e.getValue()),geometry=Converter.sub(item,"geometry");
            if(!unchanged(Converter.sub(item,"native"),Converter.sub(nativeFingerprints,e.getKey()))){if(Converter.bool(geometry.get("__hotbar"),false))hotbarEdited=true;continue;}
            result.put(e.getKey(),geometry);
        }
        if(hotbarEdited)result.entrySet().removeIf(e->Converter.bool(Converter.obj(e.getValue()).get("__hotbar"),false));
        return result;
    }
}
