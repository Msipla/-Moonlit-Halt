package dev.mispla.wayfarer;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

public final class Wayfarer implements ModInitializer {
    static final SoundEvent ROLL=SoundEvent.createVariableRangeEvent(id("tread"));
    static final SoundEvent WASH=SoundEvent.createVariableRangeEvent(id("wash"));
    static final SoundEvent DOWNWASH=SoundEvent.createVariableRangeEvent(id("downwash"));
    static final SoundEvent BUBBLES=SoundEvent.createVariableRangeEvent(id("cavitation"));
    static final SoundEvent RELEASE=SoundEvent.createVariableRangeEvent(id("release"));
    static final SoundEvent JOIN=SoundEvent.createVariableRangeEvent(id("dovetail"));
    static final SoundEvent GLAZE=SoundEvent.createVariableRangeEvent(id("glaze"));
    static final SoundEvent PAWL=SoundEvent.createVariableRangeEvent(id("pawl"));
    static final SoundEvent CHIME=SoundEvent.createVariableRangeEvent(id("copper_chime"));
    static final SoundEvent ENGINE=SoundEvent.createVariableRangeEvent(id("engine"));
    static final SoundEvent CLUTCH=SoundEvent.createVariableRangeEvent(id("clutch"));
    static final SoundEvent SERVO=SoundEvent.createVariableRangeEvent(id("servo"));
    static final SoundEvent BRAKE=SoundEvent.createVariableRangeEvent(id("brake"));
    static final Block DESK=new Interior.Desk(), LAMP=new Interior.Lamp();
    static final Block[] FITTINGS=java.util.Arrays.stream(Furnishing.ALL).map(Furniture::create).toArray(Block[]::new);
    static final RigSocket ARM=new RigSocket(RigPlan.Kind.ARM), BELT=new RigSocket(RigPlan.Kind.BELT),
        FAN=new RigSocket.Crown(), DUCT=new RigSocket(RigPlan.Kind.DUCT),
        FOIL=new RigSocket.Foil(), WALK=new RigSocket(RigPlan.Kind.WALK);
    static final Block CABINET=new CabinStorage();
    static BlockEntityType<Furniture.Pivot> PIVOT_TYPE;
    static final Block RISER=new SlideRail.Riser(), RAIL=new SlideRail(), SHOE=new SlideRail.Shoe();
    static final ResourceLocation ROAD=id("road");
    static final ResourceLocation SLIDE=id("slide"), CABINS=id("cabins"), LAUNCH=id("launch");
    static final ResourceLocation BUILD=id("loft_build");
    static final ResourceLocation NAV=id("nav"), REFIT=id("refit");
    static final ResourceLocation CONTROL = id("control"), STATUS = id("status");
    static ResourceLocation id(String path) { return new ResourceLocation("wayfarer", path); }
    static final ResourceLocation OPEN=id("open"), PREVIEW=id("preview"), YARD=id("yard"), NOTICE=id("notice");
    static final ResourceLocation WING_EDIT=id("wing_edit"), WING_SAVE=id("wing_save");
    static final Block SPINDLE=new WingPanel.Spindle(), WING=new WingPanel();
    static final Block GANGWAY=new DeckMount(), STEP=new Gangway.Tread();
    static final Block GUARD=new PromenadeRail();
    static final Block SILL=new DeckMount();
    static final Block BALCONY=new DeckMount(), LEAF=new Balcony.Leaf();
    static final Block PARLOR=new ParlorDesk.Socket(), PANE=new Parlor.Panel();
    static BlockEntityType<ParlorDesk.Locker> LOCKER_TYPE;
    static BlockEntityType<Helm.Station> HELM_TYPE;
    static BlockEntityType<Recorder.Unit> RECORDER_TYPE;
    static final Block RECORDER=new Recorder();
    static final Block HELM=new Helm();
    static final Block STEAM=new Engine(Power.STEAM), SOLAR=new Engine(Power.SOLAR);
    static final Block MOTOR=new Block(BlockBehaviour.Properties.of().strength(2).sound(SoundType.METAL));
    static final Block BEACON=new Block(BlockBehaviour.Properties.of().strength(1).lightLevel(s->14).sound(SoundType.GLASS));
    static final Block GALLEY=new Galley();
    static BlockEntityType<Galley.Oven> GALLEY_TYPE;
    static final Block COUNTER=new ServingCounter();
    static final Block GAUGE=new SignalGauge();
    static final Block VALANCE=new Valance();
    static BlockEntityType<ServingCounter.Tray> TRAY_TYPE;
    static final Block CORE = new Keel();
    static final Block PANEL = plate(0), TRIM = plate(0), JET = plate(12), TREAD = new FramePlate(metal(0).noOcclusion()), TURBINE = new Block(metal(0));
    static final Item KIT = new Kit();
    static BlockEntityType<Drive> TYPE;

