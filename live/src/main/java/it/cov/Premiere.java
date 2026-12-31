package it.cov;

// Only an observed transition from checkpoints to a finish can start automatic travel.
final class Premiere {
    static final long PERIOD=300_000, LEAD=15_000;
    boolean armed,complete;
    long next,slot,start;
    void reset(long now){
        reset(now,false);
    }
    void reset(long now,boolean confirmed){
        armed=false;
        complete=confirmed;
        slot=start=0;
        next=now+1000;
    }
    boolean request(long now){
        if(complete||now<next)return false;
        long boundary=now/PERIOD*PERIOD;
        slot=armed&&now-boundary<2000?boundary:0;
        next=boundary+PERIOD;
        return true;
    }
    void result(String row){
        if(complete||row==null)return;
        if(row.isEmpty()){armed=true;return;}
        complete=true;
        if(armed&&slot!=0)start=slot+LEAD;
    }
    boolean manual(long now){
        if(!complete||start!=0)return false;
        start=now+LEAD;
        return true;
    }
}
