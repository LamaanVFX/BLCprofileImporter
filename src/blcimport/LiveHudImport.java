package blcimport;

import java.lang.reflect.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Reapply the imported native HUD values exactly once, after OneConfig has
 * reconstructed its HUD instances. Never continually overwrite user edits. */
public final class LiveHudImport {
    private static final String CM="org.polyfrost.oneconfig.api.config.v1.ConfigManager";
    private static final String HM="org.polyfrost.oneconfig.api.hud.v1.HudManager";
    private static final Path DIR=Paths.get("blc-import","pending-huds"), RESPONSIVE=Paths.get("blc-import","responsive-layouts");
    private static final Set<String> KEYS=new LinkedHashSet<>(Arrays.asList(
      "hidden","showBackground","bgColor","bgChroma","bgChromaSpeed","bgRadius","borderEnabled","borderColor","borderChroma","borderChromaSpeed","borderSize",
      "textColor","textChroma","textChromaSpeed","showShadow","fullShadow","shadowColor","shadowChroma","shadowOffsetX","shadowOffsetY","font","textScale","textWeight","textBold","textItalic","textUnderline","caseType","textAlign","alignment","brackets","prefix","suffix","spacingMigrated",
      "mergeBackground","mergeAcrossColours","mergeDiagonally","keepBgWhenHidden","groupBackground","groupPath","padTop","padBottom","padLeft","padRight","staticWidth","staticW","staticH","useGuiScale","fixedGuiScale","customScale","showInF3","showInScreens","showInChat","showInTab","locked",
      "formatString","accuracy","trailingZeros","colorByValue","hideAboveNumber","showRange","hideAfter","mode","divider","noHitMessage","showX","showY","showZ","showDirection","showAxis","showYaw","showPitch","perAxisColors","displayMode","dimensionMode","alignDirection","sprintToggle","sprintHeld","flying","romanNumerals","hideVanillaEffects","reversed","scoreboardPoints","hideRepeatingScores","backgroundColor","titleColor","renderHealth","renderText",
      "side","reverseDirection","fillSide","rows","arrows","cpsMode","keyGap","spaceH","spaceLineW","spaceLineH","jumpPulse","perTick","bgFadeInMs","bgFadeOutMs","textFadeInMs","textFadeOutMs","keyRadius","unpressedBg","unpressedText","pressedBg","pressedText","showHead","showHeader","showFooter","showPing","numberPing","selfAtTop","bodyBgColor","headerBgColor","footerBgColor","tabWidgetColor","dynamicPingColor","ignoreModPosition","ignoreModScale","anchorTargetId","anchorPoint","selfAnchorPoint","growthAnchor","anchorOffsetX","anchorOffsetY","snapEdgeX","snapEdgeY","movedByPlayer","section","layoutRefW","layoutRefH","relativeX","relativeY","posSchema"));
    private static Path pending(String name){return DIR.resolve(Base64.getUrlEncoder().withoutPadding().encodeToString(name.getBytes(StandardCharsets.UTF_8))+".json");}
    private static Path responsive(String name){return RESPONSIVE.resolve(pending(name).getFileName());}
    static void stage(String name,Map<String,Object> huds,Map<String,Object> configs)throws Exception{if(huds.isEmpty()&&configs.isEmpty())return;Files.createDirectories(DIR);Files.deleteIfExists(responsive(name));Converter.write(pending(name),Converter.map("huds",LocalControls.withoutControls(huds),"configs",LocalControls.withoutControls(configs)));}
    static void discard(String name){try{Files.deleteIfExists(pending(name));Files.deleteIfExists(responsive(name));}catch(Exception ignored){}}
    static double viewportScale(Class<?> hm,double w)throws Exception{
        Object viewport=hm.getField("viewport").get(null);
        if(viewport!=null){double scale=((Number)viewport.getClass().getMethod("getScale").invoke(viewport)).doubleValue();if(Double.isFinite(scale)&&scale>0)return scale;}
        double pixels=hm.getField("targetPixelWidth").getInt(null);return pixels>=w&&pixels/w<=8?pixels/w:NativeImport.currentGuiScale();
    }
    static void dimensions(Converter c){try{Class<?> hm=Class.forName(HM);if(hm.getField("isConfigUiOpen").getBoolean(null)&&!(Boolean)hm.getMethod("isEditorOpen").invoke(hm.getField("INSTANCE").get(null)))return;double w=hm.getField("guiScreenWidth").getFloat(null),h=hm.getField("guiScreenHeight").getFloat(null);if(w>=100&&h>=100){c.targetW=w;c.targetH=h;c.hostGuiScale=viewportScale(hm,w);}}catch(Exception|LinkageError ignored){}}
    private static String id(String s){if(s==null)return "";s=s.replace('\\','/');s=s.substring(s.lastIndexOf('/')+1);return s.endsWith(".json")?s.substring(0,s.length()-5):s;}
    private static Object convert(Object raw,Class<?> type)throws Exception{
        if(raw==null)return null;
        if(type.isEnum())return Enum.valueOf(type.asSubclass(Enum.class),Converter.str(raw,""));
        if(raw instanceof Number){Number n=(Number)raw;if(type.getName().equals("org.polyfrost.compose.render.PolyColor"))return type.getConstructor(int.class,boolean.class,float.class).newInstance(n.intValue(),false,1.0f);if(type==Float.class||type==float.class)return n.floatValue();if(type==Double.class||type==double.class)return n.doubleValue();if(type==Integer.class||type==int.class)return n.intValue();if(type==Long.class||type==long.class)return n.longValue();if(type==Short.class||type==short.class)return n.shortValue();if(type==Byte.class||type==byte.class)return n.byteValue();}
        if(type==String[].class&&raw instanceof List){List<?> a=(List<?>)raw;String[] out=new String[a.size()];for(int i=0;i<out.length;i++)out[i]=String.valueOf(a.get(i));return out;}
        if(type==float[].class&&raw instanceof List){List<?> a=(List<?>)raw;float[] out=new float[a.size()];for(int i=0;i<out.length;i++)out[i]=((Number)a.get(i)).floatValue();return out;}
        if(raw instanceof Map){Map<String,Object> map=Converter.obj(raw);if(type.getName().equals("org.polyfrost.compose.render.PolyColor")&&type.getName().equals(map.get("class"))){List<?> rgba=Converter.arr(map.get("value"));if(rgba.size()==4){int argb=((Number)rgba.get(3)).intValue()<<24|((Number)rgba.get(0)).intValue()<<16|((Number)rgba.get(1)).intValue()<<8|((Number)rgba.get(2)).intValue();return type.getConstructor(int.class,boolean.class,float.class).newInstance(argb,false,1.0f);}}throw new IllegalArgumentException("Unsupported structured value "+type.getName());}
        if(type.isInstance(raw)||type==boolean.class&&raw instanceof Boolean)return raw;
        throw new IllegalArgumentException("Incompatible value for "+type.getName());
    }
    private static String current=""; private static Map<String,Object> manifest,responsiveState; private static int phase,stableFrames; private static double stableW,stableH,stableScale; private static final List<String> log=new ArrayList<>();
    private static final Set<String> POSITION=HudPositionGuard.LOCATION;
    public static synchronized void afterReload(){current="";manifest=null;responsiveState=null;phase=0;stableFrames=0;}
    private static void applyTree(Object tree,Map<String,Object> values,boolean hud,boolean geometry,String label)throws Exception{
        Class<?> tc=Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree"),pc=Class.forName("org.polyfrost.oneconfig.api.config.v1.Property");
        Method prop=tc.getMethod("getProp",String.class),child=tc.getMethod("getChild",String.class),set=pc.getMethod("setAs",Object.class),get=pc.getMethod("get");Field type=pc.getField("type");
        for(Map.Entry<String,Object> e:values.entrySet()){String k=e.getKey();if(k.startsWith("__")||LocalControls.protectedKey(k,e.getValue())||hud&&!KEYS.contains(k)||geometry&&POSITION.contains(k))continue;
            Object p=prop.invoke(tree,k);if(p==null){if(!hud&&e.getValue() instanceof Map&&!Converter.obj(e.getValue()).containsKey("class")){Object sub=child.invoke(tree,k);if(sub!=null)applyTree(sub,Converter.obj(e.getValue()),false,false,label+"/"+k);}continue;}
            try{Object v=convert(e.getValue(),(Class<?>)type.get(p));if(!Objects.deepEquals(get.invoke(p),v))set.invoke(p,v);if(!Objects.deepEquals(get.invoke(p),v))log.add("Native property did not retain value: "+label+"/"+k);}
            catch(Exception ex){log.add("Native property "+label+"/"+k+": "+(ex.getCause()==null?ex:ex.getCause()));}
        }
    }
    // Potion colors are not top-level HUD style fields. Reapply the native child trees,
    // then select the matching override scopes; doing this last avoids stale callbacks.
    private static void applyPotionTree(Object tree,Map<String,Object> vals,Object hud,String label)throws Exception{
        Class<?> tc=Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree");Method child=tc.getMethod("getChild",String.class);
        for(Map.Entry<String,Object> e:vals.entrySet())if(Converter.potionScopeKey(e.getKey(),vals)){
            Object scope=child.invoke(tree,e.getKey());if(scope==null){if(e.getKey().equals("global"))log.add("Missing potion global settings tree: "+label);continue;}
            Map<String,Object> raw=Converter.obj(e.getValue()),safe=new LinkedHashMap<>();
            for(String k:new String[]{"iconEnabled","durationEnabled","nameEnabled","iconBlink","durationBlink","nameBlink","blinkThreshold","nameColor","durationColor","showEffects","customName","overriddenOptions"})if(raw.containsKey(k))safe.put(k,raw.get(k));
            applyTree(scope,safe,false,false,label+"/"+e.getKey());
        }
        // Use catalog titles at runtime, which may be localized in Minecraft.
        List<String> titles=new ArrayList<>();
        try{Class<?> catalog=Class.forName(Converter.EH+"potion.EffectCatalog");Object instance=catalog.getField("INSTANCE").get(null);for(Object entry:(List<?>)catalog.getMethod("getENTRIES").invoke(instance)){
            String path=(String)entry.getClass().getMethod("getPath").invoke(entry);if(!Converter.arr(Converter.sub(vals,path).get("overriddenOptions")).isEmpty())titles.add((String)entry.getClass().getMethod("getTitle").invoke(entry));}
        }catch(Exception|LinkageError ex){titles.clear();for(Object v:Converter.arr(vals.get("overrides")))titles.add(String.valueOf(v));log.add("Potion catalog fallback: "+ex);}
        applyTree(tree,Converter.map("overrides",titles,"overrideOptionsVersion",2),false,false,label);
        Object global=child.invoke(tree,"global");if(global!=null){Class<?> pc=Class.forName("org.polyfrost.oneconfig.api.config.v1.Property");Method prop=tc.getMethod("getProp",String.class),get=pc.getMethod("get");for(String k:new String[]{"nameColor","durationColor"}){Object property=prop.invoke(global,k);if(property!=null){Object color=get.invoke(property);if(color!=null)log.add("Potion live "+k+"="+String.format(java.util.Locale.ROOT,"#%08X",color.getClass().getMethod("getArgb").invoke(color)));}}}
    }
    private static void setNative(Object hud, String key, Object raw)throws Exception{
        String setter="set"+Character.toUpperCase(key.charAt(0))+key.substring(1);
        for(Method m:hud.getClass().getMethods())if(m.getName().equals(setter)&&m.getParameterCount()==1){m.invoke(hud,convert(raw,m.getParameterTypes()[0]));return;}
        throw new NoSuchMethodException(setter);
    }
    private static void nativeKeys(Object hud,Map<String,Object> vals,String... keys){
        for(String key:keys)if(vals.containsKey(key))try{setNative(hud,key,vals.get(key));}catch(Exception e){log.add("Native setter "+key+": "+(e.getCause()==null?e:e.getCause()));}
    }
    // Only public API methods are used here. In particular setSnapEdgeX/Y are private
    // in the installed OneConfig; attempting getMethods() on them aborts placement.
    // Fail closed: invalid source/target geometry never touches the native HUD.
    // Snapshot actual native properties before mutating anchors. If a version-specific
    // setter fails, restore the former position and anchor configuration.
    static final class NativePositionSnapshot {
        final Object hud;
        final Map<String,Object> saved=new LinkedHashMap<>();
        final Map<String,Method> setters=new LinkedHashMap<>();
        final Method absolute;
        Float x,y;
        NativePositionSnapshot(Class<?> hc,Object hud)throws Exception{
            this.hud=hud;
            absolute=hc.getMethod("setAbsolutePosition",float.class,float.class);
            try{x=((Number)hc.getMethod("getX").invoke(hud)).floatValue();y=((Number)hc.getMethod("getY").invoke(hud)).floatValue();}catch(Exception ignored){}
            for(String key:HudPositionGuard.LOCATION){
                String suffix=Character.toUpperCase(key.charAt(0))+key.substring(1);
                try{
                    Object value;
                    try{value=hud.getClass().getMethod("get"+suffix).invoke(hud);}catch(NoSuchMethodException noGetter){value=hud.getClass().getMethod("is"+suffix).invoke(hud);}
                    for(Method m:hud.getClass().getMethods())if(m.getName().equals("set"+suffix)&&m.getParameterCount()==1){saved.put(key,value);setters.put(key,m);break;}
                }catch(Exception ignored){}
            }
        }
        void restore(){
            if(x!=null&&y!=null&&Float.isFinite(x)&&Float.isFinite(y))try{absolute.invoke(hud,x,y);}catch(Exception ignored){}
            for(Map.Entry<String,Object> e:saved.entrySet())try{setters.get(e.getKey()).invoke(hud,e.getValue());}catch(Exception ignored){}
        }
    }
    static void placeNative(Class<?> hc,Object hud,Map<String,Object> box,float w,float h,double[] xy)throws Exception{
        if(!HudPositionGuard.safeTarget(box,w,h,xy))return;
        NativePositionSnapshot old=new NativePositionSnapshot(hc,hud);
        // Resolve mandatory public methods before the first mutation.
        Method clear=hc.getMethod("clearAnchor"),merge=hc.getMethod("clearMergeLink$hud"),schema=hc.getMethod("setPosSchema",int.class);
        try{
            clear.invoke(hud);merge.invoke(hud);
            setNative(hud,"anchorTargetId","");setNative(hud,"groupPath","");
            for(Method m:hc.getMethods())if(m.getName().equals("setSnapEdgesKeepingPosition")&&m.getParameterCount()==2){
                Class<?>[] types=m.getParameterTypes();m.invoke(hud,Enum.valueOf(types[0].asSubclass(Enum.class),"None"),Enum.valueOf(types[1].asSubclass(Enum.class),"None"));break;
            }
            String growth=CounterLayout.growth(box,w,h);
            if(potionBox(box)){growth=potionAnchor(box,w,h);setNative(hud,"selfAnchorPoint",Converter.typed("HudAnchor",growth));}
            setNative(hud,"growthAnchor",Converter.typed("HudAnchor",growth));
            setNative(hud,"layoutRefW",w);setNative(hud,"layoutRefH",h);
            schema.invoke(hud,1);
            if(!potionBox(box))try{setNative(hud,"selfAnchorPoint",Converter.typed("HudAnchor","Auto"));}catch(NoSuchMethodException ignored){}
            try{setNative(hud,"ignoreModPosition",true);}catch(NoSuchMethodException ignored){}
            try{setNative(hud,"movedByPlayer",true);}catch(NoSuchMethodException ignored){}
            old.absolute.invoke(hud,(float)xy[0],(float)xy[1]);
            // Detect an unexpected native origin immediately; leave the last
            // usable layout in place instead of saving a failed move.
            try{
                double actualX=((Number)hc.getMethod("getX").invoke(hud)).doubleValue(),actualY=((Number)hc.getMethod("getY").invoke(hud)).doubleValue();
                if(!Double.isFinite(actualX)||!Double.isFinite(actualY)||(actualX<.5&&actualY<.5&&(xy[0]>=.5||xy[1]>=.5)&&old.x!=null&&old.y!=null&&(old.x>=.5||old.y>=.5)))throw new IllegalStateException("Native position reset to origin");
            }catch(NoSuchMethodException ignored){}
        }catch(Exception ex){old.restore();throw ex;}
    }
    static boolean potionBox(Map<String,Object> b){return "potion status".equalsIgnoreCase(Converter.str(b.get("identifier"),""));}
    static String potionAnchor(Map<String,Object> b,double w,double h){double[] r=Converter.sourceRect(b,w,h);int ax=CounterLayout.pinned(b,r,w,h,true),ay=CounterLayout.pinned(b,r,w,h,false)==2?2:0;String[][] a={{"TopLeft","Top","TopRight"},{"Left","Center","Right"},{"BottomLeft","Bottom","BottomRight"}};return a[ay][ax];}
    static double[] potionPlacement(Map<String,Object> b,double w,double h,double bw,double bh){double[] xy=CounterLayout.place(b,w,h,bw,bh),r=Converter.sourceRect(b,w,h);xy[1]=Converter.clamp(CounterLayout.pinned(b,r,w,h,false)==2?r[1]+r[3]-bh:r[1],0,Math.max(0,h-bh));return xy;}
    // True only if every saved instance of a mapped class is hidden. Never hide an enabled duplicate's primary HUD.
    static Map<String,Map<String,Object>> disabledClasses(Map<String,Object> expected){Map<String,Map<String,Object>> off=new LinkedHashMap<>();Set<String> on=new HashSet<>();for(Object raw:expected.values()){Map<String,Object> v=Converter.obj(raw);String c=Converter.str(v.get("hudClass"),"");if(c.isEmpty())continue;if(Converter.bool(v.get("hidden"),false))off.put(c,v);else on.add(c);}for(String c:on)off.remove(c);return off;}
    private static void visibility(Object hud,Map<String,Object> vals,String label){
        nativeKeys(hud,vals,"hidden","hideVanillaEffects","renderHealth","renderText");
        try{boolean actual=(Boolean)hud.getClass().getMethod("getHidden").invoke(hud);if(actual!=Converter.bool(vals.get("hidden"),false))log.add("Visibility mismatch "+label+": "+actual);}
        catch(Exception e){log.add("Visibility readback failed: "+label+" / "+e);}
    }
    static double editorScale(double physical,double viewport){return Converter.clamp(physical/Math.max(.1,viewport),.1,8);}
    private static void applyHotbar(Object hud,Map<String,Object> vals,float w,float h,double viewport)throws Exception{
        double original=Converter.num(vals.get("__sourceLogicalScale"),1);
        double scale=Converter.bool(vals.get("__vanillaScale"),false)?1:editorScale(Converter.num(vals.get("__physicalScale"),2),viewport);
        Map<String,Object> nativeVals=new LinkedHashMap<>(vals);nativeVals.put("useGuiScale",true);nativeVals.put("customScale",scale);
        for(String key:new String[]{"relativeX","relativeY","anchorOffsetX","anchorOffsetY"})nativeVals.put(key,Converter.num(vals.get(key),0)*scale/Math.max(.01,original));
        nativeKeys(hud,nativeVals,"useGuiScale","fixedGuiScale","textScale","ignoreModScale","ignoreModPosition","groupPath","section","growthAnchor","anchorPoint","selfAnchorPoint","anchorTargetId","anchorOffsetX","anchorOffsetY","relativeX","relativeY","posSchema","staticWidth","padTop","padBottom","padLeft","padRight");
        setNative(hud,"layoutRefW",w);setNative(hud,"layoutRefH",h);
        hud.getClass().getMethod("cancelForceDefault").invoke(hud);
        hud.getClass().getMethod("setMovedByUser$VanillaHUD_vanillahud",boolean.class).invoke(hud,true);
    }
    private static void scaleHotbarGroup(List<Object> members,Map<String,Object> vals,Class<?> hc,double viewport)throws Exception{
        if(members.isEmpty())return;
        float target=(float)(Converter.bool(vals.get("__vanillaScale"),false)?1:editorScale(Converter.num(vals.get("__physicalScale"),2),viewport));
        // Same API called by OneConfig's group size editor. It invalidates the cached minimum
        // dimensions and adjusts rendered bounds; individually set any non-scalable member.
        try{Class.forName("org.polyfrost.oneconfig.api.hud.v1.HudGroups").getMethod("matchScale",Collection.class,float.class).invoke(null,members,target);}
        catch(Exception ex){log.add("Native group matchScale fallback: "+ex);}
        for(Object hud:members){setNative(hud,"useGuiScale",true);setNative(hud,"customScale",target);hc.getMethod("updateAndRecalculate").invoke(hud);}
        log.add("Native Hotbar editor scale="+target+" viewport scale="+viewport+" physical="+(target*viewport)+" members="+members.size());
    }
    private static void applyConfigs(String name,Map<String,Object> configs)throws Exception{
        Class<?> cm=Class.forName(CM);Object manager=cm.getMethod("active").invoke(null);Path dir=(Path)cm.getMethod("profileDir",String.class).invoke(null,name);
        for(Map.Entry<String,Object> e:configs.entrySet()){
            String file=e.getKey();if(file.contains("/")||file.contains("\\")||(!file.endsWith(".json")&&!file.equals("betterhurtcam.toml")))continue;Map<String,Object> vals=LocalControls.withoutControls(Converter.obj(e.getValue()));
            try{
                if(file.equals("custom-block-highlight.json")){
                    Class<?> loader=Class.forName("tektonikal.customblockhighlight.config.ConfigManager"),config=Class.forName("tektonikal.customblockhighlight.config.BlockHighlightConfig");
                    Map<String,Object> local=Converter.read(dir.resolve(file));Converter.merge(local,vals);
                    Object loaded=loader.getMethod("loadFromJsonString",String.class).invoke(null,Json.write(local));
                    if(loaded==null)throw new IllegalStateException("BlockHighlight returned no config");
                    config.getMethod("setActive",config).invoke(null,loaded);loader.getMethod("save",config).invoke(null,loaded);
                    Object primary=config.getField("primary").get(loaded);Object color=primary.getClass().getField("color").get(primary);
                    log.add("BlockHighlight active renderer: width="+primary.getClass().getField("lineWidth").get(primary)+" RGB1="+color.getClass().getField("col1").get(color)+" RGB2="+color.getClass().getField("col2").get(color)+" alpha="+color.getClass().getField("alpha").get(color));continue;
                }
                if(file.equals("overflowparticles.json")){
                    Class<?> oc=Class.forName("org.polyfrost.overflowparticles.client.config.OverflowParticlesConfig");Object instance=oc.getField("INSTANCE").get(null);
                    Object tree=cm.getMethod("get",String.class).invoke(manager,file);if(tree!=null)applyTree(tree,vals,false,false,file);
                    // Config class has native public setters for these global options. Tree updates
                    // handle per-particle children (registered on the real ParticleConfig objects).
                    for(String k:new String[]{"modEnabled","alwaysSharp","alwaysCritical"})if(vals.containsKey(k))setNative(instance,k,vals.get(k));
                    if(tree!=null)cm.getMethod("save",Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree")).invoke(manager,tree);
                    log.add("OverflowParticles live: enabled="+oc.getMethod("getModEnabled").invoke(instance)+" alwaysSharp="+oc.getMethod("getAlwaysSharp").invoke(instance));continue;
                }
                if(file.equals("colorsaturation.json")){
                    Class<?> sat=Class.forName("org.polyfrost.colorsaturation.client.ColorSaturationConfig");
                    Object tree=cm.getMethod("get",String.class).invoke(manager,file);if(tree!=null)applyTree(tree,vals,false,false,file);
                    for(String k:new String[]{"isEnabled","strength","brightness","contrast","hue"})if(vals.containsKey(k)){Field f=sat.getField(k);f.set(null,convert(vals.get(k),f.getType()));}
                    if(tree!=null)cm.getMethod("save",Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree")).invoke(manager,tree);
                    Class.forName("org.polyfrost.colorsaturation.client.SaturationHandler").getMethod("updateShaderUniforms").invoke(null);
                    log.add("ColorSaturation live: enabled="+sat.getField("isEnabled").getBoolean(null)+" strength="+sat.getField("strength").getFloat(null));continue;
                }
                if(file.equals("betterhurtcam.toml")){
                    Class<?> hurt=Class.forName("net.uku3lig.betterhurtcam.BetterHurtCam");
                    Object tree=cm.getMethod("get",String.class).invoke(manager,file);if(tree!=null)applyTree(tree,vals,false,false,file);
                    hurt.getMethod("setMultiplier",double.class).invoke(null,Converter.num(vals.get("multiplier"),1));
                    hurt.getMethod("setEnabled",boolean.class).invoke(null,Converter.bool(vals.get("enabled"),true));
                    log.add("BetterHurtCam live: enabled="+hurt.getMethod("isEnabled").invoke(null)+" multiplier="+hurt.getMethod("getMultiplier").invoke(null));continue;
                }
                if(file.equals("shaketweaks.json")){
                    Class<?> shake=Class.forName("dev.microcontrollers.shaketweaks.config.ShakeTweaksConfig");
                    Object tree=cm.getMethod("get",String.class).invoke(manager,file);if(tree!=null)applyTree(tree,vals,false,false,file);
                    for(String k:new String[]{"disableScreenBobbing","disableHandBobbing","disableHorizontalBobbing","disableScreenDamage","disableHandDamage"})if(vals.containsKey(k)){Field f=shake.getField(k);f.set(null,convert(vals.get(k),f.getType()));}
                    if(tree!=null)cm.getMethod("save",Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree")).invoke(manager,tree);
                    log.add("ShakeTweaks live Disable Screen Bobbing="+shake.getField("disableScreenBobbing").getBoolean(null));continue;
                }
                if(file.equals("betterscreens.json")){
                    Class<?> bs=Class.forName("dev.microcontrollers.betterscreens.config.BetterScreensConfig");
                    Object tree=cm.getMethod("get",String.class).invoke(manager,file);
                    if(tree!=null)applyTree(tree,vals,false,false,file);
                    for(String k:new String[]{"enabled","containerScale","useModernScaling"})if(vals.containsKey(k)){Field f=bs.getField(k);f.set(null,convert(vals.get(k),f.getType()));}
                    if(tree!=null)cm.getMethod("save",Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree")).invoke(manager,tree);
                    log.add("BetterScreens live Container Scale="+bs.getField("containerScale").getInt(null));continue;
                }
                Object tree=cm.getMethod("get",String.class).invoke(manager,file);if(tree==null){log.add("Native config tree not available: "+file+"; stored profile retained");continue;}
                applyTree(tree,vals,false,false,file);cm.getMethod("save",Class.forName("org.polyfrost.oneconfig.api.config.v1.Tree")).invoke(manager,tree);log.add("Native config reapplied: "+file);
            }catch(Exception|LinkageError ex){log.add("Config reload failed: "+file+" / "+ex);}
        }
    }
    /** Render tail, not config-load callback: both viewport and HUD measurements now exist. */
    public static synchronized void afterFrame(){
        try{
            Class<?> hm=Class.forName(HM),hc=Class.forName("org.polyfrost.oneconfig.api.hud.v1.Hud");String name=(String)Class.forName(CM).getMethod("activeProfile").invoke(null);
            if(!name.equals(current)){current=name;manifest=null;responsiveState=null;phase=0;stableFrames=0;log.clear();Path f=pending(name);if(Files.isRegularFile(f)){manifest=Converter.read(f);if(!manifest.containsKey("huds"))manifest=Converter.map("huds",manifest,"configs",Converter.EMPTY);}else if(Files.isRegularFile(responsive(name)))responsiveState=Converter.read(responsive(name));}
            if(manifest==null&&responsiveState==null)return;
            // Do not use a scaled-down editor preview viewport for an in-game import.
            Object manager=hm.getField("INSTANCE").get(null);
            boolean editor=(Boolean)hm.getMethod("isEditorOpen").invoke(manager);
            // The full-screen HUD editor is a valid native viewport and must not be skipped.
            // The small profile/config preview is not a valid import target.
            if(hm.getField("isConfigUiOpen").getBoolean(null)&&!editor)return;
            float w=hm.getField("guiScreenWidth").getFloat(null),h=hm.getField("guiScreenHeight").getFloat(null);if(w<100||h<100)return;
            double viewport=viewportScale(hm,w);
            if(Math.abs(stableW-w)>.1||Math.abs(stableH-h)>.1||Math.abs(stableScale-viewport)>.001){stableW=w;stableH=h;stableScale=viewport;stableFrames=0;if(manifest!=null&&phase>0)phase=0;return;}
            if(stableFrames<3){stableFrames++;return;}
            List<?> active=(List<?>)hm.getMethod("instances").invoke(null);if(active.isEmpty())return;
            Method getId=hc.getMethod("getConfigId"),getTree=hc.getMethod("getTree");
            if(manifest==null){
                // A full game viewport is required for a resize. Do not react to temporary editor/preview sizes.
                if(editor||ResponsiveLayout.sameViewport(responsiveState,w,h,viewport))return;
                Map<String,Object> fingerprints=new LinkedHashMap<>();
                for(String key:Converter.sub(responsiveState,"huds").keySet())for(Object hud:active)if(id((String)getId.invoke(hud)).equals(id(Converter.str(Converter.sub(Converter.sub(responsiveState,"huds"),key).get("nativeId"),key)))){fingerprints.put(key,ResponsiveLayout.fingerprint(hud));break;}
                Map<String,Object> selected=ResponsiveLayout.select(responsiveState,fingerprints);
                if(selected.isEmpty()){responsiveState=null;Files.deleteIfExists(responsive(name));return;}
                manifest=Converter.map("huds",selected,"configs",Converter.EMPTY,"__geometryOnly",true);phase=0;log.clear();log.add("Resolution-only reflow: "+responsiveState.get("w")+"x"+responsiveState.get("h")+" -> "+w+"x"+h+"; "+selected.size()+" unedited HUDs");
            }
            boolean geometryOnly=Converter.bool(manifest.get("__geometryOnly"),false);
            if(geometryOnly&&editor)return;
            Map<String,Object> expected=Converter.sub(manifest,"huds");Set<Object> used=Collections.newSetFromMap(new IdentityHashMap<>());List<Object> hotbarMembers=new ArrayList<>();Map<String,Object> hotbarValues=null;
            // First frame applies style; wait for two native layout passes before measuring and placing.
            if(phase==1||phase==2||phase==4||phase==5){phase++;return;}
            if(phase==0){log.add("Starting native layout, editor="+editor+" viewport="+w+"x"+h+" scale="+viewport);if(!geometryOnly)applyConfigs(name,Converter.sub(manifest,"configs"));try{Class<?> f=Class.forName("org.polyfrost.vanillahud.util.ForceDefaultPosition");f.getMethod("invalidate").invoke(f.getField("INSTANCE").get(null));}catch(Exception ignored){}}int applied=0;boolean retry=false;
            // Measure every matched HUD before arranging any of them: ordering and changing
            // a neighbour's position cannot bias the import. The plan is recomputed after render.
            Map<String,Object> matched=new LinkedHashMap<>();Set<Object> taken=Collections.newSetFromMap(new IdentityHashMap<>());
            for(Map.Entry<String,Object> e:expected.entrySet())for(Object hud:active)if(!taken.contains(hud)&&id((String)getId.invoke(hud)).equals(id(e.getKey()))){matched.put(e.getKey(),hud);taken.add(hud);break;}
            for(Map.Entry<String,Object> e:expected.entrySet())if(!matched.containsKey(e.getKey())){List<Object> choices=new ArrayList<>();for(Object hud:active)if(!taken.contains(hud)&&hud.getClass().getName().equals(Converter.obj(e.getValue()).get("hudClass")))choices.add(hud);if(choices.size()==1){matched.put(e.getKey(),choices.get(0));taken.add(choices.get(0));}}
            // A stale live ID may not occur in the cloned files at all. Hide all instances of fully disabled mapped classes.
            Map<String,Map<String,Object>> off=geometryOnly?Collections.emptyMap():disabledClasses(expected);
            for(Object hud:active){Map<String,Object> v=off.get(hud.getClass().getName());if(v==null)continue;try{visibility(hud,v,(String)getId.invoke(hud));hc.getMethod("save").invoke(hud);}catch(Exception ex){log.add("Disabled HUD replay failed: "+ex);}}
            Map<String,double[]> measures=new LinkedHashMap<>();double hotbarX=0,hotbarW=0;
            if(phase>=6)for(Map.Entry<String,Object> e:matched.entrySet())try{Object hud=e.getValue();double bw=((Number)hc.getMethod("getScaledWidth").invoke(hud)).doubleValue(),bh=((Number)hc.getMethod("getScaledHeight").invoke(hud)).doubleValue();measures.put(e.getKey(),new double[]{bw,bh});if(id(e.getKey()).equals("vanillahud-hotbar")){hotbarW=bw;hotbarX=((Number)hc.getMethod("getX").invoke(hud)).doubleValue();}}catch(Exception ignored){}
            Map<String,double[]> positions=phase>=6?CounterLayout.plan(expected,measures,w,h,hotbarX,hotbarW):Collections.emptyMap();
            for(Map.Entry<String,Object> e:expected.entrySet()){
                Map<String,Object> vals=Converter.obj(e.getValue()),box=Converter.sub(vals,"__blcBox");
                boolean validBox=HudPositionGuard.usable(box),hotbarEntry=Converter.bool(vals.get("__hotbar"),false);
                if(!validBox&&!hotbarEntry){if(!box.isEmpty()&&phase==0)log.add("POSITION SKIPPED "+e.getKey()+": "+HudPositionGuard.reason(box));vals=HudPositionGuard.styleOnly(vals);box=Converter.EMPTY;}
                Object found=matched.get(e.getKey());
                if(found==null){if(phase>0&&!Converter.bool(vals.get("hidden"),false)){log.add("Live HUD not found: "+e.getKey());if(phase<20)retry=true;}continue;}
                used.add(found);Object tree=getTree.invoke(found);
                try{
                    boolean hotbar=Converter.bool(vals.get("__hotbar"),false);if(hotbar){hotbarMembers.add(found);hotbarValues=vals;}
                    if(vals.containsKey("hidden"))visibility(found,vals,e.getKey());
                    if(Converter.bool(vals.get("hidden"),false)&&!hotbar){hc.getMethod("save").invoke(found);applied++;continue;}
                    if(tree==null)continue;
                    if(phase==0){
                        Map<String,Object> treeVals=new LinkedHashMap<>(vals);
                        if(hotbar){treeVals.remove("customScale");treeVals.remove("useGuiScale");}
                        else if(!box.isEmpty()&&vals.containsKey("customScale")){
                            double original=Converter.num(vals.get("customScale"),1),refH=Converter.num(vals.get("layoutRefH"),h);
                            treeVals.put("customScale",ResponsiveLayout.scaleAtViewport(original,refH,h));
                        }
                        if(!geometryOnly)applyTree(tree,treeVals,true,!box.isEmpty(),e.getKey());
                        if(!geometryOnly&&found.getClass().getName().equals(Converter.EH+"potion.PotionEffectsHud"))applyPotionTree(tree,vals,found,e.getKey());
                        if(!hotbar)nativeKeys(found,treeVals,"useGuiScale","fixedGuiScale","customScale","staticWidth","staticW","staticH");if(!geometryOnly&&!hotbar)nativeKeys(found,vals,"textScale");if(!geometryOnly&&found.getClass().getName().equals(Converter.EH+"ReachHud"))nativeKeys(found,vals,"noHitMessage","accuracy","trailingZeros","hideAfter");if(!geometryOnly&&found.getClass().getName().equals(Converter.EH+"PositionHud"))nativeKeys(found,vals,"showX","showY","showZ","showAxis","showDirection","alignDirection","displayMode","accuracy");if(!geometryOnly&&vals.containsKey("unpressedText")){
                            nativeKeys(found,vals,"rows","cpsMode","keyGap","spaceH","spaceLineW","spaceLineH","keyRadius","bgFadeInMs","bgFadeOutMs","textFadeInMs","textFadeOutMs","unpressedText","pressedText","unpressedBg","pressedBg");
                            // Evergreen's update() synchronizes its key foreground from this shared designer color.
                            Object color=found.getClass().getMethod("getUnpressedText").invoke(found);
                            hc.getMethod("setTextPolyColor",color.getClass()).invoke(found,color);
                        }
                        if(hotbar)applyHotbar(found,vals,w,h,viewport);
                        // Ordinary HUD position/anchor changes are deferred until valid measured placement.
                        // No saved anchor is cleared during the style-only pass.
                        hc.getMethod("updateAndRecalculate").invoke(found);
                    }else if(phase==3){
                        if(Converter.bool(box.get("__fitWidth"),false)){
                            double actual=((Number)hc.getMethod("getScaledWidth").invoke(found)).doubleValue();double target=Converter.num(box.get("width"),0)*w/Math.max(1,Converter.num(box.get("screenWidth"),1920));
                            if(actual>1&&target>1){double old=((Number)hc.getMethod("getCustomScale").invoke(found)).doubleValue();double adjusted=Converter.clamp(old*target/actual,.1,8);setNative(found,"customScale",adjusted);hc.getMethod("updateAndRecalculate").invoke(found);log.add("Keystroke calibrated width: "+actual+" -> "+target+" scale="+adjusted);}
                        }else if(!box.isEmpty()&&Converter.bool(vals.get("staticWidth"),false)){
                            // Native editor width is a logical width, not the raw serialized staticW.
                            double target=Converter.num(box.get("width"),0)*w/Math.max(1,Converter.num(box.get("screenWidth"),1920));
                            if(target>1){hc.getMethod("applyEditorWidth",float.class).invoke(found,(float)target);
                                double targetH=Converter.num(box.get("height"),0)*h/Math.max(1,Converter.num(box.get("screenHeight"),1080));
                                double eff=((Number)hc.getMethod("getEffectiveScale").invoke(found)).doubleValue();
                                if(targetH>1&&eff>.001)setNative(found,"staticH",targetH/eff);
                                hc.getMethod("updateAndRecalculate").invoke(found);
                            }
                        }
                        continue;
                    }else if(phase>=7&&hotbar){
                        double expectedScale=Converter.bool(vals.get("__vanillaScale"),false)?1:editorScale(Converter.num(vals.get("__physicalScale"),2),viewport);
                        double actual=((Number)hc.getMethod("getEffectiveScale").invoke(found)).doubleValue();if(Math.abs(actual-expectedScale)>.01)log.add("HOTBAR SCALE MISMATCH "+e.getKey()+" expected="+expectedScale+" actual="+actual);
                    }else if(hotbar){
                        applyHotbar(found,vals,w,h,viewport);hc.getMethod("updateAndRecalculate").invoke(found);
                    }else if(!box.isEmpty()){
                        double bw=((Number)hc.getMethod("getScaledWidth").invoke(found)).doubleValue(),bh=((Number)hc.getMethod("getScaledHeight").invoke(found)).doubleValue();
                        if(bw<=1||bh<=1){if(phase<20){retry=true;continue;} // conditional HUDs (reach/potions etc.) may have no content yet
                            bw=Converter.num(box.get("width"),0)*w/Math.max(1,Converter.num(box.get("screenWidth"),1920));bh=Converter.num(box.get("height"),0)*h/Math.max(1,Converter.num(box.get("screenHeight"),1080));log.add("Used source dimensions for collapsed HUD: "+e.getKey());}
                        if(!HudPositionGuard.fits(bw,bh,w,h)){log.add("POSITION SKIPPED "+e.getKey()+": invalid native size "+bw+"x"+bh+" at "+w+"x"+h);if(phase<20)retry=true;continue;}
                        double[] xy=positions.get(e.getKey());if(potionBox(box))xy=potionPlacement(box,w,h,bw,bh);else if(xy==null)xy=CounterLayout.place(box,w,h,bw,bh);
                        if(!HudPositionGuard.safeTarget(box,w,h,xy)){log.add("POSITION SKIPPED "+e.getKey()+": unsafe computed target "+Arrays.toString(xy));continue;}
                        double beforeX=((Number)hc.getMethod("getX").invoke(found)).doubleValue(),beforeY=((Number)hc.getMethod("getY").invoke(found)).doubleValue();
                        if(phase>=7&&Math.abs(beforeX-xy[0])<=.75&&Math.abs(beforeY-xy[1])<=.75){hc.getMethod("save").invoke(found);log.add("Verified placement "+e.getKey()+" = ("+beforeX+","+beforeY+") target=("+xy[0]+","+xy[1]+") size="+bw+"x"+bh+" viewport="+w+"x"+h+" scale="+viewport);applied++;continue;}
                        if(phase>=7&&phase<20)retry=true;
                        if(phase>=20)log.add("UNVERIFIED PLACEMENT "+e.getKey()+": target=("+xy[0]+","+xy[1]+") readback=("+beforeX+","+beforeY+")");
                        // OneConfig has transient merge links in addition to the saved anchorTargetId.
                        // Clear both so a prior group cannot drag the imported HUD back to its old neighbor.
                        placeNative(hc,found,box,w,h,xy);
                        log.add("Native placement "+e.getKey()+" target=("+xy[0]+","+xy[1]+") actual=("+hc.getMethod("getX").invoke(found)+","+hc.getMethod("getY").invoke(found)+") viewport="+w+"x"+h+" size="+bw+"x"+bh);
                    }
                    if(phase>0){hc.getMethod("save").invoke(found);applied++;}
                }catch(Exception ex){log.add("Live HUD failed: "+e.getKey()+" / "+(ex.getCause()==null?ex:ex.getCause()));if(phase>=6&&phase<20&&!box.isEmpty())retry=true;}
            }
            hm.getMethod("invalidate").invoke(null);
            if((phase==0||phase==6)&&!hotbarMembers.isEmpty()){
                scaleHotbarGroup(hotbarMembers,hotbarValues,hc,viewport);
                for(Object hud:hotbarMembers)hc.getMethod("save").invoke(hud);
            }
            if(phase==0||phase==3||retry){phase++;return;}
            if(phase==6||phase==7){phase++;return;}
            for(Object hud:hotbarMembers){double eff=((Number)hc.getMethod("getEffectiveScale").invoke(hud)).doubleValue();double rendered=((Number)hc.getMethod("getRenderedW").invoke(hud)).doubleValue();log.add("Hotbar readback "+getId.invoke(hud)+" physical="+(eff*viewport)+" logical="+eff+" renderedW="+rendered+" pixels="+(rendered*viewport));
                if(id((String)getId.invoke(hud)).equals("vanillahud-hotbar")){double target=182*eff*viewport;log.add("Hotbar sprite target="+target+" px, last measured width="+(rendered*viewport)+" px");}}
            log.add("Native reload verification: "+applied+"/"+expected.size()+" HUDs applied for "+name);Files.createDirectories(DIR.getParent());Files.write(DIR.getParent().resolve("last-live-hud-import.txt"),log,StandardCharsets.UTF_8);Files.deleteIfExists(pending(name));
            responsiveState=ResponsiveLayout.snapshot(expected,matched,w,h,viewport);
            Files.createDirectories(RESPONSIVE);Converter.write(responsive(name),responsiveState);manifest=null;
        }catch(Exception|LinkageError e){System.err.println("[BLC Importer] Native reload failed: "+e);log.add("Native reload failed: "+e);try{Files.createDirectories(DIR.getParent());Files.write(DIR.getParent().resolve("last-live-hud-import.txt"),log,StandardCharsets.UTF_8);}catch(Exception ignored){}manifest=null;}
    }
}