    private static BlockBehaviour.Properties metal(int light) {
        return BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.NETHERITE_BLOCK)
            .pushReaction(PushReaction.BLOCK).noLootTable().lightLevel(s -> light);
    }
    private static Block plate(int light) { return new FramePlate(metal(light)); }

    private static void part(String name,Block block) {
        Registry.register(BuiltInRegistries.BLOCK,id(name),block);
        Registry.register(BuiltInRegistries.ITEM,id(name),new BlockItem(block,new Item.Properties()));
    }
    public void onInitialize() {
        Carousel.register();
        OrderPanel.register();
        Shuttle.register();
        PatternPress.register();
        BerthLamp.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Assembly::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(DeckMotion::support);
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register(LastKeel::respawn);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->Assembly.forget(handler.player));
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->Boarding.join(handler.player));
        for(var sound:new SoundEvent[]{ENGINE,CLUTCH,BRAKE,SERVO,ROLL,WASH,DOWNWASH,BUBBLES,RELEASE,CHIME,JOIN,GLAZE,PAWL})
            Registry.register(BuiltInRegistries.SOUND_EVENT,sound.getLocation(),sound);
        part("recorder",RECORDER);
        part("helm",HELM);part("motor",MOTOR);part("steam",STEAM);part("solar",SOLAR);part("marker",BEACON);
        Registry.register(BuiltInRegistries.BLOCK, id("keel"), CORE);
        Registry.register(BuiltInRegistries.BLOCK, id("panel"), PANEL);
        Registry.register(BuiltInRegistries.BLOCK, id("trim"), TRIM);
        Registry.register(BuiltInRegistries.BLOCK, id("jet"), JET);
        Registry.register(BuiltInRegistries.BLOCK, id("tread"), TREAD);
        Registry.register(BuiltInRegistries.BLOCK, id("turbine"), TURBINE);
        Registry.register(BuiltInRegistries.ITEM, id("kit"), KIT);
        TYPE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("keel"),
            FabricBlockEntityTypeBuilder.create(Drive::new, CORE).build());
        part("galley",GALLEY);
        part("serving_counter",COUNTER);
        part("valance",VALANCE);
        part("signal_gauge",GAUGE);
        TRAY_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("serving_counter"),
            FabricBlockEntityTypeBuilder.create(ServingCounter.Tray::new,COUNTER).build());
        part("gangway",GANGWAY);
        part("balcony",BALCONY);part("landing_sill",SILL);
        Registry.register(BuiltInRegistries.BLOCK,id("balcony_leaf"),LEAF);
        Registry.register(BuiltInRegistries.BLOCK,id("gangway_step"),STEP);
        part("parlor",PARLOR);
        part("spindle",SPINDLE);
        part("rail",RAIL);
        part("promenade_rail",GUARD);
        part("writing_desk",DESK);part("reading_lamp",LAMP);
        for(var k:Furnishing.ALL)part(k.name,k.block());
        part("fitted_locker",CABINET);
        part("swing_arm",ARM);part("belt_unit",BELT);part("crown_rotor",FAN);
        part("iris_duct",DUCT);part("outrigger_foil",FOIL);part("heron_leg",WALK);
        PIVOT_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("fitting_pivot"),
            FabricBlockEntityTypeBuilder.create(Furniture.Pivot::new,Furnishing.TABLE.block(),
                Furnishing.CLOCK.block(),Furnishing.BLIND.block(),Furnishing.PENDANT.block()).build());
        CabinRest.init();
        Registry.register(BuiltInRegistries.BLOCK,id("level_floor"),RISER);
        Registry.register(BuiltInRegistries.BLOCK,id("slide_shoe"),SHOE);
        Registry.register(BuiltInRegistries.BLOCK,id("wing"),WING);
        Registry.register(BuiltInRegistries.BLOCK,id("parlor_panel"),PANE);
        RECORDER_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("recorder"),
            FabricBlockEntityTypeBuilder.create(Recorder.Unit::new,RECORDER).build());
        HELM_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("helm"),
            FabricBlockEntityTypeBuilder.create(Helm.Station::new,HELM).build());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents.CHUNK_LOAD.register(Helm::restore);
        LOCKER_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("parlor"),
            FabricBlockEntityTypeBuilder.create(ParlorDesk.Locker::new,PARLOR,CABINET).build());
        GALLEY_TYPE=Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,id("galley"),
            FabricBlockEntityTypeBuilder.create(Galley.Oven::new,GALLEY).build());
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e -> {e.accept(KIT);e.accept(HELM);e.accept(RECORDER);e.accept(MOTOR);e.accept(STEAM);e.accept(SOLAR);e.accept(BEACON);e.accept(GALLEY);e.accept(GANGWAY);e.accept(BALCONY);e.accept(SILL);e.accept(GUARD);e.accept(PARLOR);e.accept(SPINDLE);e.accept(RAIL);e.accept(DESK);e.accept(LAMP);for(var b:FITTINGS)e.accept(b);e.accept(CABINET);e.accept(ARM);e.accept(BELT);e.accept(FAN);e.accept(DUCT);e.accept(FOIL);e.accept(WALK);});
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(e->e.addAfter(GALLEY,COUNTER,VALANCE,GAUGE));
        ServerPlayNetworking.registerGlobalReceiver(WING_SAVE,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()!=16+WingPlan.BYTES)return;
            var keel=buf.readBlockPos();
            long ticket=buf.readLong();
            var bytes=new byte[WingPlan.BYTES];buf.readBytes(bytes);
            var plan=WingPlan.decode(bytes);
            if(plan==null)return;
            server.execute(()->{
                Drive d=Drive.aboard(player);
                if(d!=null && d.getBlockPos().equals(keel))d.wings.save(d,player,ticket,plan);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(ROAD,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()!=18)return;
            var keel=buf.readBlockPos();long id=buf.readLong();int cell=buf.readUnsignedShort();
            server.execute(()->{
                var d=Drive.aboard(player);
                if(d!=null&&keel.equals(d.getBlockPos()))d.cut(player,id,cell);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(CABINS,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()!=9+SlidePlan.BYTES)return;
            var keel=buf.readBlockPos();
            int action=buf.readUnsignedByte();
            byte[] bytes=new byte[SlidePlan.BYTES];buf.readBytes(bytes);
            var plan=SlidePlan.decode(bytes);
            if(plan==null||action>Cabins.FORGET)return;
            server.execute(()->{
                var d=Drive.aboard(player);
                if(d!=null&&keel.equals(d.getBlockPos()))d.slide.rooms.order(d,player,plan,action);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(SLIDE,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()!=9+SlidePlan.BYTES)return;
            long ticket=buf.readLong();
            int act=buf.readUnsignedByte();
            byte[] bytes=new byte[SlidePlan.BYTES];buf.readBytes(bytes);
            var plan=SlidePlan.decode(bytes);
            if(plan!=null&&act<=1)server.execute(()->Assembly.rail(player,ticket,plan,act==1));
        });
        ServerPlayNetworking.registerGlobalReceiver(BUILD,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()<19||buf.readableBytes()>10+Loft.LIMIT*9)return;
            boolean aboard=buf.readBoolean();
            long ticket=buf.readLong();
            var changes=Loft.read(buf);
            if(changes!=null)server.execute(()->Assembly.construct(player,aboard,ticket,changes));
        });
        ServerPlayNetworking.registerGlobalReceiver(REFIT,(server,player,handler,buf,sender)->{
            if(buf.readableBytes()!=16)return;
            var keel=buf.readBlockPos();
            long ticket=buf.readLong();
            server.execute(()->Assembly.applyRefit(player,keel,ticket));
        });
        ServerPlayNetworking.registerGlobalReceiver(NAV,(server,player,handler,buf,sender)->{
            if (buf.readableBytes() < 9) return;
            int action = buf.readByte();
            BlockPos target = buf.readBlockPos();
            // PLOT and RETURN carry a keel address so an old chart cannot steer another ship.
            int count = 0;
            if (action == SailingPlan.PLOT || action == SailingPlan.RETURN) {
                if (!buf.isReadable()) return;
                count = buf.readUnsignedByte();
                if (count < 1 || count > Pilotage.MAX_LEGS) return;
            } else if (action != 10 && action != SailingPlan.COPY
                    && action != SailingPlan.BIND && action != SailingPlan.REBIND && action != SailingPlan.NOTE
                    && (action < 0 || action >= Passage.SLOTS)) return;
            if (buf.readableBytes() != count * 8) return;
            var stops = new java.util.ArrayList<BlockPos>(count);
            for (int i = 0; i < count; i++) stops.add(buf.readBlockPos());
            server.execute(() -> {
                Drive drive = Drive.aboard(player);
                if (drive != null && drive.getLevel() == player.level() && player.isAlive())
                    drive.navigate(player, action, target, stops);
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(CONTROL, (server, player, handler, data, sender) -> {
            var command = Control.decode(data);
            if (command == null) return;
            int action = command.action();
            server.execute(() -> {
                if (!player.isAlive() || player.isSpectator()) return;
                if(action==40){Assembly.confirm(player);return;}
                if(action>=50 && action<50+Design.CONFIGURATIONS && player.getMainHandItem().is(KIT) && player.mayBuild()) {
                    var kit=player.getMainHandItem();
                    kit.getOrCreateTag().putInt("Blueprint",action-50);
                    player.displayClientMessage(Component.literal(Design.title(Design.settings(kit))+" · 方案已装入展开器"),true);
                    return;
                }
                Drive drive = Drive.aboard(player);
                if (drive != null && drive.getLevel() == player.level() && command.matches(drive.getBlockPos()))
                    drive.input(player, action);
            });
        });
    }

    // 0.5 and the construction kit use one byte. New helm orders also name
    // the keel so a delayed packet cannot steer the next vessel boarded.
    record Control(int action, BlockPos keel) {
        static Control decode(net.minecraft.network.FriendlyByteBuf packet) {
            int size = packet.readableBytes();
            if (size != 1 && size != 9) return null;
            int action = packet.readUnsignedByte();
            if (size == 9 && action >= 40 || size == 1 && (action>=14 && action<=18 || action >= 37 && action <= 39)) return null;
            return new Control(action, size == 9 ? packet.readBlockPos() : null);
        }

        // A brief status gap can close the panel during a key press. Only a
        // stop bound to this specific keel may outlive fresh telemetry.
        static boolean current(int action,int ticks,int brakeTicks,boolean bound) {
            return ticks>0 || action==0 && bound && brakeTicks>0;
        }
        boolean matches(BlockPos aboard) { return keel == null || keel.equals(aboard); }
    }

    private static final class Keel extends Block implements EntityBlock {
        Keel() { super(metal(7)); }
        public InteractionResult use(BlockState s,Level w,BlockPos pos,net.minecraft.world.entity.player.Player p,
                net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit) {
            if(p.getItemInHand(hand).getItem() instanceof BlockItem)return InteractionResult.PASS;
            return Helm.open(w,pos,p,hand);
        }
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Drive(pos, state); }
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide || type != TYPE) return null;
            return (world, pos, block, be) -> ((Drive)be).tick((ServerLevel) world);
        }
    }

    private static final class Kit extends Item {
        Kit() { super(new Properties().stacksTo(1)); }
        public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level world,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand) {
            if(hand==net.minecraft.world.InteractionHand.MAIN_HAND && player instanceof net.minecraft.server.level.ServerPlayer sp)
                ServerPlayNetworking.send(sp,YARD,PacketByteBufs.create());
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),world.isClientSide);
        }
        public void appendHoverText(ItemStack kit, Level world, java.util.List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("tooltip.wayfarer.free").withStyle(net.minecraft.ChatFormatting.GREEN));
            int n=Design.settings(kit);
            lines.add(Component.literal(Design.title(n)+" · "+Design.purpose(n)+"  /  对空右击选配"));
            lines.add(Component.translatable("tooltip.wayfarer.kit.survey").withStyle(net.minecraft.ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.wayfarer.kit.launch").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        public InteractionResult useOn(UseOnContext ctx) {
            if(ctx.getLevel().getBlockState(ctx.getClickedPos()).is(HELM))return InteractionResult.PASS;
            var player = ctx.getPlayer();
            if (player == null || !player.mayBuild()) return InteractionResult.FAIL;
            if (ctx.getLevel() instanceof ServerLevel world) {
                String error = Hull.launch(world, ctx.getClickedPos(), player, Design.settings(ctx.getItemInHand()));
                if (error != null) {
                    player.displayClientMessage(Component.literal(error), true);
                    return InteractionResult.FAIL;
                }
                if (!player.isCreative()) ctx.getItemInHand().shrink(1);
                player.displayClientMessage(Component.literal("从南端登舱  ·  空手右击控制台，先点缓行  ·  停船点制动驻停"), false);
            }
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
    }
}
