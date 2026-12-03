package blcimport;

import java.nio.file.*;
import java.util.*;

/** Standalone regression test; does not require Minecraft or private profiles. */
public final class HotbarGroupTest {
    private static final String[] NAMES={"hotbar","experience","health","hunger","armor","air","experience-level"};
    private static final String[] PARENTS={"","hotbar","experience","experience","health","hunger","experience"};
    private static final String[] TARGETS={"TopLeft","Top","TopLeft","TopRight","TopLeft","TopRight","Top"};
    private static final String[] SELVES={"Bottom","Bottom","BottomLeft","BottomRight","BottomLeft","BottomRight","Bottom"};
    private static final int[] GAPS={0,-2,-1,-1,-1,-1,3};
    private static String id(String name){return "vanillahud-"+name+".json";}
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void close(Object value,double expected,String msg){check(Math.abs(Converter.num(value,-999)-expected)<1e-6,msg+": "+value);}
    private static void run(double base,double bonus,double host)throws Exception{
        Path root=Files.createTempDirectory("blc-hotbar-test");
        try{
            Path huds=Files.createDirectories(root.resolve("huds"));
            // Simulate mixed scales, stale anchors, missing elements and an unrelated HUD.
            Files.write(huds.resolve(id("hotbar")),Json.write(Converter.map("hudClass",Converter.VH+"HotbarHud","customScale",1.8,"groupPath","old-group","relativeX",42,"relativeY",20,"locked",true)).getBytes("UTF-8"));
            Files.write(huds.resolve(id("health")),Json.write(Converter.map("hudClass",Converter.VH+"HealthHud","customScale",0.75,"anchorTargetId","huds/other.json","hidden",true,"ignoreModPosition",false,"padTop",8)).getBytes("UTF-8"));
            byte[] unrelated="{\"hudClass\":\"example.Unrelated\",\"customScale\":2}".getBytes("UTF-8");
            Files.write(huds.resolve("other.json"),unrelated);
            Files.write(root.resolve("vanillahud-customized"),Arrays.asList("unrelated.json"));
            Map<String,Object> d=Converter.map("guiMod",Converter.map("enabled",true,"hotbarScale",base,"hotbarBonusScaling",bonus-1));
            Converter c=new Converter(new Converter.Profile(d,"test"),root);c.hostGuiScale=host;c.guiScales();
            for(int i=0;i<NAMES.length;i++){
                Map<String,Object> h=Converter.read(huds.resolve(id(NAMES[i])));
                check("vanillahud-hotbar".equals(h.get("groupPath")),NAMES[i]+" group");
                check((PARENTS[i].isEmpty()?"":"huds/"+id(PARENTS[i])).equals(h.get("anchorTargetId")),NAMES[i]+" parent");
                check(TARGETS[i].equals(Converter.value(h.get("anchorPoint"))),NAMES[i]+" target");
                check(SELVES[i].equals(Converter.value(h.get("selfAnchorPoint"))),NAMES[i]+" self");
                check(Boolean.TRUE.equals(h.get("useGuiScale")),NAMES[i]+" fixed GUI scale");
                close(h.get("fixedGuiScale"),base,NAMES[i]+" base");close(h.get("customScale"),base*bonus/host,NAMES[i]+" editor scale");
                close(h.get("anchorOffsetY"),GAPS[i]*base*bonus/host,NAMES[i]+" gap");
                close(h.get("textScale"),1,NAMES[i]+" text");
                check(Boolean.FALSE.equals(h.get("hidden")),NAMES[i]+" visibility");
                check(Boolean.TRUE.equals(h.get("ignoreModPosition"))&&Boolean.TRUE.equals(h.get("ignoreModScale")),NAMES[i]+" independent foreign transforms");
                check(Files.readAllLines(root.resolve("vanillahud-customized")).contains(id(NAMES[i])),NAMES[i]+" custom layout marker");
            }
            check(Arrays.equals(unrelated,Files.readAllBytes(huds.resolve("other.json"))),"Unrelated HUD changed");
            check(Files.readAllLines(root.resolve("vanillahud-customized")).contains("unrelated.json"),"Unrelated custom layout marker lost");
            check(Boolean.TRUE.equals(Converter.read(huds.resolve(id("hotbar"))).get("locked")),"Existing lock preference lost");
            int old=c.changed;c.guiScales();check(c.changed==old,"Reimport must be idempotent");
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path p:(Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(p);}}
    }
    public static void main(String[] args)throws Exception{run(2,1.22,2);run(3,1.75,2);run(2,1.22,3);run(1,0.75,4);System.out.println("Hotbar grouping regression: 4 scale combinations passed.");}
}
