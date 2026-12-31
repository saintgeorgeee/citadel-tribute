package it.cov;
import java.io.*;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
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
    record Mesh(Box box,GpuBuffer buffer,int count){}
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
                    var id=text(in);
                    if(id.equals("minecraft:chain"))id="minecraft:iron_chain";
                    var b=Registries.BLOCK.get(Identifier.of(id));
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
                sign.read(net.minecraft.storage.NbtReadView.create(net.minecraft.util.ErrorReporter.EMPTY,mc.world.getRegistryManager(),tag));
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
            if(state.getRenderType()!=BlockRenderType.MODEL||(BlockRenderLayers.getBlockLayer(state).isTranslucent())!=translucent)continue;
            pos.set(s.x+(i&15),s.y+(i>>8),s.z+((i>>4)&15));
            m.push();m.translate(pos.getX()-X,pos.getY(),pos.getZ()-Z);
            random.setSeed(state.getRenderingSeed(pos));manager.renderBlock(state,pos,this,m,out,true,manager.getModel(state).getParts(random));m.pop();
        }
        var data=out.endNullable();
        if(data!=null){
            try(data){
                var v=RenderSystem.getDevice().createBuffer(()->"Citadel mesh",GpuBuffer.USAGE_VERTEX,data.getBuffer());
                (translucent?glass:solid).add(new Mesh(new Box(s.x,s.y,s.z,s.x+16,s.y+16,s.z+16),v,data.getDrawParameters().indexCount()));
            }
        }
    }
    void draw(boolean transparent,Frustum fr,Vec3d eye){
        var list=transparent?glass:solid;
        if(transparent)list.sort(Comparator.comparingDouble(a->-a.box.getCenter().squaredDistanceTo(eye)));
        var layer=transparent?RenderLayers.translucentMovingBlock():RenderLayers.cutout();
        var index=RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        var indices=index.getIndexBuffer(list.stream().mapToInt(Mesh::count).max().orElse(6));
        var uniform=RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(),
            new org.joml.Vector4f(1),new org.joml.Vector3f(),new org.joml.Matrix4f());
        var atlas=mc.getTextureManager().getTexture(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"Citadel",
            RenderSystem.outputColorTextureOverride,OptionalInt.empty(),RenderSystem.outputDepthTextureOverride,OptionalDouble.empty())){
            pass.setPipeline(layer.getRenderPipeline());
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms",uniform);
            pass.bindTexture("Sampler0",atlas.getGlTextureView(),atlas.getSampler());
            pass.bindTexture("Sampler2",mc.gameRenderer.getLightmapTextureManager().getGlTextureView(),RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.setIndexBuffer(indices,index.getIndexType());
            for(var a:list)if(fr.isVisible(a.box)){
                pass.setVertexBuffer(0,a.buffer);
                pass.drawIndexed(0,0,a.count,1);
            }
        }
    }
    public void close(){
        alloc.close();
        for(var l:List.of(solid,glass))for(var a:l)a.buffer.close();
    }
}
