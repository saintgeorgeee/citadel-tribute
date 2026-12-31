package it.cov;

import java.io.*;
import java.nio.file.*;
import javax.sound.sampled.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Film and score have independent end times. Only the game listener is muted. */
final class Score {
    static final Path FILE=Path.of("config","cov3d","soundtrack.wav");
    private static Score active;
    private final MinecraftClient mc=MinecraftClient.getInstance();
    private final Object connection=mc.getNetworkHandler();
    private volatile long epoch;
    private volatile boolean cancelled,done;
    private volatile float gain;
    private boolean credits;
    private Thread worker;
    private net.minecraft.resource.Resource packTrack;
    boolean hasMusic(){return worker!=null&&!done;}

    static Score prepare(){
        stop();
        var s=active=new Score();
        s.volume();
        s.mc.getSoundManager().updateSoundVolume(SoundCategory.MASTER,0);
        s.packTrack=s.mc.getResourceManager().getResource(
            net.minecraft.util.Identifier.of("covsheep","soundtrack.wav")).orElse(null);
        if(Files.isRegularFile(FILE)||s.packTrack!=null){
            s.worker=new Thread(s::play,"Citadel soundtrack");
            s.worker.setDaemon(true);
            s.worker.start();
        }else s.done=true;
        return s;
    }
    void start(long time){epoch=time;}
    void finish(boolean natural){
        if(active!=this)return;
        credits=natural;
        if(!natural||done)stop();
        else {
            Live.LOG.info("Citadel score continues after fade");
            mc.inGameHud.getChatHud().addMessage(Text.literal("Citadel  ").formatted(Formatting.GRAY)
                .append(Text.literal("[Stop music]").styled(style->style
                    .withColor(0xd7baff).withUnderline(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/cov3d stopmusic")))));
        }
    }
    void volume(){
        gain=mc.options.getSoundVolume(SoundCategory.MASTER)*mc.options.getSoundVolume(SoundCategory.RECORDS);
    }
    static void tick(MinecraftClient client){
        var s=active;
        if(s==null)return;
        if(client.player==null||s.connection!=client.getNetworkHandler()||(s.credits&&s.done)){stop();return;}
        s.volume();
    }
    static int stop(){
        var s=active;
        if(s!=null){
            active=null;
            s.cancelled=true;
            if(s.worker!=null)s.worker.interrupt();
            s.mc.getSoundManager().updateSoundVolume(SoundCategory.MASTER,s.mc.options.getSoundVolume(SoundCategory.MASTER));
            Live.LOG.info("Citadel game sound restored");
        }
        return 1;
    }
    private void play(){
        try(var raw=new BufferedInputStream(Files.isRegularFile(FILE)?Files.newInputStream(FILE):
                packTrack.getInputStream());
            var audio=AudioSystem.getAudioInputStream(raw)){
            var fmt=audio.getFormat();
            if(fmt.getSampleSizeInBits()!=16||fmt.isBigEndian()||!AudioFormat.Encoding.PCM_SIGNED.equals(fmt.getEncoding()))
                throw new IOException("Use a signed 16-bit PCM WAV file");
            try(var line=AudioSystem.getSourceDataLine(fmt)){
                line.open(fmt,8192);
                byte[] buf=new byte[4096];
                int n=audio.read(buf);
                while(!cancelled&&(epoch==0||epoch>System.nanoTime()))Thread.sleep(1);
                if(cancelled)return;
                line.start();
                Live.LOG.info("Citadel score started at {} ms",(System.nanoTime()-epoch)/1000000);
                while(!cancelled&&n>=0){
                    float level=gain;
                    for(int i=0;i<n;i+=2){
                        int sample=(short)((buf[i]&255)|(buf[i+1]<<8));
                        int scaled=Math.round(sample*level);
                        buf[i]=(byte)scaled;buf[i+1]=(byte)(scaled>>8);
                    }
                    for(int off=0;!cancelled&&off<n;)off+=line.write(buf,off,n-off);
                    n=audio.read(buf);
                }
                if(!cancelled){
                    line.drain();
                    Live.LOG.info("Citadel score reached end at {} ms",line.getMicrosecondPosition()/1000);
                }else line.flush();
            }
        }catch(Exception e){if(!cancelled)Live.LOG.warn("Citadel soundtrack unavailable",e);}
        finally{done=true;}
    }
}
