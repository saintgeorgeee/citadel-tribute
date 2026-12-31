package it.cov;

public class TimesTest {
    static void check(String track,String row,String expected){
        Times t=new Times();
        t.accept("--- SaintGeorgee times for "+track+" ---");
        t.accept("Time frame: [Lifetime]\nShow: [Everyone's times], Sort by: [Fastest]\nYour position: None");
        if(!java.util.Objects.equals(t.accept(" 七1 七丅 | "+row+" §l§o||§r Sheepflub6 [id]"),expected))throw new AssertionError(row);
    }
    static void require(boolean condition){if(!condition)throw new AssertionError();}
    static String leaderboard(String first){
        Times parser=new Times();
        parser.accept("--- SaintGeorgee times for CitadelOfVoid ---");
        parser.accept("Time frame: [Lifetime]\nShow: [Everyone's times], Sort by: [Fastest]\nYour position: 19 with 1 checkpoints in 55.761");
        return parser.accept(first);
    }
    static boolean fallback(Premiere client,long now){
        return client.request(now,0,now);
    }
    static void worldClock(){
        // Replay the two samples around 23:30 and check the legacy deadline.
        Premiere sample=new Premiere();
        sample.reset(100000);
        require(sample.request(101000,2418188207L,1798756188000L));
        sample.result("",101100);
        require(!sample.request(112939,2418188446L,1798756199939L));
        require(sample.request(112994,2418188447L,1798756199994L));
        sample.result("Sheepflub6",113250);
        require(sample.start==127994);
        Premiere young=new Premiere();
        young.reset(1000);
        require(young.request(2000,2400,0));
        young.result("",2100);
        require(young.request(4350,2447,0));
        // Different local epochs, different computer times, same absolute world ticks.
        for(int join:new int[]{6200,8751,11900}){
            long origin=join*137L,wall=1700000000000L+join*9137L;
            Premiere c=new Premiere();
            c.reset(origin);
            for(int age=join;age<=18010;age++){
                long now=origin+(age-join)*50L;
                boolean poll=c.request(now,age+2447,wall+(age<13000?0:9000000));
                require(poll==(age==join+20||age==12000||age==18000));
                if(!poll)continue;
                if(age<18000)c.result("",now+100);
                else{
                    c.result("Sheepflub6",now+7010);
                    require(c.start==origin+(18000-join)*50L+15000);
                }
            }
        }
        Premiere c=new Premiere();
        c.reset(50000);
        require(c.request(51000,14347,10));c.result("",51050);
        require(c.request(56150,14450,500000));
        require(!c.request(56200,14446,2));
        require(!c.request(56250,14447,3));
        require(c.request(61150,14550,4));
        c.result("Sheepflub6",62000);
        require(c.start==71000);
        require(!c.request(63000,2547,5)&&c.start==71000);
        c.reset(70000);
        require(c.request(71000,26448,10000));c.result("",71100);
        require(!c.request(72000,2747,11000));
        require(c.request(357000,8447,296000));
        c.result("",357010);
        require(!c.request(367000,8447,306000));
        require(c.request(661000,8447,600000));
        c.result("",661010);
        require(!c.request(661100,20448,600100));
        require(c.request(961050,26447,900050));
    }
    static void synchronizedFinish(){
        String partial=leaderboard(" 七1 七丅 | 93C(1:38:57.970) §l§o||§r Sheepflub6");
        String finish=leaderboard(" 七1 七丅 | 1:58:02.945'七丄 §l§o||§r Sheepflub6 [id]");
        require("".equals(partial) && "Sheepflub6".equals(finish));
        long slot=1_800_000L;
        for(int lag=0;lag<=Premiere.LAST_SYNC;lag++){
            Premiere client=new Premiere();
            long join=slot-120000+lag;
            client.reset(join);
            require(fallback(client,join+1000));
            client.result(partial,join+1100);
            require(!client.complete && client.start==0 && !fallback(client,slot-1));
            require(fallback(client,slot+lag));
            client.result(finish,slot+lag);
            require(client.start==slot+15000 && !fallback(client,slot+Premiere.PERIOD));
        }
        Premiere retry=new Premiere();
        retry.reset(slot-120000);
        require(fallback(retry,slot-119000));
        require(!fallback(retry,slot-114001) && fallback(retry,slot-114000));
        require(!fallback(retry,slot-109000));
        retry.result(partial,slot-108999);
        require(fallback(retry,slot+100));
        require(!fallback(retry,slot+5099) && fallback(retry,slot+5100));
        retry.result(finish,slot+7000);
        require(retry.start==slot+15000 && !fallback(retry,slot+300000));
        // A missed initial observation must never trigger travel for a late join.
        retry.reset(slot-2000);
        require(fallback(retry,slot-1000) && fallback(retry,slot));
        retry.result(finish,slot+10);
        require(retry.complete && retry.start==0);
        // Missing the shared window must not launch a separate automatic showing.
        Premiere late=new Premiere();
        late.reset(slot-120000);
        require(fallback(late,slot-119000));
        late.result(partial,slot-118900);
        require(fallback(late,slot+2000));
        late.result(finish,slot+8001);
        require(late.complete && late.start==0 && late.manual(slot+9000));
    }
    public static void main(String[] args){
        worldClock();
        synchronizedFinish();
        check("CitadelOfVoid","93C(1:38:57.970)","");
        check("CitadelOfVoidFloor08","1:38:57.970",null);
        check("SteepleOfCheeseBurger","9:58.655'七丄",null);
        check("CitadelOfVoid","1:38:57.970'七丄","Sheepflub6");
        check("CitadelOfVoid","17:26.572","Sheepflub6");
        check("CitadelOfVoid","unknown",null);
        require(Times.footer("--- page 1 of 2 >>> ---"));
        require(Times.footer("--- page 1 of 1 ---"));
        require(Times.footer("--- <<< page 2 of 3 >>> ---"));
        require(Times.footer(" §a--- page 1 of 2 §e» §a--- "));
        require(!Times.footer("Steve » --- page 1 of 2 >>> ---"));
        require(!Times.footer("--- SaintGeorgee times for CitadelOfVoid ---"));
        Premiere p=new Premiere();
        p.reset(12345);require(!p.manual(12346));require(fallback(p,13345));p.result("Sheepflub6",13400);
        require(p.complete&&p.start==0&&!fallback(p,300000));
        require(p.manual(14000)&&p.start==29000);
        require(!p.manual(15000)&&p.start==29000);
        p.reset(90000);require(!p.manual(90001));require(fallback(p,91000));p.result(null,91010);require(!p.manual(92000));
        require(fallback(p,300000));p.result("Sheepflub6",300100);require(p.start==0);
        for(long join:new long[]{11000,150000,288000}){
            p.reset(join);require(fallback(p,join+1000));p.result("",join+1100);
            require(!p.manual(join+2000));
            require(!fallback(p,299999)&&fallback(p,300010));p.result("",300020);
            require(fallback(p,600000+join%811));p.result("Sheepflub6",601000);
            require(!p.manual(603000));
            require(p.start==615000&&!fallback(p,900000));
        }
        // A saved finish survives reconnects and leaves only manual playback.
        p.reset(900000,true);
        require(p.complete && !p.armed && p.start==0);
        require(!fallback(p,901000) && !fallback(p,1200000));
        require(p.manual(1200001) && p.start==1215001);
        p.reset(1500000,true);
        require(p.start==0 && !fallback(p,1800000) && p.manual(1800000));
        p.reset(599500);require(!p.manual(599600));require(fallback(p,600500));p.result("Sheepflub6",601000);require(p.start==0);
    }
}
