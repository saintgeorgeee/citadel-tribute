package it.cov.core;

import java.util.*;

/** Convert between stable editing cues and the actual duration of a performance. */
public final class Pace {
    public static final double[] cues={46.32,109.2,123.4,128.5,156.2,163};
    private final double[] durations=new double[cues.length-1];
    public Pace(){for(int i=0;i<durations.length;i++)set(i,cues[i+1]-cues[i]);}
    public void set(int i,double duration){
        if(!Double.isFinite(duration)||duration<=0)throw new IllegalArgumentException("Invalid duration");
        durations[i]=duration;
    }
    public double duration(int i){return durations[i];}
    public double ahead(double t,double seconds){return script(real(t)+seconds);}
    // Insert the establishing shot only on playback, leaving take timestamps intact.
    private static final double THRONE_HOLD=2;
    public double filmSeconds(double t){
        return real(t)+(t>Show.THRONE?THRONE_HOLD:0);
    }
    public double filmScript(double seconds){
        double start=real(Show.THRONE);
        if(seconds<start)return script(seconds);
        if(seconds<=start+THRONE_HOLD)return Show.THRONE;
        return script(seconds-THRONE_HOLD);
    }
    public double real(double t){return map(t,false);}
    public double script(double seconds){return map(seconds,true);}
    private double map(double t,boolean inverse){
        if(t<=cues[0])return t;
        double start=cues[0];
        for(int i=0;i<durations.length;i++){
            double next=start+durations[i],a=inverse?start:cues[i],b=inverse?next:cues[i+1];
            double x=inverse?cues[i]:start,y=inverse?cues[i+1]:next;
            if(i==0&&signsLead>0&&t<b){
                double mid=inverse?start+signsLead:60,cut=inverse?60:start+signsLead;
                if(t<mid)return x+(t-a)*(cut-x)/(mid-a);
                return cut+(t-mid)*(y-cut)/(b-mid);
            }
            if(Math.abs(t-b)<1e-8)return y;
            if(t<b)return x+(t-a)*(y-x)/(b-a);
            start=next;
        }
        return inverse?163+(t-start):start+(t-163);
    }
    // Keep the reveal, crowd and bow at game speed. Extra time is spent on the close-up.
    public double ceremony(double t){
        if(t<Show.THRONE)return t;
        double elapsed=real(t)-real(Show.THRONE);
        return Math.min(155.85,Show.THRONE+elapsed);
    }
    double signsLead;
    public void signs(double lead,double rest){signsLead=lead;set(0,lead+rest);}
    boolean legacy;
    public String encode(){return "#pace2,"+String.join(",",Arrays.stream(durations).mapToObj(Double::toString).toList())+(signsLead>0?","+signsLead:"");}
    static Pace parse(String line){
        Pace p=new Pace();
        if(line!=null&&(line.startsWith("#pace,")||line.startsWith("#pace2,"))){
            p.legacy=line.startsWith("#pace,");
            String[] fields=line.split(",");
            for(int i=0;i<p.durations.length;i++)p.set(i,Double.parseDouble(fields[i+1]));
            if(fields.length>6)p.signsLead=Double.parseDouble(fields[6]);
        }
        return p;
    }
    public String normalize(String data,double from){
        StringBuilder out=new StringBuilder();
        double offset=real(from)-from;
        for(String row:data.split("\n")){
            if(row.startsWith("t,")){out.append(row).append('\n').append(encode()).append('\n');continue;}
            int comma=row.indexOf(',');
            double t=Double.parseDouble(row.substring(0,comma));
            out.append(script(t+offset)).append(row.substring(comma)).append('\n');
        }
        return out.toString();
    }
}
