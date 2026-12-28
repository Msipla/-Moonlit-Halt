package dev.mispla.wayfarer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static dev.mispla.wayfarer.Instruments.*;

/** Small engraved silhouettes. Use shape and a lit detent as well as colour to show the active drive. */
final class ModeDial extends Instruments.Key {
    private static final String[][] CUTS={
        {"  #########     "," ###########    "," #  #  #  ##    "," #  #  #  ####  "," ##########  ## "," #+++++++###### "," ############## "," ##  ######  ## ","  #++#    #++#  ","   ##      ##   "},
        {"       #        ","       ###      ","       #        ","     #####      ","    # + + #     ","  ###########   ","  ##########  ##","   ++++++++++++ ","    ##########  "," ++   ++   ++   "},
        {"       ##       ","      ####      ","      #++#      ","     ######     ","   ###++++###   "," ###++####++### ","##   ######   ##","      #++#      ","     ######     ","    ##    ##    "},
        {"       ###      ","       #        ","      ###       ","   ##########  #","  ############ #"," # ++ # ++ #####"," ############# #","  ###########  #","    #######     ","  +           + "}
    };
    private final int index;
    ModeDial(int x,int y,Hull.Mode mode,Runnable action){
        super(x,y,69,19,mode==Hull.Mode.LAND?"房车":mode.title,action);
        index=mode.ordinal();
    }
    @Override public void renderWidget(GuiGraphics g,int mx,int my,float dt){
        int x=getX(),y=getY();
        boolean hot=isHoveredOrFocused()&&active;
        int ink=selected?GOLD:hot?IVORY:active?FOAM:0xff708386;
        Brass.patch(g,x,y,69,19,selected?384:192,selected?320:325,119,24);
        Brass.border(g,x,y,69,19,selected?GOLD:hot?FOAM:EDGE);
        if(!active&&!selected)g.fill(x+1,y+1,x+68,y+18,0x70091213);
        var shape=CUTS[index];
        for(int row=0;row<shape.length;row++){
            var line=shape[row];
            for(int col=0;col<line.length();col++){
                char c=line.charAt(col);
                if(c!=' ')g.fill(x+7+col,y+4+row,x+8+col,y+5+row,c=='#'?ink:selected?IVORY:BRASS);
            }
        }
        g.drawString(Minecraft.getInstance().font,getMessage(),x+29,y+5,selected?IVORY:ink,false);
        g.fill(x+57,y+7,x+62,y+12,INK);
        g.fill(x+58,y+8,x+61,y+11,selected?FOAM:EDGE);
    }
}
