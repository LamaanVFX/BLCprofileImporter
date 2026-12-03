package blcimport;

import java.nio.file.*;
import java.util.*;

/** Independent expected rectangles, never read back from the decoder as the oracle. */
public final class IndependentLayoutTest {
    static int checks;
    static void check(boolean v,String m){if(!v)throw new AssertionError(m);checks++;}
    static void near(double a,double b,String m){check(Math.abs(a-b)<.08,m+": "+a+" != "+b);}
    static Map<String,Object> raw(String id,String q,double l,double t,double bw,double bh,int w,int h,int grid,int mw,int mh){
        int ax=Converter.axis(q,true,.5),ay=Converter.axis(q,false,.5);
        double anchorX=ax*.5,anchorY=ay*.5;
        return Converter.map("identifier",id,"type","box","quadrant",q,
            "xPosition",anchorX+(l+anchorX*bw-anchorX*w)/Math.ceil(w/(double)grid),
            "yPosition",anchorY+(t+anchorY*bh-anchorY*h)/Math.ceil(h/(double)grid),
            "width",bw,"height",bh,"screenWidth",mw,"screenHeight",mh);
    }
    static void rect(Converter c,String id,double[] expected,int w,int h){
        Map<String,Object> box=c.boxes.get(id);check(box!=null,"missing "+id);
        for(int[] dest:new int[][]{{1920,1080},{2560,1440},{1600,900},{3440,1440}})for(int gui:new int[]{1,2,3,4}){
            double tw=Math.ceil(dest[0]/(double)gui),th=Math.ceil(dest[1]/(double)gui),sx=tw/w,sy=th/h;
            double[] got=Converter.sourceRect(box,tw,th);
            for(int i=0;i<4;i++)near(got[i],expected[i]*(i%2==0?sx:sy),id+" component "+i);
            double[] p=CounterLayout.place(box,tw,th,got[2],got[3]);
            near(p[0],got[0],id+" native X");near(p[1],got[1],id+" native Y");
        }
    }
    static void direct(int w,int h)throws Exception{
        List<Object> boxes=new ArrayList<>();Map<String,double[]> expected=new LinkedHashMap<>();
        // Four independent right-hand HUDs; all coordinates happen to lie on a
        // 3-pixel lattice. Compressing toward the anchor makes them overlap.
        for(int i=0;i<4;i++){
            String id="unseen-"+i;double[] r={w-150-i*156,h-63,120,30};
            boxes.add(raw(id,"BOTTOM_RIGHT",r[0],r[1],r[2],r[3],w,h,1,w,h));expected.put(id,r);
        }
        boxes.add(Converter.map("identifier","missing","xPosition",null,"yPosition",.5,"width",30,"height",30));
        Path dir=Files.createTempDirectory("independent-direct");try{
            Converter c=new Converter(new Converter.Profile(Converter.map("lastDisplayWidth",w,"lastDisplayHeight",h,"boxes",boxes),"arbitrary"),dir);
            for(Map.Entry<String,double[]> e:expected.entrySet())rect(c,e.getKey(),e.getValue(),w,h);
            check(!c.boxes.get("missing").containsKey("xPosition"),"missing position must not become center");
        }finally{UniversalLayoutTest.del(dir);}
    }
    static void local(int w,int h,boolean keys,boolean stale)throws Exception{
        List<Object> boxes=new ArrayList<>(),children=new ArrayList<>();Map<String,double[]> expected=new LinkedHashMap<>();
        String[] xs={"LEFT","CENTER","RIGHT"},ys={"TOP","MIDDLE","BOTTOM"};
        for(int ay=0;ay<3;ay++)for(int ax=0;ax<3;ax++){
            String id="unseen-"+ax+"-"+ay;double bw=72+ax*8,bh=24+ay*6;
            double anchorX=ax*.5*w,anchorY=ay*.5*h;
            double l=anchorX+(ax==0?27+ay*13:ax==2?-45-ay*13:21+ay*17)-ax*.5*bw;
            double t=anchorY+(ay==0?26+ax*9:ay==2?-33-ax*7:-17-ax*9)-ay*.5*bh;
            boxes.add(raw(id,ys[ay]+"_"+xs[ax],l,t,bw,bh,w,h,3,stale?1920:w,stale?1080:h));
            expected.put(id,new double[]{l,t,bw,bh});
        }
        if(keys)for(int i=0;i<3;i++){
            String k=""+("asd".charAt(i)),id="keystrokekey-"+k+"-"+i;
            boxes.add(raw(id,"TOP_RIGHT",w-180+45*i,130,43,42,w,h,3,w,h));
            children.add(Converter.map("keyName",k,"id",i,"enabled",true));
        }
        // One genuinely mixed, directly encoded box. At 1080 its raw physical
        // integer coordinates do not fit the 640x360 grid.
        if(w==1920){
            double[] r={w-402,h-140,97,31};boxes.add(raw("direct-mixed","BOTTOM_RIGHT",r[0],r[1],r[2],r[3],w,h,1,w,h));expected.put("direct-mixed",r);
        }
        Map<String,Object> d=Converter.map("lastDisplayWidth",w,"lastDisplayHeight",h,"boxes",boxes,"keyStroke",Converter.map("enabled",keys,"childMods",children));
        Path dir=Files.createTempDirectory("independent-local");try{
            Converter c=new Converter(new Converter.Profile(d,"another arbitrary name"),dir);
            for(Map.Entry<String,double[]> e:expected.entrySet())rect(c,e.getKey(),e.getValue(),w,h);
            if(keys)check(c.boxes.containsKey("keystrokes"),"standalone key grouping");
            check(!Converter.obj(boxes.get(0)).containsKey("__rawX"),"source archive mutated");
        }finally{UniversalLayoutTest.del(dir);}
    }
    public static void main(String[] args)throws Exception{
        direct(1920,1080);direct(2560,1440);
        local(1920,1080,true,false);local(2560,1440,true,true);local(2560,1440,false,true);
        System.out.println("Independent layout: "+checks+" assertions, direct/coarse-grid, logical grid, mixed box, stale metadata, missing coordinates, nine anchors, 16 destination viewports.");
    }
}
