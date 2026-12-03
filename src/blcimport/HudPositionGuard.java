package blcimport;

import java.util.*;

/** A missing or unusable source rectangle is not a request to move a HUD.
 * Used by the stored converter, native replay and resolution reflow alike. */
final class HudPositionGuard {
    static final Set<String> LOCATION=Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(
        "section","growthAnchor","relativeX","relativeY","x","y","layoutRefW","layoutRefH","posSchema","movedByPlayer",
        "anchorTargetId","anchorPoint","selfAnchorPoint","anchorOffsetX","anchorOffsetY","snapEdgeX","snapEdgeY","groupPath","ignoreModPosition")));
    static final Set<String> GEOMETRY;
    static {
        Set<String> keys=new LinkedHashSet<>(LOCATION);
        Collections.addAll(keys,"ignoreModScale","useGuiScale","fixedGuiScale","customScale","staticWidth","staticW","staticH");
        GEOMETRY=Collections.unmodifiableSet(keys);
    }
    private static boolean finiteNumber(Object o){Object v=Converter.value(o);return v instanceof Number&&Double.isFinite(((Number)v).doubleValue());}
    static boolean hasCoordinates(Map<String,Object> b){return finiteNumber(b.get("xPosition"))&&finiteNumber(b.get("yPosition"));}
    static String reason(Map<String,Object> b){
        if(!hasCoordinates(b))return "missing or non-numeric coordinates";
        double x=Converter.num(b.get("xPosition"),0),y=Converter.num(b.get("yPosition"),0);
        double sw=Converter.num(b.get("screenWidth"),0),sh=Converter.num(b.get("screenHeight"),0);
        double bw=Converter.num(b.get("width"),0),bh=Converter.num(b.get("height"),0);
        if(sw<1||sh<1||bw<=0||bh<=0)return "missing saved rectangle dimensions";
        if(bw>sw||bh>sh)return "saved rectangle exceeds source viewport";
        String q=Converter.str(b.get("quadrant"),"").toUpperCase(Locale.ROOT);
        if(Math.abs(Converter.num(b.get("__rawX"),x))<1e-9&&Math.abs(Converter.num(b.get("__rawY"),y))<1e-9&&!q.equals("TOP_LEFT"))
            return "ambiguous zero-coordinate placeholder";
        if(x<-.001||x>1.001||y<-.001||y>1.001)return "coordinates outside source viewport";
        double l=x*sw-Converter.axis(q,true,x)*.5*bw,t=y*sh-Converter.axis(q,false,y)*.5*bh;
        double visibleW=Math.max(0,Math.min(sw,l+bw)-Math.max(0,l));
        double visibleH=Math.max(0,Math.min(sh,t+bh)-Math.max(0,t));
        // Ordinary edge clipping is allowed; don't turn a completely invalid
        // rectangle into a plausible-looking origin by clamping it.
        if(visibleW<Math.min(1,bw*.05)||visibleH<Math.min(1,bh*.05))return "source rectangle outside viewport";
        return "";
    }
    static boolean usable(Map<String,Object> b){return reason(b).isEmpty();}
    static void restoreGeometry(Map<String,Object> dst,Map<String,Object> original){
        for(String key:GEOMETRY){if(original.containsKey(key))dst.put(key,original.get(key));else dst.remove(key);}
    }
    static Map<String,Object> styleOnly(Map<String,Object> v){
        Map<String,Object> out=new LinkedHashMap<>(v);for(String k:GEOMETRY)out.remove(k);out.remove("__blcBox");return out;
    }
    static boolean fits(double bw,double bh,double w,double h){return Double.isFinite(bw)&&Double.isFinite(bh)&&bw>0&&bh>0&&bw<=w+.01&&bh<=h+.01;}
    static boolean safeTarget(Map<String,Object> b,double w,double h,double[] xy){
        if(!usable(b)||xy==null||xy.length<2||!Double.isFinite(xy[0])||!Double.isFinite(xy[1])||xy[0]<0||xy[1]<0||xy[0]>w||xy[1]>h)return false;
        // Never accept a manufactured top-left origin for a non-origin source.
        // Explicit, dimensioned top-left placements remain legitimate.
        double[] r=Converter.sourceRect(b,w,h);
        return !(xy[0]<.5&&xy[1]<.5&&(r[0]>=.5||r[1]>=.5));
    }
    static void newFallback(Map<String,Object> h,int slot){
        h.put("section",Converter.typed("Section","TopCenter"));
        h.put("growthAnchor",Converter.typed("HudAnchor","Top"));
        h.put("selfAnchorPoint",Converter.typed("HudAnchor","Auto"));
        h.put("relativeX",0.0);h.put("relativeY",36.0+Math.min(12,Math.max(0,slot))*20.0);
        h.put("movedByPlayer",true);h.put("ignoreModPosition",true);
    }
}
