package it.cov;
import java.io.*;
import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.biome.ColorResolver;
import net.minecraft.world.chunk.light.LightingProvider;
import static it.cov.core.Show.*;

final class Stage implements BlockRenderView,AutoCloseable {
    final MinecraftClient mc=MinecraftClient.getInstance();
    record Section(int x,int y,int z,BlockState[] states){}
    record Mesh(Box box,VertexBuffer buffer){}
    final ArrayList<Section> sections=new ArrayList<>();
    final BlockState[][] index=new BlockState[13*13*24][];
    record Board(SignBlockEntity model,SignText front,SignText back){}
    final ArrayList<Board> signs=new ArrayList<>();
    final ArrayList<Mesh> solid=new ArrayList<>(),glass=new ArrayList<>();
    final BufferAllocator alloc=new BufferAllocator(1<<20);
    final net.minecraft.util.math.random.Random random=net.minecraft.util.math.random.Random.create(0);
    int built;
    static int key(int x,int y,int z){return ((x+1729)*13+z-842)*24+y+4;}
    public BlockState getBlockState(BlockPos p){
        int x=p.getX()>>4,z=p.getZ()>>4,y=p.getY()>>4;
        if(x>=-1729&&x<=-1717&&z>=842&&z<=854&&y>=-4&&y<20){
            var s=index[key(x,y,z)];
            if(s!=null)return s[(p.getY()&15)*256+(p.getZ()&15)*16+(p.getX()&15)];
        }
        return Blocks.AIR.getDefaultState();
    }
    public BlockEntity getBlockEntity(BlockPos p){return null;}
    public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
    public int getHeight(){return 384;}
    public int getBottomY(){return -64;}
    public int getLightLevel(LightType t,BlockPos p){return 15;}
    public int getBaseLightLevel(BlockPos p,int a){return 15;}
    public LightingProvider getLightingProvider(){return mc.world.getLightingProvider();}
    public float getBrightness(Direction d,boolean shade){return !shade?1:switch(d){case DOWN->.5f;case UP->1;case EAST,WEST->.6f;default->.8f;};}
    public int getColor(BlockPos p,ColorResolver c){return 0x8db668;}
    static String text(DataInputStream s)throws IOException{return new String(s.readNBytes(s.readInt()),java.nio.charset.StandardCharsets.UTF_8);}
    static <T extends Comparable<T>> BlockState apply(BlockState s,Property<T> p,String v){return s.with(p,p.parse(v).orElseThrow());}
    void load()throws IOException{
        try(var in=new DataInputStream(new BufferedInputStream(Stage.class.getResourceAsStream("/stage/map.bin")))){
            for(int n=in.readInt();n>0;n--){
                int x=in.readInt(),y=in.readInt(),z=in.readInt();
                BlockState[] pal=new BlockState[in.readInt()];
                for(int i=0;i<pal.length;i++){
                    var b=Registries.BLOCK.get(Identifier.of(text(in)));
                    var state=b.getDefaultState();
                    for(int j=in.readInt();j>0;j--)state=apply(state,b.getStateManager().getProperty(text(in)),text(in));
                    pal[i]=state;
                }
                var arr=new BlockState[4096];
                for(int i=0;i<arr.length;i++)arr[i]=pal[in.readUnsignedShort()];
                index[key(x,y,z)]=arr;
                sections.add(new Section(x*16,y*16,z*16,arr));
            }
            for(int n=in.readInt();n>0;n--){
                var p=new BlockPos(in.readInt(),in.readInt(),in.readInt());
                var sign=(SignBlockEntity)((BlockEntityProvider)getBlockState(p).getBlock()).createBlockEntity(p,getBlockState(p));
                var tag=new net.minecraft.nbt.NbtCompound();
                for(String side:List.of("front_text","back_text")){
                    var value=new net.minecraft.nbt.NbtCompound();
                    value.putString("color",text(in));value.putBoolean("has_glowing_text",in.readInt()!=0);
                    var messages=new net.minecraft.nbt.NbtList();
                    for(int j=0;j<4;j++)messages.add(net.minecraft.nbt.NbtString.of(text(in)));
                    value.put("messages",messages);
                    tag.put(side,value);
                }
                sign.read(tag,mc.world.getRegistryManager());
                var blank=(SignBlockEntity)((BlockEntityProvider)getBlockState(p).getBlock()).createBlockEntity(p,getBlockState(p));
                signs.add(new Board(blank,sign.getFrontText(),sign.getBackText()));
            }
        }
    }
    // Fill open cells of the ice star when the recorded positions run out.
    void extraSeats(it.cov.core.Show show,List<String> names){
        if(names.size()<=75)return;
        var spots=new ArrayList<BlockPos>();
        for(int x=-23;x<=23;x++)for(int z=-14;z<=22;z++){
            var p=new BlockPos(X+x,-62,Z+z);
            var b=getBlockState(p);
            if((b.isOf(Blocks.BLUE_ICE)||b.isOf(Blocks.PACKED_ICE)||b.isOf(Blocks.ICE))
                &&getBlockState(p.up()).getCollisionShape(this,p.up()).isEmpty()
                &&getBlockState(p.up(2)).getCollisionShape(this,p.up(2)).isEmpty())spots.add(p);
        }
        var rng=new java.util.Random(4257);
        Collections.shuffle(spots,rng);
        int n=75;
        for(var p:spots){
            if(n>=names.size())break;
            double x=p.getX()-X+.5,z=p.getZ()-Z+.5;
            if(show.guests.stream().anyMatch(g->Math.hypot(g.x()-x,g.z()-z)<.98))continue;
            double delay=rng.nextDouble()*.39;
            show.guests.add(new Guest(names.get(n++),x,-61,z,135.87+rng.nextDouble()*3.25,
                show.guests.get(0).bow()+.39+.033*Math.hypot(x,z+14)+delay,rng.nextDouble()*24-12,rng.nextDouble()*8-4));
        }
    }
    // Optimizers cull vanilla sign lettering from the server camera.
    // Keep the board model blank and position its lettering in the stage view.
    void lettering(Board board,MatrixStack m,VertexConsumerProvider buffers,Vec3d eye){
        var sign=board.model();
        var state=sign.getCachedState();
        boolean hanging=sign instanceof HangingSignBlockEntity;
        m.translate(.5,hanging?.625:.5,.5);
        m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-((AbstractSignBlock)state.getBlock()).getRotationDegrees(state)));
        if(!hanging&&!(state.getBlock() instanceof SignBlock))m.translate(0,-.3125,-.4375);
        var font=mc.textRenderer;
        float scale=(hanging?.9f:2f/3)/64;
        for(int side=0;side<2;side++){
            var value=side==0?board.front():board.back();
            var lines=value.getOrderedMessages(mc.shouldFilterText(),text->{
                var wrapped=font.wrapLines(text,sign.getMaxTextWidth());
                return wrapped.isEmpty()?net.minecraft.text.OrderedText.EMPTY:wrapped.getFirst();
            });
            m.push();
            if(side==1)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
            m.translate(0,hanging?-.32:1d/3,hanging?.073:.046667);
            m.scale(scale,-scale,scale);
            var matrix=m.peek().getPositionMatrix();
            int dark=net.minecraft.client.render.block.entity.AbstractSignBlockEntityRenderer.getTextColor(value);
            int color=value.isGlowing()?value.getColor().getSignColor():dark;
            boolean outline=value.isGlowing()&&(value.getColor()==net.minecraft.util.DyeColor.BLACK||sign.getPos().isWithinDistance(eye,16));
            for(int j=0;j<lines.length;j++){
                var line=lines[j];
                int x=-font.getWidth(line)/2,y=(j-2)*sign.getTextLineHeight();
                if(x==0)continue;
                if(outline)font.drawWithOutline(line,x,y,color,dark,matrix,buffers,0xf000f0);
                else font.draw(line,x,y,color,false,matrix,buffers,net.minecraft.client.font.TextRenderer.TextLayerType.POLYGON_OFFSET,0,0xf000f0);
            }
            m.pop();
        }
    }
    boolean build(){
        long limit=System.nanoTime()+12000000;
        while(built<sections.size()){
            Section s=sections.get(built++);
            bake(s,false);bake(s,true);
            if(System.nanoTime()>limit)return false;
        }
        return true;
    }
    void bake(Section s,boolean translucent){
        var m=new MatrixStack();
        var out=new BufferBuilder(alloc,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
        var pos=new BlockPos.Mutable();
        var manager=mc.getBlockRenderManager();
        for(int i=0;i<4096;i++){
            var state=s.states[i];
            if(state.getRenderType()!=BlockRenderType.MODEL||(RenderLayers.getBlockLayer(state)==RenderLayer.getTranslucent())!=translucent)continue;
            pos.set(s.x+(i&15),s.y+(i>>8),s.z+((i>>4)&15));
            m.push();m.translate(pos.getX()-X,pos.getY(),pos.getZ()-Z);
            manager.renderBlock(state,pos,this,m,out,true,random);m.pop();
        }
        var data=out.endNullable();
        if(data!=null){
            var v=new VertexBuffer(GlUsage.STATIC_WRITE);v.bind();v.upload(data);VertexBuffer.unbind();
            (translucent?glass:solid).add(new Mesh(new Box(s.x,s.y,s.z,s.x+16,s.y+16,s.z+16),v));
        }
    }
    void draw(boolean transparent,Frustum fr,Vec3d eye){
        var list=transparent?glass:solid;
        if(transparent)list.sort(Comparator.comparingDouble(a->-a.box.getCenter().squaredDistanceTo(eye)));
        var layer=transparent?RenderLayer.getTranslucentMovingBlock():RenderLayer.getCutoutMipped();
        layer.startDrawing();
        try{
            for(var a:list)if(fr.isVisible(a.box)){
                a.buffer.bind();
                a.buffer.draw(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix(),com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix(),com.mojang.blaze3d.systems.RenderSystem.getShader());
            }
        }finally{VertexBuffer.unbind();layer.endDrawing();}
    }
    public void close(){
        alloc.close();
        for(var l:List.of(solid,glass))for(var a:l)a.buffer.close();
    }
}
