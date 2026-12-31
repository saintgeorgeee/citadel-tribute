package it.cov;

import java.nio.file.*;
import java.util.Locale;
import static org.lwjgl.glfw.GLFW.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;

final class Watch {
    static final Path OFF=Path.of("config","cov3d.disabled");
    final Times parser=new Times();
    static final Path FINISH=Path.of("config","cov3d","citadel-of-void.finished");
    final Premiere clock=new Premiere();
    boolean confirmed=Files.isRegularFile(FINISH);
    boolean on=!Files.exists(OFF),table;
    long held;
    long deadline;
    Object connection;
    int still;
    static boolean boatLabs(MinecraftClient mc){
        var server=mc.getCurrentServerEntry();
        return server!=null&&server.address.toLowerCase(Locale.ROOT).matches("(?:mc[.])?boatlabs[.]net(?::25565)?");
    }
    static boolean menu(Screen screen){
        return screen instanceof GameMenuScreen || screen instanceof OptionsScreen ||
            screen instanceof GameOptionsScreen;
    }
    static boolean canJoin(MinecraftClient mc){
        return mc.currentScreen==null || menu(mc.currentScreen);
    }
    void countdown(net.minecraft.client.gui.DrawContext ctx){
        var mc=MinecraftClient.getInstance();
        long now=Premiere.now(),left=clock.start-now;
        if(left<=0||mc.player==null||connection!=mc.getNetworkHandler())return;
        var font=mc.textRenderer;
        String title="Citadel Completion Tribute";
        long seconds=(left+999)/1000;
        if(mc.player.getVehicle() instanceof net.minecraft.entity.vehicle.AbstractBoatEntity){
            boatCountdown(ctx,seconds);
            return;
        }
        String cue="Stay still to join · "+seconds+"s";
        int x=ctx.getScaledWindowWidth()/2,y=Math.max(4,ctx.getScaledWindowHeight()/5-16);
        int half=Math.max(font.getWidth(title),font.getWidth(cue))/2+11;
        ctx.fill(x-half,y,x+half,y+34,0xf2000000);
        ctx.drawCenteredTextWithShadow(font,title,x,y+7,0xffffffff);
        ctx.drawCenteredTextWithShadow(font,cue,x,y+19,0xffffffff);
        if(held!=0)ctx.fill(x-half,y+33,x-half+(int)Math.clamp((now-held)*2*half/3000,0,2*half),y+34,0xffffffff);
    }
    private static void boatCountdown(net.minecraft.client.gui.DrawContext ctx,long seconds){
        var font=MinecraftClient.getInstance().textRenderer;
        var action=Text.literal("DISMOUNT BOAT").formatted(net.minecraft.util.Formatting.BOLD);
        String middle="TO PARTICIPATE IN THE";
        String event="CITADEL COMPLETION TRIBUTE";
        int width=ctx.getScaledWindowWidth(),height=ctx.getScaledWindowHeight();
        int widest=Math.max(2*font.getWidth(action),Math.max(font.getWidth(middle),font.getWidth(event)));
        float scale=Math.min(1.6f,Math.min((width-36f)/widest,height/140f));
        int x=width/2,half=(int)Math.ceil(widest*scale/2)+14;
        int y=Math.max(6,height/5-(int)(22*scale));
        int detail=y+10+(int)Math.ceil(23*scale);
        int timer=detail+(int)Math.ceil(25*scale);
        ctx.fill(x-half,y,x+half,timer+17,0xff000000);
        Live.beginNotice(ctx,x,y+10,2*scale);
        try{
            ctx.drawCenteredTextWithShadow(font,action,0,0,0xffff2626);
        }finally{Live.endNotice(ctx);}
        Live.beginNotice(ctx,x,detail,scale);
        try{
            ctx.drawCenteredTextWithShadow(font,middle,0,0,0xffff4545);
            ctx.drawCenteredTextWithShadow(font,event,0,11,0xffff4545);
        }finally{Live.endNotice(ctx);}
        ctx.drawCenteredTextWithShadow(font,seconds+"s",x,timer,0xffffffff);
    }
    Watch(){
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx,delta)->{
            if(MinecraftClient.getInstance().currentScreen==null)countdown(ctx);
        });
        ScreenEvents.AFTER_INIT.register((client,screen,width,height)->{
            if(menu(screen))ScreenEvents.afterRender(screen).register((current,ctx,x,y,delta)->{
                if(client.currentScreen==current)countdown(ctx);
            });
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register((message,overlay)->{
            var mc=MinecraftClient.getInstance();
            if(overlay||!on||connection==null||connection!=mc.getNetworkHandler()||!boatLabs(mc)||
                Premiere.now()>=deadline)return true;
            String s=message.getString();
            if(table&&Times.footer(s)){
                table=false;deadline=0;parser.step=0;
                return false;
            }
            if(s.contains("»")&&!s.strip().startsWith("--- "))return true;
            if(!table&&!s.strip().startsWith("--- "))return true;
            String hit=parser.accept(s);
            if(!table&&parser.step==0&&hit==null)return true;
            table=true;
            if(hit!=null&&!clock.complete){
                clock.result(hit,Premiere.now());
                if(clock.complete){
                    confirmed=true;
                    try{
                        Files.createDirectories(FINISH.getParent());
                        Files.writeString(FINISH,hit);
                    }catch(Exception e){Live.LOG.warn("Could not save Citadel finish",e);}
                }
                if(clock.complete&&clock.start==0)note("Citadel of Void has been beaten! Use /citadelceremony rewatch to watch and travel.");
                if(clock.start!=0)Live.LOG.info("Citadel premiere scheduled at {}",clock.start);
            }
            return !(s.startsWith("--- ")&&s.contains(" times for CitadelOfVoid ---")||
                s.startsWith("Time frame:")||s.startsWith("Show:")||s.startsWith("Your position:")||
                s.strip().matches("(?:七)?[0-9]+ *[^|]*\\|.*"));
        });
    }
    void reset(){
        still=0;deadline=held=0;
        clock.reset(Premiere.now(),confirmed);
    }
    int ceremony(){
        var mc=MinecraftClient.getInstance();
        if(!boatLabs(mc)||connection==null||connection!=mc.getNetworkHandler())
            return note("Join BoatLabs to watch the tribute.");
        if(!on)return note("Checks are disabled. Use /cov3d on first.");
        if(!clock.complete)return note("Waiting for a confirmed Citadel of Void finish.");
        if(!clock.manual(Premiere.now()))return note("Countdown already in progress.");
        still=0;held=0;
        return note("Starting in 15s. Stand still on foot. Hold Del for 3s to cancel travel.");
    }
    int toggle(boolean value){
        on=value;reset();
        try{
            if(on)Files.deleteIfExists(OFF);
            else{Files.createDirectories(OFF.getParent());Files.writeString(OFF,"1");}
        }catch(Exception e){Live.LOG.warn("Cannot save watch setting",e);}
        return note(!on?"Auto off":confirmed?"Finish saved. Use /citadelceremony rewatch.":"Auto on • 5 min");
    }
    int note(String s){
        MinecraftClient.getInstance().player.sendMessage(Text.literal("Citadel • "+s),false);
        return 1;
    }
    long tick(MinecraftClient mc){
        var net=mc.getNetworkHandler();
        if(connection!=net){connection=net;reset();}
        if(!on||net==null||mc.player==null||!boatLabs(mc))return 0;
        long now=Premiere.now();
        long age=mc.world==null ? 0 : mc.world.getLevelProperties().getTime();
        if(clock.request(now,age,System.currentTimeMillis())){
            // Preserve a partially received table on retry. A fresh header restarts parsing.
            if(now>=deadline){table=false;parser.step=0;}
            deadline=now+8000;
            net.sendChatCommand("t times CitadelOfVoid");
        }
        if(clock.start==0)return 0;
        var p=mc.player;
        long remaining=clock.start-now;
        boolean eligible=canJoin(mc);
        if(!eligible||!p.isAlive()||p.hasVehicle()||
            (!p.isOnGround()&&!p.isSpectator())||p.hurtTime>0||p.getVelocity().horizontalLengthSquared()>.0001||p.isUsingItem())still=0;
        else still++;
        long window=mc.getWindow().getHandle();
        boolean cancel=eligible&&mc.isWindowFocused()&&
            (glfwGetKey(window,GLFW_KEY_DELETE)==GLFW_PRESS||glfwGetKey(window,GLFW_KEY_BACKSPACE)==GLFW_PRESS);
        if(!cancel)held=0;
        else if(held==0)held=now;
        if(cancel&&now-held>=3000){
            clock.start=0;
            note("Skipped. No travel.");
        }else if(remaining<0){
            clock.start=0;
            note("Start missed. Stand still and use /citadelceremony rewatch to retry.");
        }else if(remaining<=3000&&still>=20&&!cancel){
            long start=clock.start;clock.start=0;return start;
        }
        return 0;
    }
}
