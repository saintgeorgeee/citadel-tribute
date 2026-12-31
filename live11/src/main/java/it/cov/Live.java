package it.cov;
import it.cov.core.Show;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import com.mojang.blaze3d.systems.*;
import static org.lwjgl.glfw.GLFW.*;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class Live implements ClientModInitializer {
    static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("Citadel3D");
    static Path dir;
    static void prepare() throws Exception{
        if(dir!=null)return;
        var path=Files.createTempDirectory("cov3d");
        path.toFile().deleteOnExit();
        try(var z=new ZipInputStream(Live.class.getResourceAsStream("/stage/show.zip"))){
            for(ZipEntry e;(e=z.getNextEntry())!=null;){
                var f=path.resolve(e.getName()).normalize();
                if(!f.startsWith(path))throw new java.io.IOException();
                Files.createDirectories(f.getParent());f.getParent().toFile().deleteOnExit();
                Files.copy(z,f);f.toFile().deleteOnExit();
                Files.setLastModifiedTime(f,e.getLastModifiedTime());
            }
        }
        dir=path;
    }
    boolean pending;
    public void onInitializeClient(){
        var watch=new Watch();
        var k=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.covsheep.play",75,KeyBinding.Category.MISC));
        ClientCommandRegistrationCallback.EVENT.register((d,r)->d.register(literal("cov3d")
            .then(literal("stopmusic").executes(c->Score.stop()))
            .then(literal("on").executes(c->watch.toggle(true)))
            .then(literal("off").executes(c->watch.toggle(false)))
            .executes(c->{pending=true;return 1;})));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            Score.tick(mc);
            long start=watch.tick(mc);
            if(start!=0)pending=true;
            while(k.wasPressed())if(mc.currentScreen==null)pending=true;
            if(mc.player==null){pending=false;return;}
            if(!pending||mc.currentScreen!=null)return;
            pending=false;
            if(mc.player.hasVehicle()||!mc.player.isAlive()||mc.player.hurtTime>0){
                mc.player.sendMessage(Text.literal("Citadel • Stop somewhere safe and leave your vehicle first."),true);
                return;
            }
            mc.setScreen(new Film(mc,start));
        });
    }
    static class Eye extends Camera{
        void move(Show.View v){setPos(v.x(),v.y(),v.z());setRotation(v.yaw(),v.pitch());}
    }
    static class Film extends Screen{
        final Object world;
        final Stage stage=new Stage();
        final Eye eye=new Eye();
        final float hp;
        long epoch;
        final long scheduled;
        Travel travel;
        Score score;
        Show show;
        Cast cast;
        boolean failed,ended;
        int cursor;
        Film(MinecraftClient mc,long start){
            super(Text.literal("Citadel of Void"));
            world=mc.world;hp=mc.player.getHealth();
            scheduled=start==0?0:System.nanoTime()+(start-System.currentTimeMillis())*1000000;
        }
        public boolean shouldPause(){return false;}
        int exitKey=-1;
        long pressedAt,hintUntil;
        static final long HOLD=3_000_000_000L;
        @Override public boolean shouldCloseOnEsc(){return false;}
        @Override public boolean keyPressed(net.minecraft.client.input.KeyInput input){
            int key=input.key();
            if(key!=GLFW_KEY_ESCAPE&&key!=GLFW_KEY_DELETE&&key!=GLFW_KEY_BACKSPACE)
                return super.keyPressed(input);
            if(exitKey==-1){
                exitKey=key;
                pressedAt=System.nanoTime();
                hintUntil=pressedAt+2_000_000_000L;
            }
            return true;
        }
        @Override public boolean keyReleased(net.minecraft.client.input.KeyInput input){
            int key=input.key();
            if(key!=exitKey)return super.keyReleased(input);
            exitKey=-1;
            return true;
        }
        void exitHint(DrawContext ctx){
            long now=System.nanoTime();
            if(exitKey==-1&&now>=hintUntil)return;
            int x=width/2,y=height-30;
            String key=exitKey==-1||exitKey==GLFW_KEY_ESCAPE?"Esc":"Del";
            ctx.fill(x-80,y-5,x+80,y+14,0xc0000000);
            ctx.drawCenteredTextWithShadow(textRenderer,"Hold "+key+" for 3s to leave",x,y,0xffffffff);
            if(exitKey!=-1)ctx.fill(x-80,y+12,x-80+(int)Math.clamp((now-pressedAt)*160/HOLD,0,160),y+14,0xffffffff);
        }
        protected void init(){
            if(show!=null)return;
            long w=client.getWindow().getHandle();
            cursor=org.lwjgl.glfw.GLFW.glfwGetInputMode(w,0x33001);
            org.lwjgl.glfw.GLFW.glfwSetInputMode(w,0x33001,0x34002);
            try{
                prepare();stage.load();
                var fixed=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
                fixed.addAll(List.of("GlitchTM","Sheepflub6"));
                var props=new Properties();
                try(var in=Files.newBufferedReader(dir.resolve("show.properties"))){props.load(in);}
                fixed.addAll(Arrays.asList(props.getProperty("vip").split(",")));
                var names=client.getNetworkHandler().getListedPlayerListEntries().stream().map(e->e.getProfile().name())
                    .filter(n->!fixed.contains(n)&&n.matches("[a-zA-Z0-9_]{1,16}")).sorted(String.CASE_INSENSITIVE_ORDER).toList();
                show=new Show(dir,1,names.subList(0,Math.min(75,names.size())));stage.extraSeats(show,names);show.cameraFilter=1;
                cast=new Cast(show);
                score=Score.prepare();
                if(scheduled!=0)travel=new Travel(show);
                eye.update(client.world,client.player,false,false,1);
                LOG.info("Stage loaded. Guests {}",show.guests.size());
            }catch(Exception e){fail(e);}
        }
        void fail(Exception e){failed=true;LOG.error("Citadel scene",e);}
        public void tick(){
            if(failed||ended||client.world!=world||client.player==null||(client.player.hasVehicle()&&(travel==null||!travel.transferBoat()))||!client.player.isAlive()||client.player.hurtTime>0||client.player.getHealth()<hp){close();return;}
            if(!client.isWindowFocused())exitKey=-1;
            if(exitKey!=-1&&System.nanoTime()-pressedAt>=HOLD){close();return;}
            if(travel!=null&&epoch!=0&&System.nanoTime()<epoch&&!client.isWindowFocused()){close();return;}
            if(travel!=null&&epoch!=0)travel.tick((System.nanoTime()-epoch)*1e-9);
        }
        public void removed(){
            if(score!=null)score.finish(ended&&!failed);
            if(travel!=null)travel.close();
            if(cast!=null)cast.close();
            stage.close();
            if(frame!=null){client.getTextureManager().destroyTexture(frameId);frame.delete();}
            projection.close();noFog.close();
            if(cursor!=0)org.lwjgl.glfw.GLFW.glfwSetInputMode(client.getWindow().getHandle(),0x33001,cursor);
        }
        public void render(DrawContext ctx,int x,int y,float delta){
            ctx.fill(0,0,width,height,0xff000000);
            if(failed||ended)return;
            try{
                if(epoch==0){
                    if(!stage.build()){
                        ctx.drawCenteredTextWithShadow(textRenderer,"Citadel of Void   "+stage.built*100/stage.sections.size()+"%",width/2,height/2,0xffddddff);
                        return;
                    }
                    epoch=scheduled==0?System.nanoTime()+4_000_000_000L:scheduled+3_000_000_000L;
                    score.start(epoch);
                }
                if(System.nanoTime()<epoch){
                    line(ctx,"Great things will always be remembered as such.",-25,1,0xffffff);
                    line(ctx,"Don't leave. It'll be worth it.",-11,1,0xffffff);
                    line(ctx,"Raise volume for the best experience",17,1,0xdedede);
                    return;
                }
                double t=show.takes.pace.filmScript((System.nanoTime()-epoch)*1e-9);
                double end=show.afterRise(t);
                if(end>=4.8){ended=true;return;}
                if(end>=.68){
                    double fade=Math.min((end-.85)/.55,(4.55-end)/.55);
                    line(ctx,"We see the player you mean,",-12,fade,0xffffff);
                    line(ctx,"Sheepflub6",4,fade,0xffffff);
                    return;
                }
                var v=show.filmView(t);
                if(v.black()<255){
                    scene(v,t);
                    ctx.drawTexturedQuad(frameId,0,0,width,height,0,1,1,0);
                }
                if(v.black()>0)ctx.fill(0,0,width,height,v.black()<<24);
            }catch(Exception e){fail(e);}
            finally{exitHint(ctx);}
        }
        void line(DrawContext ctx,String text,int offset,double opacity,int rgb){
            int alpha=(int)(255*Math.clamp(opacity,0,1));
            if(alpha<4)return;
            ctx.drawText(textRenderer,text,(width-textRenderer.getWidth(text))/2,height/2+offset,(alpha<<24)|rgb,false);
        }
        final RawProjectionMatrix projection=new RawProjectionMatrix("Citadel");
        final net.minecraft.client.render.fog.FogRenderer noFog=new net.minecraft.client.render.fog.FogRenderer();
        final net.minecraft.util.Identifier frameId=net.minecraft.util.Identifier.of("covsheep","film");
        net.minecraft.client.gl.SimpleFramebuffer frame;
        // GUI commands are deferred. Keep the rendered frame alive until the GUI pass.
        final class FrameTexture extends net.minecraft.client.texture.AbstractTexture {
            FrameTexture(){
                glTexture=frame.getColorAttachment();
                glTextureView=frame.getColorAttachmentView();
                sampler=RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.FilterMode.LINEAR);
            }
            public void close(){} // attachments belong to the framebuffer
        }
        @Override public void renderBackground(DrawContext ctx,int x,int y,float delta){}
        void scene(Show.View v,double t){
            int w=client.getWindow().getFramebufferWidth(),h=client.getWindow().getFramebufferHeight();
            if(w<=0||h<=0)return;
            if(frame==null||frame.textureWidth!=w||frame.textureHeight!=h){
                if(frame!=null)frame.delete();
                frame=new net.minecraft.client.gl.SimpleFramebuffer("Citadel",w,h,true);
                client.getTextureManager().registerTexture(frameId,new FrameTexture());
            }
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                frame.getColorAttachment(),0xff000000,frame.getDepthAttachment(),1);
            eye.move(v);
            var pos=eye.getCameraPos();
            var view=new Matrix4f().rotation(eye.getRotation()).transpose();
            var proj=new Matrix4f().perspective((float)Math.toRadians(v.fov()),(float)w/h,.05f,600);
            var fr=new Frustum(view,proj);fr.setPosition(v.x(),v.y(),v.z());
            var stack=RenderSystem.getModelViewStack();
            var fog=RenderSystem.getShaderFog();
            var lights=RenderSystem.getShaderLights();
            var color=RenderSystem.outputColorTextureOverride;
            var depth=RenderSystem.outputDepthTextureOverride;
            var dispatcher=client.getEntityRenderDispatcher();
            var oldCamera=dispatcher.camera;
            var target=dispatcher.targetedEntity;
            var consumers=client.getBufferBuilders().getEntityVertexConsumers();
            var commands=client.gameRenderer.getEntityRenderDispatcher();
            var queue=commands.getQueue();
            var state=new net.minecraft.client.render.state.CameraRenderState();
            state.pos=state.entityPos=pos;state.blockPos=eye.getBlockPos();
            state.orientation=new org.joml.Quaternionf(eye.getRotation());state.initialized=true;
            RenderSystem.backupProjectionMatrix();
            stack.pushMatrix();
            try{
                RenderSystem.outputColorTextureOverride=frame.getColorAttachmentView();
                RenderSystem.outputDepthTextureOverride=frame.getDepthAttachmentView();
                RenderSystem.setShaderFog(noFog.getFogBuffer(net.minecraft.client.render.fog.FogRenderer.FogType.NONE));
                client.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.LEVEL);
                RenderSystem.setProjectionMatrix(projection.set(proj),ProjectionType.PERSPECTIVE);
                stack.set(view).translate((float)(Show.X-v.x()),(float)-v.y(),(float)(Show.Z-v.z()));
                stage.draw(false,fr,pos);
                stack.identity();
                dispatcher.configure(eye,null);
                var m=new MatrixStack();m.multiplyPositionMatrix(view);
                for(var board:stage.signs){
                    var s=board.model();
                    var p=s.getPos();
                    if(!p.isWithinDistance(pos,48))continue;
                    var r=client.getBlockEntityRenderDispatcher().get(s);
                    if(r==null)continue;
                    m.push();m.translate(p.getX()-v.x(),p.getY()-v.y(),p.getZ()-v.z());
                    submit(r,s,m,queue,state);
                    stage.lettering(board,m,consumers,pos);m.pop();
                }
                cast.render(new Cast.Context(eye,m,consumers,state,queue),t);
                commands.render();
                consumers.draw();
                stack.set(view).translate((float)(Show.X-v.x()),(float)-v.y(),(float)(Show.Z-v.z()));
                stage.draw(true,fr,pos);
            }finally{
                queue.clear();
                if(oldCamera==null)dispatcher.clearCamera();else dispatcher.configure(oldCamera,target);
                stack.popMatrix();RenderSystem.restoreProjectionMatrix();RenderSystem.setShaderFog(fog);
                RenderSystem.setShaderLights(lights);
                RenderSystem.outputColorTextureOverride=color;
                RenderSystem.outputDepthTextureOverride=depth;
            }
        }
        <S extends net.minecraft.client.render.block.entity.state.BlockEntityRenderState> void submit(
            net.minecraft.client.render.block.entity.BlockEntityRenderer<net.minecraft.block.entity.SignBlockEntity,S> r,
            net.minecraft.block.entity.SignBlockEntity sign, MatrixStack matrices,
            net.minecraft.client.render.command.OrderedRenderCommandQueue queue,
            net.minecraft.client.render.state.CameraRenderState camera){
            var state=r.createRenderState();
            r.updateRenderState(sign,state,1,camera.pos,null);
            state.lightmapCoordinates=0xf000f0;
            r.render(state,matrices,queue,camera);
        }
    }
}
