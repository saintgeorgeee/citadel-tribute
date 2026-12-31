package it.cov;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.texture.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.util.*;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.*;
import net.minecraft.entity.player.*;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import it.cov.core.Show;
import java.util.*;
import java.nio.file.*;
import static it.cov.core.Show.*;

/** Render-only actors never join the world, entity tracker or player list. */
final class Cast {
    private final MinecraftClient mc=MinecraftClient.getInstance();
    private final ClientWorld world=mc.world;
    private final Map<String,Performer> players=new HashMap<>();
    private final ArrayList<Identifier> textures=new ArrayList<>();
    private final ItemEntity[] crumbs=new ItemEntity[80];
    private final ItemStack cookie=new ItemStack(Items.COOKIE);
    private final Hull boat=new Hull();
    Show show;
    private double t;
    record Context(Camera camera, MatrixStack matrixStack, VertexConsumerProvider consumers,net.minecraft.client.render.state.CameraRenderState state,net.minecraft.client.render.command.OrderedRenderCommandQueue queue){}
    private Context ctx;
    private final List<Crumb> bites=new ArrayList<>();
    private static final Identifier COOKIE=Identifier.ofVanilla("textures/item/cookie.png");
    private record Crumb(double born,Vec3d pos,Vec3d speed,float u,float v,float size,double life){}
    // Use the take clock, including when a frame is skipped. Never emit into the connected world.
    private void prepareBites(){
        var pace=show.takes.pace;
        var rng=new java.util.Random(317);
        int last=0;
        for(double s=pace.real(123.4);s<pace.real(THRONE);s+=.01){
            Actor a=show.hero(pace.script(s));
            int use=a.use();
            if(use!=last&&use>0&&use<=24&&use%4==0){
                var forward=Vec3d.fromPolar((float)a.pitch(),(float)a.head());
                var right=Vec3d.fromPolar(0,(float)a.head()+90);
                var mouth=new Vec3d(X+a.x(),a.y()+(a.crouch()?1.17:1.45),Z+a.z()).add(forward.multiply(.37));
                for(int n=0;n<5;n++){
                    var pos=mouth.add(right.multiply(rng.nextDouble(-.105,.105))).add(0,rng.nextDouble(-.07,.06),0);
                    var vel=right.multiply(rng.nextDouble(-.071,.071)).add(forward.multiply(rng.nextDouble(.008,.065))).add(0,rng.nextDouble(.015,.102),0);
                    bites.add(new Crumb(s,pos,vel,(3+rng.nextInt(7))/16f,(3+rng.nextInt(7))/16f,
                        .028f+rng.nextFloat()*.029f,.24+rng.nextDouble()*.22));
                }
            }
            last=use;
        }
    }
    private void drawBites(){
        if(t<123.4||t>=THRONE)return;
        double now=show.takes.pace.real(t);
        var m=ctx.matrixStack();
        var layer=RenderLayers.entityCutoutNoCull(COOKIE);
        for(var c:bites){
            double dt=now-c.born;
            if(dt<0||dt>=c.life)continue;
            double ticks=dt*20;
            var rel=c.pos.add(c.speed.multiply(ticks)).add(0,-.013*ticks*ticks,0).subtract(ctx.camera().getCameraPos());
            m.push();
            m.translate(rel.x,rel.y,rel.z);
            m.multiply(ctx.camera().getRotation());
            var out=ctx.consumers().getBuffer(layer);
            float r=c.size;
            for(int i=0;i<4;i++){
                boolean right=i==1||i==2,top=i>=2;
                out.vertex(m.peek(),right?r:-r,top?r:-r,0).color(255,255,255,255)
                    .texture(c.u+(right?.25f:0),c.v+(top?0:.25f)).overlay(OverlayTexture.DEFAULT_UV)
                    .light(0xf000f0).normal(m.peek(),0,0,1);
            }
            m.pop();
        }
    }
    Cast(Show show){
        this.show=show;
        prepareBites();
        player("Sheepflub6"); player("GlitchTM");
        for(var g:show.guests)player(g.name());
        for(int i=0;i<crumbs.length;i++)crumbs[i]=new ItemEntity(world,0,0,0,cookie.copy());
    }
    void close(){ for(var id:textures)mc.getTextureManager().destroyTexture(id); }
    private Performer player(String name){return players.computeIfAbsent(name,Performer::new);}
    private class Hull extends BoatEntity{
        double[] pose;
        Hull(){super(EntityType.BIRCH_BOAT,Cast.this.world,()->Items.BIRCH_BOAT);}
        @Override public float lerpPaddlePhase(int side,float delta){
            double tick=(t-40)*20;
            int key=(int)Math.floor(tick), length=0;
            while(length<16 && show.hull(40+(key-length)/20d)[5+side]>.5)length++;
            return length==0?0:(float)((length-1+tick-key)*Math.PI/8);
        }
    }
    private class Performer extends OtherClientPlayerEntity {
        private SkinTextures skin;
        private net.minecraft.client.network.PlayerListEntry entry;
        private boolean seated;
        Performer(String name){
            super(Cast.this.world,new GameProfile(UUID.nameUUIDFromBytes(("cov/"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8)),name));
            skin=DefaultSkinHelper.getSkinTextures(getUuid());
            var id=name.toLowerCase(Locale.ROOT);
            entry=mc.getNetworkHandler().getPlayerListEntry(name);
            var file=Live.dir.resolve("skins").resolve(id+".png");
            if(Files.isRegularFile(file))try(var input=Files.newInputStream(file)){
                var image=NativeImage.read(input);
                var texture=Identifier.of("covstudio","profiles/"+id);
                var model=Files.readString(Live.dir.resolve("skins").resolve(id+".txt")).strip().equals("slim")?PlayerSkinType.SLIM:PlayerSkinType.WIDE;
                mc.getTextureManager().registerTexture(texture,new NativeImageBackedTexture(()->id,image));
                textures.add(texture);
                skin=new SkinTextures(new AssetInfo.SkinAssetInfo(texture,id),null,null,model,false);
            }catch(Exception e){Live.LOG.warn("Skin {}",name,e);}
        }
        @Override public SkinTextures getSkin(){return entry!=null?entry.getSkinTextures():skin!=null?skin:super.getSkin();}
        @Override public boolean isModelPartVisible(PlayerModelPart p){return true;}
        @Override public boolean hasVehicle(){return seated;}
        @Override public boolean isUsingItem(){return itemUseTimeLeft>0;}
        void pose(Actor a){
            seated=a.seated();
            setMainArm(a.leftArm()?Arm.LEFT:Arm.RIGHT);
            preferredHand=a.offhand()?Hand.OFF_HAND:Hand.MAIN_HAND;
            handSwinging=a.swing()>0;
            lastHandSwingProgress=handSwingProgress=a.swing();
            setSneaking(a.crouch()); setPose(a.crouch()?EntityPose.CROUCHING:EntityPose.STANDING);
            setYaw(lastYaw=(float)a.body()); lastBodyYaw=bodyYaw=lastYaw;
            lastHeadYaw=headYaw=(float)a.head(); setPitch(lastPitch=(float)a.pitch());
            age=(int)(t*20)+(getId()&31);
            limbAnimator.reset();
            limbAnimator.updateLimbs((float)(a.phase()-a.walk()),1,1);
            limbAnimator.updateLimbs((float)a.walk(),1,1);
            if(a.cookie()!=!getMainHandStack().isEmpty())equipStack(EquipmentSlot.MAINHAND,a.cookie()?cookie.copy():ItemStack.EMPTY);
            itemUseTimeLeft=a.use();activeItemStack=a.use()>0?getMainHandStack():ItemStack.EMPTY;
        }
    }
    private void draw(Entity e,double x,double y,double z){
        e.setPosition(e.lastX=e.lastRenderX=x,e.lastY=e.lastRenderY=y,e.lastZ=e.lastRenderZ=z);
        Vec3d eye=ctx.camera().getCameraPos();
        var renderer=mc.getEntityRenderDispatcher();
        var state=renderer.getAndUpdateRenderState(e,1);
        state.light=0xf000f0;
        state.shadowPieces.clear();
        renderer.render(state,ctx.state(),x-eye.x,y-eye.y,z-eye.z,ctx.matrixStack(),ctx.queue());
    }
    private void actor(Actor a){
        var p=player(a.name()); p.pose(a);
        draw(p,X+a.x(),a.y(),Z+a.z());
    }
    void render(Context context,double time){
        ctx=context;t=time;
        // Hold the first recorded seated pose and matching hull together during the fly-in.
        double sheepTime=Math.max(37.0,t);
        if(show.hasBoat(sheepTime)){
            double[] b=boat.pose=show.hull(sheepTime);
            boat.setYaw(boat.lastYaw=(float)b[4]);boat.age=(int)(20*t);
            draw(boat,b[1],b[2],b[3]);
        }
        if(show.hasHero(sheepTime))actor(show.hero(sheepTime));
        if(show.hasAuthor(t))actor(show.author(t));
        for(int n=0;n<show.guests.size();n++){
            var g=show.guests.get(n);
            if(show.ceremony(t)>=g.start())actor(show.guest(g,t));
        }
        int i=0;
        for(var p:show.cookies(t)){
            var e=crumbs[i++];e.age=(int)(p.age()*20);
            draw(e,p.x()+X,p.y(),p.z()+Z);
        }
        drawBites();
        ctx=null;
    }
}
