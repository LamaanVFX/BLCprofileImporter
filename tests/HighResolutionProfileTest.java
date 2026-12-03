package blcimport;

import java.nio.file.*;
import java.util.*;

/** Actual mixed-resolution BLC fixture, plus negative detection and native viewport tests. */
public final class HighResolutionProfileTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void close(double a,double b,double tolerance,String msg){check(Math.abs(a-b)<=tolerance,msg+": "+a+" != "+b);}
    static void rect(Converter c,String id,double... want){double[] actual=Converter.sourceRect(c.boxes.get(id),2560,1440);for(int i=0;i<4;i++)close(actual[i],want[i],.02,id+" rectangle["+i+"]");}
    static String find(Converter c,String identifier){return RepairLayoutTest.id(c,identifier);}
    public static void main(String[] args)throws Exception{
        Path root=Files.createTempDirectory("blc-hires-test");
        try{
            Converter.Profile p=Converter.load(Paths.get(args[0]));
            Converter c=new Converter(p,Files.createDirectory(root.resolve("high")));
            check(c.report.stream().anyMatch(x->x.contains("854x480 anchor grid (GUI 3, 39/42")),"1440p lattice detected");
            check(c.boxes.get("fps").get("screenWidth").equals(2560.0),"stale 1920 metadata replaced");
            rect(c,"fps",775,1385,130,30);rect(c,"reach display",1657,1385,130,30);
            rect(c,"tps",20,1385,129,30);rect(c,"ping",161,1385,130,30);
            rect(c,"keystrokes",2407,14,133,121);rect(c,"cps",2408,142,132,31);
            rect(c,"potion status",0,564.5,183,255);rect(c,"scoreboard",2358,620,200,200);
            Map<String,Object> sourceFps=null;for(Object o:Converter.arr(p.data.get("boxes")))if("fps".equals(Converter.obj(o).get("identifier")))sourceFps=Converter.obj(o);
            check(Converter.num(sourceFps.get("screenWidth"),0)==1920,"raw source was mutated");
            c.targetW=854;c.targetH=480;c.hostGuiScale=3;c.repairLayout=true;c.convert();
            check(c.report.stream().noneMatch(x->x.startsWith("LAYOUT REPAIR")),"coherent high-res source should not need heuristic repair");
            rect(c,"keystrokes",2407,14,133,121);
            String f=find(c,"fps"),r=find(c,"reach display"),t=find(c,"tps"),pi=find(c,"ping"),k=find(c,"keystrokes"),cp=find(c,"cps");
            Map<String,Object> keys=Converter.obj(c.liveHuds.get(k));check(Converter.arr(keys.get("rows")).equals(Arrays.asList("Movement","Spacebar")),"native key rows");
            check(Converter.num(keys.get("keyGap"),0)>.3&&Converter.num(keys.get("keyGap"),0)<2,"key gap derived from children");
            // Exercise differing render measurements and the actual native placement adapter.
            int cases=0;for(int[] res:new int[][]{{1920,1080},{2560,1440},{3440,1440},{3840,2160}})for(int gui:new int[]{1,2,3,4}){
                double w=Math.ceil(res[0]/(double)gui),h=Math.ceil(res[1]/(double)gui),sx=w/2560,sy=h/1440;
                double barW=182*3.72/gui,barX=(w-barW)/2;
                Map<String,double[]> sizes=new LinkedHashMap<>();
                for(String id:Arrays.asList(f,r,t,pi,cp))sizes.put(id,new double[]{115*sx,28*sy});sizes.put(k,new double[]{136*sx,118*sy});
                Map<String,double[]> plan=CounterLayout.plan(c.liveHuds,sizes,w,h,barX,barW);
                close(barX-plan.get(f)[0]-sizes.get(f)[0],(1280-182*3.72/2-905)*sx,.02,"FPS relative to hotbar");
                close(plan.get(r)[0]-barX-barW,(1657-1280-182*3.72/2)*sx,.02,"Reach relative to hotbar");
                close(plan.get(pi)[0]-plan.get(t)[0]-sizes.get(t)[0],12*sx,.02,"TPS/Ping source gap");
                close(plan.get(cp)[1]-plan.get(k)[1]-sizes.get(k)[1],7*sy,.02,"keys/CPS source gap");
                close(plan.get(k)[0]+sizes.get(k)[0],2540*sx,.02,"right edge");
                UniversalLayoutTest.FakeHud hud=new UniversalLayoutTest.FakeHud();LiveHudImport.placeNative(UniversalLayoutTest.FakeHud.class,hud,Converter.sub(keys,"__blcBox"),(float)w,(float)h,plan.get(k));close(hud.px,plan.get(k)[0],.01,"native X");close(hud.py,plan.get(k)[1],.01,"native Y");cases++;
            }
            for(int i=1;i<args.length;i++){
                Converter legacy=new Converter(Converter.load(Paths.get(args[i])),Files.createDirectory(root.resolve("legacy"+i)));
                check(!legacy.boxes.isEmpty(),"profile boxes missing: "+args[i]);
            }
            // A physical-grid 1440p layout with independent keys that are already compact
            // must not be decoded as logical offsets, even if positions lie on a coarse lattice.
            List<Object> ordinary=new ArrayList<>();for(int i=0;i<12;i++)ordinary.add(Converter.map("identifier","other"+i,"quadrant","TOP_LEFT","xPosition",(30+i*60)/2560.0,"yPosition",(30+i*30)/1440.0,"width",43,"height",42,"screenWidth",2560,"screenHeight",1440));
            for(int i=0;i<3;i++)ordinary.add(Converter.map("identifier","keystrokekey-"+"asd".charAt(i)+"-"+i,"quadrant","TOP_RIGHT","xPosition",(2400+i*45)/2560.0,"yPosition",42/1440.0,"width",43,"height",42,"screenWidth",2560,"screenHeight",1440));
            Converter plain=new Converter(new Converter.Profile(Converter.map("lastDisplayWidth",2560,"lastDisplayHeight",1440,"boxes",ordinary),"physical"),Files.createDirectory(root.resolve("physical")));
            check(Converter.num(plain.boxes.get("other0").get("__sourceGridScale"),1)==1,"ordinary physical-grid layout incorrectly decoded");
            System.out.println("High-resolution source: 8 independently expected rectangles, 5 enabled standalone keys, "+cases+" native viewport cases, "+(args.length-1)+" additional profile parses and physical-grid negative case passed.");
        }finally{UniversalLayoutTest.del(root);}
    }
}
