package it.cov;

import it.cov.core.Show;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;

// Normal spectator flight via client input. Only the server can change modes or teleport.
final class Travel {
    enum Step { START, TRANSFER, SPECTATE, FLY, LAND, DONE }
    final MinecraftClient mc=MinecraftClient.getInstance();
    final ClientPlayerEntity p=mc.player;
    final Object connection=mc.getNetworkHandler();
    final Vec3d center=new Vec3d(Show.X,-61,Show.Z);
    final Vec3d seat;
    final float yaw;
    Step step=Step.START;
    Input original;
    int wait,settled;
    String warning;
    final Flight controls=new Flight();
    Travel(Show show){
        String name=p.getGameProfile().name();
        Vec3d dest=null;
        if(name.equalsIgnoreCase("Sheepflub6"))dest=new Vec3d(Show.X,-62,Show.Z-41.43);
        else if(name.equalsIgnoreCase("GlitchTM"))dest=new Vec3d(Show.X,-63,Show.Z-29.11);
        else for(var g:show.guests)if(g.name().equalsIgnoreCase(name)){
            dest=new Vec3d(Show.X+g.x(),g.y(),Show.Z+g.z());break;
        }
        seat=dest;
        yaw=dest==null||name.equalsIgnoreCase("Sheepflub6")?0:
            (float)Math.toDegrees(Math.atan2(dest.x-Show.X,Show.Z-41.5-dest.z));
    }
    // Floor 12 automatically seats the player in a boat after /tt.
    boolean transferBoat(){
        return (step==Step.TRANSFER||step==Step.SPECTATE)&&p.getVehicle() instanceof net.minecraft.entity.vehicle.BoatEntity;
    }
    boolean near(){return p.getEntityPos().squaredDistanceTo(center)<=40000;}
    void command(String cmd,Step next){
        wait=0;step=next;
        p.networkHandler.sendChatCommand(cmd);
    }
    void spectator(){
        if(p.isSpectator()){step=Step.SPECTATE;wait=0;}
        else command("gamemode spectator",Step.SPECTATE);
    }
    void tick(double elapsed){
        if(step==Step.DONE||elapsed<1)return;
        if(p!=mc.player||connection!=mc.getNetworkHandler()||!Watch.boatLabs(mc)||!p.isAlive()||(p.hasVehicle()&&!transferBoat())||elapsed>140){
            stop("Travel interrupted.");return;
        }
        wait++;
        switch(step){
            case START -> {
                if(seat==null){stop("No seat available.");return;}
                if(!p.isSpectator()&&mc.interactionManager.getCurrentGameMode()!=GameMode.ADVENTURE){
                    stop("Travel requires adventure or spectator mode.");return;
                }
                if(near())spectator();
                else command("tt CitadelOfVoidFloor12",Step.TRANSFER);
            }
            case TRANSFER -> {
                if(near()&&wait>=8){
                    if(transferBoat()&&wait<40){
                        if(p.input!=controls){original=p.input;p.input=controls;}
                    }else{release();spectator();}
                }
                else if(wait>200)stop("Floor 12 transfer not confirmed.");
            }
            case SPECTATE -> {
                if(p.isSpectator()&&!p.hasVehicle()&&near()&&p.getAbilities().flying){
                    original=p.input;p.input=controls;step=Step.FLY;wait=0;
                }else if(wait>120)stop("Spectator mode not confirmed.");
            }
            case FLY -> {
                if(!p.isSpectator()||p.input!=controls||!near()){stop("Spectator flight interrupted.");return;}
                if(atSeat()&&p.getVelocity().lengthSquared()<.0001){
                    if(++settled>=12){
                        release();
                        p.setYaw(yaw);p.setPitch(0);
                        if(safe())command("gamemode adventure",Step.LAND);
                        else stop("Seat blocked or map not verified.");
                    }
                }else settled=0;
            }
            case LAND -> {
                if(mc.interactionManager.getCurrentGameMode()==GameMode.ADVENTURE){
                    step=Step.DONE;
                    Live.LOG.info("Citadel adventure mode confirmed at {}",p.getEntityPos());
                }else if(wait>120)stop("Adventure mode not confirmed.");
            }
            default -> {}
        }
    }
    boolean atSeat(){
        var v=p.getEntityPos().subtract(seat);
        return v.horizontalLengthSquared()<.0144&&v.y>=.01&&v.y<.56;
    }
    boolean safe(){
        var w=mc.world;
        if(!w.getBlockState(new BlockPos(Show.X,-62,Show.Z)).isOf(Blocks.PACKED_ICE)
            ||!w.getBlockState(new BlockPos(Show.X,-63,Show.Z-42)).isOf(Blocks.PURPLE_CONCRETE))return false;
        var a=p.getEntityPos();
        Box box=new Box(a.x-.3,seat.y,a.z-.3,a.x+.3,seat.y+1.81,a.z+.3);
        if(!w.isSpaceEmpty(p,box)||!w.getOtherEntities(p,box,e->!e.isSpectator()&&e.isCollidable(p)).isEmpty())return false;
        for(var other:w.getPlayers())if(other!=p&&!other.isSpectator()&&other.getBoundingBox().intersects(box))return false;
        for(var b:BlockPos.iterate(BlockPos.ofFloored(box.minX,box.minY,box.minZ),BlockPos.ofFloored(box.maxX,box.maxY,box.maxZ))){
            var state=w.getBlockState(b);
            if(!state.isAir()&&!state.isOf(Blocks.LIGHT))return false;
        }
        var floor=w.getBlockState(BlockPos.ofFloored(a.x,seat.y-.1,a.z));
        return floor.isOf(Blocks.PACKED_ICE)||floor.isOf(Blocks.BLUE_ICE)||floor.isOf(Blocks.ICE)
            ||floor.isOf(Blocks.GILDED_BLACKSTONE)||floor.isOf(Blocks.BLACK_CONCRETE)
            ||floor.isOf(Blocks.PURPLE_CONCRETE)||floor.isOf(Blocks.CRIMSON_HYPHAE);
    }
    void release(){
        if(p.input==controls&&original!=null)p.input=original;
    }
    void stop(String reason){
        release();step=Step.DONE;warning=reason;
        Live.LOG.warn("Citadel: {}",reason);
    }
    void close(){
        release();
        if(mc.player!=p)return;
        if(p.isSpectator()&&step!=Step.START){
            p.sendMessage(Text.literal("Citadel • Still in spectator. Move to safe ground before /gamemode adventure."),false);
        }else if(warning!=null)p.sendMessage(Text.literal("Citadel • "+warning),false);
    }
    final class Flight extends Input {
        public void tick(){
            movementVector=Vec2f.ZERO;playerInput=PlayerInput.DEFAULT;
            if(step==Step.TRANSFER&&transferBoat()){
                playerInput=new PlayerInput(false,false,false,false,false,true,false);
                return;
            }
            if(!p.isSpectator()||step!=Step.FLY)return;
            var d=seat.subtract(p.getEntityPos());var v=p.getVelocity();
            // Steer toward the projected stopping point, then let vanilla drag settle.
            double dx=d.x-v.x/.09,dz=d.z-v.z/.09;
            double distance=Math.hypot(dx,dz);
            boolean go=distance>.065;
            if(go){
                p.setYaw((float)Math.toDegrees(Math.atan2(-dx,dz)));p.setPitch(0);
                movementVector=new Vec2f(0,(float)Math.min(1,distance*.75));
            }else p.setYaw(yaw);
            double rise=d.y+.27-v.y/.4;
            double margin=Math.max(.193,p.getAbilities().getFlySpeed()*3.8);
            playerInput=new PlayerInput(go,false,false,false,rise>margin,rise< -margin,false);
        }
    }
}
