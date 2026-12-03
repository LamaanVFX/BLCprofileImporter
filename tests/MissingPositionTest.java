package blcimport;
import java.nio.file.*;
import java.util.*;

public final class MissingPositionTest {
    static int checks;
    static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    static Map<String,Object> source(String id,Object x,Object y,double w,double h,String q){
        return Converter.map("identifier",id,"type","box","xPosition",x,"yPosition",y,"width",w,"height",h,"screenWidth",1920,"screenHeight",1080,"quadrant",q);
    }
    static Map<String,Object> local(String cl){
        return Converter.map("hudClass",cl,"hidden",false,"section",Converter.typed("Section","CenterRight"),"relativeX",22.5,"relativeY",-17.0,
            "growthAnchor",Converter.typed("HudAnchor","Right"),"selfAnchorPoint",Converter.typed("HudAnchor","Right"),"anchorTargetId","huds/local-anchor.json",
            "groupPath","local-group","anchorOffsetX",7.0,"anchorOffsetY",9.0,"layoutRefW",854.0,"layoutRefH",480.0,"customScale",1.4,"useGuiScale",false,
            "fixedGuiScale",2.0,"ignoreModPosition",false,"ignoreModScale",true,"posSchema",1,"movedByPlayer",false,"textColor",123);
    }
    static void sameGeometry(Map<String,Object> a,Map<String,Object> b){
        for(String k:HudPositionGuard.GEOMETRY)check(Objects.equals(a.get(k),b.get(k)),"recipient geometry changed: "+k+" from "+a.get(k)+" to "+b.get(k));
    }
    static void absent(Path root,Map<String,Object> src)throws Exception{
        Files.createDirectories(root.resolve("huds"));
        Path scoreboard=root.resolve("huds/vanillahud-scoreboard.json"),fps=root.resolve("huds/fps-local.json");
        Map<String,Object> localScore=local(Converter.VH+"ScoreboardHud"),localFps=local(Converter.EH+"FpsHud");
        Converter.write(scoreboard,localScore);Converter.write(fps,localFps);
        localScore=Converter.read(scoreboard);localFps=Converter.read(fps);
        List<Object> boxes=new ArrayList<>();if(src!=null){boxes.add(src);Map<String,Object> copy=new LinkedHashMap<>(src);copy.put("identifier","fps");boxes.add(copy);}
        Converter c=new Converter(new Converter.Profile(Converter.map("lastDisplayWidth",1920,"lastDisplayHeight",1080,"boxes",boxes,"scoreboard",Converter.map("enabled",true,"showNumbers",false),"showFPS",Converter.map("enabled",true),"showPing",Converter.map("enabled",true)),"anonymous"),root);
        c.targetW=960;c.targetH=540;c.repairLayout=true;c.convert();
        Map<String,Object> a=Converter.read(scoreboard),b=Converter.read(fps);sameGeometry(localScore,a);sameGeometry(localFps,b);
        check(Converter.num(a.get("scoreboardPoints"),-1)==0,"scoreboard settings still imported");
        for(String id:new String[]{"vanillahud-scoreboard.json","fps-local.json","blc-showping.json"}){
            Map<String,Object> live=Converter.sub(c.liveHuds,id);check(!live.isEmpty(),"missing live entry "+id);
            check(!live.containsKey("__blcBox"),"bad position staged");
            for(String k:HudPositionGuard.GEOMETRY)check(!live.containsKey(k),"geometry replay leaked "+k);
            check(!ResponsiveLayout.eligible(live),"style-only HUD must not be moved on resize");
        }
        Map<String,Object> ping=Converter.read(root.resolve("huds/blc-showping.json"));
        check(!"TopLeft".equals(Converter.value(ping.get("section")))&&Converter.num(ping.get("relativeY"),0)>0,"new missing HUD at origin");
        check(c.report.stream().anyMatch(s->s.contains("POSITION SKIPPED scoreboard")),"missing diagnostic");
    }
    public static class Native extends UniversalLayoutTest.FakeHud {
        public float getX(){return px;} public float getY(){return py;}
        public boolean fail;
        @Override public void setAbsolutePosition(float x,float y){if(fail&&x>0){fail=false;px=0;py=0;return;}super.setAbsolutePosition(x,y);}
    }
    static void nativeChecks()throws Exception{
        Map<String,Object> valid=source("scoreboard",.99,.5,170,180,"MIDDLE_RIGHT");
        Map<String,Object> invalid=source("scoreboard",0,0,0,0,"TOP_LEFT");
        for(int[] vp:new int[][]{{960,540},{854,480},{1280,720}}){
            Native hud=new Native();hud.px=75;hud.py=48;
            LiveHudImport.placeNative(Native.class,hud,invalid,vp[0],vp[1],new double[]{0,0});
            check(!hud.clear&&hud.px==75&&hud.py==48,"invalid source touched native anchor");
            LiveHudImport.placeNative(Native.class,hud,valid,vp[0],vp[1],new double[]{0,0});
            check(!hud.clear&&hud.px==75&&hud.py==48,"manufactured origin touched native anchor");
            Map<String,Object> expected=Converter.map("bad",Converter.map("__blcBox",invalid),"good",Converter.map("__blcBox",valid));
            Map<String,double[]> plan=CounterLayout.plan(expected,Collections.emptyMap(),vp[0],vp[1],0,0);
            check(!plan.containsKey("bad")&&plan.containsKey("good"),"invalid box entered layout solver");
            check(!CounterLayout.plan(expected,Collections.singletonMap("good",new double[]{vp[0]*2,vp[1]*2}),vp[0],vp[1],0,0).containsKey("good"),"oversize native HUD entered layout solver");
            LiveHudImport.placeNative(Native.class,hud,valid,vp[0],vp[1],plan.get("good"));
            check(hud.clear&&hud.px>0&&hud.py>0,"valid source no longer moves");
            float oldX=hud.px,oldY=hud.py;hud.fail=true;boolean failed=false;
            try{LiveHudImport.placeNative(Native.class,hud,valid,vp[0],vp[1],plan.get("good"));}catch(IllegalStateException ex){failed=true;}
            check(failed&&hud.px==oldX&&hud.py==oldY,"native origin rollback failed");
            Map<String,Object> corner=source("fps",0,0,50,20,"TOP_LEFT");
            check(HudPositionGuard.usable(corner),"explicit top-left rejected");
            LiveHudImport.placeNative(Native.class,hud,corner,vp[0],vp[1],new double[]{0,0});
            check(hud.px==0&&hud.py==0,"explicit top-left placement was lost");
        }
    }
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("missing-pos");
        try{
            List<Map<String,Object>> inputs=Arrays.asList(null,source("scoreboard",0,0,0,0,"TOP_LEFT"),source("scoreboard",null,.5,170,180,"MIDDLE_RIGHT"),source("scoreboard",0,0,170,180,"MIDDLE_RIGHT"),source("scoreboard",2,2,170,180,"BOTTOM_RIGHT"),source("scoreboard",.99,.5,3000,180,"MIDDLE_RIGHT"),Converter.map("identifier","scoreboard","xPosition",0,"yPosition",0,"quadrant","TOP_LEFT"));
            int i=0;for(Map<String,Object> src:inputs)absent(Files.createDirectory(root.resolve("case-"+i++)),src);
            nativeChecks();
            System.out.println("Missing position protection: "+checks+" assertions; recipient scoreboard/counter anchors and scale, invalid positions, fresh HUD fallback, native origin guard, responsive reflow and legitimate top-left preserved.");
        }finally{UniversalLayoutTest.del(root);}
    }
}
